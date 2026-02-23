package io.legado.app.lib.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.AuthToken
import io.legado.app.data.entities.UserInfo
import io.legado.app.lib.network.ApiClient
import io.legado.app.network.dto.QQLoginRequest
import io.legado.app.network.dto.WechatLoginRequest
import io.legado.app.model.auth.WechatLoginResponse
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.flow.Flow

/**
 * 认证管理器
 * 处理用户登录、注册、令牌管理等认证相关功能
 */
class AuthManager private constructor(private val context: Context) {

    // 延迟初始化，避免循环依赖
    private val apiClient: ApiClient by lazy {
        ApiClient.getInstance()
    }

    companion object {
        @Volatile
        private var INSTANCE: AuthManager? = null

        fun getInstance(context: Context): AuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    /**
     * 使用微信信息登录
     */
    suspend fun loginWithWechat(request: WechatLoginRequest): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("AuthManager", "开始微信登录")
            LogUtils.d("AuthManager", "请求参数: code=${request.code}, clientId=${request.clientId}, loginType=${request.loginType}, phoneCode=${request.phoneCode}")
            
            // 调用后端微信登录接口
            val response = apiClient.wechatLogin(request)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse != null && apiResponse.isSuccess()) {
                    val loginResponse = apiResponse.data
                    if (loginResponse != null) {
                        // 将网络DTO转换为内部模型
                        val wechatLoginResponse = WechatLoginResponse(
                            user = UserInfo(
                                id = loginResponse.user.id,
                                phone = loginResponse.user.phone,
                                nickname = loginResponse.user.nickname ?: "用户",
                                avatar = loginResponse.user.avatar,
                                membershipType = 0,
                                membershipExpire = null,
                                isGuest = false
                            ),
                            accessToken = loginResponse.accessToken,
                            refreshToken = "", // 后端暂不返回refreshToken
                            expiresIn = loginResponse.expiresIn,
                            isNewUser = loginResponse.isNewUser
                        )
                        LogUtils.d("AuthManager", "微信登录成功: ${wechatLoginResponse.user.nickname}")
                        Result.success(wechatLoginResponse)
                    } else {
                        LogUtils.e("AuthManager", "微信登录响应data为空")
                        Result.failure(Exception("登录响应数据为空"))
                    }
                } else {
                    val errorMsg = apiResponse?.message ?: "登录响应为空"
                    LogUtils.e("AuthManager", "微信登录失败: $errorMsg")
                    Result.failure(Exception(errorMsg))
                }
            } else {
                LogUtils.e("AuthManager", "微信登录失败: ${response.code()} ${response.message()}")
                Result.failure(Exception("登录失败: ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "微信登录异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 使用QQ信息登录
     */
    suspend fun loginWithQQ(request: QQLoginRequest): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("AuthManager", "开始QQ登录")
            LogUtils.d("AuthManager", "请求参数: openId=${request.openId}, clientId=${request.clientId}")

            val response = apiClient.qqLogin(request)

            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse != null && apiResponse.isSuccess()) {
                    val loginResponse = apiResponse.data
                    if (loginResponse != null) {
                        val wechatLoginResponse = WechatLoginResponse(
                            user = UserInfo(
                                id = loginResponse.user.id,
                                phone = loginResponse.user.phone,
                                nickname = loginResponse.user.nickname ?: "用户",
                                avatar = loginResponse.user.avatar,
                                membershipType = 0,
                                membershipExpire = null,
                                isGuest = false
                            ),
                            accessToken = loginResponse.accessToken,
                            refreshToken = "",
                            expiresIn = loginResponse.expiresIn,
                            isNewUser = loginResponse.isNewUser
                        )
                        LogUtils.d("AuthManager", "QQ登录成功: ${wechatLoginResponse.user.nickname}")
                        Result.success(wechatLoginResponse)
                    } else {
                        Result.failure(Exception("登录响应数据为空"))
                    }
                } else {
                    val errorMsg = apiResponse?.message ?: "登录响应为空"
                    Result.failure(Exception(errorMsg))
                }
            } else {
                Result.failure(Exception("登录失败: ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "QQ登录异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 保存认证令牌
     */
    suspend fun saveAuthToken(accessToken: String, refreshToken: String, expiresIn: Long) {
        try {
            val authToken = AuthToken(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = System.currentTimeMillis() + expiresIn * 1000 // 转换为时间戳
            )
            appDb.authTokenDao.insert(authToken)
            LogUtils.d("AuthManager", "认证令牌保存成功")
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "保存认证令牌失败: ${e.message}")
        }
    }

    /**
     * 获取当前认证令牌
     */
    suspend fun getCurrentAuthToken(): AuthToken? {
        return try {
            appDb.authTokenDao.getAuthToken()
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "获取认证令牌失败: ${e.message}")
            null
        }
    }

    /**
     * 获取认证令牌Flow
     */
    fun getAuthTokenFlow(): Flow<AuthToken?> {
        return appDb.authTokenDao.getAuthTokenFlow()
    }

    /**
     * 刷新认证令牌
     */
    suspend fun refreshAuthToken(): Result<AuthToken> {
        return try {
            val currentToken = getCurrentAuthToken()
            if (currentToken == null) {
                return Result.failure(Exception("没有可刷新的令牌"))
            }

            LogUtils.d("AuthManager", "开始刷新认证令牌")
            
            val response = apiClient.refreshToken(currentToken.refreshToken)
            
            if (response.isSuccessful) {
                val tokenResponse = response.body()
                if (tokenResponse != null) {
                    val newToken = AuthToken(
                        accessToken = tokenResponse.accessToken,
                        refreshToken = tokenResponse.refreshToken,
                        expiresIn = System.currentTimeMillis() + tokenResponse.expiresIn * 1000
                    )
                    appDb.authTokenDao.insert(newToken)
                    LogUtils.d("AuthManager", "认证令牌刷新成功")
                    Result.success(newToken)
                } else {
                    LogUtils.e("AuthManager", "令牌刷新响应为空")
                    Result.failure(Exception("令牌刷新响应为空"))
                }
            } else {
                LogUtils.e("AuthManager", "令牌刷新失败: ${response.code()} ${response.message()}")
                Result.failure(Exception("令牌刷新失败: ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "令牌刷新异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 清除认证令牌
     */
    suspend fun clearAuthToken() {
        try {
            appDb.authTokenDao.deleteAll()
            LogUtils.d("AuthManager", "认证令牌已清除")
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "清除认证令牌失败: ${e.message}")
        }
    }

    /**
     * 检查是否已登录
     */
    suspend fun isLoggedIn(): Boolean {
        return try {
            val token = getCurrentAuthToken()
            token != null && !token.isExpired()
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "检查登录状态失败: ${e.message}")
            false
        }
    }

    /**
     * 检查是否有有效令牌
     */
    suspend fun hasValidToken(): Boolean {
        return try {
            appDb.authTokenDao.hasValidToken()
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "检查有效令牌失败: ${e.message}")
            false
        }
    }

    /**
     * 登出
     */
    suspend fun logout() {
        try {
            // 清除认证令牌
            clearAuthToken()
            
            // 清除用户信息（保留游客信息）
            appDb.userInfoDao.deleteAll()
            
            LogUtils.d("AuthManager", "用户已登出")
        } catch (e: Exception) {
            LogUtils.e("AuthManager", "登出失败: ${e.message}")
        }
    }
}
