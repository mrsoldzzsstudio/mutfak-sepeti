package com.mutfaksepeti.core.data.repository

import com.mutfaksepeti.core.data.local.ResolvedPriceDao
import com.mutfaksepeti.core.data.local.ResolvedPriceEntity
import com.mutfaksepeti.core.data.remote.PriceRemoteDataSource
import com.mutfaksepeti.core.data.remote.RemoteResolvedPriceDto
import com.mutfaksepeti.core.data.seed.SeedLocations
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.LocationRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import com.mutfaksepeti.core.model.ResolvedPrice
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class SeedLocationRepository @Inject constructor() : LocationRepository {
    private val citiesById = SeedLocations.cities.associateBy { it.id }
    private val districtsById = SeedLocations.districts.associateBy { it.id }
    private val districtsByCity = SeedLocations.districts.groupBy { it.cityId }

    override fun cities(): List<City> = SeedLocations.cities

    override fun districtsForCity(cityId: String): List<District> = districtsByCity[cityId].orEmpty()

    override fun district(districtId: String): District? = districtsById[districtId]

    override fun toUserLocation(districtId: String): UserLocation? {
        val d = districtsById[districtId] ?: return null
        val c = citiesById[d.cityId] ?: return null
        return UserLocation(
            districtId = d.id,
            cityId = c.id,
            label = "${d.name}, ${c.name}",
            isPilot = c.isPilot,
        )
    }
}

/**
 * Offline-first price repository backed by Room ([ResolvedPriceDao]) + Supabase RPC ([PriceRemoteDataSource]).
 *
 * Reads always come from Room so the app is instant and works offline. On subscription (or manual refresh),
 * stale districts trigger a single-flight background fetch of all resolved prices for that district, which
 * simultaneously populates both basket prices and Aktüel promos.
 */
class OfflineFirstPriceRepository(
    private val dao: ResolvedPriceDao,
    private val remote: PriceRemoteDataSource,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = System::currentTimeMillis,
    private val staleAfterMillis: Long = DEFAULT_STALE_MILLIS,
) : PriceRepository {

    private val syncState = MutableStateFlow(SyncState.IDLE)
    private val refreshMutex = Mutex()

    override fun observeSyncState(): Flow<SyncState> = syncState

    override fun observeResolvedPrices(districtId: String, canonicalIds: Set<String>): Flow<List<ResolvedPrice>> {
        val base = if (canonicalIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            dao.observeForDistrict(districtId, canonicalIds.toList()).map { rows ->
                rows.mapNotNull(ResolvedPriceEntity::toResolvedPrice)
            }
        }
        return base.onStart {
            scope.launch { refresh(districtId, force = false) }
        }
    }

    override suspend fun refresh(districtId: String, force: Boolean): Result<Int> = refreshMutex.withLock {
        val now = clock()
        if (!force) {
            val last = dao.lastFetchedAt(districtId)
            if (last != null && now - last < staleAfterMillis) {
                return@withLock Result.success(0)
            }
        }
        syncState.value = SyncState.SYNCING
        try {
            val remoteRows = remote.fetchResolvedPrices(districtId = districtId, canonicalIds = null)
            val fetchedAt = clock()
            val entities = remoteRows.map { it.toEntity(districtId, fetchedAt) }
            dao.replaceDistrictPrices(districtId, entities)
            syncState.value = SyncState.IDLE
            Result.success(entities.size)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ioe: IOException) {
            syncState.value = SyncState.OFFLINE
            Result.failure(ioe)
        } catch (t: Throwable) {
            // Ktor / OkHttp wrap unresolved hosts & socket timeouts in various exceptions; classify network failures cleanly.
            val msg = t.message.orEmpty().lowercase()
            val isNetwork = t.cause is IOException ||
                "unable to resolve host" in msg ||
                "timeout" in msg ||
                "connect" in msg ||
                "network" in msg
            syncState.value = if (isNetwork) SyncState.OFFLINE else SyncState.ERROR
            Result.failure(t)
        }
    }

    private fun RemoteResolvedPriceDto.toEntity(districtId: String, fetchedAtMillis: Long) = ResolvedPriceEntity(
        districtId = districtId,
        canonicalId = canonicalId,
        chainId = chainId,
        label = labelTr,
        packQty = packQty,
        priceKurus = priceKurus,
        regularPriceKurus = regularPriceKurus,
        badge = badge,
        confidence = confidence,
        ageDays = ageDays,
        isPromo = isPromo,
        promoValidTo = promoValidTo,
        fetchedAtMillis = fetchedAtMillis,
    )

    companion object {
        const val DEFAULT_STALE_MILLIS = 30L * 60L * 1000L // 30 minutes
    }
}

/**
 * Offline-first Aktüel repository reading active promo rows cached in Room by [OfflineFirstPriceRepository].
 */
class OfflineFirstAktuelRepository(
    private val dao: ResolvedPriceDao,
    private val priceRepository: OfflineFirstPriceRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val todayProvider: () -> LocalDate = { LocalDate.now(ZoneId.of("Europe/Istanbul")) },
) : AktuelRepository {

    override fun observeDeals(districtId: String): Flow<List<AktuelDeal>> =
        dao.observePromosForDistrict(districtId)
            .map { rows ->
                val today = todayProvider().toString()
                rows.mapNotNull(ResolvedPriceEntity::toAktuelDeal)
                    .filter { it.validUntil >= today }
            }
            .onStart {
                scope.launch { priceRepository.refresh(districtId, force = false) }
            }

    override suspend fun refresh(districtId: String, force: Boolean): Result<Int> =
        priceRepository.refresh(districtId, force = force)
}
