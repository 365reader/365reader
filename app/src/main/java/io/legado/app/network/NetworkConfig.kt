package io.legado.app.network

import io.legado.app.BuildConfig
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import splitties.init.appCtx

/**
 * 网络配置
 */
object NetworkConfig {
    
    /**
     * 默认的sz-boot-parent服务器地址
     * 可以通过设置进行配置
     * 注意：Android模拟器访问宿主机localhost需要使用 10.0.2.2
     * 如果是真机测试，需要使用电脑的局域网IP地址
     * 使用USB调试时，执行 adb reverse tcp:9991 tcp:9991 后可使用 127.0.0.1
     */
//    private const val DEFAULT_BASE_URL = "http://127.0.0.1:9991/api/admin/"

    private const val DEFAULT_BASE_URL = BuildConfig.API_BASE_URL;

    /**
     * 获取基础URL
     */
    fun getBaseUrl(): String {
        return (appCtx.getPrefString("server_base_url", DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL).let { url ->
            if (url.endsWith("/")) url else "$url/"
        }
    }
    
    /**
     * 设置基础URL
     */
    fun setBaseUrl(baseUrl: String) {
        val formattedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        appCtx.putPrefString("server_base_url", formattedUrl)
    }
    
    /**
     * 连接超时时间（秒）
     */
    const val CONNECT_TIMEOUT = 15L
    
    /**
     * 写入超时时间（秒）
     */
    const val WRITE_TIMEOUT = 15L
    
    /**
     * 读取超时时间（秒）
     */
    const val READ_TIMEOUT = 60L
    
    /**
     * 调用超时时间（秒）
     */
    const val CALL_TIMEOUT = 60L
    
    /**
     * 重试次数
     */
    const val RETRY_COUNT = 3
    
    /**
     * 重试间隔（毫秒）
     */
    const val RETRY_DELAY = 1000L
    
    /**
     * 是否启用日志
     */
    fun isLoggingEnabled(): Boolean {
        return BuildConfig.DEBUG
    }
    
    /**
     * 获取用户代理
     */
    fun getUserAgent(): String {
        return AppConfig.userAgent
    }
}