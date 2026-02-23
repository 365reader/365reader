package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 会员状态信息
 * 用于展示用户的会员状态、过期时间和剩余天数
 */
data class VipMemberInfo(
    @SerializedName("userId")
    val userId: Int,
    
    @SerializedName("isVip")
    val isVip: Boolean,
    
    @SerializedName("expireTime")
    val expireTime: String?,
    
    @SerializedName("remainingDays")
    val remainingDays: Long?,
    
    @SerializedName("memberLevel")
    val memberLevel: String?
) {
    /**
     * 判断会员是否有效
     */
    fun isValid(): Boolean = isVip && remainingDays != null && remainingDays > 0
    
    /**
     * 判断会员是否即将过期（剩余天数小于等于7天）
     */
    fun isExpiringSoon(): Boolean = isVip && remainingDays != null && remainingDays in 1..7
    
    /**
     * 获取会员状态描述
     */
    fun getStatusDescription(): String {
        return when {
            !isVip -> "非会员"
            remainingDays == null || remainingDays <= 0 -> "会员已过期"
            remainingDays <= 7 -> "会员即将过期"
            else -> "会员有效"
        }
    }
}

/**
 * 会员配置信息
 * 用于展示可购买的会员套餐
 */
data class VipConfig(
    @SerializedName("id")
    val id: Int,
    
    @SerializedName("name")
    val name: String,
    
    @SerializedName("level")
    val level: Int,
    
    @SerializedName("duration")
    val duration: Int,
    
    @SerializedName("price")
    val price: Double,
    
    @SerializedName("originalPrice")
    val originalPrice: Any?,
    
    @SerializedName("description")
    val description: String?,
    
    @SerializedName("sortOrder")
    val sortOrder: Int?,
    
    @SerializedName("status")
    val status: Int,
    
    @SerializedName("createTime")
    val createTime: String?,
    
    @SerializedName("updateTime")
    val updateTime: String?
) {
    /**
     * 获取原价的Double值
     * 后端可能返回数字、字符串数字或空字符串，统一处理
     */
    fun getOriginalPriceValue(): Double? {
        return when (originalPrice) {
            is Number -> originalPrice.toDouble()
            is String -> originalPrice.toString().toDoubleOrNull()
            else -> null
        }
    }
    
    /**
     * 判断配置是否启用
     */
    fun isEnabled(): Boolean = status == 1
    
    /**
     * 判断是否有折扣
     */
    fun hasDiscount(): Boolean {
        val op = getOriginalPriceValue()
        return op != null && op > price
    }
    
    /**
     * 获取折扣率（百分比）
     */
    fun getDiscountRate(): Int? {
        val op = getOriginalPriceValue()
        return if (op != null && op > price) {
            ((1 - price / op) * 100).toInt()
        } else {
            null
        }
    }
    
    /**
     * 获取价格显示文本
     */
    fun getPriceText(): String {
        return "¥${String.format("%.2f", price)}"
    }
    
    /**
     * 获取原价显示文本
     */
    fun getOriginalPriceText(): String? {
        return getOriginalPriceValue()?.let { "¥${String.format("%.2f", it)}" }
    }
    
    /**
     * 获取时长描述
     */
    fun getDurationDescription(): String {
        return when {
            duration >= 365 -> "${duration / 365}年"
            duration >= 30 -> "${duration / 30}个月"
            else -> "${duration}天"
        }
    }
}

/**
 * 会员订单信息
 */
data class VipOrder(
    @SerializedName("id")
    val id: Long,
    
    @SerializedName("orderNo")
    val orderNo: String,
    
    @SerializedName("userId")
    val userId: Int,
    
    @SerializedName("configId")
    val configId: Int,
    
    @SerializedName("configName")
    val configName: String,
    
    @SerializedName("duration")
    val duration: Int,
    
    @SerializedName("amount")
    val amount: Double,
    
    @SerializedName("payAmount")
    val payAmount: Double?,
    
    @SerializedName("payType")
    val payType: String?,
    
    @SerializedName("payStatus")
    val payStatus: Int,
    
    @SerializedName("transactionId")
    val transactionId: String?,
    
    @SerializedName("payTime")
    val payTime: String?,
    
    @SerializedName("expireTime")
    val expireTime: String?,
    
    @SerializedName("createTime")
    val createTime: String
) {
    companion object {
        const val PAY_STATUS_PENDING = 0  // 待支付
        const val PAY_STATUS_PAID = 1     // 已支付
        const val PAY_STATUS_CANCELLED = 2 // 已取消
        const val PAY_STATUS_REFUNDED = 3  // 已退款
    }
    
    /**
     * 判断订单是否待支付
     */
    fun isPending(): Boolean = payStatus == PAY_STATUS_PENDING
    
    /**
     * 判断订单是否已支付
     */
    fun isPaid(): Boolean = payStatus == PAY_STATUS_PAID
    
    /**
     * 判断订单是否已取消
     */
    fun isCancelled(): Boolean = payStatus == PAY_STATUS_CANCELLED
    
    /**
     * 判断订单是否已退款
     */
    fun isRefunded(): Boolean = payStatus == PAY_STATUS_REFUNDED
    
    /**
     * 获取支付状态描述
     */
    fun getPayStatusDescription(): String {
        return when (payStatus) {
            PAY_STATUS_PENDING -> "待支付"
            PAY_STATUS_PAID -> "已支付"
            PAY_STATUS_CANCELLED -> "已取消"
            PAY_STATUS_REFUNDED -> "已退款"
            else -> "未知状态"
        }
    }
    
    /**
     * 获取金额显示文本
     */
    fun getAmountText(): String {
        return "¥${String.format("%.2f", amount)}"
    }
}

/**
 * 创建会员订单请求
 */
data class CreateVipOrderRequest(
    @SerializedName("configId")
    val configId: Int,
    
    @SerializedName("payType")
    val payType: String  // 支付方式：wechat/alipay
)

/**
 * 会员统计信息
 */
data class VipStatistics(
    @SerializedName("totalMembers")
    val totalMembers: Int,
    
    @SerializedName("activeMembers")
    val activeMembers: Int,
    
    @SerializedName("newMembers")
    val newMembers: Int,
    
    @SerializedName("totalRevenue")
    val totalRevenue: Double,
    
    @SerializedName("todayRevenue")
    val todayRevenue: Double,
    
    @SerializedName("renewalRate")
    val renewalRate: Double
)
