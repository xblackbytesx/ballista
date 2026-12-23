package com.xblackbytesx.ballista.ui.wave

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import kotlinx.coroutines.launch

/**
 * The alphabet along the screen edge (decisions 17 and 23). Touch it and
 * the letters near the finger bulge out into a wide wave, the one under it
 * grows and takes the accent, and every letter crossed ticks. The wave
 * sticks to the thumb: the gesture keeps tracking once the finger leaves
 * the strip, and pulling inward drags the crest along, so the thumb can
 * wander up, down and inward and keep scrolling. The strip is a compact
 * column (one [SLOT] per letter) rather than the full screen height.
 *
 * Performance: the touch position and the wave's presence are read only
 * inside the draw lambda, so dragging redraws one canvas and recomposes
 * nothing. Letter layouts are measured once per alphabet and style.
 */
@Composable
fun AlphabetWave(
    letters: List<Char>,
    hand: Hand,
    onGrab: () -> Unit,
    onLetter: (Int) -> Unit,
    onRelease: () -> Unit,
    haptic: (Haptic) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalStyle.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val base = remember(style) {
        TextStyle(color = style.text, fontFamily = style.font, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
    val layouts = remember(letters, base) { letters.map { measurer.measure(it.toString(), base) } }
    val touchY = remember { mutableFloatStateOf(Float.NaN) }
    // How far the finger has moved inward since it went down, in px (draw phase only).
    val inward = remember { mutableFloatStateOf(0f) }
    // Lets go of the inward pull smoothly after release instead of snapping.
    val pullBack = remember { Animatable(0f) }
    val presence = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val current = remember { intArrayOf(-1) }
    val onLetterNow = rememberUpdatedState(onLetter)
    val onGrabNow = rememberUpdatedState(onGrab)
    val onReleaseNow = rememberUpdatedState(onRelease)
    val hapticNow = rememberUpdatedState(haptic)
    val idleAlpha = style.look.waveIdleAlpha
    val sign = if (hand == Hand.RIGHT) -1f else 1f
    val description = stringResource(R.string.wave_description, letters.joinToString(" "))

    Canvas(
        modifier
            .height(SLOT * letters.size.coerceAtLeast(1))
            .width(TOUCH_WIDTH)
            // Its own layer: a wave frame re-records only the letters, not the screen behind.
            // Not clipped, so the crest still draws far outside the strip.
            .graphicsLayer()
            // Keeps the back gesture from taking the drag (the system honors up to 200 dp per edge).
            .systemGestureExclusion()
            .semantics { contentDescription = description }
            .pointerInput(letters, sign) {
                fun track(y: Float) {
                    touchY.floatValue = y
                    // Past either end the first or last letter stays selected.
                    val i = WaveMath.indexAt(y, 0f, size.height.toFloat(), letters.size)
                    if (i != current[0] && i >= 0) {
                        current[0] = i
                        hapticNow.value(Haptic.LETTER)
                        onLetterNow.value(i)
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (letters.isEmpty()) return@awaitEachGesture
                    current[0] = -1
                    val downX = down.position.x
                    inward.floatValue = 0f
                    scope.launch { pullBack.snapTo(1f) }
                    hapticNow.value(Haptic.WAVE_GRAB)
                    onGrabNow.value()
                    scope.launch { presence.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)) }
                    track(down.position.y)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            track(change.position.y)
                            inward.floatValue = (sign * (change.position.x - downX)).coerceAtLeast(0f)
                            change.consume()
                        }
                    } finally {
                        // Also when the gesture is cut off (an install changes the alphabet
                        // mid-slide): the list must never stay stuck on one letter.
                        onReleaseNow.value()
                        scope.launch { presence.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                        scope.launch { pullBack.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) }
                    }
                }
            },
    ) {
        val n = layouts.size
        if (n == 0) return@Canvas
        val p = presence.value
        val y = touchY.floatValue
        // The crest rides just ahead of the thumb; pulling inward also widens the wave.
        val pulled = (inward.floatValue * pullBack.value).coerceAtMost(MAX_PULL.toPx())
        val spread = BULGE_SPREAD.toPx() + pulled * 0.25f
        val bulge = BULGE.toPx() + pulled
        val anchorX = size.width / 2f
        layouts.forEachIndexed { i, layout ->
            val restY = WaveMath.centerOf(i, 0f, size.height, n)
            val pull = if (y.isNaN()) 0f else WaveMath.pull(restY, y, spread) * p
            // Letters part around the thumb so the big ones near it never overlap.
            val cy = if (y.isNaN()) restY else WaveMath.spreadY(restY, y, spread, SPREAD_APART * p)
            val selected = i == current[0] && p > 0.01f
            val alpha = (idleAlpha + (1f - idleAlpha) * (0.25f * p + 0.75f * pull)).coerceIn(0f, 1f)
            if (alpha <= 0.01f) return@forEachIndexed
            val k = 1f + 1.35f * pull
            val color = if (selected) lerp(style.text, style.accent, p) else style.text
            translate(left = anchorX + sign * bulge * pull - layout.size.width / 2f, top = cy - layout.size.height / 2f) {
                scale(k, pivot = Offset(layout.size.width / 2f, layout.size.height / 2f)) {
                    drawText(layout, color = color, alpha = alpha)
                }
            }
        }
    }
}

private val TOUCH_WIDTH = 36.dp
/** Height per letter: 27 letters make a strip of about 460 dp, well inside thumb reach. */
private val SLOT = 17.dp
/** How far the crest stands out from the edge with the thumb on the strip. */
private val BULGE = 104.dp
/** Standard deviation of the bell: about seven letters visibly move with the crest. */
private val BULGE_SPREAD = 60.dp
/** The crest follows the thumb inward up to here. */
private val MAX_PULL = 200.dp
/** How strongly letters part vertically around the thumb (see WaveMath.spreadY). */
private const val SPREAD_APART = 0.75f
