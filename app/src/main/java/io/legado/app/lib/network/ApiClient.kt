package io.legado.app.lib.network

import android.content.Context
import io.legado.app.BuildConfig
import io.legado.app.network.dto.QQLoginRequest
import io.legado.app.network.dto.WechatLoginRequest
import io.legado.app.network.dto.WechatLoginResponse
import io.legado.app.network.dto.WechatUserInfo
import io.legado.app.network.dto.RefreshTokenRequest
import io.legado.app.network.dto.TokenResponse
import io.legado.app.network.dto.ApiResponse
import io.legado.app.network.dto.VipMemberInfo
import io.legado.app.network.dto.VipConfig
import io.legado.app.network.dto.VipOrder
import io.legado.app.network.dto.CreateVipOrderRequest
import io.legado.app.network.dto.TrainingInfo
import io.legado.app.utils.LogUtils
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * API客户端
 * 处理与后端服务的网络通信
 */
class ApiClient private constructor(context: Context) {

    private val apiService: ApiService

    companion object {
        // 后端服务地址，实际使用时应该从配置文件读取
        // 注意：Android模拟器访问宿主机localhost需要使用 10.0.2.2
        // 如果是真机测试，需要使用电脑的局域网IP地址
        // 使用USB调试时，执行 adb reverse tcp:9991 tcp:9991 后可使用 127.0.0.1
//        private const val BASE_URL = "http://127.0.0.1:9991/api/admin/"
        private const val BASE_URL = BuildConfig.API_BASE_URL;

        @Volatile
        private var INSTANCE: ApiClient? = null

        fun getInstance(): ApiClient {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ApiClient(splitties.init.appCtx).also { INSTANCE = it }
            }
        }
    }

    init {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(context)) // 添加认证拦截器
            .apply {
                if (BuildConfig.DEBUG) {
                    val loggingInterceptor = HttpLoggingInterceptor { message ->
                        // 分段打印长日志，避免被截断
                        if (message.length > 4000) {
                            var i = 0
                            while (i < message.length) {
                                val end = minOf(i + 4000, message.length)
                                LogUtils.d("ApiClient", message.substring(i, end))
                                i = end
                            }
                        } else {
                            LogUtils.d("ApiClient", message)
                        }
                    }
                    loggingInterceptor.level = HttpLoggingInterceptor.Level.BODY
                    addInterceptor(loggingInterceptor)
                }
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        apiService = retrofit.create(ApiService::class.java)
    }

    /**
     * 微信登录
     */
    suspend fun wechatLogin(request: WechatLoginRequest): Response<ApiResponse<WechatLoginResponse>> {
        return apiService.wechatLogin(request)
    }

    /**
     * QQ登录
     */
    suspend fun qqLogin(request: QQLoginRequest): Response<ApiResponse<WechatLoginResponse>> {
        return apiService.qqLogin(request)
    }

    /**
     * 刷新令牌
     */
    suspend fun refreshToken(refreshToken: String): Response<TokenResponse> {
        return apiService.refreshToken(RefreshTokenRequest(refreshToken))
    }

    /**
     * 获取用户信息
     */
    suspend fun getUserInfo(): Response<WechatLoginResponse> {
        return apiService.getUserInfo()
    }

    /**
     * 获取当前登录用户个人信息
     * 需要用户认证，token会通过AuthInterceptor自动添加到请求头
     * 
     * @return Response<ApiResponse<WechatUserInfo>> 用户个人信息（包含会员信息）
     */
    suspend fun getCurrentUserInfo(): Response<ApiResponse<WechatUserInfo>> {
        return apiService.getCurrentUserInfo()
    }

    /**
     * 登出
     */
    suspend fun logout(): Response<Unit> {
        return apiService.logout()
    }

    // ==================== 会员相关接口 ====================

    /**
     * 查询当前用户会员状态
     * 需要用户认证，token会通过AuthInterceptor自动添加到请求头
     * 
     * @return Response<ApiResponse<VipMemberInfo>> 会员状态信息
     */
    suspend fun getMemberStatus(): Response<ApiResponse<VipMemberInfo>> {
        return apiService.getMemberStatus()
    }

    /**
     * 查询所有可用会员套餐列表
     * 此接口无需用户认证，未登录用户也可以查看会员套餐
     * 
     * @return Response<ApiResponse<List<VipConfig>>> 会员套餐列表
     */
    suspend fun getVipConfigs(): Response<ApiResponse<List<VipConfig>>> {
        return apiService.getVipConfigs()
    }

    /**
     * 创建会员订单
     * 需要用户认证，token会通过AuthInterceptor自动添加到请求头
     * 
     * @param request 创建订单请求
     * @return Response<ApiResponse<VipOrder>> 创建的订单信息
     */
    suspend fun createVipOrder(request: CreateVipOrderRequest): Response<ApiResponse<VipOrder>> {
        return apiService.createVipOrder(request)
    }
    
    /**
     * 获取微信支付参数
     * 需要用户认证
     * 
     * @param orderNo 订单号
     * @return Response<ApiResponse<Map<String, Any>>> 微信支付参数
     */
    suspend fun getWechatPayParams(orderNo: String): Response<ApiResponse<Map<String, Any>>> {
        return apiService.getWechatPayParams(orderNo)
    }
    
    /**
     * 获取支付宝支付参数
     * 需要用户认证
     * 
     * @param orderNo 订单号
     * @return Response<ApiResponse<Map<String, Any>>> 支付宝支付参数
     */
    suspend fun getAlipayParams(orderNo: String): Response<ApiResponse<Map<String, Any>>> {
        return apiService.getAlipayParams(orderNo)
    }
    
    /**
     * 查询订单详情
     * 需要用户认证
     * 
     * @param orderNo 订单号
     * @return Response<ApiResponse<VipOrder>> 订单详情
     */
    suspend fun getVipOrder(orderNo: String): Response<ApiResponse<VipOrder>> {
        return apiService.getVipOrder(orderNo)
    }

    /**
     * 查询用户订单列表
     * 需要用户认证
     * 
     * @return Response<ApiResponse<List<VipOrder>>> 订单列表
     */
    suspend fun getVipOrders(): Response<ApiResponse<List<VipOrder>>> {
        return apiService.getVipOrders()
    }

    // ==================== 培训相关接口 ====================

    /**
     * 查询培训列表（公开接口）
     * 此接口无需用户认证
     * 
     * @param type 类型：1常见疑问 2视频教程，null表示查询全部
     * @return Response<ApiResponse<List<TrainingInfo>>> 培训列表
     */
    suspend fun getTrainingList(type: Int? = null): Response<ApiResponse<List<TrainingInfo>>> {
        return apiService.getTrainingList(type)
    }

    /**
     * 查询常见疑问列表（公开接口）
     * 
     * @return Response<ApiResponse<List<TrainingInfo>>> 常见疑问列表
     */
    suspend fun getFaqList(): Response<ApiResponse<List<TrainingInfo>>> {
        return apiService.getTrainingList(TrainingInfo.TYPE_FAQ)
    }

    /**
     * 查询视频教程列表（公开接口）
     * 
     * @return Response<ApiResponse<List<TrainingInfo>>> 视频教程列表
     */
    suspend fun getVideoTutorialList(): Response<ApiResponse<List<TrainingInfo>>> {
        return apiService.getTrainingList(TrainingInfo.TYPE_VIDEO)
    }

    /**
     * 查询书籍添加说明列表（公开接口）
     * 
     * @return Response<ApiResponse<List<TrainingInfo>>> 书籍添加说明列表
     */
    suspend fun getBookGuideList(): Response<ApiResponse<List<TrainingInfo>>> {
        return apiService.getTrainingList(TrainingInfo.TYPE_BOOK_GUIDE)
    }
}
