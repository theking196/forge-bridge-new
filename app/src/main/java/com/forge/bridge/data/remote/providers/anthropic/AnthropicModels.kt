package com.forge.bridge.data.remote.providers.anthropic

import com.google.gson.annotations.SerializedName

data class AnthropicRequest(
    val model: String,
    val messages: List<AnthropicMessage>,
    @SerializedName("max_tokens") val maxTokens: Int = 4096,
    val stream: Boolean = true,
    val system: String? = null,
    val temperature: Double? = 0.7
)

data class AnthropicMessage(
    val role: String,
    val content: String
)

data class AnthropicResponse(
    val id: String? = null,
    val model: String? = null,
    val type: String? = null,
    val content: List<AnthropicContent>? = null,
    val usage: AnthropicUsage? = null,
    @SerializedName("stop_reason") val stopReason: String? = null
)

data class AnthropicContent(
    val type: String? = null,
    val text: String? = null
)

data class AnthropicUsage(
    @SerializedName("input_tokens") val inputTokens: Int? = null,
    @SerializedName("output_tokens") val outputTokens: Int? = null
)

// SSE streaming format
data class AnthropicStreamEvent(
    val type: String? = null,
    val delta: AnthropicDelta? = null,
    val content_block: AnthropicContent? = null,
    val usage: AnthropicUsage? = null
)

data class AnthropicDelta(
    val type: String? = null,
    val text: String? = null,
    @SerializedName("stop_reason") val stopReason: String? = null
)
