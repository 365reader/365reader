package io.legado.app.network

import android.content.Context
import io.legado.app.constant.AppLog

/**
 * 网络层初始化器
 */
object NetworkInitializer {
    
    private var isInitialized = false
    
    /**
     * 初始化网络层
     */
    fun initialize(context: Context) {
        if (isInitialized) {
            AppLog.put("网络层已经初始化，跳过重复初始化")
            return
        }
        
        try {
            val baseUrl = NetworkConfig.getBaseUrl()
            NetworkClient.getInstance().initialize(context, baseUrl)
            isInitialized = true
            AppLog.put("网络层初始化成功，基础URL: $baseUrl")
        } catch (e: Exception) {
            AppLog.put("网络层初始化失败: ${e.message}", e)
            throw e
        }
    }
    
    /**
     * 检查是否已初始化
     */
    fun isInitialized(): Boolean = isInitialized
    
    /**
     * 更新服务器地址
     */
    fun updateServerUrl(context: Context, newUrl: String) {
        try {
            NetworkConfig.setBaseUrl(newUrl)
            NetworkClient.getInstance().updateBaseUrl(context, newUrl)
            AppLog.put("服务器地址更新成功: $newUrl")
        } catch (e: Exception) {
            AppLog.put("更新服务器地址失败: ${e.message}", e)
            throw e
        }
    }
}