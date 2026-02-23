package io.legado.app.model.auth

import android.content.Context
import android.content.SharedPreferences
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * 游客模式管理器
 * 负责游客模式的状态切换、数据隔离和登录引导
 */
class GuestModeManager private constructor(private val context: Context) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs: SharedPreferences = context.getSharedPreferences("guest_mode_prefs", Context.MODE_PRIVATE)
    
    companion object {
        @Volatile
        private var INSTANCE: GuestModeManager? = null
        
        fun getInstance(context: Context): GuestModeManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GuestModeManager(context.applicationContext).also { INSTANCE = it }
            }
        }
        
        // 游客模式配置常量
        private const val KEY_GUEST_SESSION_COUNT = "guest_session_count"
        private const val KEY_LAST_LOGIN_PROMPT = "last_login_prompt"
        private const val KEY_GUEST_READING_TIME = "guest_reading_time"
        private const val KEY_GUEST_BOOKS_READ = "guest_books_read"
        
        // 登录引导触发条件
        private const val MAX_GUEST_SESSIONS = 5 // 游客模式使用5次后提示登录
        private const val LOGIN_PROMPT_INTERVAL = 24 * 60 * 60 * 1000L // 24小时提示一次
        private const val READING_TIME_THRESHOLD = 30 * 60 * 1000L // 阅读30分钟后提示
        private const val BOOKS_READ_THRESHOLD = 3 // 阅读3本书后提示
    }
    
    // 游客模式状态流
    private val _guestModeState = MutableStateFlow(GuestModeState())
    val guestModeState: StateFlow<GuestModeState> = _guestModeState.asStateFlow()
    
    // 登录引导状态流
    private val _loginPromptState = MutableStateFlow(LoginPromptState())
    val loginPromptState: StateFlow<LoginPromptState> = _loginPromptState.asStateFlow()
    
    init {
        // 初始化游客模式状态
        updateGuestModeState()
        
        // 监听游客模式使用情况
        scope.launch {
            monitorGuestUsage()
        }
    }
    
    /**
     * 切换到游客模式
     */
    suspend fun switchToGuestMode(): Result<Unit> {
        return try {
            // 清除现有用户数据和令牌
            appDb.userInfoDao.deleteAll()
            appDb.authTokenDao.deleteAll()
            
            // 创建游客用户
            val guestUser = createGuestUser()
            appDb.userInfoDao.insert(guestUser)
            
            // 增加游客会话计数
            incrementGuestSessionCount()
            
            // 更新状态
            updateGuestModeState()
            
            LogUtils.d("GuestModeManager", "Successfully switched to guest mode")
            Result.success(Unit)
        } catch (e: Exception) {
            LogUtils.e("GuestModeManager", "Failed to switch to guest mode: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 从游客模式切换到正式用户
     */
    suspend fun switchFromGuestToUser(user: UserInfo): Result<Unit> {
        return try {
            // 确保不是游客用户
            val normalUser = user.copy(isGuest = false)
            
            // 删除游客用户数据
            appDb.userInfoDao.deleteAll()
            
            // 插入正式用户数据
            appDb.userInfoDao.insert(normalUser)
            
            // 清除游客模式相关数据
            clearGuestModeData()
            
            // 更新状态
            updateGuestModeState()
            
            LogUtils.d("GuestModeManager", "Successfully switched from guest to user: ${user.nickname}")
            Result.success(Unit)
        } catch (e: Exception) {
            LogUtils.e("GuestModeManager", "Failed to switch from guest to user: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 检查是否应该显示登录引导
     */
    fun shouldShowLoginPrompt(): Boolean {
        val currentTime = System.currentTimeMillis()
        val lastPromptTime = prefs.getLong(KEY_LAST_LOGIN_PROMPT, 0)
        val sessionCount = prefs.getInt(KEY_GUEST_SESSION_COUNT, 0)
        val readingTime = prefs.getLong(KEY_GUEST_READING_TIME, 0)
        val booksRead = prefs.getInt(KEY_GUEST_BOOKS_READ, 0)
        
        // 检查是否满足任一触发条件
        val shouldPrompt = when {
            // 距离上次提示超过间隔时间
            currentTime - lastPromptTime > LOGIN_PROMPT_INTERVAL -> {
                // 检查是否满足其他条件
                sessionCount >= MAX_GUEST_SESSIONS ||
                readingTime >= READING_TIME_THRESHOLD ||
                booksRead >= BOOKS_READ_THRESHOLD
            }
            else -> false
        }
        
        LogUtils.d("GuestModeManager", "Should show login prompt: $shouldPrompt " +
                "(sessions: $sessionCount, readingTime: ${readingTime/1000}s, booksRead: $booksRead)")
        
        return shouldPrompt
    }
    
    /**
     * 记录登录引导已显示
     */
    fun markLoginPromptShown() {
        prefs.edit()
            .putLong(KEY_LAST_LOGIN_PROMPT, System.currentTimeMillis())
            .apply()
        
        updateLoginPromptState()
        LogUtils.d("GuestModeManager", "Login prompt marked as shown")
    }
    
    /**
     * 记录阅读时间
     */
    fun recordReadingTime(duration: Long) {
        val currentTime = prefs.getLong(KEY_GUEST_READING_TIME, 0)
        prefs.edit()
            .putLong(KEY_GUEST_READING_TIME, currentTime + duration)
            .apply()
        
        updateLoginPromptState()
        LogUtils.d("GuestModeManager", "Recorded reading time: ${duration/1000}s, total: ${(currentTime + duration)/1000}s")
    }
    
    /**
     * 记录阅读书籍
     */
    fun recordBookRead() {
        val currentCount = prefs.getInt(KEY_GUEST_BOOKS_READ, 0)
        prefs.edit()
            .putInt(KEY_GUEST_BOOKS_READ, currentCount + 1)
            .apply()
        
        updateLoginPromptState()
        LogUtils.d("GuestModeManager", "Recorded book read, total: ${currentCount + 1}")
    }
    
    /**
     * 获取游客模式使用统计
     */
    fun getGuestUsageStats(): GuestUsageStats {
        return GuestUsageStats(
            sessionCount = prefs.getInt(KEY_GUEST_SESSION_COUNT, 0),
            totalReadingTime = prefs.getLong(KEY_GUEST_READING_TIME, 0),
            booksRead = prefs.getInt(KEY_GUEST_BOOKS_READ, 0),
            lastLoginPrompt = prefs.getLong(KEY_LAST_LOGIN_PROMPT, 0)
        )
    }
    
    /**
     * 检查功能是否对游客开放
     */
    fun isFeatureAvailableForGuest(feature: String): Boolean {
        // Legado内置功能对游客开放
        val guestAvailableFeatures = setOf(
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
        
        return guestAvailableFeatures.contains(feature)
    }
    
    /**
     * 获取功能限制提示信息
     */
    fun getFeatureRestrictionMessage(feature: String): String {
        return when (feature) {
            "cloud_sync" -> "云同步功能需要登录后使用，登录后可在多设备间同步阅读进度"
            "membership_info" -> "会员功能需要登录后查看，登录即可获得免费会员体验"
            "premium_content" -> "精品内容需要登录后访问，更多优质资源等你发现"
            "social_features" -> "社交功能需要登录后使用，与书友分享阅读心得"
            "recommendation" -> "个性化推荐需要登录后开启，为你推荐更合适的好书"
            "statistics" -> "阅读统计需要登录后查看，记录你的阅读成长轨迹"
            "payment" -> "付费功能需要登录后使用，安全便捷的支付体验"
            else -> "该功能需要登录后使用，登录即可享受完整功能"
        }
    }
    
    /**
     * 创建游客用户
     */
    private fun createGuestUser(): UserInfo {
        return UserInfo(
            id = -1L, // 游客用户使用负数ID
            phone = null,
            nickname = "游客用户",
            avatar = null,
            wechatOpenId = null,
            wechatUnionId = null,
            membershipType = 0,
            membershipExpire = null,
            isGuest = true,
            createTime = System.currentTimeMillis(),
            updateTime = System.currentTimeMillis()
        )
    }
    
    /**
     * 增加游客会话计数
     */
    private fun incrementGuestSessionCount() {
        val currentCount = prefs.getInt(KEY_GUEST_SESSION_COUNT, 0)
        prefs.edit()
            .putInt(KEY_GUEST_SESSION_COUNT, currentCount + 1)
            .apply()
    }
    
    /**
     * 清除游客模式数据
     */
    private fun clearGuestModeData() {
        prefs.edit()
            .remove(KEY_GUEST_SESSION_COUNT)
            .remove(KEY_LAST_LOGIN_PROMPT)
            .remove(KEY_GUEST_READING_TIME)
            .remove(KEY_GUEST_BOOKS_READ)
            .apply()
    }
    
    /**
     * 更新游客模式状态
     */
    private fun updateGuestModeState() {
        scope.launch {
            try {
                val currentUser = appDb.userInfoDao.getCurrentUser()
                val isGuest = currentUser?.isGuest == true
                val stats = getGuestUsageStats()
                
                _guestModeState.value = GuestModeState(
                    isGuestMode = isGuest,
                    guestUser = if (isGuest) currentUser else null,
                    usageStats = stats
                )
            } catch (e: Exception) {
                LogUtils.e("GuestModeManager", "Failed to update guest mode state: ${e.message}")
            }
        }
    }
    
    /**
     * 更新登录引导状态
     */
    private fun updateLoginPromptState() {
        val shouldShow = shouldShowLoginPrompt()
        val stats = getGuestUsageStats()
        
        _loginPromptState.value = LoginPromptState(
            shouldShowPrompt = shouldShow,
            promptReason = getPromptReason(stats),
            usageStats = stats
        )
    }
    
    /**
     * 获取提示原因
     */
    private fun getPromptReason(stats: GuestUsageStats): LoginPromptReason {
        return when {
            stats.sessionCount >= MAX_GUEST_SESSIONS -> LoginPromptReason.MAX_SESSIONS_REACHED
            stats.totalReadingTime >= READING_TIME_THRESHOLD -> LoginPromptReason.READING_TIME_THRESHOLD
            stats.booksRead >= BOOKS_READ_THRESHOLD -> LoginPromptReason.BOOKS_READ_THRESHOLD
            else -> LoginPromptReason.NONE
        }
    }
    
    /**
     * 监听游客使用情况
     */
    private suspend fun monitorGuestUsage() {
        // 监听用户状态变化，更新游客模式状态
        appDb.userInfoDao.getCurrentUserFlow().collect { user ->
            updateGuestModeState()
            updateLoginPromptState()
        }
    }
}

/**
 * 游客模式状态
 */
data class GuestModeState(
    val isGuestMode: Boolean = false,
    val guestUser: UserInfo? = null,
    val usageStats: GuestUsageStats = GuestUsageStats()
)

/**
 * 登录引导状态
 */
data class LoginPromptState(
    val shouldShowPrompt: Boolean = false,
    val promptReason: LoginPromptReason = LoginPromptReason.NONE,
    val usageStats: GuestUsageStats = GuestUsageStats()
)

/**
 * 游客使用统计
 */
data class GuestUsageStats(
    val sessionCount: Int = 0,
    val totalReadingTime: Long = 0L,
    val booksRead: Int = 0,
    val lastLoginPrompt: Long = 0L
) : java.io.Serializable

/**
 * 登录引导原因
 */
enum class LoginPromptReason : java.io.Serializable {
    NONE,
    MAX_SESSIONS_REACHED,
    READING_TIME_THRESHOLD,
    BOOKS_READ_THRESHOLD
}