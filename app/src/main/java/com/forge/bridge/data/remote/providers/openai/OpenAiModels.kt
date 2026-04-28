package com.forge.bridge.data.remote.providers.openai

import com.google.gson.annotations.SerializedName

data class ChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val stream: Boolean = true,
    val temperature: Double? = 0.7,
    @SerializedName("max_tokens") val maxTokens: Int? = null
)

data class OpenAiMessage(
    val role: String,
    val content: String
)

data class ChatResponse(
    val id: String? = null,
    val model: String? = null,
    val choices: List<Choice>? = null,
    val usage: OpenAiUsage? = null
)

data class Choice(
    val index: Int? = null,
    val delta: Delta? = null,
    val message: OpenAiMessage? = null,
    @SerializedName("finish_reason") val finishReason: String? = null
)

data class Delta(
    val role: String? = null,
    val content: String? = null
)

data class OpenAiUsage(
    @SerializedName("prompt_tokens") val promptTokens: Int? = null,
    @SerializedName("completion_tokens") val completionTokens: Int? = null
)
