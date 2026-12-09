package com.xblackbytesx.ballista

import android.content.Intent
import androidx.core.net.toUri
import android.provider.MediaStore
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.ProfileKind
import kotlinx.coroutines.flow.first

/**
 * The very first start puts the phone's dialer, messages, browser and
 * camera on the home screen, so Home is never an empty page (decision 9).
 * Resolved through the system's defaults, never by package name.
 */
object Seeding {
    suspend fun seedOnce(app: BallistaApp) {
        if (app.settings.current.seeded) return
        val catalog: AppCatalog = app.apps.catalog.first { it.loaded }
        val pm = app.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
            Intent(Intent.ACTION_VIEW, "https://example.org".toUri()),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val packages = intents.mapNotNull { pm.resolveActivity(it, 0)?.activityInfo?.packageName }
        val favorites = packages.mapNotNull { pkg ->
            catalog.apps.firstOrNull { it.component.packageName == pkg && it.profile == ProfileKind.MAIN }?.id
        }.distinct()
        app.settings.update { s -> s.copy(favorites = s.favorites.ifEmpty { favorites }, seeded = true) }
    }
}
