package com.xblackbytesx.ballista.ui

import com.xblackbytesx.ballista.notifications.Notice
import android.graphics.Rect
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.Shortcut
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.GestureAction

/**
 * What the launcher screen can ask for. The activity implements it with the
 * real system; screenshot tests pass a no-op one.
 */
@Stable
interface LauncherCallbacks {
    fun launch(app: AppEntry, bounds: Rect?): Boolean
    suspend fun shortcuts(app: AppEntry): List<Shortcut>
    suspend fun shortcutIcon(shortcut: Shortcut, sizePx: Int): ImageBitmap?
    fun launchShortcut(shortcut: Shortcut, bounds: Rect?): Boolean
    fun appInfo(app: AppEntry, bounds: Rect?)
    fun uninstall(app: AppEntry)
    fun setFavorite(app: AppEntry, favorite: Boolean)
    fun setHidden(app: AppEntry, hidden: Boolean)
    fun rename(app: AppEntry, label: String?)
    fun togglePrivateSpace(profile: Profile)
    fun privateSpaceSettings()
    /** False when nothing on the phone opens the search address. */
    fun webSearch(query: String): Boolean
    fun openAlarms()
    fun openCalendar()
    fun openEvent(event: AgendaEvent)
    /** A gesture on the home screen that is not handled by the screen itself. */
    fun gesture(action: GestureAction)
    fun wallpaper()
    fun settings()
    fun haptic(event: Haptic)
    /** Adds the app to the folder, or takes it out. */
    fun toggleFolderMember(app: AppEntry, folderId: String)
    /** Settings at the folders page, or at one folder. */
    fun editFolders(folderId: String?)
    /** Opens a notification; false when it could not be (it went away, or has nothing to open). */
    fun openNotice(notice: Notice): Boolean
    fun dismissNotice(notice: Notice)
    /** Saves where the home block sits, 0 = top, 1 = bottom (decision 38). */
    fun setHomePosition(bias: Float)
}
