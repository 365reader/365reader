package io.legado.app.lib.wechat

import com.google.gson.annotations.SerializedName

/**
 * 微信用户信息
 */
data class WechatUserInfo(
    @SerializedName("openid")
    val openId: String,
    
    @SerializedName("nickname")
    val nickname: String,
    
    @SerializedName("sex")
    val sex: Int, // 1为男性，2为女性
    
    @SerializedName("province")
    val province: String,
    
    @SerializedName("city")
    val city: String,
    
    @SerializedName("country")
    val country: String,
    
    @SerializedName("headimgurl")
    val headImgUrl: String,
    
    @SerializedName("privilege")
    val privilege: List<String>? = null,
    
    @SerializedName("unionid")
    val unionId: String? = null
)

/**
 * 微信Access Token响应
 */
data class WechatAccessTokenResponse(
    @SerializedName("access_token")
    val accessToken: String,
    
    @SerializedName("expires_in")
    val expiresIn: Int,
    
    @SerializedName("refresh_token")
    val refreshToken: String,
    
    @SerializedName("openid")
    val openId: String,
    
    @SerializedName("scope")
    val scope: String,
    
    @SerializedName("unionid")
    val unionId: String? = null
)

/**
 * 微信手机号信息
 */
data class WechatPhoneInfo(
    @SerializedName("phoneNumber")
    val phoneNumber: String,
    
    @SerializedName("purePhoneNumber")
    val purePhoneNumber: String,
    
    @SerializedName("countryCode")
    val countryCode: String,
    
    @SerializedName("watermark")
    val watermark: WechatWatermark
)

/**
 * 微信水印信息
 */
data class WechatWatermark(
    @SerializedName("appid")
    val appId: String,
    
    @SerializedName("timestamp")
    val timestamp: Long
)