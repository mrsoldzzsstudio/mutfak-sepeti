package com.mutfaksepeti.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BasketDao {
    @Query("SELECT * FROM basket_item ORDER BY sortOrder ASC, canonicalId ASC")
    fun observeAll(): Flow<List<BasketItemEntity>>

    @Query("SELECT COUNT(*) FROM basket_item")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM basket_item")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: BasketItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<BasketItemEntity>)

    @Query("UPDATE basket_item SET qty = :qty, updatedAtMillis = :updatedAtMillis WHERE canonicalId = :canonicalId")
    suspend fun updateQty(canonicalId: String, qty: Long, updatedAtMillis: Long)

    @Query("DELETE FROM basket_item WHERE canonicalId = :canonicalId")
    suspend fun delete(canonicalId: String)

    @Query("DELETE FROM basket_item")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<BasketItemEntity>) {
        clear()
        if (items.isNotEmpty()) upsertAll(items)
    }
}

@Dao
interface ResolvedPriceDao {
    @Query(
        "SELECT * FROM resolved_price WHERE districtId = :districtId AND canonicalId IN (:canonicalIds)",
    )
    fun observeForDistrict(districtId: String, canonicalIds: List<String>): Flow<List<ResolvedPriceEntity>>

    @Query("SELECT * FROM resolved_price WHERE districtId = :districtId")
    fun observeAllForDistrict(districtId: String): Flow<List<ResolvedPriceEntity>>

    @Query("SELECT * FROM resolved_price WHERE districtId = :districtId AND isPromo = 1")
    fun observePromosForDistrict(districtId: String): Flow<List<ResolvedPriceEntity>>

    @Query("SELECT MAX(fetchedAtMillis) FROM resolved_price WHERE districtId = :districtId")
    suspend fun lastFetchedAt(districtId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<ResolvedPriceEntity>)

    @Query("DELETE FROM resolved_price WHERE districtId = :districtId")
    suspend fun deleteForDistrict(districtId: String)

    @Transaction
    suspend fun replaceDistrictPrices(districtId: String, rows: List<ResolvedPriceEntity>) {
        deleteForDistrict(districtId)
        if (rows.isNotEmpty()) insertAll(rows)
    }
}

@Dao
interface ReceiptDao {
    @Transaction
    @Query("SELECT * FROM receipt ORDER BY purchasedDate DESC, createdAtMillis DESC")
    fun observeAllWithLines(): Flow<List<ReceiptWithLines>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(lines: List<ReceiptLineEntity>)

    @Transaction
    suspend fun insertReceiptWithLines(receipt: ReceiptEntity, lines: List<ReceiptLineEntity>) {
        insertReceipt(receipt)
        if (lines.isNotEmpty()) insertLines(lines)
    }

    @Query("UPDATE receipt SET syncStatus = :status, contributedCount = :contributedCount WHERE id = :receiptId")
    suspend fun updateSyncStatus(receiptId: String, status: String, contributedCount: Int)

    @Query("DELETE FROM receipt WHERE id = :receiptId")
    suspend fun deleteReceipt(receiptId: String)
}
