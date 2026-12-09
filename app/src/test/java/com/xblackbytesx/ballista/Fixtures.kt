package com.xblackbytesx.ballista

import android.content.ComponentName
import android.os.Process
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.AppKey
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.ProfileKind

/** Made-up apps for tests and screenshots. Needs Robolectric (ComponentName, UserHandle). */
object Fixtures {
    fun app(
        label: String,
        pkg: String = "org.example." + label.lowercase().replace(Regex("[^a-z]"), ""),
        hidden: Boolean = false,
        profile: ProfileKind = ProfileKind.MAIN,
        renamed: String? = null,
    ): AppEntry {
        val serial = if (profile == ProfileKind.PRIVATE) 11L else 0L
        val key = AppKey(pkg, "$pkg.Main", serial)
        return AppEntry(
            key = key,
            label = renamed ?: label,
            originalLabel = label,
            component = ComponentName(pkg, "$pkg.Main"),
            user = Process.myUserHandle(),
            profile = profile,
            version = 0,
            hidden = hidden,
        )
    }

    val labels = listOf(
        "Aegis", "Alarm", "Antennapod", "Auxio", "Bitwarden", "Calculator", "Calendar", "Camera",
        "Clock", "Contacts", "DAVx5", "Element", "Etar", "F-Droid", "Files", "Firefox", "Fossify Gallery",
        "Gadgetbridge", "Home Assistant", "Jellyfin", "K-9 Mail", "Keep", "Maps", "Messages", "Molly",
        "Mull", "Nextcloud", "NewPipe", "Notes", "Obtainium", "Organic Maps", "Phone", "Photos",
        "Podcasts", "Recorder", "Settings", "Signal", "Simple Keyboard", "Tasks", "Termux", "Tusky",
        "Vanadium", "Weather", "Wikipedia", "Ölkarte", "2FAS",
    )

    fun catalog(
        privateLocked: Boolean = true,
        privateHiddenWhenLocked: Boolean = false,
        hidden: Set<String> = emptySet(),
    ): AppCatalog {
        val apps = labels.map { app(it, hidden = it in hidden) }
            .sortedWith(compareBy(java.text.Collator.getInstance().apply { strength = java.text.Collator.SECONDARY }) { it.label })
        val privateApps = if (privateLocked) emptyList() else listOf(app("WhatsApp", profile = ProfileKind.PRIVATE))
        return AppCatalog(
            apps = apps,
            privateApps = privateApps,
            privateSpace = Profile(Process.myUserHandle(), 11, ProfileKind.PRIVATE, privateLocked, privateHiddenWhenLocked),
            workProfile = null,
            loaded = true,
        )
    }
}
