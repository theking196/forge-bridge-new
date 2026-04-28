package com.forge.bridge.data.remote.providers.claude

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClaudeSession(
    val sessionKey: String? = null,
    val organizationId: String? = null,
    val userId: String? = null
)

@Serializable
data class ClaudeProxyRequest(
    val model: String,
    val messages: List<ClaudeProxyMessage>,
    @SerialName("max_tokens") val maxTokens: Int = 4096,
    val stream: Boolean = true,
    val system: String? = null,
    val temperature: Double? = 0.7,
    @SerialName("thinking") val thinkingConfig: ThinkingConfig? = null
)

@Serializable
data class ClaudeProxyMessage(
    val role: String,
    val content: String
)

@Serializable
data class ThinkingConfig(
    val type: String = "enabled",
    @SerialName("budget_tokens") val budgetTokens: Int = 8000
)

@Serializable
data class ClaudeProxyResponse(
    val id: String? = null,
    val type: String? = null,
    val role: String? = null,
    val content: List<ClaudeContentBlock>? = null,
    val model: String? = null,
    @SerialName("stop_reason") val stopReason: String? = null,
    val usage: ClaudeProxyUsage? = null
)

@Serializable
data class ClaudeContentBlock(
    val type: String? = null,
    val text: String? = null,
    val thinking: String? = null
)

@Serializable
data class ClaudeProxyUsage(
    @SerialName("input_tokens") val inputTokens: Int? = null,
    @SerialName("output_tokens") val outputTokens: Int? = null
)

@Serializable
data class ClaudeStreamEvent(
    val type: String? = null,
    val delta: ClaudeDelta? = null,
    val content_block: ClaudeContentBlock? = null,
    val usage: ClaudeProxyUsage? = null
)

@Serializable
data class ClaudeDelta(
    val type: String? = null,
    val text: String? = null,
    val thinking: String? = null,
    @SerialName("stop_reason") val stopReason: String? = null
)