package io.legado.app.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 认证令牌实体
 */
@Entity(tableName = "auth_token")
data class AuthToken(
    @PrimaryKey 
    val id: Int = 1, // 只保存一个令牌记录
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long, // 过期时间戳
    val tokenType: String = "Bearer",
    val createTime: Long = System.currentTimeMillis(),
    val updateTime: Long = System.currentTimeMillis()
) {
    /**
     * 检查令牌是否过期
     */
    fun isExpired(): Boolean {
        return System.currentTimeMillis() > expiresIn
    }

    /**
     * 检查令牌是否即将过期（提前5分钟刷新）
     */
    fun isNearExpiry(): Boolean {
        val fiveMinutes = 5 * 60 * 1000L
        return System.currentTimeMillis() > (expiresIn - fiveMinutes)
    }
}