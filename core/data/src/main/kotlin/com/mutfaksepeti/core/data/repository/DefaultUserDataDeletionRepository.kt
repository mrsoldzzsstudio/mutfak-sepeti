package com.mutfaksepeti.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.mutfaksepeti.core.data.local.MutfakSepetiDatabase
import com.mutfaksepeti.core.domain.repository.UserDataDeletionRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mandatory KVKK & Google Play in-app data deletion ("Tüm verilerimi sil").
 *
 * Wipes all local Room tables (basket, cached prices, receipt history) and all DataStore preferences,
 * and invokes Supabase's `delete_my_user_data()` RPC when live credentials are configured.
 */
class DefaultUserDataDeletionRepository(
    private val database: MutfakSepetiDatabase,
    private val dataStore: DataStore<Preferences>,
    private val supabaseClient: SupabaseClient?,
) : UserDataDeletionRepository {

    override suspend fun deleteAllUserData(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // 1. Best-effort remote user-data purge when Supabase is configured.
            if (supabaseClient != null) {
                runCatching {
                    supabaseClient.postgrest.rpc("delete_my_user_data")
                }
            }
            // 2. Wipe all local Room tables (basket, resolved prices, receipts, receipt lines).
            database.clearAllTables()
            // 3. Wipe all local DataStore preferences (onboarding, location, privacy, debug override).
            dataStore.edit { it.clear() }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
