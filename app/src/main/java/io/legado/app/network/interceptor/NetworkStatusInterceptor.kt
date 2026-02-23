package io.legado.app.network.interceptor

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.legado.app.constant.AppLog
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * 网络状态检测拦截器
 */
class NetworkStatusInterceptor(private val context: Context) : Interceptor {

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!isNetworkAvailable()) {
            throw IOException("网络连接不可用，请检查网络设置")
        }
        
        val request = chain.request()
        AppLog.put("网络请求: ${request.method} ${request.url}")
        
        val startTime = System.currentTimeMillis()
        val response = chain.proceed(request)
        val endTime = System.currentTimeMillis()
        
        AppLog.put("网络响应: ${response.code} ${request.url} (${endTime - startTime}ms)")
        
        return response
    }
    
    /**
     * 检查网络是否可用
     */
    private fun isNetworkAvailable(): Boolean {
        return try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = connectivityManager.activeNetwork ?: return false
            val networkCapabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            AppLog.put("检查网络状态失败: ${e.message}", e)
            true // 如果检查失败，假设网络可用
        }
    }
}