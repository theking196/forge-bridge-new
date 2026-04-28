package com.forge.bridge.data.remote.providers

import com.forge.bridge.data.remote.providers.anthropic.AnthropicAdapter
import com.forge.bridge.data.remote.providers.chatgpt.ChatGptProxyAdapter
import com.forge.bridge.data.remote.providers.claude.ClaudeProxyAdapter
import com.forge.bridge.data.remote.providers.openai.OpenAiAdapter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRegistry @Inject constructor(
    private val openAiAdapter: OpenAiAdapter,
    private val anthropicAdapter: AnthropicAdapter,
    private val chatGptProxyAdapter: ChatGptProxyAdapter,
    private val claudeProxyAdapter: ClaudeProxyAdapter
) {
    private val adapters = mutableMapOf<String, ProviderAdapter>()

    init {
        register(openAiAdapter)
        register(anthropicAdapter)
        register(chatGptProxyAdapter)
        register(claudeProxyAdapter)
    }

    fun register(adapter: ProviderAdapter) {
        adapters[adapter.providerId] = adapter
    }

    fun get(id: String): ProviderAdapter? = adapters[id]

    fun getAll(): List<ProviderAdapter> = adapters.values.toList()

    fun getAvailable(): List<ProviderAdapter> = adapters.values.filter {
    runCatching { kotlinx.coroutines.runBlocking { it.isAuthenticated() } }.getOrDefault(false)
}
}
