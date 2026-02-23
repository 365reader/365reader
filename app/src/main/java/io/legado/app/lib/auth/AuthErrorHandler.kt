package io.legado.app.lib.auth

import android.content.Context
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.utils.LogUtils
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 认证错误处理器
 * 处理认证过程中的各种异常情况和错误恢复
 */
object AuthErrorHandler {

    /**
     * 处理网络错误
     */
    fun handleNetworkError(context: Context, error: Throwable) {
        LogUtils.e("AuthErrorHandler", "网络错误: ${error.message}")
        context.toastOnUi("网络连接失败，请检查网络设置")
    }

    /**
     * 处理token过期
     */
    fun handleTokenExpired(context: Context) {
        LogUtils.e("AuthErrorHandler", "Token已过期")
        
        CoroutineScope(Dispatchers.Main).launch {
            context.toastOnUi("登录已过期，请重新登录")
            
            // 自动登出
            val authManager = AuthIntegrationManager.getInstance(context)
            authManager.logout()
            
            // 可以在这里发送事件通知UI跳转到登录页面
            // EventBus.post(EventBus.TOKEN_EXPIRED)
        }
    }

    /**
     * 处理微信授权失败
     */
    fun handleWechatAuthError(context: Context, errorCode: Int, errorMsg: String) {
        LogUtils.e("AuthErrorHandler", "微信授权失败: $errorCode - $errorMsg")
        
        val message = when (errorCode) {
            -1 -> "微信授权失败，请重试"
            -2 -> "您取消了微信授权"
            -4 -> "微信授权被拒绝"
            -100 -> "未安装微信，请先安装微信"
            -101 -> "微信版本过低，请升级微信"
            -102 -> "发起授权请求失败"
            else -> "微信授权失败: $errorMsg"
        }
        
        context.toastOnUi(message)
    }

    /**
     * 处理服务器错误
     */
    fun handleServerError(context: Context, code: Int, message: String) {
        LogUtils.e("AuthErrorHandler", "服务器错误: $code - $message")
        
        val errorMessage = when (code) {
            400 -> "请求参数错误"
            401 -> "未授权，请重新登录"
            403 -> "权限不足"
            404 -> "用户不存在"
            409 -> "手机号已被注册"
            429 -> "请求过于频繁，请稍后再试"
            500 -> "服务器内部错误"
            502 -> "服务暂时不可用"
            503 -> "服务维护中"
            else -> "服务器错误: $message"
        }
        
        context.toastOnUi(errorMessage)
    }

    /**
     * 处理数据库错误
     */
    fun handleDatabaseError(context: Context, error: Throwable) {
        LogUtils.e("AuthErrorHandler", "数据库错误: ${error.message}")
        context.toastOnUi("数据保存失败，请重试")
    }

    /**
     * 处理权限不足
     */
    fun handlePermissionDenied(context: Context, feature: String) {
        LogUtils.e("AuthErrorHandler", "权限不足: $feature")
        
        val authManager = AuthIntegrationManager.getInstance(context)
        val prompt = authManager.getPermissionPrompt(feature)
        context.toastOnUi(prompt)
    }

    /**
     * 尝试恢复认证状态
     */
    suspend fun tryRecoverAuthState(context: Context): Boolean {
        return try {
            LogUtils.d("AuthErrorHandler", "尝试恢复认证状态")
            
            val authManager = AuthIntegrationManager.getInstance(context)
            
            // 尝试刷新token
            if (authManager.isLoggedIn()) {
                val refreshResult = authManager.autoRefreshTokenIfNeeded()
                if (refreshResult) {
                    LogUtils.d("AuthErrorHandler", "认证状态恢复成功")
                    return true
                }
            }
            
            LogUtils.e("AuthErrorHandler", "认证状态恢复失败")
            false
        } catch (e: Exception) {
            LogUtils.e("AuthErrorHandler", "恢复认证状态异常: ${e.message}")
            false
        }
    }

    /**
     * 处理通用错误
     */
    fun handleGenericError(context: Context, error: Throwable) {
        LogUtils.e("AuthErrorHandler", "通用错误: ${error.message}")
        
        val message = when (error) {
            is java.net.UnknownHostException -> "网络连接失败"
            is java.net.SocketTimeoutException -> "连接超时"
            is java.io.IOException -> "网络错误"
            else -> "操作失败: ${error.message}"
        }
        
        context.toastOnUi(message)
    }
}
