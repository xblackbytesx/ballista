package com.xblackbytesx.ballista.apps

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import androidx.core.net.toUri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings as AndroidSettings
import android.util.Log
import android.view.View
import androidx.compose.runtime.Immutable

/** An app shortcut (long-press menu), as Ballista shows it. */
@Immutable
data class Shortcut(val id: String, val label: String, val info: ShortcutInfo)

/**
 * Everything that leaves Ballista for another app or the system. Every call
 * is guarded: a vanished app or a missing handler is a no-op, never a crash
 * on the home screen.
 */
class AppActions(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /** Opens an app growing out of [bounds] (screen pixels), the way the system animates it. */
    fun launch(app: AppEntry, bounds: Rect?, view: View?): Boolean = try {
        launcherApps.startMainActivity(app.component, app.user, bounds, options(bounds, view))
        true
    } catch (e: RuntimeException) {
        // ActivityNotFound, SecurityException (suspended or locked profile).
        Log.w(TAG, "launch ${app.id} failed", e)
        false
    }

    fun shortcuts(app: AppEntry): List<Shortcut> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        return try {
            val q = LauncherApps.ShortcutQuery()
                .setPackage(app.component.packageName)
                .setActivity(app.component)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            launcherApps.getShortcuts(q, app.user).orEmpty()
                .filter { it.isEnabled }
                .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
                .take(MAX_SHORTCUTS)
                .map { Shortcut(it.id, (it.shortLabel ?: it.longLabel ?: it.id).toString(), it) }
        } catch (e: RuntimeException) {
            Log.w(TAG, "shortcuts for ${app.id} failed", e)
            emptyList()
        }
    }

    fun launchShortcut(shortcut: Shortcut, bounds: Rect?, view: View?): Boolean = try {
        launcherApps.startShortcut(shortcut.info, bounds, options(bounds, view))
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "shortcut ${shortcut.id} failed", e)
        false
    }

    fun shortcutIcon(shortcut: Shortcut, density: Int) = try {
        launcherApps.getShortcutIconDrawable(shortcut.info, density)
    } catch (_: RuntimeException) {
        null
    }

    fun openAppInfo(app: AppEntry, bounds: Rect?) = guard {
        launcherApps.startAppDetailsActivity(app.component, app.user, bounds, null)
    }

    fun uninstall(app: AppEntry) = guard {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun webSearch(template: String, query: String) = guard {
        val url = template.replace("%s", Uri.encode(query))
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Sends a notification's content intent, as a tap in the shade does (decision 27). */
    fun openNotice(intent: android.app.PendingIntent, bounds: android.graphics.Rect?) = guard {
        val opts = (if (bounds != null) ActivityOptions.makeClipRevealAnimation(null, bounds.left, bounds.top, bounds.width(), bounds.height()) else ActivityOptions.makeBasic())
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS)
        intent.send(context, 0, null, null, null, null, opts.toBundle())
    }

    fun openAlarms() = guard {
        context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The calendar app at today, or at [millis]. */
    fun openCalendar(millis: Long = System.currentTimeMillis()) = guard {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(millis.toString()).build()
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openEvent(eventId: Long, begin: Long, end: Long) = guard {
        val uri = android.content.ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun openWallpaperPicker() = guard {
        context.startActivity(
            Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun openSettings() = guard {
        context.startActivity(
            Intent(context, com.xblackbytesx.ballista.SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Settings at the folders page, or at one folder's page. */
    fun openFolderSettings(folderId: String?) = guard {
        context.startActivity(
            Intent(context, com.xblackbytesx.ballista.SettingsActivity::class.java)
                .putExtra(com.xblackbytesx.ballista.SettingsActivity.EXTRA_FOLDERS, true)
                .putExtra(com.xblackbytesx.ballista.SettingsActivity.EXTRA_FOLDER_ID, folderId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    fun openPrivateSpaceSettings() = guard {
        val sender = launcherApps.privateSpaceSettingsIntent ?: return@guard
        val opts = ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS)
        context.startIntentSender(sender, null, 0, 0, 0, opts.toBundle())
    }

    /** The system's Home app chooser, for "Set as default". */
    fun homeRoleIntent(): Intent? {
        val rm = context.getSystemService(RoleManager::class.java) ?: return null
        if (!rm.isRoleAvailable(RoleManager.ROLE_HOME)) return null
        return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }

    fun isDefaultHome(): Boolean =
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true

    fun openHomeSettings() = guard {
        context.startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Pulls the notification shade down. There is no public API for this;
     * `StatusBarManager.expandNotificationsPanel` is the hidden method every
     * launcher uses (decision 11). If a future release blocks it, the
     * gesture does nothing rather than crash.
     */
    fun expandNotifications(): Boolean = try {
        val sbm = context.getSystemService("statusbar")
        sbm.javaClass.getMethod("expandNotificationsPanel").invoke(sbm)
        true
    } catch (e: ReflectiveOperationException) {
        Log.w(TAG, "expandNotificationsPanel unavailable", e)
        false
    } catch (e: RuntimeException) {
        Log.w(TAG, "expandNotificationsPanel failed", e)
        false
    }

    private fun options(bounds: Rect?, view: View?): Bundle? {
        if (bounds == null || view == null) return null
        val loc = IntArray(2).also { view.getLocationOnScreen(it) }
        return ActivityOptions.makeClipRevealAnimation(
            view,
            bounds.left - loc[0],
            bounds.top - loc[1],
            bounds.width(),
            bounds.height(),
        ).toBundle()
    }

    private inline fun guard(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "no handler", e)
        false
    } catch (e: RuntimeException) {
        Log.w(TAG, "action failed", e)
        false
    }

    private companion object {
        const val TAG = "Ballista.Actions"
        const val MAX_SHORTCUTS = 5
    }
}
