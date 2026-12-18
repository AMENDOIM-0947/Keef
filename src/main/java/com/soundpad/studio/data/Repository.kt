package com.soundpad.studio.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.store by preferencesDataStore(name = "soundpad_studio")

/** Persistência local: pads, cortes, fades, volumes, perfis de EQ, fonte e tema (DataStore + JSON). */
class Repository(private val ctx: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val kPads = stringPreferencesKey("pads")
    private val kProfiles = stringPreferencesKey("eq_profiles")
    private val kSettings = stringPreferencesKey("settings")

    data class Snapshot(val pads: List<PadConfig>, val customProfiles: List<EqProfile>, val settings: AppSettings)

    suspend fun load(): Snapshot {
        val p: Preferences = ctx.store.data.first()
        return Snapshot(
            pads = runCatching { json.decodeFromString<List<PadConfig>>(p[kPads] ?: "[]") }.getOrDefault(emptyList()),
            customProfiles = runCatching { json.decodeFromString<List<EqProfile>>(p[kProfiles] ?: "[]") }.getOrDefault(emptyList()),
            settings = runCatching { json.decodeFromString<AppSettings>(p[kSettings] ?: "{}") }.getOrDefault(AppSettings())
        )
    }

    suspend fun save(pads: List<PadConfig>, customProfiles: List<EqProfile>, settings: AppSettings) {
        ctx.store.edit {
            it[kPads] = json.encodeToString(pads)
            it[kProfiles] = json.encodeToString(customProfiles)
            it[kSettings] = json.encodeToString(settings)
        }
    }
}
