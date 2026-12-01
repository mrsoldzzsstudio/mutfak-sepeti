package com.mutfaksepeti.core.data.repository

import com.mutfaksepeti.core.data.local.ReceiptDao
import com.mutfaksepeti.core.data.local.ReceiptEntity
import com.mutfaksepeti.core.data.local.ReceiptLineEntity
import com.mutfaksepeti.core.data.local.ReceiptWithLines
import com.mutfaksepeti.core.data.remote.AnonymizedPriceItem
import com.mutfaksepeti.core.data.remote.ReceiptContributionRemoteDataSource
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.ReceiptRepository
import com.mutfaksepeti.core.model.ReceiptSaveOutcome
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.SavedReceipt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-first [ReceiptRepository] with optional anonymized price contribution to Supabase.
 *
 * Raw receipt photos and PDFs are NEVER persisted or uploaded. Every confirmed receipt is saved
 * locally in Room for personal spend & "Benim Enflasyonum" tracking; when the user opts in and
 * Supabase is configured, only matched `(canonicalId, label, packQty, priceKurus)` rows are sent.
 */
class OfflineFirstReceiptRepository(
    private val receiptDao: ReceiptDao,
    private val remote: ReceiptContributionRemoteDataSource?,
    private val priceRepository: PriceRepository,
) : ReceiptRepository {

    override fun observeReceipts(): Flow<List<SavedReceipt>> =
        receiptDao.observeAllWithLines().map { list -> list.map(ReceiptWithLines::toModel) }

    override suspend fun saveReceipt(
        receipt: SavedReceipt,
        contributeToCommunity: Boolean,
    ): Result<ReceiptSaveOutcome> {
        val now = System.currentTimeMillis()
        val initialStatus = if (contributeToCommunity && remote != null && receipt.chain != null) {
            ReceiptSyncStatus.PENDING_SYNC
        } else {
            ReceiptSyncStatus.LOCAL_ONLY
        }

        val entity = ReceiptEntity(
            id = receipt.id,
            chainId = receipt.chain?.id,
            districtId = receipt.districtId,
            purchasedDate = receipt.purchasedDate,
            totalKurus = receipt.total.value,
            inputType = receipt.inputType.name,
            syncStatus = initialStatus.name,
            contributedCount = 0,
            createdAtMillis = now,
        )
        val lineEntities = receipt.lines.map { line ->
            ReceiptLineEntity(
                receiptId = receipt.id,
                label = line.label,
                canonicalId = line.canonicalId,
                packQty = line.packQty,
                priceKurus = line.price.value,
                lineTotalKurus = line.lineTotal.value,
            )
        }
        receiptDao.insertReceiptWithLines(entity, lineEntities)

        val chain = receipt.chain
        val contributable = receipt.lines.mapNotNull { line ->
            val cid = line.canonicalId ?: return@mapNotNull null
            if (line.packQty <= 0L || line.price.value <= 0L) return@mapNotNull null
            AnonymizedPriceItem(
                canonicalId = cid,
                labelTr = line.label,
                packQty = line.packQty,
                priceKurus = line.price.value,
            )
        }

        if (!contributeToCommunity || remote == null || chain == null || contributable.isEmpty()) {
            return Result.success(
                ReceiptSaveOutcome(
                    savedLinesCount = receipt.lines.size,
                    contributedCount = 0,
                    syncStatus = ReceiptSyncStatus.LOCAL_ONLY,
                ),
            )
        }

        return try {
            val response = remote.submitPrices(
                chainId = chain.id,
                districtId = receipt.districtId,
                observedOn = receipt.purchasedDate,
                items = contributable,
            )
            val contributed = response.acceptedCount + response.pendingCount
            receiptDao.updateSyncStatus(receipt.id, ReceiptSyncStatus.SYNCED.name, contributed)
            if (response.acceptedCount > 0) {
                priceRepository.refresh(receipt.districtId, force = true)
            }
            Result.success(
                ReceiptSaveOutcome(
                    savedLinesCount = receipt.lines.size,
                    contributedCount = contributed,
                    syncStatus = ReceiptSyncStatus.SYNCED,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Local save already succeeded; keep PENDING_SYNC so the user never loses their receipt.
            receiptDao.updateSyncStatus(receipt.id, ReceiptSyncStatus.PENDING_SYNC.name, 0)
            Result.success(
                ReceiptSaveOutcome(
                    savedLinesCount = receipt.lines.size,
                    contributedCount = 0,
                    syncStatus = ReceiptSyncStatus.PENDING_SYNC,
                ),
            )
        }
    }

    override suspend fun deleteReceipt(receiptId: String) {
        receiptDao.deleteReceipt(receiptId)
    }
}
