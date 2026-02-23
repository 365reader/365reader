package io.legado.app.lib.network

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
import retrofit2.Response
import retrofit2.http.*

/**
 * API服务接口
 * 定义与后端服务的接口规范
 */
interface ApiService {

    /**
     * 微信登录
     */
    @POST("auth/wechat/login")
    suspend fun wechatLogin(@Body request: WechatLoginRequest): Response<ApiResponse<WechatLoginResponse>>

    /**
     * QQ登录
     */
    @POST("auth/wechat/qq-login")
    suspend fun qqLogin(@Body request: QQLoginRequest): Response<ApiResponse<WechatLoginResponse>>

    /**
     * 刷新令牌
     */
    @POST("auth/refresh-token")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): Response<TokenResponse>

    /**
     * 获取用户信息
     */
    @GET("user/info")
    suspend fun getUserInfo(): Response<WechatLoginResponse>

    /**
     * 获取当前登录用户个人信息
     */
    @GET("auth/wechat/userinfo")
    suspend fun getCurrentUserInfo(): Response<ApiResponse<WechatUserInfo>>

    /**
     * 登出
     */
    @POST("auth/logout")
    suspend fun logout(): Response<Unit>

    // ==================== 会员相关接口 ====================

    /**
     * 查询当前用户会员状态
     */
    @GET("vip/member/status")
    suspend fun getMemberStatus(): Response<ApiResponse<VipMemberInfo>>

    /**
     * 查询所有可用会员套餐列表
     */
    @GET("vip/config/list")
    suspend fun getVipConfigs(): Response<ApiResponse<List<VipConfig>>>

    /**
     * 创建会员订单
     */
    @POST("vip/order/create")
    suspend fun createVipOrder(@Body request: CreateVipOrderRequest): Response<ApiResponse<VipOrder>>
    
    /**
     * 获取微信支付参数
     */
    @POST("vip/order/pay/{orderNo}")
    suspend fun getWechatPayParams(@Path("orderNo") orderNo: String): Response<ApiResponse<Map<String, Any>>>
    
    /**
     * 获取支付宝支付参数
     */
    @POST("vip/order/pay/{orderNo}")
    suspend fun getAlipayParams(@Path("orderNo") orderNo: String): Response<ApiResponse<Map<String, Any>>>
    
    /**
     * 查询订单详情
     */
    @GET("vip/order/{orderNo}")
    suspend fun getVipOrder(@Path("orderNo") orderNo: String): Response<ApiResponse<VipOrder>>

    /**
     * 查询用户订单列表
     */
    @GET("vip/order/list")
    suspend fun getVipOrders(): Response<ApiResponse<List<VipOrder>>>

    // ==================== 培训相关接口 ====================

    /**
     * 查询培训列表（公开接口）
     * @param type 类型：1常见疑问 2视频教程
     */
    @GET("training/public/list")
    suspend fun getTrainingList(@Query("type") type: Int?): Response<ApiResponse<List<TrainingInfo>>>
}
