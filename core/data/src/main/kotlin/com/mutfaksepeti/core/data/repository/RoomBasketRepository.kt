package com.mutfaksepeti.core.data.repository

import com.mutfaksepeti.core.data.local.BasketDao
import com.mutfaksepeti.core.data.local.BasketItemEntity
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.model.BasketItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [BasketRepository].
 * Always persisted on-device so the user's fixed basket works offline and survives restarts.
 */
@Singleton
class RoomBasketRepository @Inject constructor(
    private val basketDao: BasketDao,
) : BasketRepository {

    override fun observeBasket(): Flow<List<BasketItem>> =
        basketDao.observeAll().map { entities -> entities.map(BasketItemEntity::toModel) }

    override suspend fun add(canonicalId: String, qty: Long) {
        val nextSort = basketDao.maxSortOrder() + 1
        basketDao.insertIfAbsent(
            BasketItemEntity(
                canonicalId = canonicalId,
                qty = qty.coerceAtLeast(1L),
                sortOrder = nextSort,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun updateQty(canonicalId: String, qty: Long) {
        basketDao.updateQty(
            canonicalId = canonicalId,
            qty = qty.coerceAtLeast(1L),
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    override suspend fun remove(canonicalId: String) {
        basketDao.delete(canonicalId)
    }

    override suspend fun replaceAll(items: List<BasketItem>) {
        val now = System.currentTimeMillis()
        val entities = items.mapIndexed { index, item ->
            BasketItemEntity(
                canonicalId = item.canonicalId,
                qty = item.qty.coerceAtLeast(1L),
                sortOrder = index,
                updatedAtMillis = now,
            )
        }
        basketDao.replaceAll(entities)
    }
}
