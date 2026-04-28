package com.forge.bridge.data.remote.providers.openai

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
class OpenAiAdapter @Inject constructor(
    private val vaultManager: VaultManager
) : ProviderAdapter {

    override val providerId = "openai-api"
    override val providerName = "OpenAI"
    override val availableModels = listOf("gpt-4o", "gpt-4o-mini", "gpt-4.1", "o3-mini")
    override val features = listOf("chat", "streaming", "tools")

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) {
            level = LogLevel.NONE
        }
        defaultRequest {
            url("https://api.openai.com/v1/")
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return !vaultManager.getApiKey(providerId).isNullOrBlank()
    }

    override suspend fun testConnection(): Boolean {
        val key = vaultManager.getApiKey(providerId) ?: return false
        return try {
            val response = client.get("models") {
                header(HttpHeaders.Authorization, "Bearer $key")
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun generate(request: GenerateRequest): Flow<Chunk> = flow {
        val key = vaultManager.getApiKey(providerId)
            ?: throw IllegalStateException("OpenAI API key not configured")

        val messages = mutableListOf<OpenAiMessage>()
        request.systemPrompt?.let {
            messages.add(OpenAiMessage(role = "system", content = it))
        }
        messages.addAll(request.messages.map { OpenAiMessage(role = it.role, content = it.content) })

        val body = ChatRequest(
            model = request.model,
            messages = messages,
            stream = request.stream,
            temperature = request.temperature
        )

        if (request.stream) {
            val response = client.preparePost("chat/completions") {
                header(HttpHeaders.Authorization, "Bearer $key")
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
                        val parsed = Json.decodeFromString<ChatResponse>(data)
                        val delta = parsed.choices?.firstOrNull()?.delta
                        val finish = parsed.choices?.firstOrNull()?.finishReason

                        if (!delta?.content.isNullOrBlank()) {
                            emit(Chunk(
                                type = "content",
                                chunk = delta!!.content!!,
                                provider = providerName,
                                model = request.model
                            ))
                        }
                        if (finish != null) {
                            emit(Chunk(
                                type = "finish",
                                provider = providerName,
                                model = request.model,
                                finishReason = finish,
                                usage = parsed.usage?.let { Usage(it.promptTokens ?: 0, it.completionTokens ?: 0) }
                            ))
                        }
                    } catch (_: Exception) {
                        // Skip malformed lines
                    }
                }
            }
        } else {
            val response = client.post("chat/completions") {
                header(HttpHeaders.Authorization, "Bearer $key")
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(body)
            }
            val parsed = response.body<ChatResponse>()
            val content = parsed.choices?.firstOrNull()?.message?.content ?: ""
            emit(Chunk(type = "content", chunk = content, provider = providerName, model = request.model))
            emit(Chunk(
                type = "finish",
                provider = providerName,
                model = request.model,
                finishReason = "stop",
                usage = parsed.usage?.let { Usage(it.promptTokens ?: 0, it.completionTokens ?: 0) }
            ))
        }
    }
}
