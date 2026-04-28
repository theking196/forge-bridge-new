package com.forge.bridge.data.remote.providers.claude

import com.google.gson.annotations.SerializedName

/**
 * Claude Proxy Adapter models based on research.
 *
 * Key findings from reverse engineering [^38^] [^197^] [^199^]:
 * - Claude Code CLI uses OAuth tokens (sk-ant-oat01-*) for subscription auth
 * - These tokens DON'T work with the Anthropic Messages API directly
 * - The workaround: remove ANTHROPIC_API_KEY env var to force OAuth fallback
 * - Anthropic blocked third-party harnesses from subscription access on April 4, 2026 [^197^]
 * - CLIProxyAPI and claude_max use the CLI as a subprocess proxy [^199^]
 *
 * This adapter implements the "claude_max" pattern for Android:
 * 1. Capture OAuth token via WebView login to claude.ai
 * 2. Use the token with Claude Code's internal endpoints
 * 3. Fall back to API key if subscription auth fails
 */

// Session from claude.ai login
data class ClaudeSession(
    val sessionKey: String? = null,
    val organizationId: String? = null,
    val userId: String? = null
)

// Internal API request format (similar to Anthropic but with OAuth)
data class ClaudeProxyRequest(
    val model: String,
    val messages: List<ClaudeProxyMessage>,
    @SerializedName("max_tokens") val maxTokens: Int = 4096,
    val stream: Boolean = true,
    val system: String? = null,
    val temperature: Double? = 0.7,
    @SerializedName("thinking") val thinkingConfig: ThinkingConfig? = null
)

data class ClaudeProxyMessage(
    val role: String,
    val content: String
)

data class ThinkingConfig(
    val type: String = "enabled",
    @SerializedName("budget_tokens") val budgetTokens: Int = 8000
)

// Response format
data class ClaudeProxyResponse(
    val id: String? = null,
    val type: String? = null,
    val role: String? = null,
    val content: List<ClaudeContentBlock>? = null,
    val model: String? = null,
    @SerializedName("stop_reason") val stopReason: String? = null,
    val usage: ClaudeProxyUsage? = null
)

data class ClaudeContentBlock(
    val type: String? = null,
    val text: String? = null,
    val thinking: String? = null
)

data class ClaudeProxyUsage(
    @SerializedName("input_tokens") val inputTokens: Int? = null,
    @SerializedName("output_tokens") val outputTokens: Int? = null
)

// SSE stream event
data class ClaudeStreamEvent(
    val type: String? = null,
    val delta: ClaudeDelta? = null,
    val content_block: ClaudeContentBlock? = null,
    val usage: ClaudeProxyUsage? = null
)

data class ClaudeDelta(
    val type: String? = null,
    val text: String? = null,
    val thinking: String? = null,
    @SerializedName("stop_reason") val stopReason: String? = null
)
