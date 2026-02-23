package io.legado.app.network.api

import io.legado.app.network.dto.*
import retrofit2.Response
import retrofit2.http.*

/**
 * 用户相关API接口
 * 对接sz-boot-parent后端服务
 * 
 * 注意：BASE_URL已经包含了/api/admin/，所以这里的路径不需要再加api/前缀
 * 例如：BASE_URL = "http://172.20.10.2:9991/api/admin/"
 *      @GET("user/info") -> http://172.20.10.2:9991/api/admin/user/info
 */
interface UserApi {

    /**
     * 手机号密码登录
     * POST /api/admin/auth/login
     */
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<LoginResponse>>

    /**
     * 手机号验证码注册
     * POST /api/admin/auth/register
     */
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<ApiResponse<RegisterResponse>>

    /**
     * 微信授权登录（App端）
     * POST /api/admin/wechat/mini/user/app-login
     */
    @POST("wechat/mini/user/app-login")
    suspend fun wechatLogin(@Body request: WechatLoginRequest): Response<ApiResponse<WechatLoginResponse>>

    /**
     * QQ授权登录（App端）
     * POST /api/admin/auth/wechat/qq-login
     */
    @POST("auth/wechat/qq-login")
    suspend fun qqLogin(@Body request: QQLoginRequest): Response<ApiResponse<WechatLoginResponse>>

    /**
     * 刷新JWT令牌
     * POST /api/admin/auth/refresh-token
     */
    @POST("auth/refresh-token")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): Response<ApiResponse<TokenResponse>>

    /**
     * 获取用户信息
     * GET /api/admin/user/info
     */
    @GET("user/info")
    suspend fun getUserInfo(): Response<ApiResponse<UserInfo>>

    /**
     * 更新用户信息
     * PUT /api/admin/user/info
     */
    @PUT("user/info")
    suspend fun updateUserInfo(@Body request: UpdateUserRequest): Response<ApiResponse<Void>>

    /**
     * 绑定微信
     * POST /api/admin/user/bind-wechat
     */
    @POST("user/bind-wechat")
    suspend fun bindWechat(@Body request: BindWechatRequest): Response<ApiResponse<Void>>

    /**
     * 登出
     * POST /api/admin/auth/logout
     */
    @POST("auth/logout")
    suspend fun logout(): Response<ApiResponse<Void>>

    /**
     * 发送验证码
     * POST /api/admin/auth/send-code
     */
    @POST("auth/send-code")
    suspend fun sendVerificationCode(@Body request: SendCodeRequest): Response<ApiResponse<Void>>

    /**
     * 获取会员信息
     * GET /api/admin/user/membership
     */
    @GET("user/membership")
    suspend fun getMembershipInfo(): Response<ApiResponse<MembershipInfo>>

    /**
     * 上报阅读时长
     * POST /api/admin/auth/wechat/report-reading
     */
    @POST("auth/wechat/report-reading")
    suspend fun reportReading(@Body request: ReportReadingRequest): Response<ApiResponse<Void>>
}