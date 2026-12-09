package com.xblackbytesx.ballista.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xblackbytesx.ballista.ballista

/**
 * Notification access (decision 27): keeps [NoticeStore] in step with the
 * shade. Only what an app badge would show counts: no ongoing or
 * foreground-service notifications (media, navigation, downloads), no
 * group summaries, and nothing on a channel whose dot the owner switched
 * off. Kept in memory only; nothing is written or sent anywhere.
 */
class NoticeListener : NotificationListenerService() {
    private val byKey = LinkedHashMap<String, Pair<String, Notice>>()

    override fun onListenerConnected() {
        val store = applicationContext.ballista.notices
        store.listener = this
        byKey.clear()
        try {
            activeNotifications?.forEach { add(it) }
        } catch (_: RuntimeException) {
            // Access was taken away between the bind and this call.
        }
        publish()
    }

    override fun onListenerDisconnected() {
        val store = applicationContext.ballista.notices
        if (store.listener === this) store.listener = null
        byKey.clear()
        publish()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        byKey.remove(sbn.key)
        add(sbn, rankingMap)
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        if (byKey.remove(sbn.key) != null) publish()
    }

    internal fun dismiss(key: String) {
        try {
            cancelNotification(key)
        } catch (_: RuntimeException) {
        }
    }

    private fun add(sbn: StatusBarNotification, ranking: RankingMap? = currentRanking) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        val flags = n.flags
        if (flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY) != 0) return
        val r = Ranking()
        if (ranking != null && ranking.getRanking(sbn.key, r) && !r.canShowBadge()) return
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val secret = n.visibility == Notification.VISIBILITY_SECRET
        val text = if (secret) "" else (
            extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: n.tickerText
            )?.toString().orEmpty().lineSequence().firstOrNull().orEmpty().trim()
        val notice = Notice(
            key = sbn.key,
            title = if (secret) "" else title,
            text = text,
            postTime = sbn.postTime,
            clearable = sbn.isClearable,
            intent = n.contentIntent,
            autoCancel = flags and Notification.FLAG_AUTO_CANCEL != 0,
        )
        byKey[sbn.key] = noticeKey(sbn.packageName, sbn.user) to notice
    }

    private fun publish() {
        val grouped = byKey.values.groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> AppNotices(list.sortedByDescending { it.postTime }) }
        applicationContext.ballista.notices.publish(grouped)
    }
}
