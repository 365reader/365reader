package io.legado.app.network.api

import io.legado.app.network.dto.*
import retrofit2.Response
import retrofit2.http.*

/**
 * 会员相关API接口
 * 对接sz-boot-parent后端服务的会员功能
 * 
 * 注意：BASE_URL已经包含了/api/admin/，所以这里的路径不需要再加api/前缀
 * 例如：BASE_URL = "http://172.20.10.2:9991/api/admin/"
 *      @GET("vip/member/status") -> http://172.20.10.2:9991/api/admin/vip/member/status
 */
interface VipApi {
    
    /**
     * 查询当前用户会员状态
     * GET /api/admin/vip/member/status
     */
    @GET("vip/member/status")
    suspend fun getMemberStatus(): Response<ApiResponse<VipMemberInfo>>
    
    /**
     * 查询所有可用会员套餐
     * GET /api/admin/vip/config/list
     */
    @GET("vip/config/list")
    suspend fun getVipConfigs(): Response<ApiResponse<List<VipConfig>>>
    
    /**
     * 创建会员订单
     * POST /api/admin/vip/order/create
     */
    @POST("vip/order/create")
    suspend fun createVipOrder(@Body request: CreateVipOrderRequest): Response<ApiResponse<VipOrder>>
    
    /**
     * 发起支付
     * POST /api/admin/vip/order/pay/{orderNo}
     */
    @POST("vip/order/pay/{orderNo}")
    suspend fun payOrder(@Path("orderNo") orderNo: String): Response<ApiResponse<Map<String, Any>>>
    
    /**
     * 查询订单详情
     * GET /api/admin/vip/order/{orderNo}
     */
    @GET("vip/order/{orderNo}")
    suspend fun getOrderDetail(@Path("orderNo") orderNo: String): Response<ApiResponse<VipOrder>>
    
    /**
     * 查询用户订单列表
     * GET /api/admin/vip/order/list
     */
    @GET("vip/order/list")
    suspend fun getUserOrders(@Query("userId") userId: Int): Response<ApiResponse<List<VipOrder>>>
    
    /**
     * 取消订单
     * POST /api/admin/vip/order/cancel/{orderNo}
     */
    @POST("vip/order/cancel/{orderNo}")
    suspend fun cancelOrder(@Path("orderNo") orderNo: String): Response<ApiResponse<Void>>
}
