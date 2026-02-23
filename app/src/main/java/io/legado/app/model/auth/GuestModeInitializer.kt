package io.legado.app.model.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 游客模式初始化器
 * 负责应用启动时的游客模式初始化和状态检查
 */
class GuestModeInitializer private constructor(private val context: Context) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    companion object {
        @Volatile
        private var INSTANCE: GuestModeInitializer? = null
        
        fun getInstance(context: Context): GuestModeInitializer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GuestModeInitializer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val authProvider = AuthProvider.getInstance(context)
    private val userStateManager = authProvider.provideUserStateManager()
    private val guestModeManager = GuestModeManager.getInstance(context)
    private val guestModeIntegration = GuestModeIntegration.getInstance(context)
    
    /**
     * 初始化游客模式
     */
    fun initialize() {
        scope.launch {
            try {
                LogUtils.d("GuestModeInitializer", "Starting guest mode initialization")
                
                // 1. 检查当前用户状态
                val currentUser = appDb.userInfoDao.getCurrentUser()
                val hasValidToken = appDb.authTokenDao.hasValidToken(System.currentTimeMillis())
                
                LogUtils.d("GuestModeInitializer", "Current user: ${currentUser?.nickname}, hasValidToken: $hasValidToken")
                
                // 2. 根据状态决定初始化策略
                when {
                    currentUser == null -> {
                        // 没有用户数据，初始化为游客模式
                        initializeAsGuest()
                    }
                    currentUser.isGuest -> {
                        // 已经是游客模式，验证数据完整性
                        validateGuestMode(currentUser)
                    }
                    !hasValidToken -> {
                        // 有用户数据但token无效，保持用户数据但标记为未登录
                        handleExpiredToken(currentUser)
                    }
                    else -> {
                        // 正常的已登录用户，验证状态
                        validateLoggedInUser(currentUser)
                    }
                }
                
                // 3. 确保Legado功能正常工作
                guestModeIntegration.ensureLegadoFunctionsWork()
                
                LogUtils.d("GuestModeInitializer", "Guest mode initialization completed")
                
            } catch (e: Exception) {
                LogUtils.e("GuestModeInitializer", "Failed to initialize guest mode: ${e.message}")
                // 初始化失败时，尝试回退到游客模式
                fallbackToGuestMode()
            }
        }
    }
    
    /**
     * 初始化为游客模式
     */
    private suspend fun initializeAsGuest() {
        try {
            LogUtils.d("GuestModeInitializer", "Initializing as guest mode")
            
            val result = guestModeManager.switchToGuestMode()
            if (result.isSuccess) {
                LogUtils.d("GuestModeInitializer", "Successfully initialized as guest")
            } else {
                throw Exception("Failed to switch to guest mode")
            }
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to initialize as guest: ${e.message}")
            throw e
        }
    }
    
    /**
     * 验证游客模式
     */
    private suspend fun validateGuestMode(guestUser: io.legado.app.data.entities.UserInfo) {
        try {
            LogUtils.d("GuestModeInitializer", "Validating guest mode for user: ${guestUser.nickname}")
            
            // 检查游客用户数据的完整性
            if (guestUser.id != -1L) {
                LogUtils.d("GuestModeInitializer", "Guest user ID is not -1, correcting...")
                val correctedUser = guestUser.copy(id = -1L)
                appDb.userInfoDao.update(correctedUser)
            }
            
            // 确保没有有效的token
            val hasToken = appDb.authTokenDao.hasValidToken(System.currentTimeMillis())
            if (hasToken) {
                LogUtils.d("GuestModeInitializer", "Guest user has valid token, clearing...")
                appDb.authTokenDao.deleteAll()
            }
            
            LogUtils.d("GuestModeInitializer", "Guest mode validation completed")
            
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to validate guest mode: ${e.message}")
            throw e
        }
    }
    
    /**
     * 处理过期token
     */
    private suspend fun handleExpiredToken(user: io.legado.app.data.entities.UserInfo) {
        try {
            LogUtils.d("GuestModeInitializer", "Handling expired token for user: ${user.nickname}")
            
            // 清除过期的token
            appDb.authTokenDao.deleteAll()
            
            // 保持用户数据，但状态为未登录
            LogUtils.d("GuestModeInitializer", "Token cleared, user remains logged out")
            
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to handle expired token: ${e.message}")
            throw e
        }
    }
    
    /**
     * 验证已登录用户
     */
    private suspend fun validateLoggedInUser(user: io.legado.app.data.entities.UserInfo) {
        try {
            LogUtils.d("GuestModeInitializer", "Validating logged in user: ${user.nickname}")
            
            // 检查用户数据完整性
            if (user.isGuest) {
                LogUtils.d("GuestModeInitializer", "Logged in user is marked as guest, correcting...")
                val correctedUser = user.copy(isGuest = false)
                appDb.userInfoDao.update(correctedUser)
            }
            
            LogUtils.d("GuestModeInitializer", "Logged in user validation completed")
            
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to validate logged in user: ${e.message}")
            throw e
        }
    }
    
    /**
     * 回退到游客模式
     */
    private suspend fun fallbackToGuestMode() {
        try {
            LogUtils.d("GuestModeInitializer", "Falling back to guest mode")
            
            // 清除所有数据
            appDb.userInfoDao.deleteAll()
            appDb.authTokenDao.deleteAll()
            
            // 重新初始化为游客模式
            initializeAsGuest()
            
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to fallback to guest mode: ${e.message}")
        }
    }
    
    /**
     * 检查初始化状态
     */
    fun checkInitializationStatus(): InitializationStatus {
        return try {
            val currentState = userStateManager.userState.value
            val integrationState = guestModeIntegration.integrationState.value
            
            InitializationStatus(
                isInitialized = true,
                userType = when {
                    currentState.isGuest -> UserType.GUEST
                    currentState.isLoggedIn -> UserType.LOGGED_IN
                    else -> UserType.LOGGED_OUT
                },
                isHealthy = integrationState.isIntegrationHealthy,
                featureAccessSummary = integrationState.featureAccessSummary
            )
        } catch (e: Exception) {
            LogUtils.e("GuestModeInitializer", "Failed to check initialization status: ${e.message}")
            InitializationStatus(
                isInitialized = false,
                userType = UserType.UNKNOWN,
                isHealthy = false,
                error = e.message
            )
        }
    }
    
    /**
     * 重新初始化
     */
    fun reinitialize() {
        LogUtils.d("GuestModeInitializer", "Reinitializing guest mode")
        initialize()
    }
}

/**
 * 初始化状态
 */
data class InitializationStatus(
    val isInitialized: Boolean,
    val userType: UserType,
    val isHealthy: Boolean,
    val featureAccessSummary: FeatureAccessSummary = FeatureAccessSummary(),
    val error: String? = null
)

/**
 * 用户类型枚举
 */
enum class UserType {
    GUEST,
    LOGGED_IN,
    LOGGED_OUT,
    UNKNOWN
}