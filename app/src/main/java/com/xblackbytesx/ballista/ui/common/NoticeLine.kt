package com.xblackbytesx.ballista.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import kotlin.math.abs
import kotlinx.coroutines.launch

/** The accent dot after an app's name (decision 27). */
@Composable
fun NoticeDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(start = 8.dp)
            .size(7.dp)
            .background(LocalStyle.current.accent, CircleShape),
    )
}

/**
 * The newest notification under an app's name. Tap opens it. When
 * [onDismiss] is set it can be swiped sideways to dismiss it: it follows
 * the finger and fades, ticks where letting go dismisses, and springs back
 * otherwise. Without it (folder rows, whose sideways swipe opens the
 * folder) it is tap only and lets drags through.
 */
@Composable
fun NoticeLine(
    notice: Notice,
    onOpen: (Notice) -> Unit,
    onDismiss: ((Notice) -> Unit)?,
    haptic: (Haptic) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalStyle.current
    val offset = remember(notice.key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dismissNow = rememberUpdatedState(onDismiss)
    val hapticNow = rememberUpdatedState(haptic)
    val quiet = remember { MutableInteractionSource() }
    val swipe = if (onDismiss == null || !notice.clearable) Modifier else Modifier.pointerInput(notice.key) {
        val threshold = 80.dp.toPx()
        var total = 0f
        var armed = false
        detectHorizontalDragGestures(
            onDragStart = {
                total = 0f
                armed = false
            },
            onHorizontalDrag = { change, dx ->
                change.consume()
                total += dx
                val now = abs(total) >= threshold
                if (now != armed) hapticNow.value(if (now) Haptic.THRESHOLD else Haptic.THRESHOLD_BACK)
                armed = now
                scope.launch { offset.snapTo(total) }
            },
            onDragEnd = {
                if (armed) {
                    val target = if (total > 0) size.width.toFloat() else -size.width.toFloat()
                    scope.launch {
                        offset.animateTo(target, tween(140))
                        dismissNow.value?.invoke(notice)
                    }
                } else {
                    scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 700f)) }
                }
            },
            onDragCancel = { scope.launch { offset.animateTo(0f) } },
        )
    }
    Text(
        notice.preview,
        style = style.small.copy(color = style.textDim),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .then(swipe)
            .graphicsLayer {
                translationX = offset.value
                alpha = (1f - abs(offset.value) / (size.width.coerceAtLeast(1f) * 0.8f)).coerceIn(0f, 1f)
            }
            .clickable(quiet, null) { onOpen(notice) }
            .padding(top = 1.dp, bottom = 2.dp),
    )
}
