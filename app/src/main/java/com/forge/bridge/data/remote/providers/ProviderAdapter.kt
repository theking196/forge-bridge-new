package com.forge.bridge.data.remote.providers

import kotlinx.coroutines.flow.Flow

data class Message(
    val role: String, // user, assistant, system
    val content: String
)

data class GenerateRequest(
    val model: String,
    val messages: List<Message>,
    val stream: Boolean = true,
    val systemPrompt: String? = null,
    val temperature: Double? = 0.7
)

data class Chunk(
    val type: String = "content", // content, tool_call, finish, error
    val chunk: String = "",
    val provider: String = "",
    val model: String = "",
    val finishReason: String? = null,
    val usage: Usage? = null
)

data class Usage(
    val input: Int = 0,
    val output: Int = 0
)

interface ProviderAdapter {
    val providerId: String
    val providerName: String
    val availableModels: List<String>
    val features: List<String> // chat, streaming, file_upload, etc.

    suspend fun isAuthenticated(): Boolean
    suspend fun generate(request: GenerateRequest): Flow<Chunk>
    suspend fun testConnection(): Boolean
}
