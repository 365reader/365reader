package io.legado.app.network.interceptor

import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.network.NetworkErrorCode
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * 令牌过期自动刷新拦截器
 */
class TokenRefreshInterceptor : Interceptor {

    companion object {
        private val refreshMutex = Mutex()
        private var isRefreshing = false
    }

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        
        // 检查是否是401未授权错误
        if (response.code == NetworkErrorCode.UNAUTHORIZED) {
            response.close()
            
            // Token刷新逻辑暂时简化，直接清除token让用户重新登录
            runBlocking {
                try {
                    appDb.authTokenDao.deleteAll()
                    AppLog.put("Token无效，已清除本地token")
                } catch (e: Exception) {
                    AppLog.put("清除token失败: ${e.message}", e)
                }
            }
        }
        
        return response
    }
}