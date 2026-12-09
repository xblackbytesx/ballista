package com.xblackbytesx.ballista.notifications

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.HomeItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One notification as Ballista shows it (decision 27). Lives in memory only. */
@Immutable
data class Notice(
    /** The system's key, for opening and dismissing it. */
    val key: String,
    val title: String,
    /** Empty when the app marked it secret or it has no text. */
    val text: String,
    val postTime: Long,
    val clearable: Boolean,
    /** Opens what the notification is about; null in tests. */
    val intent: PendingIntent? = null,
    val autoCancel: Boolean = false,
) {
    /** The one-line preview: "Anna: Are we still on?" or just the title. */
    val preview: String get() = if (text.isEmpty()) title else if (title.isEmpty()) text else "$title: $text"
}

/** What one app has: its notifications, newest first. */
@Immutable
data class AppNotices(val items: List<Notice>) {
    val newest: Notice? get() = items.firstOrNull()
    val count: Int get() = items.size
}

/** The key notifications are grouped by: package and profile. */
fun noticeKey(pkg: String, user: UserHandle): String = pkg + "#" + user.hashCode()

val AppEntry.noticeKey: String get() = noticeKey(component.packageName, user)

/** Notifications of an app, or null. */
fun Map<String, AppNotices>.of(app: AppEntry): AppNotices? = this[app.noticeKey]

/** A folder's notifications: every member's, newest first. */
fun Map<String, AppNotices>.of(group: HomeItem.Group): AppNotices? {
    val members = (listOfNotNull(group.cover) + group.apps).distinctBy { it.noticeKey }
    val all = members.flatMap { this.of(it)?.items.orEmpty() }
    return if (all.isEmpty()) null else AppNotices(all.sortedByDescending { it.postTime })
}

/**
 * The live set of notifications, filled by [NoticeListener] while Ballista
 * has notification access. Empty without access.
 */
class NoticeStore(private val context: Context) {
    private val _notices = MutableStateFlow<Map<String, AppNotices>>(emptyMap())
    val notices: StateFlow<Map<String, AppNotices>> = _notices.asStateFlow()

    /** Set by the listener while it is connected. */
    internal var listener: NoticeListener? = null

    internal fun publish(map: Map<String, AppNotices>) {
        _notices.value = map
    }

    val component: ComponentName get() = ComponentName(context, NoticeListener::class.java)

    fun hasAccess(): Boolean = try {
        context.getSystemService(android.app.NotificationManager::class.java).isNotificationListenerAccessGranted(component)
    } catch (_: RuntimeException) {
        false
    }

    /** Takes a notification away, as a swipe in the shade would. */
    fun dismiss(notice: Notice) {
        if (notice.clearable) listener?.dismiss(notice.key)
    }

    /** After opening, an auto-cancel notification goes, like a tap in the shade. */
    fun opened(notice: Notice) {
        if (notice.autoCancel && notice.clearable) listener?.dismiss(notice.key)
    }
}
