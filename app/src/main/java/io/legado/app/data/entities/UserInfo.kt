package io.legado.app.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 用户信息实体
 */
@Entity(tableName = "user_info")
data class UserInfo(
    @PrimaryKey 
    val id: Long,
    val phone: String?,
    val nickname: String?,
    val avatar: String?,
    val membershipType: Int, // 0:普通用户 1:VIP用户
    val membershipExpire: Long?, // 会员到期时间戳
    val isGuest: Boolean = false, // 是否为游客
    val wechatOpenId: String? = null,
    val wechatUnionId: String? = null,
    val createTime: Long = System.currentTimeMillis(),
    val updateTime: Long = System.currentTimeMillis()
)