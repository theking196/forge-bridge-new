package com.forge.bridge.data.local

import androidx.room.*
import com.forge.bridge.data.local.entities.TokenEntity

@Dao
interface TokenDao {
    @Query("SELECT * FROM tokens WHERE providerId = :providerId")
    suspend fun getForProvider(providerId: String): List<TokenEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(token: TokenEntity)

    @Query("DELETE FROM tokens WHERE providerId = :providerId")
    suspend fun deleteForProvider(providerId: String)
}
