package io.legado.app.ui.auth

import android.content.Context
import io.legado.app.help.config.LocalConfig
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.LogUtils
import splitties.init.appCtx

/**
 * 登录流程管理器
 * 负责决定应用启动时的登录流程
 */
object LoginFlowManager {

    /**
     * 检查是否需要显示登录欢迎界面
     */
    fun shouldShowLoginWelcome(): Boolean {
        // 如果是首次启动应用，显示登录欢迎界面
        if (LocalConfig.isFirstOpenApp) {
            LogUtils.d("LoginFlowManager", "首次启动应用，显示登录欢迎界面")
            return true
        }
        
        // 如果用户既没有登录也没有选择游客模式，显示登录欢迎界面
        if (!isUserLoggedIn() && !isGuestMode()) {
            LogUtils.d("LoginFlowManager", "用户未登录且未选择游客模式，显示登录欢迎界面")
            return true
        }
        
        LogUtils.d("LoginFlowManager", "用户已登录或已选择游客模式，直接进入主界面")
        return false
    }
    
    /**
     * 检查是否为游客模式
     */
    private fun isGuestMode(): Boolean {
        return try {
            val authManager = AuthIntegrationManager.getInstance(appCtx)
            authManager.isGuestMode()
        } catch (e: Exception) {
            LogUtils.e("LoginFlowManager", "检查游客模式失败: ${e.message}")
            false
        }
    }

    /**
     * 处理启动流程
     */
    fun handleStartupFlow(context: Context) {
        if (shouldShowLoginWelcome()) {
            // 显示登录欢迎界面
            LoginWelcomeActivity.start(context)
        } else {
            // 直接进入主界面
            MainActivity.start(context)
        }
    }

    /**
     * 检查用户是否已登录
     */
    private fun isUserLoggedIn(): Boolean {
        return try {
            val authManager = AuthIntegrationManager.getInstance(appCtx)
            authManager.isLoggedIn()
        } catch (e: Exception) {
            LogUtils.e("LoginFlowManager", "检查登录状态失败: ${e.message}")
            false
        }
    }

    /**
     * 标记用户已完成首次登录流程
     */
    fun markLoginFlowCompleted() {
        // isFirstOpenApp 会在第一次访问时自动设置为 false
        // 这里只需要记录日志
        LogUtils.d("LoginFlowManager", "登录流程已完成")
    }
}
