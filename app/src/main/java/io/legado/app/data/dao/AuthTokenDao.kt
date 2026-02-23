package io.legado.app.data.dao

import androidx.room.*
import io.legado.app.data.entities.AuthToken
import kotlinx.coroutines.flow.Flow

/**
 * 认证令牌DAO
 */
@Dao
interface AuthTokenDao {

    @Query("SELECT * FROM auth_token WHERE id = 1")
    suspend fun getAuthToken(): AuthToken?

    @Query("SELECT * FROM auth_token WHERE id = 1")
    fun getAuthTokenFlow(): Flow<AuthToken?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(authToken: AuthToken)

    @Update
    suspend fun update(authToken: AuthToken)

    @Query("DELETE FROM auth_token")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) > 0 FROM auth_token WHERE id = 1 AND expiresIn > :currentTime")
    suspend fun hasValidToken(currentTime: Long = System.currentTimeMillis()): Boolean
}