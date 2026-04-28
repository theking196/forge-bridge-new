package com.forge.bridge.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tokens")
data class TokenEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val tokenType: String, // API_KEY, ACCESS_TOKEN, REFRESH_TOKEN, SESSION
    val encryptedValue: String,
    val expiresAt: Long? = null,
    val scope: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
