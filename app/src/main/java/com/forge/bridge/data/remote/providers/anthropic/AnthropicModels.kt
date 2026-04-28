package com.forge.bridge.data.remote.providers.anthropic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AnthropicRequest(
    val model: String,
    val messages: List<AnthropicMessage>,
    @SerialName("max_tokens") val maxTokens: Int = 4096,
    val stream: Boolean = true,
    val system: String? = null,
    val temperature: Double? = 0.7
)

@Serializable
data class AnthropicMessage(
    val role: String,
    val content: String
)

@Serializable
data class AnthropicResponse(
    val id: String? = null,
    val model: String? = null,
    val type: String? = null,
    val content: List<AnthropicContent>? = null,
    val usage: AnthropicUsage? = null,
    @SerialName("stop_reason") val stopReason: String? = null
)

@Serializable
data class AnthropicContent(
    val type: String? = null,
    val text: String? = null
)

@Serializable
data class AnthropicUsage(
    @SerialName("input_tokens") val inputTokens: Int? = null,
    @SerialName("output_tokens") val outputTokens: Int? = null
)

@Serializable
data class AnthropicStreamEvent(
    val type: String? = null,
    val delta: AnthropicDelta? = null,
    val content_block: AnthropicContent? = null,
    val usage: AnthropicUsage? = null
)

@Serializable
data class AnthropicDelta(
    val type: String? = null,
    val text: String? = null,
    @SerialName("stop_reason") val stopReason: String? = null
)