package com.forge.bridge.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val securePrefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "forge_bridge_vault",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun storeApiKey(providerId: String, key: String) {
        securePrefs.edit().putString("key_$providerId", key).apply()
    }

    fun getApiKey(providerId: String): String? {
        return securePrefs.getString("key_$providerId", null)
    }

    fun deleteApiKey(providerId: String) {
        securePrefs.edit().remove("key_$providerId").apply()
    }

    fun storeToken(providerId: String, tokenType: String, value: String) {
        securePrefs.edit().putString("token_${providerId}_$tokenType", value).apply()
    }

    fun getToken(providerId: String, tokenType: String): String? {
        return securePrefs.getString("token_${providerId}_$tokenType", null)
    }

    fun deleteToken(providerId: String, tokenType: String) {
        securePrefs.edit().remove("token_${providerId}_$tokenType").apply()
    }

    fun clearProvider(providerId: String) {
        securePrefs.all.keys
            .filter { it.startsWith("key_$providerId") || it.startsWith("token_${providerId}_") }
            .forEach { securePrefs.edit().remove(it).apply() }
    }
}
