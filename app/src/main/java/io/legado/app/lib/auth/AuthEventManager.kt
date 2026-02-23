package io.legado.app.lib.auth

import android.app.Activity
import android.content.Intent
import io.legado.app.ui.auth.LoginWelcomeActivity
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * 认证事件管理器
 * 用于处理登录过期等全局认证事件
 */
object AuthEventManager {
    
    private const val TAG = "AuthEventManager"
    
    // 登录过期事件流
    private val _tokenExpiredEvent = MutableSharedFlow<Unit>(replay = 0)
    val tokenExpiredEvent = _tokenExpiredEvent.asSharedFlow()
    
    // 当前活动的Activity引用（弱引用避免内存泄漏）
    private var currentActivityRef: WeakReference<Activity>? = null
    
    // 防止重复跳转
    private var isNavigatingToLogin = false
    
    /**
     * 设置当前Activity
     * 应在Activity的onResume中调用
     */
    fun setCurrentActivity(activity: Activity) {
        currentActivityRef = WeakReference(activity)
    }
    
    /**
     * 清除当前Activity
     * 应在Activity的onPause中调用
     */
    fun clearCurrentActivity(activity: Activity) {
        if (currentActivityRef?.get() == activity) {
            currentActivityRef = null
        }
    }
    
    /**
     * 发送登录过期事件
     * 在检测到C105错误码时调用
     */
    fun notifyTokenExpired() {
        LogUtils.d(TAG, "发送登录过期事件")
        CoroutineScope(Dispatchers.Main).launch {
            _tokenExpiredEvent.emit(Unit)
        }
        
        // 直接跳转到登录页面
        navigateToLogin()
    }
    
    /**
     * 跳转到登录页面
     */
    private fun navigateToLogin() {
        if (isNavigatingToLogin) {
            LogUtils.d(TAG, "已在跳转登录页面中，跳过")
            return
        }
        
        val activity = currentActivityRef?.get()
        if (activity == null) {
            LogUtils.e(TAG, "没有可用的Activity，无法跳转登录页面")
            return
        }
        
        if (activity.isFinishing || activity.isDestroyed) {
            LogUtils.e(TAG, "Activity已销毁，无法跳转登录页面")
            return
        }
        
        // 如果当前已经在登录页面，不再跳转
        if (activity is LoginWelcomeActivity) {
            LogUtils.d(TAG, "当前已在登录页面，跳过")
            return
        }
        
        isNavigatingToLogin = true
        LogUtils.d(TAG, "跳转到登录页面")
        
        try {
            val intent = Intent(activity, LoginWelcomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            activity.startActivity(intent)
        } catch (e: Exception) {
            LogUtils.e(TAG, "跳转登录页面失败: ${e.message}")
        } finally {
            // 延迟重置标志，避免短时间内重复跳转
            CoroutineScope(Dispatchers.Main).launch {
                kotlinx.coroutines.delay(2000)
                isNavigatingToLogin = false
            }
        }
    }
    
    /**
     * 重置跳转状态
     * 在登录成功后调用
     */
    fun resetNavigationState() {
        isNavigatingToLogin = false
    }
}
