package io.legado.app.utils

import android.content.Context
import androidx.fragment.app.FragmentActivity
import io.legado.app.model.auth.*
import io.legado.app.ui.auth.LoginPromptManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 游客模式相关扩展函数
 */

/**
 * 检查功能访问权限并处理限制
 */
fun Context.checkFeatureAccess(
    feature: String,
    onAccessGranted: () -> Unit,
    onAccessDenied: ((FeatureAccessResult.Denied) -> Unit)? = null
) {
    val authManager = getAuthManager()
    val userStateManager = getUserStateManager()
    
    val accessResult = userStateManager.getFeatureAccessResult(feature)
    
    when (accessResult) {
        is FeatureAccessResult.Allowed -> {
            onAccessGranted()
        }
        is FeatureAccessResult.Denied -> {
            if (onAccessDenied != null) {
                onAccessDenied(accessResult)
            } else {
                // 默认处理：显示登录引导
                handleFeatureAccessDenied(feature, accessResult)
            }
        }
    }
}

/**
 * 处理功能访问被拒绝的情况
 */
private fun Context.handleFeatureAccessDenied(feature: String, result: FeatureAccessResult.Denied) {
    when (result.reason) {
        AccessDeniedReason.GUEST_MODE_RESTRICTION,
        AccessDeniedReason.NOT_LOGGED_IN -> {
            showLoginPromptForFeature(feature, result.message)
        }
        AccessDeniedReason.MEMBERSHIP_REQUIRED -> {
            showMembershipPrompt(feature, result.message)
        }
        else -> {
            LogUtils.d("GuestModeExtensions", "Feature access denied: ${result.message}")
            // 可以显示通用的错误提示
        }
    }
}

/**
 * 显示功能限制的登录引导
 */
private fun Context.showLoginPromptForFeature(feature: String, message: String) {
    try {
        val promptManager = LoginPromptManager(this)
        promptManager.showFeatureRestrictionPrompt(
            featureName = feature,
            message = message,
            onLoginClick = {
                // 启动登录流程
                startLoginFlow()
            }
        )
    } catch (e: Exception) {
        LogUtils.e("GuestModeExtensions", "Failed to show login prompt: ${e.message}")
    }
}

/**
 * 显示会员权限提示
 */
private fun Context.showMembershipPrompt(feature: String, message: String) {
    // TODO: 实现会员权限提示对话框
    LogUtils.d("GuestModeExtensions", "Membership required for feature: $feature")
}

/**
 * 启动登录流程
 */
private fun Context.startLoginFlow() {
    try {
        // TODO: 启动实际的登录Activity
        // val intent = Intent(this, LoginActivity::class.java)
        // startActivity(intent)
        LogUtils.d("GuestModeExtensions", "Starting login flow")
    } catch (e: Exception) {
        LogUtils.e("GuestModeExtensions", "Failed to start login flow: ${e.message}")
    }
}

/**
 * 检查并显示登录引导
 */
fun Context.checkAndShowLoginPrompt() {
    val userStateManager = getUserStateManager()
    val guestModeManager = GuestModeManager.getInstance(this)
    
    if (userStateManager.userState.value.isGuest && userStateManager.shouldShowLoginPrompt()) {
        val promptState = guestModeManager.loginPromptState.value
        
        if (promptState.shouldShowPrompt) {
            val promptManager = LoginPromptManager(this)
            promptManager.showLoginPrompt(
                reason = promptState.promptReason,
                usageStats = promptState.usageStats,
                onLoginClick = {
                    startLoginFlow()
                },
                onDismiss = {
                    userStateManager.markLoginPromptShown()
                }
            )
        }
    }
}

/**
 * 记录阅读活动（用于触发登录引导）
 */
fun Context.recordReadingActivity(duration: Long = 0L, bookFinished: Boolean = false) {
    try {
        val userStateManager = getUserStateManager()
        
        if (userStateManager.userState.value.isGuest) {
            if (duration > 0) {
                userStateManager.recordReadingTime(duration)
            }
            
            if (bookFinished) {
                userStateManager.recordBookRead()
            }
            
            LogUtils.d("GuestModeExtensions", "Recorded reading activity: ${duration}ms, finished: $bookFinished")
        }
    } catch (e: Exception) {
        LogUtils.e("GuestModeExtensions", "Failed to record reading activity: ${e.message}")
    }
}

/**
 * 切换到游客模式
 */
fun Context.switchToGuestMode(onSuccess: (() -> Unit)? = null, onError: ((Exception) -> Unit)? = null) {
    CoroutineScope(Dispatchers.Main).launch {
        try {
            val authManager = getAuthManager()
            authManager.switchToGuestMode()
            onSuccess?.invoke()
            LogUtils.d("GuestModeExtensions", "Successfully switched to guest mode")
        } catch (e: Exception) {
            LogUtils.e("GuestModeExtensions", "Failed to switch to guest mode: ${e.message}")
            onError?.invoke(e)
        }
    }
}

/**
 * 获取游客模式使用统计
 */
fun Context.getGuestUsageStats(): GuestUsageStats {
    return try {
        val guestModeManager = GuestModeManager.getInstance(this)
        guestModeManager.getGuestUsageStats()
    } catch (e: Exception) {
        LogUtils.e("GuestModeExtensions", "Failed to get guest usage stats: ${e.message}")
        GuestUsageStats()
    }
}



/**
 * 获取功能限制提示信息
 */
fun Context.getFeatureRestrictionMessage(feature: String): String {
    return try {
        val guestModeManager = GuestModeManager.getInstance(this)
        guestModeManager.getFeatureRestrictionMessage(feature)
    } catch (e: Exception) {
        LogUtils.e("GuestModeExtensions", "Failed to get feature restriction message: ${e.message}")
        "该功能需要登录后使用"
    }
}

