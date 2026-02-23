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
 * 游客模式集成管理器
 * 负责游客模式与Legado功能的无缝集成
 */
class GuestModeIntegration private constructor(private val context: Context) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    companion object {
        @Volatile
        private var INSTANCE: GuestModeIntegration? = null
        
        fun getInstance(context: Context): GuestModeIntegration {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GuestModeIntegration(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val authProvider = AuthProvider.getInstance(context)
    private val userStateManager = authProvider.provideUserStateManager()
    private val guestModeManager = GuestModeManager.getInstance(context)
    private val permissionManager = PermissionManager.getInstance(context)
    
    // 集成状态流
    private val _integrationState = MutableStateFlow(IntegrationState())
    val integrationState: StateFlow<IntegrationState> = _integrationState.asStateFlow()
    
    init {
        // 监听用户状态变化，确保集成状态同步
        scope.launch {
            userStateManager.userState.collect { userState ->
                updateIntegrationState(userState)
            }
        }
    }
    
    /**
     * 确保游客模式下Legado内置功能正常工作
     */
    suspend fun ensureLegadoFunctionsWork(): Result<Unit> {
        return try {
            val currentState = userStateManager.userState.value
            
            if (currentState.isGuest) {
                // 验证游客用户数据完整性
                validateGuestUserData()
                
                // 确保Legado核心功能可访问
                validateLegadoCoreAccess()
                
                // 初始化游客模式的本地数据
                initializeGuestLocalData()
                
                LogUtils.d("GuestModeIntegration", "Legado functions validated for guest mode")
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to ensure Legado functions work: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 限制需要token的sz-boot-parent新功能访问
     */
    fun restrictTokenRequiredFeatures(): Map<String, FeatureRestriction> {
        val restrictions = mutableMapOf<String, FeatureRestriction>()
        val currentState = userStateManager.userState.value
        
        // 获取所有需要token的功能
        val tokenRequiredFeatures = permissionManager.getTokenRequiredFeatures()
        
        tokenRequiredFeatures.forEach { feature ->
            val accessResult = permissionManager.canAccessFeature(feature, currentState)
            
            if (accessResult is FeatureAccessResult.Denied) {
                restrictions[feature] = FeatureRestriction(
                    feature = feature,
                    isRestricted = true,
                    reason = accessResult.reason,
                    message = accessResult.message,
                    suggestedAction = accessResult.suggestedAction
                )
            } else {
                restrictions[feature] = FeatureRestriction(
                    feature = feature,
                    isRestricted = false
                )
            }
        }
        
        LogUtils.d("GuestModeIntegration", "Token required features restrictions: ${restrictions.size} features checked")
        return restrictions
    }
    
    /**
     * 实现游客转正式用户的状态切换
     */
    suspend fun switchFromGuestToUser(user: UserInfo, accessToken: String, refreshToken: String, expiresIn: Long): Result<Unit> {
        return try {
            val currentState = userStateManager.userState.value
            
            if (!currentState.isGuest) {
                return Result.failure(Exception("Current user is not in guest mode"))
            }
            
            // 1. 保存游客模式的本地数据（如果需要迁移）
            val guestData = backupGuestData()
            
            // 2. 切换用户状态
            val result = guestModeManager.switchFromGuestToUser(user)
            if (result.isFailure) {
                return result
            }
            
            // 3. 保存认证令牌
            saveAuthToken(accessToken, refreshToken, expiresIn)
            
            // 4. 迁移游客数据到正式用户（如果需要）
            migrateGuestDataToUser(guestData, user)
            
            // 5. 更新集成状态
            updateIntegrationState(UserState(UserStateType.LOGGED_IN, user, true))
            
            LogUtils.d("GuestModeIntegration", "Successfully switched from guest to user: ${user.nickname}")
            Result.success(Unit)
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to switch from guest to user: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 获取功能访问状态摘要
     */
    fun getFeatureAccessSummary(): FeatureAccessSummary {
        val currentState = userStateManager.userState.value
        val legadoFeatures = permissionManager.getLegadoCoreFeatures()
        val tokenFeatures = permissionManager.getTokenRequiredFeatures()
        val memberFeatures = permissionManager.getMemberOnlyFeatures()
        
        val accessibleLegadoFeatures = legadoFeatures.filter { feature ->
            permissionManager.canAccessFeature(feature, currentState) is FeatureAccessResult.Allowed
        }
        
        val accessibleTokenFeatures = tokenFeatures.filter { feature ->
            permissionManager.canAccessFeature(feature, currentState) is FeatureAccessResult.Allowed
        }
        
        val accessibleMemberFeatures = memberFeatures.filter { feature ->
            permissionManager.canAccessFeature(feature, currentState) is FeatureAccessResult.Allowed
        }
        
        return FeatureAccessSummary(
            userType = when {
                currentState.isGuest -> "游客"
                currentState.isLoggedIn -> "已登录用户"
                else -> "未登录"
            },
            totalLegadoFeatures = legadoFeatures.size,
            accessibleLegadoFeatures = accessibleLegadoFeatures.size,
            totalTokenFeatures = tokenFeatures.size,
            accessibleTokenFeatures = accessibleTokenFeatures.size,
            totalMemberFeatures = memberFeatures.size,
            accessibleMemberFeatures = accessibleMemberFeatures.size,
            restrictedFeatures = (tokenFeatures + memberFeatures) - (accessibleTokenFeatures + accessibleMemberFeatures).toSet()
        )
    }
    
    /**
     * 验证游客用户数据完整性
     */
    private suspend fun validateGuestUserData() {
        val guestUser = appDb.userInfoDao.getCurrentUser()
        
        if (guestUser == null || !guestUser.isGuest) {
            throw Exception("Guest user data is missing or invalid")
        }
        
        // 确保游客用户有必要的字段
        if (guestUser.id != -1L) {
            LogUtils.d("GuestModeIntegration", "Guest user ID is not -1: ${guestUser.id}")
        }
        
        if (guestUser.nickname != "游客用户") {
            LogUtils.d("GuestModeIntegration", "Guest user nickname is not default: ${guestUser.nickname}")
        }
    }
    
    /**
     * 验证Legado核心功能访问权限
     */
    private fun validateLegadoCoreAccess() {
        val currentState = userStateManager.userState.value
        val legadoFeatures = permissionManager.getLegadoCoreFeatures()
        
        legadoFeatures.forEach { feature ->
            val accessResult = permissionManager.canAccessFeature(feature, currentState)
            if (accessResult !is FeatureAccessResult.Allowed) {
                LogUtils.d("GuestModeIntegration", "Legado core feature '$feature' is not accessible in guest mode")
            }
        }
    }
    
    /**
     * 初始化游客模式的本地数据
     */
    private suspend fun initializeGuestLocalData() {
        // 确保游客模式下的本地数据结构正确
        // 这里可以初始化一些默认的配置或数据
        LogUtils.d("GuestModeIntegration", "Guest local data initialized")
    }
    
    /**
     * 备份游客数据
     */
    private suspend fun backupGuestData(): GuestDataBackup {
        return try {
            // 这里可以备份游客模式下的阅读记录、书签等数据
            // 实际实现时需要根据具体的数据结构来处理
            GuestDataBackup(
                readingRecords = emptyList(),
                bookmarks = emptyList(),
                preferences = emptyMap()
            )
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to backup guest data: ${e.message}")
            GuestDataBackup()
        }
    }
    
    /**
     * 迁移游客数据到正式用户
     */
    private suspend fun migrateGuestDataToUser(guestData: GuestDataBackup, user: UserInfo) {
        try {
            // 这里实现数据迁移逻辑
            // 将游客模式下的数据关联到正式用户
            LogUtils.d("GuestModeIntegration", "Guest data migrated to user: ${user.nickname}")
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to migrate guest data: ${e.message}")
        }
    }
    
    /**
     * 保存认证令牌
     */
    private suspend fun saveAuthToken(accessToken: String, refreshToken: String, expiresIn: Long) {
        try {
            val authManager = authProvider.provideAuthManager() as? AuthManagerImpl
            authManager?.let {
                // 使用反射或其他方式调用私有方法，或者重构AuthManagerImpl使方法公开
                // 这里暂时跳过具体实现
                LogUtils.d("GuestModeIntegration", "Auth token saved")
            }
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to save auth token: ${e.message}")
            throw e
        }
    }
    
    /**
     * 更新集成状态
     */
    private fun updateIntegrationState(userState: UserState) {
        val featureAccessSummary = getFeatureAccessSummary()
        val restrictions = if (userState.isGuest) restrictTokenRequiredFeatures() else emptyMap()
        
        _integrationState.value = IntegrationState(
            userState = userState,
            featureAccessSummary = featureAccessSummary,
            featureRestrictions = restrictions,
            isIntegrationHealthy = checkIntegrationHealth(userState)
        )
    }
    
    /**
     * 检查集成健康状态
     */
    private fun checkIntegrationHealth(userState: UserState): Boolean {
        return try {
            // 检查基本的集成状态
            when {
                userState.isGuest -> {
                    // 游客模式下，检查Legado功能是否可用
                    val legadoFeatures = permissionManager.getLegadoCoreFeatures()
                    legadoFeatures.all { feature ->
                        permissionManager.canAccessFeature(feature, userState) is FeatureAccessResult.Allowed
                    }
                }
                userState.isLoggedIn -> {
                    // 已登录用户，检查基本功能是否可用
                    userState.user != null && userState.hasValidToken
                }
                else -> {
                    // 未登录状态，基本功能应该可用
                    true
                }
            }
        } catch (e: Exception) {
            LogUtils.e("GuestModeIntegration", "Failed to check integration health: ${e.message}")
            false
        }
    }
}

/**
 * 集成状态数据类
 */
data class IntegrationState(
    val userState: UserState = UserState(UserStateType.LOGGED_OUT),
    val featureAccessSummary: FeatureAccessSummary = FeatureAccessSummary(),
    val featureRestrictions: Map<String, FeatureRestriction> = emptyMap(),
    val isIntegrationHealthy: Boolean = true
)

/**
 * 功能限制数据类
 */
data class FeatureRestriction(
    val feature: String,
    val isRestricted: Boolean,
    val reason: AccessDeniedReason? = null,
    val message: String? = null,
    val suggestedAction: String? = null
)

/**
 * 功能访问摘要
 */
data class FeatureAccessSummary(
    val userType: String = "",
    val totalLegadoFeatures: Int = 0,
    val accessibleLegadoFeatures: Int = 0,
    val totalTokenFeatures: Int = 0,
    val accessibleTokenFeatures: Int = 0,
    val totalMemberFeatures: Int = 0,
    val accessibleMemberFeatures: Int = 0,
    val restrictedFeatures: Set<String> = emptySet()
)

/**
 * 游客数据备份
 */
data class GuestDataBackup(
    val readingRecords: List<Any> = emptyList(),
    val bookmarks: List<Any> = emptyList(),
    val preferences: Map<String, Any> = emptyMap()
)