package com.forge.bridge.data.remote.providers.chatgpt

import com.google.gson.annotations.SerializedName

/**
 * ChatGPT internal API models based on reverse engineering research.
 * Sources: acheong08/ChatGPT [^187^], 0xdevalias gist [^176^], Medium reverse engineering [^180^]
 *
 * Internal endpoints:
 * - POST https://chat.openai.com/backend-api/conversation (send message)
 * - GET  https://chat.openai.com/backend-api/models (list models)
 * - GET  https://chat.openai.com/api/auth/session (get JWT access token from session)
 * - POST https://chat.openai.com/backend-api/moderations (content moderation)
 */

// Request to /backend-api/conversation
data class ChatGptConversationRequest(
    val action: String = "next", // "next" for follow-up, "variant" for first message
    val messages: List<ChatGptMessage>? = null,
    val conversation_id: String? = null,
    val parent_message_id: String? = null,
    val model: String = "auto", // auto, gpt-4o, gpt-4, etc.
    val timezone_offset_min: Int = -480,
    val suggestions: List<String> = emptyList(),
    val history_and_training_disabled: Boolean = false,
    val conversation_mode: ConversationMode? = null,
    val force_use_search: Boolean = false,
    val supports_buffering: Boolean = true
)

data class ChatGptMessage(
    val id: String,
    val author: Author,
    val content: Content,
    val metadata: Map<String, Any> = emptyMap()
)

data class Author(
    val role: String // "user" or "assistant"
)

data class Content(
    val content_type: String = "text", // text, image, etc.
    val parts: List<String>
)

data class ConversationMode(
    val kind: String = "primary_assistant"
)

// SSE response from /backend-api/conversation
// Each line: data: {json}
data class ChatGptStreamEvent(
    val message: ChatGptStreamMessage? = null,
    val conversation_id: String? = null,
    val error: String? = null,
    val finish_reason: String? = null
)

data class ChatGptStreamMessage(
    val id: String? = null,
    val role: String? = null,
    val content: ChatGptStreamContent? = null,
    val end_turn: Boolean? = null,
    val metadata: Map<String, Any>? = null
)

data class ChatGptStreamContent(
    val content_type: String? = null,
    val parts: List<String>? = null
)

// Session response from /api/auth/session
data class ChatGptSession(
    val user: ChatGptUser? = null,
    val expires: String? = null,
    val accessToken: String? = null,
    val authProvider: String? = null
)

data class ChatGptUser(
    val id: String? = null,
    val name: String? = null,
    val email: String? = null,
    val image: String? = null,
    val picture: String? = null,
    val groups: List<String>? = null
)

// Models response from /backend-api/models
data class ChatGptModelsResponse(
    val models: List<ChatGptModel>? = null
)

data class ChatGptModel(
    val slug: String? = null,
    val max_tokens: Int? = null,
    val title: String? = null,
    val description: String? = null,
    val tags: List<String>? = null
)
