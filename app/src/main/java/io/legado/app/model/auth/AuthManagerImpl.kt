package io.legado.app.model.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.AuthToken
import io.legado.app.data.entities.UserInfo
import io.legado.app.help.crypto.KeystoreHelper
import io.legado.app.model.auth.api.AuthApiService
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 认证管理器实现类
 */
class AuthManagerImpl(
    private val apiService: AuthApiService,
    private val userStateManager: UserStateManager,
    private val context: Context? = null
) : AuthManager {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // 延迟初始化游客模式管理器
    private val guestModeManager: GuestModeManager? by lazy {
        context?.let { GuestModeManager.getInstance(it) }
    }
    
    override suspend fun login(phone: String, password: String): Result<LoginResponse> {
        return try {
            val result = apiService.login(phone, password)
            result.onSuccess { response ->
                // 保存用户信息和令牌
                saveUserAndToken(response.user, response.accessToken, response.refreshToken, response.expiresIn)
                userStateManager.updateLastLoginTime(response.user.id)
            }
            result
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Login failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun register(phone: String, code: String, password: String): Result<RegisterResponse> {
        return try {
            val result = apiService.register(phone, code, password)
            result.onSuccess { response ->
                // 保存用户信息和令牌
                saveUserAndToken(response.user, response.accessToken, response.refreshToken, response.expiresIn)
            }
            result
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Register failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun loginWithWechat(): Result<WechatLoginResponse> {
        return try {
            val result = apiService.loginWithWechat()
            result.onSuccess { response ->
                // 保存用户信息和令牌
                saveUserAndToken(response.user, response.accessToken, response.refreshToken, response.expiresIn)
                if (!response.isNewUser) {
                    userStateManager.updateLastLoginTime(response.user.id)
                }
            }
            result
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Wechat login failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 微信登录（带手机号授权）
     */
    suspend fun loginWithWechatAndPhone(phoneCode: String? = null): Result<WechatLoginResponse> {
        return try {
            // 如果AuthApiServiceImpl支持手机号授权，调用对应方法
            val apiServiceImpl = apiService as? io.legado.app.model.auth.api.AuthApiServiceImpl
            val result = apiServiceImpl?.loginWithWechatAndPhone(phoneCode) ?: apiService.loginWithWechat()
            
            result.onSuccess { response ->
                // 保存用户信息和令牌
                saveUserAndToken(response.user, response.accessToken, response.refreshToken, response.expiresIn)
                if (!response.isNewUser) {
                    userStateManager.updateLastLoginTime(response.user.id)
                }
            }
            result
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Wechat login with phone failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun refreshToken(): Result<TokenResponse> {
        return try {
            val currentToken = appDb.authTokenDao.getAuthToken()
            if (currentToken?.refreshToken == null) {
                return Result.failure(Exception("No refresh token available"))
            }
            
            val result = apiService.refreshToken(currentToken.refreshToken)
            result.onSuccess { response ->
                // 更新令牌
                saveToken(response.accessToken, response.refreshToken, response.expiresIn)
            }
            result
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Refresh token failed: ${e.message}")
            Result.failure(e)
        }
    }
    
    override fun logout() {
        scope.launch {
            try {
                // 清除本地数据
                userStateManager.logout()
                // 清除加密存储的敏感数据
                if (KeystoreHelper.isKeystoreSupported()) {
                    KeystoreHelper.deleteKey()
                }
                LogUtils.d("AuthManager", "Logout completed")
            } catch (e: Exception) {
                LogUtils.e("AuthManager", "Logout failed: ${e.message}")
            }
        }
    }
    
    override fun isLoggedIn(): Boolean {
        return userStateManager.userState.value.isLoggedIn
    }
    
    override fun getCurrentUser(): UserInfo? {
        return userStateManager.userState.value.user
    }
    
    override suspend fun getValidAccessToken(): String? {
        return try {
            val token = appDb.authTokenDao.getAuthToken()
            when {
                token == null -> null
                token.expiresIn <= System.currentTimeMillis() -> {
                    // 令牌过期，尝试刷新
                    val refreshResult = refreshToken()
                    if (refreshResult.isSuccess) {
                        appDb.authTokenDao.getAuthToken()?.accessToken
                    } else {
                        null
                    }
                }
                else -> {
                    // 令牌有效，解密返回
                    if (KeystoreHelper.isKeystoreSupported()) {
                        KeystoreHelper.decrypt(token.accessToken)
                    } else {
                        token.accessToken
                    }
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Failed to get valid access token: ${e.message}")
            null
        }
    }
    
    override suspend fun isTokenValid(): Boolean {
        return appDb.authTokenDao.hasValidToken(System.currentTimeMillis())
    }
    
    override suspend fun switchToGuestMode() {
        try {
            // 优先使用GuestModeManager
            val result = guestModeManager?.switchToGuestMode()
            if (result?.isSuccess == true) {
                LogUtils.d("AuthManager", "Switched to guest mode via GuestModeManager")
            } else {
                // 回退到UserStateManager
                userStateManager.switchToGuest()
                LogUtils.d("AuthManager", "Switched to guest mode via UserStateManager")
            }
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Failed to switch to guest mode: ${e.message}")
            throw e
        }
    }
    
    override fun canAccessFeature(feature: String): Boolean {
        return userStateManager.canAccessFeature(feature)
    }
    
    /**
     * 保存用户信息和令牌
     */
    private suspend fun saveUserAndToken(user: UserInfo, accessToken: String, refreshToken: String, expiresIn: Long) {
        // 保存用户信息
        userStateManager.switchToUser(user)
        
        // 保存令牌（如果refreshToken为空，使用accessToken作为refreshToken）
        val actualRefreshToken = if (refreshToken.isBlank()) accessToken else refreshToken
        saveToken(accessToken, actualRefreshToken, expiresIn)
    }
    
    /**
     * 保存令牌
     */
    private suspend fun saveToken(accessToken: String, refreshToken: String, expiresIn: Long) {
        try {
            val expireTime = System.currentTimeMillis() + (expiresIn * 1000)
            
            // 如果支持Keystore，加密存储令牌
            val encryptedAccessToken = if (KeystoreHelper.isKeystoreSupported()) {
                KeystoreHelper.encrypt(accessToken) ?: accessToken
            } else {
                accessToken
            }
            
            val encryptedRefreshToken = if (KeystoreHelper.isKeystoreSupported()) {
                KeystoreHelper.encrypt(refreshToken) ?: refreshToken
            } else {
                refreshToken
            }
            
            val authToken = AuthToken(
                accessToken = encryptedAccessToken,
                refreshToken = encryptedRefreshToken,
                expiresIn = expireTime
            )
            
            appDb.authTokenDao.insert(authToken)
            LogUtils.d("AuthManager", "Token saved successfully")
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "Failed to save token: ${e.message}")
            throw e
        }
    }
}