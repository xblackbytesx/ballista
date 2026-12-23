package com.xblackbytesx.ballista.settings

import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The JSON used for settings and for exported themes alike. */
val BallistaJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    coerceInputValues = true
}

private object SettingsSerializer : Serializer<Settings> {
    override val defaultValue = Settings().migrated()

    override suspend fun readFrom(input: InputStream): Settings =
        try {
            BallistaJson.decodeFromString(Settings.serializer(), input.readBytes().decodeToString()).migrated()
        } catch (e: SerializationException) {
            throw CorruptionException("settings.json does not parse", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("settings.json does not parse", e)
        }

    override suspend fun writeTo(t: Settings, output: OutputStream) {
        output.write(BallistaJson.encodeToString(Settings.serializer(), t).encodeToByteArray())
    }
}

/**
 * Settings on disk (`files/settings.json`) through DataStore, plus a hot
 * [StateFlow] for the UI. The first value is read synchronously once at
 * process start so the home screen never draws a default look first
 * (decision 6): a few KB of JSON, well under a frame.
 */
class SettingsStore(context: Context, scope: CoroutineScope) {
    private val store: DataStore<Settings> = DataStoreFactory.create(
        serializer = SettingsSerializer,
        // A file that no longer parses is replaced, never a crash at Home.
        corruptionHandler = ReplaceFileCorruptionHandler { Settings().migrated() },
        // Its own scope: reads, writes and the fsync after them stay off the main thread.
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        produceFile = { File(context.filesDir, "settings.json") },
    )

    private val initial: Settings = runBlocking { store.data.first() }

    val settings: StateFlow<Settings> = store.data.stateIn(scope, SharingStarted.Eagerly, initial)

    val current: Settings get() = settings.value

    suspend fun update(transform: (Settings) -> Settings) {
        store.updateData(transform)
    }
}
