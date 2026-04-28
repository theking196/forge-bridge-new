package com.forge.bridge.data.remote.providers.anthropic

import com.forge.bridge.data.local.VaultManager
import com.forge.bridge.data.remote.providers.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnthropicAdapter @Inject constructor(
    private val vaultManager: VaultManager
) : ProviderAdapter {

    override val providerId = "anthropic-api"
    override val providerName = "Anthropic"
    override val availableModels = listOf(
        "claude-sonnet-4-20250514",
        "claude-opus-4-20250514",
        "claude-3-7-sonnet-20250219",
        "claude-3-5-haiku-20241022"
    )
    override val features = listOf("chat", "streaming", "tools")

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) { level = LogLevel.NONE }
        defaultRequest {
            url("https://api.anthropic.com/v1/")
            header("anthropic-version", "2023-06-01")
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return !vaultManager.getApiKey(providerId).isNullOrBlank()
    }

    override suspend fun testConnection(): Boolean {
        val key = vaultManager.getApiKey(providerId) ?: return false
        return try {
            val response = client.get("models") {
                header("x-api-key", key)
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun generate(request: GenerateRequest): Flow<Chunk> = flow {
        val key = vaultManager.getApiKey(providerId)
            ?: throw IllegalStateException("Anthropic API key not configured")

        val messages = request.messages.filter { it.role != "system" }
            .map { AnthropicMessage(role = it.role, content = it.content) }
        val systemPrompt = request.systemPrompt
            ?: request.messages.find { it.role == "system" }?.content

        val body = AnthropicRequest(
            model = request.model,
            messages = messages,
            stream = request.stream,
            system = systemPrompt,
            temperature = request.temperature,
            maxTokens = 4096
        )

        if (request.stream) {
            val response = client.preparePost("messages") {
                header("x-api-key", key)
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(body)
            }

            response.execute { httpResponse ->
                val channel = httpResponse.bodyAsChannel()
                while (!channel.isClosedForRead) {
                    val line = channel.readUTF8Line() ?: continue
                    if (!line.startsWith("data: ")) continue
                    val data = line.removePrefix("data: ").trim()
                    if (data == "[DONE]") break

                    try {
                        val parsed = Json.decodeFromString<AnthropicStreamEvent>(data)
                        when (parsed.type) {
                            "content_block_delta" -> {
                                parsed.delta?.text?.let { text ->
                                    emit(Chunk(
                                        type = "content",
                                        chunk = text,
                                        provider = providerName,
                                        model = request.model
                                    ))
                                }
                            }
                            "message_stop" -> {
                                emit(Chunk(
                                    type = "finish",
                                    provider = providerName,
                                    model = request.model,
                                    finishReason = "stop",
                                    usage = parsed.usage?.let {
                                        Usage(it.inputTokens ?: 0, it.outputTokens ?: 0)
                                    }
                                ))
                            }
                        }
                    } catch (_: Exception) {
                        // Skip malformed lines
                    }
                }
            }
        } else {
            val response = client.post("messages") {
                header("x-api-key", key)
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(body)
            }
            val parsed = response.body<AnthropicResponse>()
            val text = parsed.content?.firstOrNull()?.text ?: ""
            emit(Chunk(type = "content", chunk = text, provider = providerName, model = request.model))
            emit(Chunk(
                type = "finish",
                provider = providerName,
                model = request.model,
                finishReason = parsed.stopReason ?: "stop",
                usage = parsed.usage?.let { Usage(it.inputTokens ?: 0, it.outputTokens ?: 0) }
            ))
        }
    }
}
