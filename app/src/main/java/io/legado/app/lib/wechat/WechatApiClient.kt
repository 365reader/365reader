package io.legado.app.lib.wechat

import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 微信API客户端
 */
class WechatApiClient private constructor() {

    private val apiService: WechatApiService

    companion object {
        private const val WECHAT_API_BASE_URL = "https://api.weixin.qq.com/"
        
        @Volatile
        private var INSTANCE: WechatApiClient? = null

        fun getInstance(): WechatApiClient {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: WechatApiClient().also { INSTANCE = it }
            }
        }
    }

    init {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    val loggingInterceptor = HttpLoggingInterceptor { message ->
                        LogUtils.d("WechatApi", message)
                    }
                    loggingInterceptor.level = HttpLoggingInterceptor.Level.BODY
                    addInterceptor(loggingInterceptor)
                }
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(WECHAT_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        apiService = retrofit.create(WechatApiService::class.java)
    }

    /**
     * 通过授权码获取访问令牌
     */
    suspend fun getAccessToken(code: String, appSecret: String): Result<WechatAccessTokenResponse> {
        return try {
            val response = apiService.getAccessToken(
                appId = BuildConfig.WECHAT_APPID,
                appSecret = appSecret,
                code = code
            )
            
            if (response.isSuccessful) {
                response.body()?.let { tokenResponse ->
                    Result.success(tokenResponse)
                } ?: Result.failure(Exception("响应体为空"))
            } else {
                Result.failure(Exception("获取访问令牌失败: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("WechatApiClient", "获取访问令牌异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 获取用户信息
     */
    suspend fun getUserInfo(accessToken: String, openId: String): Result<WechatUserInfo> {
        return try {
            val response = apiService.getUserInfo(accessToken, openId)
            
            if (response.isSuccessful) {
                response.body()?.let { userInfo ->
                    Result.success(userInfo)
                } ?: Result.failure(Exception("响应体为空"))
            } else {
                Result.failure(Exception("获取用户信息失败: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("WechatApiClient", "获取用户信息异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 检验访问令牌是否有效
     */
    suspend fun checkAccessToken(accessToken: String, openId: String): Result<Boolean> {
        return try {
            val response = apiService.checkAccessToken(accessToken, openId)
            
            if (response.isSuccessful) {
                val result = response.body()
                val errCode = result?.get("errcode") as? Double ?: -1.0
                Result.success(errCode == 0.0)
            } else {
                Result.failure(Exception("检验访问令牌失败: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("WechatApiClient", "检验访问令牌异常: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 刷新访问令牌
     */
    suspend fun refreshAccessToken(refreshToken: String): Result<WechatAccessTokenResponse> {
        return try {
            val response = apiService.refreshAccessToken(
                appId = BuildConfig.WECHAT_APPID,
                refreshToken = refreshToken
            )
            
            if (response.isSuccessful) {
                response.body()?.let { tokenResponse ->
                    Result.success(tokenResponse)
                } ?: Result.failure(Exception("响应体为空"))
            } else {
                Result.failure(Exception("刷新访问令牌失败: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            LogUtils.e("WechatApiClient", "刷新访问令牌异常: ${e.message}")
            Result.failure(e)
        }
    }
}