package com.xblackbytesx.ballista.ui.home

import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.notifications.of
import android.graphics.Rect
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.HomeItem
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.ui.common.FolderRow
import androidx.compose.runtime.key
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.settings.ClockStyle
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.common.AppRow
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Upcoming events under the clock (decision 13), one line each, with their calendar's color. */
@Composable
fun AgendaList(events: List<AgendaEvent>, now: Long, hand: Hand, onEvent: (AgendaEvent) -> Unit) {
    if (events.isEmpty()) return
    val style = LocalStyle.current
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val is24 = DateFormat.is24HourFormat(context)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val todayLabel = stringResource(R.string.agenda_today)
    val tomorrowLabel = stringResource(R.string.agenda_tomorrow)
    val nowLabel = stringResource(R.string.agenda_now)
    val locale = LocalConfiguration.current.locales[0]
    val timeFmt = remember(is24, locale) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", locale) }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth(),
        horizontalAlignment = if (hand == Hand.LEFT) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (e in events) {
            val begin = Instant.ofEpochMilli(e.begin).atZone(zone)
            val day: LocalDate = begin.toLocalDate()
            val dayText = when (day) {
                today -> null
                today.plusDays(1) -> tomorrowLabel
                else -> dayFmt.format(begin)
            }
            val whenText = when {
                e.allDay -> dayText ?: todayLabel
                e.begin <= now -> nowLabel
                else -> listOfNotNull(dayText, timeFmt.format(begin)).joinToString(" ")
            }
            val quiet = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(quiet, null) { onEvent(e) },
            ) {
                val dot = Color(e.color).copy(alpha = 1f)
                Canvas(Modifier.size(7.dp)) { drawCircle(dot) }
                Spacer(Modifier.width(10.dp))
                Text(whenText, style = style.small, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Text(e.title, style = style.small.copy(color = style.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The home screen's apps and folders, top to bottom. */
@Composable
fun HomeItemsList(
    items: List<HomeItem>,
    hand: Hand,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry, Rect?) -> Unit,
    onFolderOpen: (HomeItem.Group, Rect?) -> Unit,
    onFolderMenu: (HomeItem.Group, Rect?) -> Unit,
    haptic: (Haptic) -> Unit,
    modifier: Modifier = Modifier,
    /** Notifications by app; empty without access or with dots and previews off. */
    notices: Map<String, AppNotices> = emptyMap(),
    dots: Boolean = true,
    previews: Boolean = true,
    onOpenNotice: (Notice) -> Unit = {},
    onDismissNotice: (Notice) -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        for (item in items) key(item.id) {
            when (item) {
                is HomeItem.App -> {
                    val n = notices.of(item.app)
                    AppRow(
                        app = item.app,
                        hand = hand,
                        onClick = { onLaunch(item.app, it) },
                        onLongClick = { onMenu(item.app, it) },
                        notices = n?.takeIf { dots || previews },
                        preview = previews,
                        onOpenNotice = onOpenNotice,
                        onDismissNotice = onDismissNotice,
                        haptic = haptic,
                        showDot = dots,
                    )
                }
                is HomeItem.Group -> FolderRow(
                    group = item,
                    hand = hand,
                    onTap = { r -> item.cover?.let { onLaunch(it, r) } },
                    onOpen = { onFolderOpen(item, it) },
                    onLongClick = { onFolderMenu(item, it) },
                    haptic = haptic,
                    notices = notices.of(item)?.takeIf { dots || previews },
                    preview = previews,
                    onOpenNotice = onOpenNotice,
                    showDot = dots,
                )
            }
        }
        if (items.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.home_no_favorites),
                style = LocalStyle.current.small,
                textAlign = if (hand == Hand.LEFT) TextAlign.End else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

