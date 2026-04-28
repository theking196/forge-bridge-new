package com.forge.bridge.data.remote.providers.claude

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

/**
 * Claude Proxy Adapter — uses subscription OAuth tokens.
 *
 * Based on the claude_max workaround [^38^] and CLIProxyAPI approach [^199^]:
 * - OAuth tokens (sk-ant-oat01-*) are captured via WebView login
 * - These tokens work with Claude Code's internal API but NOT the public Messages API
 * - Anthropic blocked third-party harness access on April 4, 2026 [^197^]
 * - This adapter uses the internal endpoint pattern that Claude Code CLI uses
 *
 * ⚠️ WARNING: This is unofficial and subject to breaking changes.
 * As of April 2026, Anthropic actively blocks third-party subscription usage [^197^].
 */
@Singleton
class ClaudeProxyAdapter @Inject constructor(
    private val vaultManager: VaultManager
) : ProviderAdapter {

    override val providerId = "claude-proxy"
    override val providerName = "Claude (Proxy)"
    override val availableModels = listOf(
        "claude-sonnet-4-20250514",
        "claude-opus-4-20250514",
        "claude-3-7-sonnet-20250219",
        "claude-3-5-haiku-20241022"
    )
    override val features = listOf("chat", "streaming", "thinking")

    // Claude Code uses a different base URL than the public API
    private val baseUrl = "https://api.claude.ai" // Internal endpoint used by CLI

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) { level = LogLevel.NONE }
        defaultRequest {
            header(HttpHeaders.UserAgent, "ClaudeCode/0.1.0")
            header("anthropic-client-sha", "android-forge-bridge")
            header("anthropic-client-version", "0.1.0")
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return getOAuthToken() != null || vaultManager.getApiKey("claude-api") != null
    }

    override suspend fun testConnection(): Boolean {
        val token = getOAuthToken()
        if (token != null) {
            return testOAuthConnection(token)
        }
        // Fall back to API key
        val apiKey = vaultManager.getApiKey("claude-api")
        return if (apiKey != null) testApiKeyConnection(apiKey) else false
    }

    private suspend fun getOAuthToken(): String? {
        return vaultManager.getToken(providerId, "OAUTH")
    }

    private suspend fun testOAuthConnection(token: String): Boolean {
        return try {
            val response = client.get("$baseUrl/v1/models") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun testApiKeyConnection(apiKey: String): Boolean {
        return try {
            val response = client.get("https://api.anthropic.com/v1/models") {
                header("x-api-key", apiKey)
                header("anthropic-version", "2023-06-01")
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun generate(request: GenerateRequest): Flow<Chunk> = flow {
        val oauthToken = getOAuthToken()
        val apiKey = vaultManager.getApiKey("claude-api")

        if (oauthToken != null) {
            // Try OAuth/subscription path first
            try {
                generateWithOAuth(oauthToken, request).collect { emit(it) }
                return@flow
            } catch (e: Exception) {
                // OAuth failed, try API key fallback
                if (apiKey == null) throw e
            }
        }

        if (apiKey != null) {
            // Fall back to official API
            generateWithApiKey(apiKey, request).collect { emit(it) }
        } else {
            throw IllegalStateException("No Claude authentication available")
        }
    }

    private suspend fun generateWithOAuth(token: String, request: GenerateRequest): Flow<Chunk> = flow {
        val messages = request.messages.filter { it.role != "system" }
            .map { ClaudeProxyMessage(role = it.role, content = it.content) }
        val systemPrompt = request.systemPrompt
            ?: request.messages.find { it.role == "system" }?.content

        val body = ClaudeProxyRequest(
            model = request.model,
            messages = messages,
            stream = request.stream,
            system = systemPrompt,
            temperature = request.temperature,
            thinkingConfig = if (request.model.contains("thinking")) {
                ThinkingConfig(budgetTokens = 8000)
            } else null
        )

        if (request.stream) {
            val response = client.preparePost("$baseUrl/v1/messages") {
                header(HttpHeaders.Authorization, "Bearer $token")
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                header("anthropic-version", "2023-06-01")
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
                        val parsed = Json.decodeFromString<ClaudeStreamEvent>(data)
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
                                parsed.delta?.thinking?.let { thinking ->
                                    emit(Chunk(
                                        type = "thinking",
                                        chunk = thinking,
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
                                    finishReason = parsed.delta?.stopReason ?: "stop",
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
            val response = client.post("$baseUrl/v1/messages") {
                header(HttpHeaders.Authorization, "Bearer $token")
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                header("anthropic-version", "2023-06-01")
                setBody(body)
            }
            val parsed = response.body<ClaudeProxyResponse>()
            val text = parsed.content?.filter { it.type == "text" }?.joinToString("") { it.text ?: "" } ?: ""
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

    private suspend fun generateWithApiKey(apiKey: String, request: GenerateRequest): Flow<Chunk> = flow {
        // Delegate to the official Anthropic API adapter pattern
        val messages = request.messages.filter { it.role != "system" }
            .map { ClaudeProxyMessage(role = it.role, content = it.content) }
        val systemPrompt = request.systemPrompt
            ?: request.messages.find { it.role == "system" }?.content

        val body = ClaudeProxyRequest(
            model = request.model,
            messages = messages,
            stream = request.stream,
            system = systemPrompt,
            temperature = request.temperature
        )

        if (request.stream) {
            val response = client.preparePost("https://api.anthropic.com/v1/messages") {
                header("x-api-key", apiKey)
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                header("anthropic-version", "2023-06-01")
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
                        val parsed = Json.decodeFromString<ClaudeStreamEvent>(data)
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
                                    finishReason = parsed.delta?.stopReason ?: "stop",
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
            val response = client.post("https://api.anthropic.com/v1/messages") {
                header("x-api-key", apiKey)
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                header("anthropic-version", "2023-06-01")
                setBody(body)
            }
            val parsed = response.body<ClaudeProxyResponse>()
            val text = parsed.content?.filter { it.type == "text" }?.joinToString("") { it.text ?: "" } ?: ""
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

    /**
     * Store OAuth token from WebView login.
     */
    fun storeOAuthToken(token: String) {
        vaultManager.storeToken(providerId, "OAUTH", token)
    }

    /**
     * Store API key as fallback.
     */
    fun storeApiKey(key: String) {
        vaultManager.storeApiKey("claude-api", key)
    }

    /**
     * Clear all auth.
     */
    fun clearAuth() {
        vaultManager.clearProvider(providerId)
        vaultManager.deleteApiKey("claude-api")
    }
}
