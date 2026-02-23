package io.legado.app.model.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * 用户状态管理器
 * 负责管理用户登录状态、游客模式切换等
 */
class UserStateManager(private val context: Context? = null) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // 延迟初始化管理器，避免循环依赖
    private val guestModeManager: GuestModeManager? by lazy {
        context?.let { GuestModeManager.getInstance(it) }
    }
    
    private val permissionManager: PermissionManager? by lazy {
        context?.let { PermissionManager.getInstance(it) }
    }
    
    // 内部状态流
    private val _userState = MutableStateFlow(UserState(UserStateType.LOGGED_OUT))
    
    // 对外暴露的状态流
    val userState: StateFlow<UserState> = _userState.asStateFlow()
    
    // 便捷属性
    val isGuest: StateFlow<Boolean> = userState.map { it.isGuest }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )
    
    val isLoggedIn: StateFlow<Boolean> = userState.map { it.isLoggedIn }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )
    
    val currentUser: StateFlow<UserInfo?> = userState.map { it.user }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )
    
    init {
        // 监听数据库中的用户信息变化
        scope.launch {
            combine(
                appDb.userInfoDao.getCurrentUserFlow(),
                appDb.authTokenDao.getAuthTokenFlow()
            ) { user, token ->
                val hasValidToken = token != null && token.expiresIn > System.currentTimeMillis()
                
                when {
                    user == null -> UserState(UserStateType.LOGGED_OUT)
                    user.isGuest -> UserState(UserStateType.GUEST, user, false)
                    hasValidToken -> UserState(UserStateType.LOGGED_IN, user, true)
                    else -> UserState(UserStateType.LOGGED_OUT, user, false)
                }
            }.collect { newState ->
                _userState.value = newState
                LogUtils.d("UserStateManager", "User state changed: ${newState.type}, user: ${newState.user?.nickname}")
            }
        }
    }
    
    /**
     * 切换到游客模式
     */
    suspend fun switchToGuest() {
        try {
            // 使用GuestModeManager处理游客模式切换
            val result = guestModeManager?.switchToGuestMode()
            if (result?.isSuccess == true) {
                LogUtils.d("UserStateManager", "Switched to guest mode successfully")
            } else {
                // 回退到原有逻辑
                fallbackSwitchToGuest()
            }
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to switch to guest mode: ${e.message}")
            // 回退到原有逻辑
            fallbackSwitchToGuest()
        }
    }
    
    /**
     * 回退的游客模式切换逻辑
     */
    private suspend fun fallbackSwitchToGuest() {
        // 清除现有用户数据和令牌
        appDb.userInfoDao.deleteAll()
        appDb.authTokenDao.deleteAll()
        
        // 创建游客用户
        val guestUser = UserInfo(
            id = -1L, // 游客用户使用负数ID
            phone = null,
            nickname = "游客用户",
            avatar = null,
            wechatOpenId = null,
            wechatUnionId = null,
            membershipType = 0,
            membershipExpire = null,
            isGuest = true
        )
        
        appDb.userInfoDao.insert(guestUser)
        LogUtils.d("UserStateManager", "Switched to guest mode (fallback)")
    }
    
    /**
     * 切换到正式用户
     */
    suspend fun switchToUser(user: UserInfo) {
        try {
            // 使用GuestModeManager处理从游客到正式用户的切换
            val currentState = _userState.value
            val manager = guestModeManager
            if (currentState.isGuest && manager != null) {
                val result = manager.switchFromGuestToUser(user)
                if (result.isSuccess) {
                    LogUtils.d("UserStateManager", "Switched from guest to user: ${user.nickname}")
                    return
                }
            }
            
            // 回退到原有逻辑
            val normalUser = user.copy(isGuest = false)
            appDb.userInfoDao.insert(normalUser)
            LogUtils.d("UserStateManager", "Switched to user: ${user.nickname}")
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to switch to user: ${e.message}")
            throw e
        }
    }
    
    /**
     * 更新用户信息
     */
    suspend fun updateUserInfo(user: UserInfo) {
        try {
            appDb.userInfoDao.update(user)
            LogUtils.d("UserStateManager", "Updated user info: ${user.nickname}")
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to update user info: ${e.message}")
            throw e
        }
    }
    
    /**
     * 更新最后登录时间
     */
    suspend fun updateLastLoginTime(userId: Long) {
        try {
            // 由于UserInfo实体中没有lastLoginTime字段，这里先获取用户然后更新updateTime
            val user = appDb.userInfoDao.getUserById(userId)
            if (user != null) {
                val updatedUser = user.copy(updateTime = System.currentTimeMillis())
                appDb.userInfoDao.update(updatedUser)
            }
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to update last login time: ${e.message}")
        }
    }
    
    /**
     * 更新会员信息
     */
    suspend fun updateMembership(userId: Long, type: Int, expire: Long?) {
        try {
            val user = appDb.userInfoDao.getUserById(userId)
            if (user != null) {
                val updatedUser = user.copy(
                    membershipType = type,
                    membershipExpire = expire,
                    updateTime = System.currentTimeMillis()
                )
                appDb.userInfoDao.update(updatedUser)
                LogUtils.d("UserStateManager", "Updated membership: type=$type, expire=$expire")
            }
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to update membership: ${e.message}")
            throw e
        }
    }
    
    /**
     * 登出用户
     */
    suspend fun logout() {
        try {
            // 清除用户数据和令牌
            appDb.userInfoDao.deleteAll()
            appDb.authTokenDao.deleteAll()
            LogUtils.d("UserStateManager", "User logged out")
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "Failed to logout: ${e.message}")
            throw e
        }
    }
    
    /**
     * 检查是否需要token认证的功能
     * 区分Legado内置功能和需要token的新功能
     */
    fun requiresAuthentication(feature: String): Boolean {
        // 优先使用PermissionManager
        return permissionManager?.requiresAuthentication(feature) ?: run {
            // 回退到原有逻辑
            val legadoFeatures = setOf(
                "book_reading",
                "book_search",
                "book_source",
                "rss_reading",
                "local_book",
                "book_cache",
                "reading_record",
                "bookmark",
                "replace_rule",
                "txt_toc_rule",
                "theme_config",
                "backup_restore"
            )
            
            val authRequiredFeatures = setOf(
                "cloud_sync",
                "membership_info",
                "user_profile",
                "premium_content",
                "social_features",
                "recommendation",
                "statistics",
                "payment"
            )
            
            authRequiredFeatures.contains(feature)
        }
    }
    
    /**
     * 检查功能访问权限
     */
    fun canAccessFeature(feature: String): Boolean {
        val currentState = _userState.value
        
        // 优先使用PermissionManager
        permissionManager?.let { manager ->
            val result = manager.canAccessFeature(feature, currentState)
            manager.logFeatureAccess(feature, result, currentState)
            return result is FeatureAccessResult.Allowed
        }
        
        // 回退到原有逻辑
        return when {
            // 游客模式只能访问基础功能
            currentState.isGuest -> !requiresAuthentication(feature)
            // 已登录用户可以访问所有功能
            currentState.isLoggedIn -> true
            // 未登录用户只能访问基础功能
            else -> !requiresAuthentication(feature)
        }
    }
    
    /**
     * 获取功能访问结果详情
     */
    fun getFeatureAccessResult(feature: String): FeatureAccessResult {
        val currentState = _userState.value
        
        return permissionManager?.canAccessFeature(feature, currentState) ?: run {
            // 回退逻辑
            if (canAccessFeature(feature)) {
                FeatureAccessResult.Allowed
            } else {
                FeatureAccessResult.Denied(
                    reason = if (currentState.isGuest) AccessDeniedReason.GUEST_MODE_RESTRICTION 
                            else AccessDeniedReason.NOT_LOGGED_IN,
                    message = "此功能需要登录后使用"
                )
            }
        }
    }
    
    /**
     * 检查是否应该显示登录引导
     */
    fun shouldShowLoginPrompt(): Boolean {
        return guestModeManager?.shouldShowLoginPrompt() ?: false
    }
    
    /**
     * 记录登录引导已显示
     */
    fun markLoginPromptShown() {
        guestModeManager?.markLoginPromptShown()
    }
    
    /**
     * 记录阅读时间（用于登录引导触发）
     */
    fun recordReadingTime(duration: Long) {
        guestModeManager?.recordReadingTime(duration)
    }
    
    /**
     * 记录阅读书籍（用于登录引导触发）
     */
    fun recordBookRead() {
        guestModeManager?.recordBookRead()
    }
}