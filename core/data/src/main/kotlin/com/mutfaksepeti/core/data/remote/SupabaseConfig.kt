package com.mutfaksepeti.core.data.remote

/**
 * Runtime Supabase coordinates supplied from `local.properties` / env via `BuildConfig`.
 * When either field is blank, the app runs in demo mode using bundled fictional prices.
 */
data class SupabaseConfig(
    val url: String,
    val anonKey: String,
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && anonKey.isNotBlank()
}
