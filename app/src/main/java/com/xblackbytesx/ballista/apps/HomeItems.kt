package com.xblackbytesx.ballista.apps

import androidx.compose.runtime.Immutable
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.FolderLabel
import com.xblackbytesx.ballista.settings.Settings

/** One row of the home screen: an app, or a folder with its cover. */
@Immutable
sealed interface HomeItem {
    val id: String

    data class App(val app: AppEntry) : HomeItem {
        override val id get() = app.id
    }

    data class Group(
        val folder: Folder,
        /** The cover, when it is set and installed (and not in a locked Private Space). */
        val cover: AppEntry?,
        /** Members that are on the phone right now, in the folder's order. */
        val apps: List<AppEntry>,
    ) : HomeItem {
        override val id get() = folder.homeId

        /** What the row says: the folder's name, or the cover's when the owner chose that. */
        val label: String get() = if (folder.label == FolderLabel.COVER && cover != null) cover.label else folder.name
    }
}

object HomeItems {
    /**
     * The home screen in order. Apps that are gone are skipped; a folder
     * always shows, even when none of its apps are here right now. Hidden
     * apps never show on home, in a folder or not.
     */
    fun resolve(settings: Settings, catalog: AppCatalog): List<HomeItem> {
        val folders = settings.folders.associateBy { it.homeId }
        return settings.favorites.mapNotNull { id ->
            val folder = folders[id]
            if (folder != null) {
                val apps = folder.apps.mapNotNull(catalog::find).filterNot { it.hidden }
                HomeItem.Group(folder, folder.cover?.let(catalog::find)?.takeUnless { it.hidden }, apps)
            } else {
                catalog.find(id)?.takeUnless { it.hidden }?.let { HomeItem.App(it) }
            }
        }
    }

    /** Settings after adding [folder] at the end of the home screen. */
    fun addFolder(s: Settings, folder: Folder): Settings =
        s.copy(folders = s.folders + folder, favorites = s.favorites + folder.homeId)

    fun deleteFolder(s: Settings, id: String): Settings =
        s.copy(folders = s.folders.filterNot { it.id == id }, favorites = s.favorites - (Folder.FOLDER_PREFIX + id))

    fun updateFolder(s: Settings, id: String, transform: (Folder) -> Folder): Settings =
        s.copy(folders = s.folders.map { if (it.id == id) transform(it).normalized() else it })

    /** Adds [appId] to the folder, or takes it out; a removed cover is cleared. */
    fun toggleMember(s: Settings, folderId: String, appId: String): Settings = updateFolder(s, folderId) { f ->
        if (appId in f.apps) f.copy(apps = f.apps - appId) else f.copy(apps = f.apps + appId)
    }

    /** A cover is always a member; with no members there is no cover. */
    private fun Folder.normalized(): Folder = if (cover != null && cover !in apps) copy(cover = null) else this
}
