package com.mutfaksepeti.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        BasketItemEntity::class,
        ResolvedPriceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MutfakSepetiDatabase : RoomDatabase() {
    abstract fun basketDao(): BasketDao
    abstract fun resolvedPriceDao(): ResolvedPriceDao

    companion object {
        const val DB_NAME = "mutfak_sepeti.db"
    }
}
