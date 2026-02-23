package io.legado.app.data.dao

import androidx.room.*
import io.legado.app.data.entities.UserInfo
import kotlinx.coroutines.flow.Flow

/**
 * 用户信息DAO
 */
@Dao
interface UserInfoDao {

    @Query("SELECT * FROM user_info WHERE id = :id")
    suspend fun getUserById(id: Long): UserInfo?

    @Query("SELECT * FROM user_info WHERE phone = :phone")
    suspend fun getUserByPhone(phone: String): UserInfo?

    @Query("SELECT * FROM user_info WHERE wechatOpenId = :openId")
    suspend fun getUserByWechatOpenId(openId: String): UserInfo?

    @Query("SELECT * FROM user_info WHERE isGuest = 1 LIMIT 1")
    suspend fun getGuestUser(): UserInfo?

    @Query("SELECT * FROM user_info WHERE isGuest = 0 LIMIT 1")
    suspend fun getCurrentUser(): UserInfo?

    @Query("SELECT * FROM user_info WHERE isGuest = 0 LIMIT 1")
    fun getCurrentUserFlow(): Flow<UserInfo?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(userInfo: UserInfo)

    @Update
    suspend fun update(userInfo: UserInfo)

    @Delete
    suspend fun delete(userInfo: UserInfo)

    @Query("DELETE FROM user_info WHERE isGuest = 1")
    suspend fun deleteGuestUsers()

    @Query("DELETE FROM user_info")
    suspend fun deleteAll()
}