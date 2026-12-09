package com.xblackbytesx.ballista.calendar

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.util.Log
import androidx.compose.runtime.Immutable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@Immutable
data class AgendaEvent(
    val eventId: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    /** ARGB of the event or its calendar. */
    val color: Int,
    val calendarId: Long,
)

@Immutable
data class CalendarSource(val id: Long, val name: String, val account: String, val color: Int)

/**
 * Upcoming events from the phone's calendar provider (decision 13): every
 * sync adapter feeds it (DAVx5, Etar, Fossify, a Google account if there is
 * one), so this needs no account of its own and no network.
 */
class Agenda(private val context: Context) {
    private val resolver: ContentResolver = context.contentResolver

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * Events from now until the end of the [days]-th day, at most [max],
     * re-emitted whenever the provider changes (an observer, not a poll) and
     * on [refresh] (the minute ticker, so finished events drop off).
     */
    fun events(days: Int, max: Int, hiddenCalendars: Set<Long>, refresh: Flow<Unit>): Flow<List<AgendaEvent>> = callbackFlow {
        fun push() {
            trySend(query(days, max, hiddenCalendars))
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = push()
        }
        if (hasPermission()) {
            resolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        }
        push()
        val ticks = launch { refresh.collect { push() } }
        awaitClose {
            ticks.cancel()
            resolver.unregisterContentObserver(observer)
        }
    }.conflate().flowOn(Dispatchers.IO)

    fun query(days: Int, max: Int, hiddenCalendars: Set<Long>): List<AgendaEvent> {
        if (!hasPermission()) return emptyList()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val end = LocalDate.now(zone).plusDays(days.coerceIn(1, 14).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        // All-day events are stored at UTC midnight; widen the window so today's still count.
        val begin = now - Duration.ofDays(1).toMillis()
        val uri = Instances.CONTENT_URI.buildUpon()
            .appendPath(begin.toString())
            .appendPath(end.toString())
            .build()
        val projection = arrayOf(
            Instances.EVENT_ID,
            Instances.TITLE,
            Instances.BEGIN,
            Instances.END,
            Instances.ALL_DAY,
            Instances.DISPLAY_COLOR,
            Instances.CALENDAR_ID,
        )
        val selection = "${Instances.VISIBLE} = 1 AND ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED}"
        val out = ArrayList<AgendaEvent>()
        try {
            resolver.query(uri, projection, selection, null, "${Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(4) == 1
                    var b = c.getLong(2)
                    var e = c.getLong(3)
                    if (allDay) {
                        // UTC midnight to local midnight of the same date.
                        b = utcDayToLocal(b, zone)
                        e = utcDayToLocal(e, zone)
                    }
                    if (e <= now) continue
                    val cal = c.getLong(6)
                    if (cal in hiddenCalendars) continue
                    out += AgendaEvent(
                        eventId = c.getLong(0),
                        title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "(no title)",
                        begin = b,
                        end = e,
                        allDay = allDay,
                        color = c.getInt(5),
                        calendarId = cal,
                    )
                }
            }
        } catch (e: RuntimeException) {
            // A misbehaving sync adapter's provider must not take Home down.
            Log.w("Ballista.Agenda", "calendar query failed", e)
        }
        // All-day first within a day, then by start.
        return out.sortedWith(compareBy({ dayOf(it.begin, zone) }, { !it.allDay }, { it.begin })).take(max.coerceIn(1, 10))
    }

    fun calendars(): List<CalendarSource> {
        if (!hasPermission()) return emptyList()
        val out = ArrayList<CalendarSource>()
        try {
            resolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                ),
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    out += CalendarSource(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getInt(3))
                }
            }
        } catch (e: RuntimeException) {
            Log.w("Ballista.Agenda", "calendar list failed", e)
        }
        return out
    }

    private fun utcDayToLocal(millis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    private fun dayOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
