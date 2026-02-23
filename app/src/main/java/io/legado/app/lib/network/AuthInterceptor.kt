package io.legado.app.lib.network

import android.content.Context
import io.legado.app.lib.auth.AuthManager
import io.legado.app.lib.auth.AuthEventManager
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * 认证拦截器
 * 自动为需要认证的请求添加token，并处理token过期
 */
class AuthInterceptor(private val context: Context) : Interceptor {

    // 延迟初始化，避免循环依赖
    private val authManager: AuthManager by lazy {
        AuthManager.getInstance(context)
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath
        
        LogUtils.d("AuthInterceptor", "请求路径: $path")
        
        // 检查是否需要认证
        if (!needsAuth(path)) {
            LogUtils.d("AuthInterceptor", "路径无需认证: $path")
            return chain.proceed(originalRequest)
        }

        // 获取token
        val token = runBlocking {
            authManager.getCurrentAuthToken()
        }

        if (token == null) {
            LogUtils.e("AuthInterceptor", "请求需要认证但没有token")
            return chain.proceed(originalRequest)
        }

        // 检查token是否过期
        if (token.isExpired()) {
            LogUtils.d("AuthInterceptor", "Token已过期，尝试刷新")
            val refreshResult = runBlocking {
                authManager.refreshAuthToken()
            }
            
            if (refreshResult.isFailure) {
                LogUtils.e("AuthInterceptor", "Token刷新失败")
                return chain.proceed(originalRequest)
            }
            
            val newToken = refreshResult.getOrNull()!!
            
            // 使用新token重试请求
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer ${newToken.accessToken}")
                .build()
            
            return chain.proceed(newRequest)
        }

        // 添加token到请求头
        val authenticatedRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer ${token.accessToken}")
            .build()

        val response = chain.proceed(authenticatedRequest)

        // 检查响应体中的错误码
        val responseBody = response.body
        if (responseBody != null) {
            val bodyString = responseBody.string()
            
            // 检查是否包含C105错误码（登录过期）
            if (bodyString.contains("\"code\":\"C105\"") || bodyString.contains("\"code\": \"C105\"")) {
                LogUtils.e("AuthInterceptor", "检测到C105错误码，登录信息已过期")
                
                // 清除本地token
                runBlocking {
                    authManager.clearAuthToken()
                }
                
                // 通知UI层跳转登录页面
                AuthEventManager.notifyTokenExpired()
            }
            
            // 重新构建响应（因为body只能读取一次）
            return response.newBuilder()
                .body(bodyString.toResponseBody(responseBody.contentType()))
                .build()
        }

        // 处理401未授权响应
        if (response.code == 401) {
            LogUtils.e("AuthInterceptor", "收到401响应，尝试刷新token")
            response.close()
            
            val refreshResult = runBlocking {
                authManager.refreshAuthToken()
            }
            
            if (refreshResult.isSuccess) {
                val newToken = refreshResult.getOrNull()!!
                val retryRequest = originalRequest.newBuilder()
                    .header("Authorization", "Bearer ${newToken.accessToken}")
                    .build()
                
                return chain.proceed(retryRequest)
            } else {
                LogUtils.e("AuthInterceptor", "Token刷新失败，需要重新登录")
                // 通知UI层跳转登录页面
                AuthEventManager.notifyTokenExpired()
            }
        }

        return response
    }

    /**
     * 判断请求是否需要认证
     */
    private fun needsAuth(path: String): Boolean {
        // 不需要认证的路径
        val noAuthPaths = listOf(
            "auth/login",
            "auth/register",
            "auth/wechat/login",
            "auth/refresh",
            "vip/config/list"  // 允许未登录用户查看会员套餐列表
        )
        
        val needAuth = !noAuthPaths.any { path.contains(it) }
        LogUtils.d("AuthInterceptor", "路径 $path 需要认证: $needAuth, 白名单: $noAuthPaths")
        
        return needAuth
    }
}
