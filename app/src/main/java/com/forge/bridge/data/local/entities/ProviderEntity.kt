package com.forge.bridge.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "providers")
data class ProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val providerType: String, // OPENAI, ANTHROPIC, GEMINI, etc.
    val tier: String, // API, PROXY, BROWSER
    val status: String, // DISCONNECTED, CONNECTED, ERROR
    val apiKeyRef: String? = null,
    val baseUrl: String? = null,
    val defaultModel: String? = null,
    val featuresJson: String = "[]",
    val modelsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
