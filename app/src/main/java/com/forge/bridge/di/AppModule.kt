package com.forge.bridge.di

import android.content.Context
import androidx.room.Room
import com.forge.bridge.data.local.BridgeDatabase
import com.forge.bridge.data.local.ProviderDao
import com.forge.bridge.data.local.TokenDao
import com.forge.bridge.data.local.VaultManager
import com.forge.bridge.data.remote.providers.ProviderRegistry
import com.forge.bridge.data.remote.providers.anthropic.AnthropicAdapter
import com.forge.bridge.data.remote.providers.chatgpt.ChatGptProxyAdapter
import com.forge.bridge.data.remote.providers.claude.ClaudeProxyAdapter
import com.forge.bridge.data.remote.providers.openai.OpenAiAdapter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BridgeDatabase {
        return Room.databaseBuilder(
            context,
            BridgeDatabase::class.java,
            "forge_bridge.db"
        ).build()
    }

    @Provides
    fun provideProviderDao(db: BridgeDatabase): ProviderDao = db.providerDao()

    @Provides
    fun provideTokenDao(db: BridgeDatabase): TokenDao = db.tokenDao()

    @Provides
    @Singleton
    fun provideProviderRegistry(
        openAi: OpenAiAdapter,
        anthropic: AnthropicAdapter,
        chatGpt: ChatGptProxyAdapter,
        claude: ClaudeProxyAdapter
    ): ProviderRegistry = ProviderRegistry(openAi, anthropic, chatGpt, claude)
}
