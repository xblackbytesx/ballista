package com.xblackbytesx.ballista

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.Shortcut
import com.xblackbytesx.ballista.apps.Suggestion
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.calendar.CalendarSource
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconPackInfo
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.GestureAction
import com.xblackbytesx.ballista.settings.IconShape
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.SettingsCodec
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.ui.LauncherCallbacks
import com.xblackbytesx.ballista.ui.common.IconSource
import com.xblackbytesx.ballista.ui.settings.SettingsHost

/** Plain discs with the app's first letter, in the look's colors. */
object FakeIcons : IconSource {
    private val palette = listOf(0xFF5C9DFF, 0xFF4CC38A, 0xFFF2A65A, 0xFFE5636B, 0xFFB085F5, 0xFF46C2D6, 0xFFE8C547)
    private val cache = HashMap<String, ImageBitmap>()

    override fun cached(app: AppEntry, spec: IconSpec): ImageBitmap = cache.getOrPut("${app.id}|${spec.hashCode()}") {
        val size = spec.sizePx.coerceAtLeast(8)
        val bmp = createBitmap(size, size)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        // Monochrome (the default look, decision 36): the letter as a glyph in the
        // theme's colors, on a plate or bare, as the real loader draws it.
        p.color = if (spec.themed) spec.themedBg else palette[Math.floorMod(app.label.hashCode(), palette.size)].toInt()
        if (!spec.themed || spec.plate) c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        p.color = if (spec.themed) spec.themedFg else android.graphics.Color.WHITE
        p.textSize = size * 0.5f
        p.textAlign = android.graphics.Paint.Align.CENTER
        c.drawText(app.label.take(1), size / 2f, size * 0.68f, p)
        bmp.asImageBitmap().also { check(it.asAndroidBitmap().width == size) }
    }

    override suspend fun load(app: AppEntry, spec: IconSpec) = cached(app, spec)
}

/** Answers every request with nothing; tests override what they look at. */
open class NoCallbacks : LauncherCallbacks {
    override fun launch(app: AppEntry, bounds: Rect?) = true
    override suspend fun shortcuts(app: AppEntry) = emptyList<Shortcut>()
    override suspend fun shortcutIcon(shortcut: Shortcut, sizePx: Int): ImageBitmap? = null
    override fun launchShortcut(shortcut: Shortcut, bounds: Rect?) = true
    override fun appInfo(app: AppEntry, bounds: Rect?) = Unit
    override fun uninstall(app: AppEntry) = Unit
    override fun setFavorite(app: AppEntry, favorite: Boolean) = Unit
    override fun setHidden(app: AppEntry, hidden: Boolean) = Unit
    override fun setHomePosition(bias: Float) = Unit
    override fun rename(app: AppEntry, label: String?) = Unit
    override fun togglePrivateSpace(profile: Profile) = Unit
    override fun privateSpaceSettings() = Unit
    override fun webSearch(query: String) = true
    override fun openAlarms() = Unit
    override fun openCalendar() = Unit
    override fun openEvent(event: AgendaEvent) = Unit
    override fun gesture(action: GestureAction) = Unit
    override fun wallpaper() = Unit
    override fun settings() = Unit
    override fun haptic(event: Haptic) = Unit
    override fun toggleFolderMember(app: AppEntry, folderId: String) = Unit
    override fun editFolders(folderId: String?) = Unit
    override fun openNotice(notice: Notice) = true
    override fun dismissNotice(notice: Notice) = Unit
}

/** Settings that go nowhere; tests override what they look at. */
open class FakeHost : SettingsHost {
    override fun update(transform: (Settings) -> Settings) = Unit
    override fun haptic(event: Haptic) = Unit
    override fun isDefaultHome() = false
    override fun requestDefaultHome() = Unit
    override suspend fun iconPacks() = listOf(IconPackInfo("org.example.pack", "Arcticons"))
    override suspend fun calendars() = emptyList<CalendarSource>()
    override fun hasCalendarPermission() = false
    override fun requestCalendarPermission(onResult: (Boolean) -> Unit) = Unit
    override fun exportTheme(theme: Theme) = Unit
    override fun importTheme() = Unit
    override fun exportSettings() = Unit
    override fun importSettings() = Unit
    override var restore: SettingsCodec.Restore? = null
    override fun confirmRestore() = Unit
    override fun cancelRestore() = Unit
    override fun openUrl(url: String) = Unit
    override suspend fun suggestFolder(kind: Suggestion, name: String) =
        Folder("s", name)
    override fun hasNotificationAccess() = false
    override fun requestNotificationAccess() = Unit
    override fun showWallpaper(show: Boolean) = Unit
    override val versionName = "0.1.0"
}


/** The settings lists' icon spec. */
val TEST_SPEC = IconSpec(96, null, IconShape.SYSTEM, themed = false, themedFg = 0, themedBg = 0)
