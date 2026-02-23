package io.legado.app.lib.wechat

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 微信API服务接口
 */
interface WechatApiService {

    /**
     * 通过code获取access_token
     */
    @GET("sns/oauth2/access_token")
    suspend fun getAccessToken(
        @Query("appid") appId: String,
        @Query("secret") appSecret: String,
        @Query("code") code: String,
        @Query("grant_type") grantType: String = "authorization_code"
    ): Response<WechatAccessTokenResponse>

    /**
     * 获取用户信息
     */
    @GET("sns/userinfo")
    suspend fun getUserInfo(
        @Query("access_token") accessToken: String,
        @Query("openid") openId: String,
        @Query("lang") lang: String = "zh_CN"
    ): Response<WechatUserInfo>

    /**
     * 检验授权凭证（access_token）是否有效
     */
    @GET("sns/auth")
    suspend fun checkAccessToken(
        @Query("access_token") accessToken: String,
        @Query("openid") openId: String
    ): Response<Map<String, Any>>

    /**
     * 刷新access_token
     */
    @GET("sns/oauth2/refresh_token")
    suspend fun refreshAccessToken(
        @Query("appid") appId: String,
        @Query("grant_type") grantType: String = "refresh_token",
        @Query("refresh_token") refreshToken: String
    ): Response<WechatAccessTokenResponse>
}