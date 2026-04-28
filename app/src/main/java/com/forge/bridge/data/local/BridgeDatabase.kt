package com.forge.bridge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.forge.bridge.data.local.entities.ProviderEntity
import com.forge.bridge.data.local.entities.TokenEntity

@Database(
    entities = [ProviderEntity::class, TokenEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BridgeDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun tokenDao(): TokenDao
}
