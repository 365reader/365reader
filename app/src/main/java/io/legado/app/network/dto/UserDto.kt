package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 用户信息
 */
data class UserInfo(
    @SerializedName("id")
    val id: Long,
    
    @SerializedName("phone")
    val phone: String?,
    
    @SerializedName("nickname")
    val nickname: String?,
    
    @SerializedName("avatar")
    val avatar: String?,
    
    @SerializedName("wechatOpenid")
    val wechatOpenid: String?,
    
    @SerializedName("wechatUnionid")
    val wechatUnionid: String?,
    
    @SerializedName("status")
    val status: Int,
    
    @SerializedName("registerTime")
    val registerTime: String?,
    
    @SerializedName("lastLoginTime")
    val lastLoginTime: String?,
    
    @SerializedName("agreementVersion")
    val agreementVersion: String?,
    
    @SerializedName("agreementTime")
    val agreementTime: String?,
    
    @SerializedName("membershipType")
    val membershipType: Int? = 0,
    
    @SerializedName("membershipExpire")
    val membershipExpire: Long? = null
)

/**
 * 更新用户信息请求
 */
data class UpdateUserRequest(
    @SerializedName("nickname")
    val nickname: String?,
    
    @SerializedName("avatar")
    val avatar: String?
)

/**
 * 绑定微信请求
 */
data class BindWechatRequest(
    @SerializedName("code")
    val code: String,
    
    @SerializedName("phoneCode")
    val phoneCode: String? = null
)

/**
 * 会员信息
 */
data class MembershipInfo(
    @SerializedName("id")
    val id: Long,
    
    @SerializedName("userId")
    val userId: Long,
    
    @SerializedName("membershipType")
    val membershipType: Int, // 0:普通 1:VIP
    
    @SerializedName("expireTime")
    val expireTime: String?,
    
    @SerializedName("freeDays")
    val freeDays: Int,
    
    @SerializedName("isExpired")
    val isExpired: Boolean
)