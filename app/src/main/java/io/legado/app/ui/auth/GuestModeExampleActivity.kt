package io.legado.app.ui.auth

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.model.auth.*
import io.legado.app.ui.auth.LoginPromptManager
import io.legado.app.utils.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 游客模式示例Activity
 * 展示如何在实际应用中使用游客模式功能
 */
class GuestModeExampleActivity : AppCompatActivity() {
    
    private lateinit var statusTextView: TextView
    private lateinit var switchToGuestButton: Button
    private lateinit var checkCloudSyncButton: Button
    private lateinit var checkBookReadingButton: Button
    private lateinit var showLoginPromptButton: Button
    private lateinit var recordReadingButton: Button
    
    private lateinit var loginPromptManager: LoginPromptManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // TODO: 实际使用时需要创建对应的布局文件
        // setContentView(R.layout.activity_guest_mode_example)
        
        // initViews()
        // initObservers()
        loginPromptManager = LoginPromptManager(this)
    }
    
    private fun initViews() {
        // TODO: 实际使用时需要创建对应的布局文件 activity_guest_mode_example.xml
        // statusTextView = findViewById(R.id.tv_status)
        // switchToGuestButton = findViewById(R.id.btn_switch_to_guest)
        // checkCloudSyncButton = findViewById(R.id.btn_check_cloud_sync)
        // checkBookReadingButton = findViewById(R.id.btn_check_book_reading)
        // showLoginPromptButton = findViewById(R.id.btn_show_login_prompt)
        // recordReadingButton = findViewById(R.id.btn_record_reading)
        
        // 设置按钮点击事件
        switchToGuestButton.setOnClickListener {
            switchToGuestMode()
        }
        
        checkCloudSyncButton.setOnClickListener {
            checkFeatureAccess("cloud_sync")
        }
        
        checkBookReadingButton.setOnClickListener {
            checkFeatureAccess("book_reading")
        }
        
        showLoginPromptButton.setOnClickListener {
            showLoginPromptIfNeeded()
        }
        
        recordReadingButton.setOnClickListener {
            recordReadingActivity()
        }
    }
    
    private fun initObservers() {
        // 观察用户状态变化
        lifecycleScope.launch {
            getUserStateManager().userState.collect { userState ->
                updateStatusDisplay(userState)
            }
        }
        
        // 观察游客模式状态变化
        lifecycleScope.launch {
            getGuestModeManager().guestModeState.collect { guestState ->
                updateGuestModeDisplay(guestState)
            }
        }
        
        // 观察登录引导状态变化
        lifecycleScope.launch {
            getGuestModeManager().loginPromptState.collect { promptState ->
                updateLoginPromptDisplay(promptState)
            }
        }
    }
    
    private fun switchToGuestMode() {
        switchToGuestMode(
            onSuccess = {
                showMessage("成功切换到游客模式")
            },
            onError = { error ->
                showMessage("切换到游客模式失败: ${error.message}")
            }
        )
    }
    
    private fun checkFeatureAccess(feature: String) {
        checkFeatureAccess(
            feature = feature,
            onAccessGranted = {
                showMessage("功能 '$feature' 可以访问")
            },
            onAccessDenied = { result ->
                showMessage("功能 '$feature' 访问被拒绝: ${result.message}")
                
                // 如果是游客模式限制，显示登录引导
                if (result.reason == AccessDeniedReason.GUEST_MODE_RESTRICTION) {
                    loginPromptManager.showFeatureRestrictionPrompt(
                        featureName = feature,
                        message = result.message,
                        onLoginClick = {
                            showMessage("用户点击了登录按钮")
                            // 这里应该启动登录流程
                        }
                    )
                }
            }
        )
    }
    
    private fun showLoginPromptIfNeeded() {
        if (shouldShowLoginPrompt()) {
            val guestModeManager = getGuestModeManager()
            val promptState = guestModeManager.loginPromptState.value
            
            loginPromptManager.showLoginPrompt(
                reason = promptState.promptReason,
                usageStats = promptState.usageStats,
                onLoginClick = {
                    showMessage("用户选择登录")
                    // 这里应该启动登录流程
                },
                onDismiss = {
                    getUserStateManager().markLoginPromptShown()
                    showMessage("登录引导已关闭")
                }
            )
        } else {
            showMessage("当前不需要显示登录引导")
        }
    }
    
    private fun recordReadingActivity() {
        // 模拟记录30秒的阅读时间
        recordReadingActivity(duration = 30 * 1000L, bookFinished = false)
        showMessage("已记录30秒阅读时间")
        
        // 检查是否应该显示登录引导
        if (shouldShowLoginPrompt()) {
            showMessage("达到登录引导触发条件")
        }
    }
    
    private fun updateStatusDisplay(userState: UserState) {
        val statusText = buildString {
            appendLine("用户状态: ${userState.type}")
            appendLine("是否游客: ${userState.isGuest}")
            appendLine("是否已登录: ${userState.isLoggedIn}")
            appendLine("用户昵称: ${userState.user?.nickname ?: "无"}")
            appendLine("有效令牌: ${userState.hasValidToken}")
            
            // 添加功能访问摘要
            val summary = getFeatureAccessSummary()
            appendLine("\n功能访问摘要:")
            appendLine("用户类型: ${summary.userType}")
            appendLine("Legado功能: ${summary.accessibleLegadoFeatures}/${summary.totalLegadoFeatures}")
            appendLine("Token功能: ${summary.accessibleTokenFeatures}/${summary.totalTokenFeatures}")
            appendLine("会员功能: ${summary.accessibleMemberFeatures}/${summary.totalMemberFeatures}")
            
            if (summary.restrictedFeatures.isNotEmpty()) {
                appendLine("受限功能: ${summary.restrictedFeatures.joinToString(", ")}")
            }
        }
        
        statusTextView.text = statusText
    }
    
    private fun updateGuestModeDisplay(guestState: GuestModeState) {
        if (guestState.isGuestMode) {
            val stats = guestState.usageStats
            val statsText = "游客统计 - 会话:${stats.sessionCount}, 阅读:${stats.totalReadingTime/1000}s, 书籍:${stats.booksRead}"
            showMessage(statsText)
        }
    }
    
    private fun updateLoginPromptDisplay(promptState: LoginPromptState) {
        if (promptState.shouldShowPrompt) {
            val reasonText = when (promptState.promptReason) {
                LoginPromptReason.MAX_SESSIONS_REACHED -> "达到最大会话数"
                LoginPromptReason.READING_TIME_THRESHOLD -> "达到阅读时间阈值"
                LoginPromptReason.BOOKS_READ_THRESHOLD -> "达到阅读书籍数阈值"
                else -> "其他原因"
            }
            showMessage("登录引导触发: $reasonText")
        }
    }
    
    private fun showMessage(message: String) {
        // 这里可以使用Toast、Snackbar或其他方式显示消息
        // Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        LogUtils.d("GuestModeExample", message)
    }
}

/**
 * 游客模式功能演示ViewModel
 */
class GuestModeExampleViewModel(private val context: android.content.Context) {
    
    private val authManager = context.getAuthManager()
    private val userStateManager = context.getUserStateManager()
    private val guestModeManager = context.getGuestModeManager()
    private val permissionManager = context.getPermissionManager()
    private val guestModeIntegration = context.getGuestModeIntegration()
    
    /**
     * 获取当前状态信息
     */
    fun getCurrentStatusInfo(): StatusInfo {
        val userState = userStateManager.userState.value
        val guestState = guestModeManager.guestModeState.value
        val promptState = guestModeManager.loginPromptState.value
        val featureAccessSummary = guestModeIntegration.getFeatureAccessSummary()
        
        return StatusInfo(
            userState = userState,
            guestState = guestState,
            promptState = promptState,
            featureAccessSummary = featureAccessSummary
        )
    }
    
    /**
     * 测试所有功能的访问权限
     */
    fun testAllFeatureAccess(): Map<String, FeatureAccessResult> {
        val userState = userStateManager.userState.value
        val allFeatures = permissionManager.getLegadoCoreFeatures() + 
                         permissionManager.getTokenRequiredFeatures() + 
                         permissionManager.getMemberOnlyFeatures()
        
        return allFeatures.associateWith { feature ->
            permissionManager.canAccessFeature(feature, userState)
        }
    }
    
    /**
     * 模拟用户活动
     */
    suspend fun simulateUserActivity() {
        // 模拟阅读活动
        repeat(3) {
            guestModeManager.recordReadingTime(10 * 60 * 1000L) // 10分钟
            kotlinx.coroutines.delay(1000)
        }
        
        // 模拟读完一本书
        guestModeManager.recordBookRead()
    }
}

/**
 * 状态信息数据类
 */
data class StatusInfo(
    val userState: UserState,
    val guestState: GuestModeState,
    val promptState: LoginPromptState,
    val featureAccessSummary: FeatureAccessSummary
)