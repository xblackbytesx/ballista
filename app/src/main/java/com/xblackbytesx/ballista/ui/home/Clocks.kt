package com.xblackbytesx.ballista.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.settings.ClockStyle
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The clock and date (decision 21). Taps open alarms and the calendar.
 * Every style takes its size, weight and colors from the look, so themes
 * restyle all of them.
 */
@Composable
fun Clock(now: Long, hand: Hand, onClockClick: () -> Unit, onDateClick: () -> Unit) {
    val style = LocalStyle.current
    val look = style.look
    if (look.clock == ClockStyle.HIDDEN && !look.showDate) return
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24 = DateFormat.is24HourFormat(context)
    val zone = ZoneId.systemDefault()
    val t = remember(now) { Instant.ofEpochMilli(now).atZone(zone) }
    val time = remember(now, is24, locale) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm", locale).format(t) }
    val date = remember(now, locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(t)
    }
    val align = if (hand == Hand.LEFT) Alignment.End else Alignment.Start
    val textAlign = if (hand == Hand.LEFT) TextAlign.End else TextAlign.Start
    val quiet = remember { MutableInteractionSource() }
    val tap = Modifier.clickable(quiet, null, onClick = onClockClick)
    val clockPx = with(LocalDensity.current) { style.clock.fontSize.toPx() }
    // The style's weight maps to line thickness for the drawn clocks.
    val thickness = 0.05f + 0.12f * ((look.clockWeight - 100) / 800f).coerceIn(0f, 1f)

    Column(horizontalAlignment = align, modifier = Modifier.fillMaxWidth()) {
        when (look.clock) {
            ClockStyle.LARGE -> Text(time, style = style.clock, textAlign = textAlign, modifier = tap)
            ClockStyle.STACKED -> {
                val (h, m) = time.split(':').let { it[0] to it.getOrElse(1) { "" } }
                Column(horizontalAlignment = align, modifier = tap) {
                    Text(h.padStart(2, '0'), style = style.clock, lineHeight = style.clock.fontSize * 0.92f)
                    Text(m, style = style.clock, lineHeight = style.clock.fontSize * 0.92f)
                }
            }
            ClockStyle.SMALL -> Text(time, style = style.clock.copy(fontSize = style.clock.fontSize * 0.5f), modifier = tap)
            ClockStyle.DUO -> {
                val (h, m) = time.split(':').let { it[0] to it.getOrElse(1) { "" } }
                val bold = FontWeight((look.clockWeight + 400).coerceAtMost(900))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = style.clockAccent, fontWeight = bold, shadow = style.clockHalo ?: style.clock.shadow)) { append(h) }
                        withStyle(SpanStyle(color = style.textDim)) { append(":") }
                        append(m)
                    },
                    style = style.clock,
                    modifier = tap,
                )
            }
            ClockStyle.OUTLINE -> Text(
                time,
                style = style.clock.copy(drawStyle = Stroke(width = clockPx * thickness * 0.35f), shadow = null),
                modifier = tap,
            )
            ClockStyle.SEGMENT -> SegmentClock(time, style.text, style.clockAccent, clockPx, thickness, tap)
            ClockStyle.ANALOG -> AnalogClock(t.hour, t.minute, style.text, style.clockAccent, clockPx, thickness, tap)
            ClockStyle.WORDS -> {
                if (locale.language == "en") {
                    val (h, m) = TimeWords.of(t.hour, t.minute)
                    val s = style.clock.copy(fontSize = style.clock.fontSize * 0.62f, lineHeight = style.clock.fontSize * 0.68f)
                    Column(horizontalAlignment = align, modifier = tap) {
                        Text(h, style = s)
                        Text(m, style = s.copy(color = style.clockAccent, shadow = style.clockHalo ?: s.shadow))
                    }
                } else {
                    // Spelled-out time is English only for now; other languages get digits.
                    Text(time, style = style.clock, textAlign = textAlign, modifier = tap)
                }
            }
            ClockStyle.HIDDEN -> Unit
        }
        if (look.showDate) {
            Text(
                date,
                style = style.small.copy(color = style.text),
                textAlign = textAlign,
                modifier = Modifier
                    .padding(top = if (look.clock == ClockStyle.ANALOG || look.clock == ClockStyle.SEGMENT) 10.dp else 2.dp)
                    .clickable(quiet, null, onClick = onDateClick),
            )
        }
    }
}

/** Seven-segment digits, unlit segments faintly visible like a real display. */
@Composable
private fun SegmentClock(time: String, on: Color, accent: Color, clockPx: Float, thickness: Float, modifier: Modifier) {
    val density = LocalDensity.current
    val h = clockPx * 0.95f
    val w = h * 0.52f
    val gap = h * 0.16f
    val colon = h * 0.22f
    val digits = time.filter { it.isDigit() }
    val totalPx = digits.length * w + (digits.length - 1) * gap + colon
    val size = with(density) { Size(totalPx, h).let { androidx.compose.ui.unit.DpSize(it.width.toDp(), it.height.toDp()) } }
    Canvas(modifier.size(size)) {
        val t = h * thickness.coerceIn(0.07f, 0.16f)
        var x = 0f
        val hoursLen = time.substringBefore(':').length
        digits.forEachIndexed { i, c ->
            if (i == hoursLen) {
                // The colon, in the accent.
                val cx = x - gap / 2 + colon / 2
                drawCircle(accent, t * 0.55f, Offset(cx, h * 0.32f))
                drawCircle(accent, t * 0.55f, Offset(cx, h * 0.68f))
                x += colon
            }
            drawDigit(c - '0', x, 0f, w, h, t, on)
            x += w + gap
        }
    }
}

private val SEGMENTS = arrayOf(
    "abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abfgcd",
)

private fun DrawScope.drawDigit(d: Int, x: Float, y: Float, w: Float, h: Float, t: Float, color: Color) {
    val lit = SEGMENTS.getOrElse(d) { "" }
    val r = CornerRadius(t / 2, t / 2)
    val inset = t * 0.6f
    val half = h / 2
    fun seg(name: Char, left: Float, top: Float, sw: Float, sh: Float) {
        drawRoundRect(
            color = if (name in lit) color else color.copy(alpha = 0.07f),
            topLeft = Offset(left, top),
            size = Size(sw, sh),
            cornerRadius = r,
        )
    }
    val hl = w - 2 * inset
    val vl = half - inset * 1.5f
    seg('a', x + inset, y, hl, t)
    seg('g', x + inset, y + half - t / 2, hl, t)
    seg('d', x + inset, y + h - t, hl, t)
    seg('f', x, y + inset, t, vl)
    seg('b', x + w - t, y + inset, t, vl)
    seg('e', x, y + half + inset * 0.5f, t, vl)
    seg('c', x + w - t, y + half + inset * 0.5f, t, vl)
}

/** A plain dial: twelve ticks, two hands, the minute hand in the accent. */
@Composable
private fun AnalogClock(hour: Int, minute: Int, ink: Color, accent: Color, clockPx: Float, thickness: Float, modifier: Modifier) {
    val diameter: Dp = with(LocalDensity.current) { (clockPx * 1.8f).toDp() }
    Canvas(modifier.size(diameter)) {
        val radius = size.minDimension / 2
        val c = center
        val stroke = radius * thickness.coerceIn(0.05f, 0.16f)
        drawCircle(ink.copy(alpha = 0.22f), radius - stroke / 2, c, style = Stroke(stroke * 0.5f))
        for (i in 0 until 12) {
            rotate(i * 30f, c) {
                val long = i % 3 == 0
                drawLine(
                    ink.copy(alpha = if (long) 0.85f else 0.4f),
                    Offset(c.x, c.y - radius + stroke * 1.2f),
                    Offset(c.x, c.y - radius + stroke * (if (long) 3.2f else 2.2f)),
                    strokeWidth = stroke * 0.5f,
                    cap = StrokeCap.Round,
                )
            }
        }
        val hourAngle = (hour % 12) * 30f + minute * 0.5f
        rotate(hourAngle, c) {
            drawLine(ink, c, Offset(c.x, c.y - radius * 0.5f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        }
        rotate(minute * 6f, c) {
            drawLine(accent, c, Offset(c.x, c.y - radius * 0.78f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        }
        drawCircle(accent, stroke * 0.9f, c)
    }
}
