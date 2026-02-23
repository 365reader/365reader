package io.legado.app.lib.auth

import android.content.Context
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 认证系统初始化器
 * 在应用启动时初始化认证相关组件
 */
object AuthInitializer {

    private var isInitialized = false

    /**
     * 初始化认证系统
     * 注意：此方法只能在用户同意隐私协议后调用
     */
    fun initialize(context: Context) {
        if (isInitialized) {
            LogUtils.e("AuthInitializer", "认证系统已经初始化")
            return
        }

        // 检查隐私协议同意状态
        if (!io.legado.app.help.PrivacyManager.isPrivacyAgreed()) {
            LogUtils.d("AuthInitializer", "用户未同意隐私协议，跳过认证系统初始化")
            return
        }

        LogUtils.d("AuthInitializer", "开始初始化认证系统")

        // 在IO线程初始化
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 初始化集成管理器
                val authIntegrationManager = AuthIntegrationManager.getInstance(context)
                authIntegrationManager.initialize()

                isInitialized = true
                LogUtils.d("AuthInitializer", "认证系统初始化完成")
            } catch (e: Exception) {
                LogUtils.e("AuthInitializer", "认证系统初始化失败: ${e.message}")
            }
        }
    }

    /**
     * 检查是否已初始化
     */
    fun isInitialized(): Boolean {
        return isInitialized
    }
}
