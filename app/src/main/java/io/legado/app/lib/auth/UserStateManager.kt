package io.legado.app.lib.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 用户状态管理器
 * 管理用户登录状态、游客模式等
 */
class UserStateManager private constructor(private val context: Context) {

    private val _userState = MutableStateFlow<UserState>(UserState.Loading)
    val userState: StateFlow<UserState> = _userState.asStateFlow()

    private val _isGuest = MutableStateFlow(false)
    val isGuest: StateFlow<Boolean> = _isGuest.asStateFlow()

    private val _currentUser = MutableStateFlow<UserInfo?>(null)
    val currentUser: StateFlow<UserInfo?> = _currentUser.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: UserStateManager? = null

        fun getInstance(context: Context): UserStateManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: UserStateManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    /**
     * 用户状态
     */
    sealed class UserState {
        object Loading : UserState()
        object Guest : UserState()
        data class LoggedIn(val user: UserInfo) : UserState()
        object LoggedOut : UserState()
    }

    /**
     * 初始化用户状态
     */
    suspend fun initializeUserState() {
        try {
            LogUtils.d("UserStateManager", "初始化用户状态")
            
            // 检查是否有当前用户
            val currentUser = appDb.userInfoDao.getCurrentUser()
            if (currentUser != null) {
                if (currentUser.isGuest) {
                    switchToGuest()
                } else {
                    switchToUser(currentUser)
                }
            } else {
                // 检查是否有游客用户
                val guestUser = appDb.userInfoDao.getGuestUser()
                if (guestUser != null) {
                    switchToGuest()
                } else {
                    _userState.value = UserState.LoggedOut
                    _isGuest.value = false
                    _currentUser.value = null
                }
            }
            
            LogUtils.d("UserStateManager", "用户状态初始化完成: ${_userState.value}")
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "初始化用户状态失败: ${e.message}")
            _userState.value = UserState.LoggedOut
            _isGuest.value = false
            _currentUser.value = null
        }
    }

    /**
     * 切换到用户模式
     */
    fun switchToUser(user: UserInfo) {
        LogUtils.d("UserStateManager", "切换到用户模式: ${user.nickname}")
        _userState.value = UserState.LoggedIn(user)
        _isGuest.value = false
        _currentUser.value = user
    }

    /**
     * 切换到游客模式
     */
    fun switchToGuest() {
        LogUtils.d("UserStateManager", "切换到游客模式")
        _userState.value = UserState.Guest
        _isGuest.value = true
        _currentUser.value = null
    }

    /**
     * 登出
     */
    fun logout() {
        LogUtils.d("UserStateManager", "用户登出")
        _userState.value = UserState.LoggedOut
        _isGuest.value = false
        _currentUser.value = null
    }

    /**
     * 更新用户信息
     */
    suspend fun updateUserInfo(user: UserInfo) {
        try {
            appDb.userInfoDao.update(user)
            if (!user.isGuest) {
                switchToUser(user)
            }
            LogUtils.d("UserStateManager", "用户信息更新成功")
        } catch (e: Exception) {
            LogUtils.e("UserStateManager", "更新用户信息失败: ${e.message}")
        }
    }

    /**
     * 获取当前用户Flow
     */
    fun getCurrentUserFlow(): Flow<UserInfo?> {
        return appDb.userInfoDao.getCurrentUserFlow()
    }

    /**
     * 检查是否为游客模式
     */
    fun isGuestMode(): Boolean {
        return _isGuest.value
    }

    /**
     * 检查是否已登录
     */
    fun isLoggedIn(): Boolean {
        return _userState.value is UserState.LoggedIn
    }

    /**
     * 获取当前用户
     */
    fun getCurrentUser(): UserInfo? {
        return _currentUser.value
    }

    /**
     * 检查用户是否为VIP
     */
    fun isVipUser(): Boolean {
        val user = getCurrentUser()
        return user != null && 
               !user.isGuest && 
               user.membershipType == 1 && 
               (user.membershipExpire == null || user.membershipExpire > System.currentTimeMillis())
    }

    /**
     * 检查用户权限
     */
    fun hasPermission(permission: String): Boolean {
        return when (permission) {
            "read_basic" -> true // 所有用户都可以基础阅读
            "sync_data" -> isLoggedIn() // 只有登录用户可以同步数据
            "vip_features" -> isVipUser() // 只有VIP用户可以使用VIP功能
            else -> false
        }
    }
}