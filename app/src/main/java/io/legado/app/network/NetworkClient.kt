package io.legado.app.network

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import io.legado.app.BuildConfig
import io.legado.app.constant.AppConst
import io.legado.app.help.config.AppConfig
import io.legado.app.help.http.SSLHelper
import io.legado.app.network.api.AdApi
import io.legado.app.network.api.AppVersionApi
import io.legado.app.network.api.UserApi
import io.legado.app.network.api.VipApi
import io.legado.app.network.interceptor.AuthInterceptor
import io.legado.app.network.interceptor.NetworkStatusInterceptor
import io.legado.app.network.interceptor.TokenRefreshInterceptor
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 网络客户端配置
 */
class NetworkClient private constructor() {
    
    companion object {
        @Volatile
        private var INSTANCE: NetworkClient? = null
        
        fun getInstance(): NetworkClient {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: NetworkClient().also { INSTANCE = it }
            }
        }
    }
    
    private var retrofit: Retrofit? = null
    private var okHttpClient: OkHttpClient? = null
    
    /**
     * 检查网络客户端是否已初始化
     */
    fun isInitialized(): Boolean = retrofit != null
    
    /**
     * 初始化网络客户端
     */
    fun initialize(context: Context, baseUrl: String) {
        val gson = createGson()
        okHttpClient = createOkHttpClient(context)
        retrofit = createRetrofit(baseUrl, gson, okHttpClient!!)
    }
    
    /**
     * 简化版初始化（不需要认证拦截器）
     * 用于仅访问公共API的场景，如广告配置同步
     */
    fun initializeSimple(context: Context, baseUrl: String) {
        val gson = createGson()
        okHttpClient = createSimpleOkHttpClient(context)
        retrofit = createRetrofit(baseUrl, gson, okHttpClient!!)
    }
    
    /**
     * 获取用户API接口
     */
    fun getUserApi(): UserApi {
        return retrofit?.create(UserApi::class.java)
            ?: throw IllegalStateException("NetworkClient未初始化，请先调用initialize方法")
    }
    
    /**
     * 获取会员API接口
     */
    fun getVipApi(): VipApi {
        return retrofit?.create(VipApi::class.java)
            ?: throw IllegalStateException("NetworkClient未初始化，请先调用initialize方法")
    }
    
    /**
     * 获取广告API接口
     */
    fun getAdApi(): AdApi {
        return retrofit?.create(AdApi::class.java)
            ?: throw IllegalStateException("NetworkClient未初始化，请先调用initialize方法")
    }
    
    /**
     * 获取APP版本检查API接口
     */
    fun getAppVersionApi(): AppVersionApi {
        return retrofit?.create(AppVersionApi::class.java)
            ?: throw IllegalStateException("NetworkClient未初始化，请先调用initialize方法")
    }
    
    /**
     * 创建Gson实例
     */
    private fun createGson(): Gson {
        return GsonBuilder()
            .setDateFormat("yyyy-MM-dd HH:mm:ss")
            .serializeNulls()
            .create()
    }
    
    /**
     * 创建OkHttpClient
     */
    private fun createOkHttpClient(context: Context): OkHttpClient {
        val specs = arrayListOf(
            ConnectionSpec.MODERN_TLS,
            ConnectionSpec.COMPATIBLE_TLS,
            ConnectionSpec.CLEARTEXT
        )
        
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .connectionSpecs(specs)
            .followRedirects(true)
            .followSslRedirects(true)
            // SSL配置
            .sslSocketFactory(SSLHelper.unsafeSSLSocketFactory, SSLHelper.unsafeTrustManager)
            .hostnameVerifier(SSLHelper.unsafeHostnameVerifier)
            // 添加拦截器
            .addInterceptor(NetworkStatusInterceptor(context))
            .addInterceptor(AuthInterceptor())
            .addInterceptor(TokenRefreshInterceptor())
            .addInterceptor { chain ->
                val request = chain.request()
                val builder = request.newBuilder()
                
                // 添加通用请求头
                if (request.header(AppConst.UA_NAME) == null) {
                    builder.addHeader(AppConst.UA_NAME, AppConfig.userAgent)
                }
                builder.addHeader("Accept", "application/json")
                builder.addHeader("Content-Type", "application/json; charset=utf-8")
                builder.addHeader("Keep-Alive", "300")
                builder.addHeader("Connection", "Keep-Alive")
                
                chain.proceed(builder.build())
            }
        
        // 添加日志拦截器（仅在调试模式下）
        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            builder.addInterceptor(loggingInterceptor)
        }
        
        return builder.build()
    }
    
    /**
     * 创建简化版OkHttpClient（不包含认证拦截器）
     */
    private fun createSimpleOkHttpClient(context: Context): OkHttpClient {
        val specs = arrayListOf(
            ConnectionSpec.MODERN_TLS,
            ConnectionSpec.COMPATIBLE_TLS,
            ConnectionSpec.CLEARTEXT
        )
        
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .connectionSpecs(specs)
            .followRedirects(true)
            .followSslRedirects(true)
            // SSL配置
            .sslSocketFactory(SSLHelper.unsafeSSLSocketFactory, SSLHelper.unsafeTrustManager)
            .hostnameVerifier(SSLHelper.unsafeHostnameVerifier)
            // 添加网络状态拦截器
            .addInterceptor(NetworkStatusInterceptor(context))
            .addInterceptor { chain ->
                val request = chain.request()
                val builder = request.newBuilder()
                
                // 添加通用请求头
                if (request.header(AppConst.UA_NAME) == null) {
                    builder.addHeader(AppConst.UA_NAME, AppConfig.userAgent)
                }
                builder.addHeader("Accept", "application/json")
                builder.addHeader("Content-Type", "application/json; charset=utf-8")
                builder.addHeader("Keep-Alive", "300")
                builder.addHeader("Connection", "Keep-Alive")
                
                chain.proceed(builder.build())
            }
        
        // 添加日志拦截器（仅在调试模式下）
        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            builder.addInterceptor(loggingInterceptor)
        }
        
        return builder.build()
    }
    
    /**
     * 创建Retrofit实例
     */
    private fun createRetrofit(baseUrl: String, gson: Gson, okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
    
    /**
     * 更新基础URL
     */
    fun updateBaseUrl(context: Context, newBaseUrl: String) {
        initialize(context, newBaseUrl)
    }
}