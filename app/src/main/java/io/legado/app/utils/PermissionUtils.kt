package io.legado.app.utils

import android.content.Context
import io.legado.app.integration.AuthIntegrationManager

/**
 * 权限检查工具类
 * 提供便捷的权限检查方法
 */
object PermissionUtils {

    /**
     * 检查功能权限
     */
    fun checkFeaturePermission(context: Context, feature: String): Boolean {
        val authManager = AuthIntegrationManager.getInstance(context)
        return authManager.checkFeaturePermission(feature)
    }

    /**
     * 获取权限提示信息
     */
    fun getPermissionPrompt(context: Context, feature: String): String {
        val authManager = AuthIntegrationManager.getInstance(context)
        return authManager.getPermissionPrompt(feature)
    }

    /**
     * 检查是否需要登录
     */
    fun requireLogin(context: Context, feature: String): Boolean {
        val authManager = AuthIntegrationManager.getInstance(context)
        return !authManager.isLoggedIn() && !authManager.checkFeaturePermission(feature)
    }

    /**
     * 检查是否需要VIP
     */
    fun requireVip(context: Context, feature: String): Boolean {
        val authManager = AuthIntegrationManager.getInstance(context)
        return authManager.isLoggedIn() && 
               !authManager.isVipUser() && 
               !authManager.checkFeaturePermission(feature)
    }
}
