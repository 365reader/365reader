package io.legado.app.network.interceptor

import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * JWT令牌自动添加拦截器
 */
class AuthInterceptor : Interceptor {

    companion object {
        private const val AUTHORIZATION_HEADER = "Authorization"
        private const val BEARER_PREFIX = "Bearer "
        
        // 不需要token的接口路径
        private val NO_AUTH_PATHS = setOf(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/wechat-login",
            "/api/auth/refresh-token",
            "/api/auth/send-code"
        )
    }

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val url = originalRequest.url.encodedPath
        
        // 检查是否需要添加token
        if (NO_AUTH_PATHS.any { url.contains(it) }) {
            AppLog.put("AuthInterceptor: 跳过认证路径: $url")
            return chain.proceed(originalRequest)
        }
        
        // 直接从数据库获取token（与登录时保存的位置一致）
        val token = runBlocking {
            try {
                val authToken = appDb.authTokenDao.getAuthToken()
                AppLog.put("AuthInterceptor: 获取到token记录: ${authToken != null}, accessToken长度: ${authToken?.accessToken?.length ?: 0}, 过期时间: ${authToken?.expiresIn}, 当前时间: ${System.currentTimeMillis()}, 是否过期: ${authToken?.isExpired()}")
                if (authToken != null && !authToken.isExpired() && authToken.accessToken.isNotBlank()) {
                    authToken.accessToken
                } else {
                    AppLog.put("AuthInterceptor: token无效 - null=${authToken == null}, expired=${authToken?.isExpired()}, blank=${authToken?.accessToken?.isBlank()}")
                    null
                }
            } catch (e: Exception) {
                AppLog.put("AuthInterceptor: 获取访问令牌失败: ${e.message}", e)
                null
            }
        }
        
        // 如果没有token，直接发送原始请求
        if (token.isNullOrBlank()) {
            AppLog.put("AuthInterceptor: 没有有效token，发送无认证请求")
            return chain.proceed(originalRequest)
        }
        
        AppLog.put("AuthInterceptor: 添加Authorization头，token前20字符: ${token.take(20)}...")
        
        // 添加Authorization头
        val authenticatedRequest = originalRequest.newBuilder()
            .header(AUTHORIZATION_HEADER, BEARER_PREFIX + token)
            .build()
        
        return chain.proceed(authenticatedRequest)
    }
}