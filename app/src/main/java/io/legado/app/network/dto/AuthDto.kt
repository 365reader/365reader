package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 登录请求
 */
data class LoginRequest(
    @SerializedName("phone")
    val phone: String,
    
    @SerializedName("password")
    val password: String,
    
    @SerializedName("deviceInfo")
    val deviceInfo: String? = null
)

/**
 * 登录响应
 */
data class LoginResponse(
    @SerializedName("accessToken")
    val accessToken: String,
    
    @SerializedName("refreshToken")
    val refreshToken: String,
    
    @SerializedName("expiresIn")
    val expiresIn: Long,
    
    @SerializedName("user")
    val user: UserInfo
)

/**
 * 注册请求
 */
data class RegisterRequest(
    @SerializedName("phone")
    val phone: String,
    
    @SerializedName("verificationCode")
    val verificationCode: String,
    
    @SerializedName("password")
    val password: String,
    
    @SerializedName("nickname")
    val nickname: String? = null,
    
    @SerializedName("agreementVersion")
    val agreementVersion: String,
    
    @SerializedName("deviceInfo")
    val deviceInfo: String? = null
)

/**
 * 注册响应
 */
data class RegisterResponse(
    @SerializedName("accessToken")
    val accessToken: String,
    
    @SerializedName("refreshToken")
    val refreshToken: String,
    
    @SerializedName("expiresIn")
    val expiresIn: Long,
    
    @SerializedName("user")
    val user: UserInfo,
    
    @SerializedName("freeMembershipDays")
    val freeMembershipDays: Int
)

/**
 * 微信登录请求
 */
data class WechatLoginRequest(
    @SerializedName("code")
    val code: String,
    
    @SerializedName("clientId")
    val clientId: String = "150aaaefe13d4ea0972a3706a889889e",
    
    @SerializedName("loginType")
    val loginType: String = "app",
    
    @SerializedName("phoneCode")
    val phoneCode: String? = null
)

/**
 * 微信登录响应
 */
data class WechatLoginResponse(
    @SerializedName("accessToken")
    val accessToken: String,
    
    @SerializedName("expireIn")
    val expiresIn: Long,
    
    @SerializedName("userInfo")
    val user: WechatUserInfo,
    
    @SerializedName("isNewUser")
    val isNewUser: Boolean = false,
    
    @SerializedName("freeMembershipDays")
    val freeMembershipDays: Int? = null
)

/**
 * 微信用户信息（从后端返回）
 */
data class WechatUserInfo(
    @SerializedName("userId")
    val id: Long = 0,
    
    @SerializedName("openid")
    val openid: String? = null,
    
    @SerializedName("username")
    val username: String? = null,
    
    @SerializedName("nickname")
    val nickname: String? = null,
    
    @SerializedName("phone")
    val phone: String? = null,
    
    @SerializedName("logo")
    val avatar: String? = null,
    
    @SerializedName("email")
    val email: String? = null,
    
    @SerializedName("hasPhone")
    val hasPhone: Boolean = false,
    
    @SerializedName("memberType")
    val memberType: Int? = 0,
    
    @SerializedName("memberTypeName")
    val memberTypeName: String? = null,
    
    @SerializedName("memberLevel")
    val memberLevel: Int? = 0,
    
    @SerializedName("vipExpireTime")
    val vipExpireTime: String? = null,
    
    @SerializedName("isVip")
    val isVip: Boolean? = false
) {
    /**
     * 判断是否为VIP会员（兼容null值）
     */
    fun isVipMember(): Boolean = isVip == true
    
    /**
     * 获取会员类型ID（兼容null值）
     */
    fun getMemberTypeValue(): Int = memberType ?: 0
    
    /**
     * 获取会员类型名称
     */
    fun getMemberTypeNameValue(): String = memberTypeName ?: "非会员"
    
    /**
     * 获取会员等级（兼容null值）
     */
    fun getMemberLevelValue(): Int = memberLevel ?: 0
}

/**
 * 刷新令牌请求
 */
data class RefreshTokenRequest(
    @SerializedName("refreshToken")
    val refreshToken: String
)

/**
 * 令牌响应
 */
data class TokenResponse(
    @SerializedName("accessToken")
    val accessToken: String,
    
    @SerializedName("refreshToken")
    val refreshToken: String,
    
    @SerializedName("expiresIn")
    val expiresIn: Long
)

/**
 * 发送验证码请求
 */
data class SendCodeRequest(
    @SerializedName("phone")
    val phone: String,
    
    @SerializedName("type")
    val type: String // "register" or "login"
)

/**
 * QQ登录请求
 */
data class QQLoginRequest(
    @SerializedName("openId")
    val openId: String,

    @SerializedName("accessToken")
    val accessToken: String,

    @SerializedName("nickname")
    val nickname: String? = null,

    @SerializedName("avatar")
    val avatar: String? = null,

    @SerializedName("clientId")
    val clientId: String = "150aaaefe13d4ea0972a3706a889889e"
)