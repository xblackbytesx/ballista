package com.xblackbytesx.ballista.apps

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable

/**
 * One launchable activity in one profile. The id is stable across restarts
 * and reinstalls: package, class and the profile's serial number (decision 5).
 */
@Immutable
data class AppKey(val pkg: String, val cls: String, val userSerial: Long) {
    /** Built once: every row, lookup and icon request asks for it. */
    val id: String = "$pkg/$cls#$userSerial"
}

/** Which kind of profile an app lives in. */
enum class ProfileKind { MAIN, WORK, PRIVATE, OTHER }

@Immutable
data class AppEntry(
    val key: AppKey,
    /** The label the owner sees (renamed, or the app's own). */
    val label: String,
    /** The app's own label, for search and for "Reset name". */
    val originalLabel: String,
    val component: ComponentName,
    val user: UserHandle,
    val profile: ProfileKind,
    /** Bumped when the package updates, so icon caches refresh. */
    val version: Long,
    val hidden: Boolean,
) {
    val id: String get() = key.id
}

/** A profile Ballista shows: its apps and whether it is locked (quiet mode). */
@Immutable
data class Profile(
    val user: UserHandle,
    val serial: Long,
    val kind: ProfileKind,
    val locked: Boolean,
    /** Private Space with "Hide when locked" on: no entry point while locked. */
    val hiddenWhenLocked: Boolean,
)

/** What the repository publishes: every app of every profile, sorted. */
@Immutable
data class AppCatalog(
    /** Main-profile and work apps, sorted by label, hidden ones included. */
    val apps: List<AppEntry>,
    /** Apps inside Private Space (empty while locked). */
    val privateApps: List<AppEntry>,
    val privateSpace: Profile?,
    val loaded: Boolean,
) {
    private val byId: Map<String, AppEntry> by lazy { (apps + privateApps).associateBy { it.id } }

    fun find(id: String): AppEntry? = byId[id]

    /** What the list shows: everything that is not hidden. */
    val visible: List<AppEntry> by lazy { apps.filterNot { it.hidden } }

    companion object {
        val EMPTY = AppCatalog(emptyList(), emptyList(), null, loaded = false)
    }
}
