package com.xblackbytesx.ballista.settings

import kotlinx.serialization.Serializable

/**
 * All settings as one file (decision 35), for moving between builds (debug
 * and release have different app ids, so separate data) or phones:
 * `{"ballistaSettings": 1, "app": "0.1.0", "settings": {...}}`.
 *
 * Apps are stored by their keys (`package/class#profile`), which are the
 * same in every Ballista build on one phone. On another phone the main
 * profile's apps match too; Private Space and work apps may not, and are
 * then skipped like any app that is not installed.
 */
object SettingsCodec {
    const val VERSION = 1
    const val MIME = "application/json"

    /** A settings file is a few KB; this bounds a wrong pick, not a real file. */
    const val MAX_BYTES = 2 * 1024 * 1024

    @Serializable
    private data class SettingsFile(
        val ballistaSettings: Int,
        /** The version that wrote it, for the restore summary. */
        val app: String? = null,
        val settings: Settings,
    )

    /** What a file holds, shown before anything is replaced. */
    data class Restore(val settings: Settings, val fromVersion: String?) {
        val homeItems get() = settings.favorites.size
        val folders get() = settings.folders.size
        val hidden get() = settings.hidden.size
        val themes get() = settings.customThemes.size
    }

    fun encode(settings: Settings, appVersion: String): String =
        BallistaJson.encodeToString(SettingsFile.serializer(), SettingsFile(VERSION, appVersion, settings))

    /**
     * The settings in [text], brought to this version's defaults and ranges,
     * or an [ImportException] saying why not.
     */
    fun decode(text: String): Result<Restore> = try {
        val file = BallistaJson.decodeFromString(SettingsFile.serializer(), text)
        if (file.ballistaSettings > VERSION) {
            Result.failure(ImportException(ImportProblem.NEWER))
        } else {
            // Already set up: the first-start favorites must not be added on top.
            Result.success(Restore(file.settings.migrated().sanitized().copy(seeded = true), file.app))
        }
    } catch (_: IllegalArgumentException) {
        // SerializationException is one too.
        Result.failure(ImportException(ImportProblem.UNREADABLE))
    }

    fun fileName(date: java.time.LocalDate): String = "ballista-settings-$date.json"
}

/**
 * What a file from outside may hold: numbers in range, every id once (lists
 * use them as keys, and a second one would crash the page), every folder on
 * the home screen, and a search address that is one.
 */
internal fun Settings.sanitized(): Settings {
    val uniqueFolders = folders.distinctBy { it.id }.map { f ->
        val apps = f.apps.distinct()
        f.copy(apps = apps, cover = f.cover?.takeIf { it in apps })
    }
    val builtIn = BuiltInThemes.all.map { it.id }.toSet()
    return copy(
        look = look.sanitized(),
        customThemes = customThemes.filterNot { it.id in builtIn }.distinctBy { it.id }
            .map { it.copy(look = it.look.sanitized(), builtIn = false) },
        folders = uniqueFolders,
        favorites = (favorites + uniqueFolders.map { it.homeId }).distinct(),
        search = if (SearchSettings.isWebUrl(search.webUrl)) search else search.copy(webUrl = SearchSettings.DEFAULT_WEB_URL),
    )
}
