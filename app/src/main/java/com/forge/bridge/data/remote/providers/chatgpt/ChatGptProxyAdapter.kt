package com.forge.bridge.data.remote.providers.chatgpt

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
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ChatGPT Proxy Adapter - uses reverse-engineered internal API.
 *
 * This adapter uses the session token captured via WebView login to call
 * ChatGPT's internal backend API endpoints. Based on research from:
 * - acheong08/ChatGPT [^187^]
 * - 0xdevalias reverse engineering gist [^176^]
 * - Medium reverse engineering article [^180^]
 *
 * ⚠️ WARNING: This uses unofficial endpoints. OpenAI can break or block
 * this at any time. Use at your own risk.
 */
@Singleton
class ChatGptProxyAdapter @Inject constructor(
    private val vaultManager: VaultManager
) : ProviderAdapter {

    override val providerId = "chatgpt-proxy"
    override val providerName = "ChatGPT (Proxy)"
    override val availableModels = listOf("auto", "gpt-4o", "gpt-4", "o3-mini")
    override val features = listOf("chat", "streaming", "file_upload", "browsing", "memory")

    private val baseUrl = "https://chat.openai.com"

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) { level = LogLevel.NONE }
        defaultRequest {
            header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            header(HttpHeaders.Accept, "text/event-stream")
            header(HttpHeaders.Referrer, "$baseUrl/")
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return getAccessToken() != null
    }

    override suspend fun testConnection(): Boolean {
        val token = getAccessToken() ?: return false
        return try {
            val response = client.get("$baseUrl/backend-api/models") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Get JWT access token from session.
     * The session endpoint returns a JWT that is valid for ~30 days [^180^].
     */
    private suspend fun getAccessToken(): String? {
        // First try cached token
        vaultManager.getToken(providerId, "ACCESS_TOKEN")?.let { return it }

        // Try to get from session token
        val sessionToken = vaultManager.getToken(providerId, "SESSION")
            ?: return null

        return try {
            val response = client.get("$baseUrl/api/auth/session") {
                header(HttpHeaders.Cookie, "__Secure-next-auth.session-token=$sessionToken")
            }
            if (response.status == HttpStatusCode.OK) {
                val session = response.body<ChatGptSession>()
                session.accessToken?.also {
                    vaultManager.storeToken(providerId, "ACCESS_TOKEN", it)
                }
            } else null
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun generate(request: GenerateRequest): Flow<Chunk> = flow {
        val accessToken = getAccessToken()
            ?: throw IllegalStateException("ChatGPT session expired. Re-authenticate via WebView.")

        val sessionToken = vaultManager.getToken(providerId, "SESSION")
            ?: throw IllegalStateException("No session token found")

        val conversationId = vaultManager.getToken(providerId, "CONVERSATION_ID")
        val parentMessageId = vaultManager.getToken(providerId, "PARENT_MESSAGE_ID")
            ?: UUID.randomUUID().toString()

        val messageId = UUID.randomUUID().toString()

        val body = ChatGptConversationRequest(
            action = if (conversationId == null) "variant" else "next",
            messages = listOf(
                ChatGptMessage(
                    id = messageId,
                    author = Author(role = "user"),
                    content = Content(
                        content_type = "text",
                        parts = listOf(request.messages.lastOrNull()?.content ?: "")
                    )
                )
            ),
            conversation_id = conversationId,
            parent_message_id = parentMessageId,
            model = request.model.takeIf { it != "auto" } ?: "auto",
            history_and_training_disabled = false
        )

        val response = client.preparePost("$baseUrl/backend-api/conversation") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            header(HttpHeaders.ContentType, ContentType.Application.Json)
            header(HttpHeaders.Cookie, "__Secure-next-auth.session-token=$sessionToken")
            setBody(body)
        }

        var fullText = ""
        var currentConversationId = conversationId
        var currentMessageId: String? = null

        response.execute { httpResponse ->
            val channel = httpResponse.bodyAsChannel()
            while (!channel.isClosedForRead) {
                val line = channel.readUTF8Line() ?: continue
                if (!line.startsWith("data: ")) continue
                val data = line.removePrefix("data: ").trim()
                if (data == "[DONE]") break

                try {
                    val parsed = Json.decodeFromString<ChatGptStreamEvent>(data)

                    // Track conversation state
                    parsed.conversation_id?.let {
                        currentConversationId = it
                        vaultManager.storeToken(providerId, "CONVERSATION_ID", it)
                    }
                    parsed.message?.id?.let { currentMessageId = it }

                    // Extract text content
                    val part = parsed.message?.content?.parts?.firstOrNull()
                    if (!part.isNullOrBlank() && part != fullText) {
                        val newText = part.removePrefix(fullText)
                        fullText = part
                        emit(Chunk(
                            type = "content",
                            chunk = newText,
                            provider = providerName,
                            model = request.model
                        ))
                    }

                    // Check for finish
                    if (parsed.message?.end_turn == true || parsed.finish_reason != null) {
                        currentMessageId?.let {
                            vaultManager.storeToken(providerId, "PARENT_MESSAGE_ID", it)
                        }
                        emit(Chunk(
                            type = "finish",
                            provider = providerName,
                            model = request.model,
                            finishReason = parsed.finish_reason ?: "stop"
                        ))
                    }
                } catch (_: Exception) {
                    // Skip malformed lines
                }
            }
        }
    }

    /**
     * Start a new conversation. Clears stored conversation state.
     */
    fun resetConversation() {
        vaultManager.deleteToken(providerId, "CONVERSATION_ID")
        vaultManager.deleteToken(providerId, "PARENT_MESSAGE_ID")
    }
}
