package io.legado.app.integration

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.lib.auth.AuthManager
import io.legado.app.lib.auth.AuthErrorHandler
import io.legado.app.lib.auth.AuthPerformanceMonitor
import io.legado.app.lib.auth.UserStateManager
import io.legado.app.lib.qq.QQAuthManager
import io.legado.app.lib.qq.QQAuthResult
import io.legado.app.lib.qq.QQUserInfoResult
import io.legado.app.lib.wechat.WechatAuthManager
import io.legado.app.lib.wechat.WechatAuthResult
import io.legado.app.network.dto.QQLoginRequest
import io.legado.app.network.dto.WechatLoginRequest
import io.legado.app.utils.LogUtils

/**
 * 认证集成管理器
 * 整合微信登录、游客模式、token管理和权限控制
 */
class AuthIntegrationManager private constructor(private val context: Context) {

    private val authManager = AuthManager.getInstance(context)
    private val userStateManager = UserStateManager.getInstance(context)
    private val wechatAuthManager = WechatAuthManager.getInstance(context)
    private val qqAuthManager = QQAuthManager.getInstance(context)

    companion object {
        @Volatile
        private var INSTANCE: AuthIntegrationManager? = null

        fun getInstance(context: Context): AuthIntegrationManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthIntegrationManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    /**
     * 初始化认证系统
     */
    suspend fun initialize() {
        try {
            AuthPerformanceMonitor.measureOperation("auth_system_init") {
                LogUtils.d("AuthIntegrationManager", "初始化认证系统")
                
                // 首先初始化网络层（必须在其他需要网络的组件之前）
                AuthPerformanceMonitor.measureOperation("network_init") {
                    try {
                        if (!io.legado.app.network.NetworkClient.getInstance().isInitialized()) {
                            val baseUrl = io.legado.app.network.NetworkConfig.getBaseUrl()
                            io.legado.app.network.NetworkClient.getInstance().initialize(context, baseUrl)
                        }
                        LogUtils.d("AuthIntegrationManager", "网络层初始化完成")
                    } catch (e: Exception) {
                        LogUtils.e("AuthIntegrationManager", "网络层初始化失败: ${e.message}")
                        // 网络层初始化失败不阻断其他初始化
                    }
                }
                
                // 初始化用户状态
                AuthPerformanceMonitor.measureOperation("user_state_init") {
                    userStateManager.initializeUserState()
                }
                
                // 检查token有效性
                val hasValidToken = authManager.hasValidToken()
                if (!hasValidToken && userStateManager.isLoggedIn()) {
                    // token过期但用户状态为已登录，尝试刷新token
                    val refreshResult = authManager.refreshAuthToken()
                    if (refreshResult.isFailure) {
                        // 刷新失败，登出用户
                        LogUtils.e("AuthIntegrationManager", "Token刷新失败，自动登出")
                        logout()
                    }
                }
                
                LogUtils.d("AuthIntegrationManager", "认证系统初始化完成")
            }
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "初始化认证系统失败: ${e.message}")
            AuthErrorHandler.handleDatabaseError(context, e)
        }
    }

    /**
     * 微信登录完整流程
     */
    suspend fun loginWithWechat(): Result<UserInfo> {
        return try {
            AuthPerformanceMonitor.measureOperation("wechat_login") {
                LogUtils.d("AuthIntegrationManager", "开始微信登录流程")
                
                // 1. 检查微信是否安装
                if (!wechatAuthManager.isWechatInstalled()) {
                    AuthErrorHandler.handleWechatAuthError(context, -100, "未安装微信")
                    return@measureOperation Result.failure(Exception("未安装微信"))
                }
                
                if (!wechatAuthManager.isWechatSupportApi()) {
                    AuthErrorHandler.handleWechatAuthError(context, -101, "微信版本过低")
                    return@measureOperation Result.failure(Exception("微信版本过低"))
                }
                
                // 2. 发起微信授权
                val authResult = wechatAuthManager.requestAuth()
                when (authResult) {
                    is WechatAuthResult.Error -> {
                        LogUtils.e("AuthIntegrationManager", "微信授权失败: ${authResult.errorMsg}")
                        AuthErrorHandler.handleWechatAuthError(context, authResult.errorCode, authResult.errorMsg)
                        return@measureOperation Result.failure(Exception(authResult.errorMsg))
                    }
                    is WechatAuthResult.Success -> {
                        // 3. 使用授权码登录后端
                        val loginRequest = WechatLoginRequest(
                            code = authResult.code,
                            clientId = "150aaaefe13d4ea0972a3706a889889e",
                            loginType = "app",
                            phoneCode = null
                        )
                        
                        val loginResult = authManager.loginWithWechat(loginRequest)
                        if (loginResult.isFailure) {
                            AuthErrorHandler.handleNetworkError(context, loginResult.exceptionOrNull()!!)
                            return@measureOperation Result.failure(loginResult.exceptionOrNull()!!)
                        }
                        
                        val loginResponse = loginResult.getOrNull()!!
                        
                        // 4. 保存token
                        authManager.saveAuthToken(
                            loginResponse.accessToken,
                            loginResponse.refreshToken,
                            loginResponse.expiresIn
                        )
                        
                        // 5. 保存用户信息
                        val userInfo = UserInfo(
                            id = loginResponse.user.id,
                            phone = loginResponse.user.phone,
                            nickname = loginResponse.user.nickname,
                            avatar = loginResponse.user.avatar,
                            membershipType = loginResponse.user.membershipType,
                            membershipExpire = loginResponse.user.membershipExpire,
                            isGuest = false
                        )
                        appDb.userInfoDao.insert(userInfo)
                        
                        // 6. 更新用户状态
                        userStateManager.switchToUser(userInfo)
                        
                        // 7. 同步会员状态到本地存储
                        val memberExpire = loginResponse.user.membershipExpire
                        if (loginResponse.user.membershipType > 0 && memberExpire != null && memberExpire > System.currentTimeMillis()) {
                            // 用户是有效会员，同步到本地
                            io.legado.app.help.vip.OfflineVipManager.syncFromServer(memberExpire)
                            LogUtils.d("AuthIntegrationManager", "同步会员状态: 过期时间=${memberExpire}")
                        } else {
                            // 用户不是会员或已过期，清除本地购买会员数据
                            io.legado.app.help.vip.OfflineVipManager.clearPurchasedVipData()
                            LogUtils.d("AuthIntegrationManager", "用户非会员，清除本地购买会员数据")
                        }
                        
                        LogUtils.d("AuthIntegrationManager", "微信登录成功: ${userInfo.nickname}")
                        Result.success(userInfo)
                    }
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "微信登录流程异常: ${e.message}")
            AuthErrorHandler.handleGenericError(context, e)
            Result.failure(e)
        }
    }

    /**
     * QQ登录完整流程
     */
    suspend fun loginWithQQ(activity: android.app.Activity): Result<UserInfo> {
        return try {
            AuthPerformanceMonitor.measureOperation("qq_login") {
                LogUtils.d("AuthIntegrationManager", "开始QQ登录流程")

                // 1. 检查QQ是否安装
                if (!qqAuthManager.isQQInstalled()) {
                    AuthErrorHandler.handleGenericError(context, Exception("未安装QQ"))
                    return@measureOperation Result.failure(Exception("未安装QQ"))
                }

                // 2. 发起QQ授权
                val authResult = qqAuthManager.requestAuth(activity)
                when (authResult) {
                    is QQAuthResult.Error -> {
                        LogUtils.e("AuthIntegrationManager", "QQ授权失败: ${authResult.errorMsg}")
                        AuthErrorHandler.handleGenericError(context, Exception(authResult.errorMsg))
                        return@measureOperation Result.failure(Exception(authResult.errorMsg))
                    }
                    is QQAuthResult.Success -> {
                        // 3. 获取QQ用户信息（昵称、头像）
                        var nickname: String? = null
                        var avatar: String? = null
                        val userInfoResult = qqAuthManager.getUserInfo(activity)
                        if (userInfoResult is QQUserInfoResult.Success) {
                            nickname = userInfoResult.nickname
                            avatar = userInfoResult.avatar
                        }

                        // 4. 使用QQ授权信息登录后端
                        val loginRequest = QQLoginRequest(
                            openId = authResult.openId,
                            accessToken = authResult.accessToken,
                            nickname = nickname,
                            avatar = avatar,
                            clientId = "150aaaefe13d4ea0972a3706a889889e"
                        )

                        val loginResult = authManager.loginWithQQ(loginRequest)
                        if (loginResult.isFailure) {
                            AuthErrorHandler.handleNetworkError(context, loginResult.exceptionOrNull()!!)
                            return@measureOperation Result.failure(loginResult.exceptionOrNull()!!)
                        }

                        val loginResponse = loginResult.getOrNull()!!

                        // 5. 保存token
                        authManager.saveAuthToken(
                            loginResponse.accessToken,
                            loginResponse.refreshToken,
                            loginResponse.expiresIn
                        )

                        // 6. 保存用户信息
                        val userInfo = UserInfo(
                            id = loginResponse.user.id,
                            phone = loginResponse.user.phone,
                            nickname = loginResponse.user.nickname,
                            avatar = loginResponse.user.avatar,
                            membershipType = loginResponse.user.membershipType,
                            membershipExpire = loginResponse.user.membershipExpire,
                            isGuest = false
                        )
                        appDb.userInfoDao.insert(userInfo)

                        // 7. 更新用户状态
                        userStateManager.switchToUser(userInfo)

                        // 8. 同步会员状态到本地存储
                        val memberExpire = loginResponse.user.membershipExpire
                        if (loginResponse.user.membershipType > 0 && memberExpire != null && memberExpire > System.currentTimeMillis()) {
                            io.legado.app.help.vip.OfflineVipManager.syncFromServer(memberExpire)
                        } else {
                            io.legado.app.help.vip.OfflineVipManager.clearPurchasedVipData()
                        }

                        LogUtils.d("AuthIntegrationManager", "QQ登录成功: ${userInfo.nickname}")
                        Result.success(userInfo)
                    }
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "QQ登录流程异常: ${e.message}")
            AuthErrorHandler.handleGenericError(context, e)
            Result.failure(e)
        }
    }

    /**
     * 切换到游客模式
     */
    suspend fun switchToGuestMode(): Result<Unit> {
        return try {
            LogUtils.d("AuthIntegrationManager", "切换到游客模式")
            
            // 检查是否已有游客用户
            var guestUser = appDb.userInfoDao.getGuestUser()
            if (guestUser == null) {
                // 创建游客用户
                guestUser = UserInfo(
                    id = 0L,
                    phone = null,
                    nickname = "游客",
                    avatar = null,
                    membershipType = 0,
                    membershipExpire = null,
                    isGuest = true
                )
                appDb.userInfoDao.insert(guestUser)
            }
            
            // 更新用户状态
            userStateManager.switchToGuest()
            
            LogUtils.d("AuthIntegrationManager", "已切换到游客模式")
            Result.success(Unit)
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "切换游客模式失败: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 登出
     */
    suspend fun logout() {
        try {
            LogUtils.d("AuthIntegrationManager", "开始登出")
            
            // 1. 清除token
            authManager.logout()
            
            // 2. 更新用户状态
            userStateManager.logout()
            
            // 3. 清除本地购买会员数据（广告会员保留，因为是本地观看广告获得的）
            io.legado.app.help.vip.OfflineVipManager.clearPurchasedVipData()
            
            LogUtils.d("AuthIntegrationManager", "登出成功")
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "登出失败: ${e.message}")
        }
    }

    /**
     * 检查功能权限
     * @param feature 功能标识
     * @return true表示有权限，false表示无权限
     */
    fun checkFeaturePermission(feature: String): Boolean {
        return when (feature) {
            // Legado内置功能 - 所有用户都可以访问
            "read_book" -> true
            "search_book" -> true
            "book_source" -> true
            "local_book" -> true
            "book_cache" -> true
            
            // 需要登录的功能
            "cloud_sync" -> userStateManager.isLoggedIn()
            "backup_restore" -> userStateManager.isLoggedIn()
            "user_profile" -> userStateManager.isLoggedIn()
            
            // 需要VIP的功能
            "vip_book_source" -> userStateManager.isVipUser()
            "ad_free" -> userStateManager.isVipUser()
            "advanced_features" -> userStateManager.isVipUser()
            
            else -> false
        }
    }

    /**
     * 获取功能权限提示信息
     */
    fun getPermissionPrompt(feature: String): String {
        return when {
            userStateManager.isGuestMode() -> "此功能需要登录，请先登录"
            !userStateManager.isVipUser() -> "此功能需要VIP会员，请升级会员"
            else -> "您没有权限访问此功能"
        }
    }

    /**
     * 自动刷新token
     */
    suspend fun autoRefreshTokenIfNeeded(): Boolean {
        return try {
            val token = authManager.getCurrentAuthToken()
            if (token != null) {
                // 检查token是否即将过期（剩余时间少于5分钟）
                val isExpiringSoon = (token.expiresIn - System.currentTimeMillis()) < 5 * 60 * 1000
                if (isExpiringSoon) {
                    LogUtils.d("AuthIntegrationManager", "Token即将过期，自动刷新")
                    val result = authManager.refreshAuthToken()
                    result.isSuccess
                } else {
                    true
                }
            } else {
                false
            }
        } catch (e: Exception) {
            LogUtils.e("AuthIntegrationManager", "自动刷新token失败: ${e.message}")
            false
        }
    }

    /**
     * 获取当前用户信息
     */
    fun getCurrentUser(): UserInfo? {
        return userStateManager.getCurrentUser()
    }

    /**
     * 检查是否为游客模式
     */
    fun isGuestMode(): Boolean {
        return userStateManager.isGuestMode()
    }

    /**
     * 检查是否已登录
     */
    fun isLoggedIn(): Boolean {
        return userStateManager.isLoggedIn()
    }

    /**
     * 检查是否为VIP用户
     */
    fun isVipUser(): Boolean {
        return userStateManager.isVipUser()
    }

    /**
     * 监听用户状态变化
     */
    fun observeUserState() = userStateManager.userState

    /**
     * 监听游客模式状态
     */
    fun observeGuestMode() = userStateManager.isGuest
}
