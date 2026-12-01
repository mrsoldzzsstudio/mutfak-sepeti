package com.mutfaksepeti.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        BasketItemEntity::class,
        ResolvedPriceEntity::class,
        ReceiptEntity::class,
        ReceiptLineEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MutfakSepetiDatabase : RoomDatabase() {
    abstract fun basketDao(): BasketDao
    abstract fun resolvedPriceDao(): ResolvedPriceDao
    abstract fun receiptDao(): ReceiptDao

    companion object {
        const val DB_NAME = "mutfak_sepeti.db"
    }
}
