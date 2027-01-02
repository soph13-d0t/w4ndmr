package com.w4ndmr.app.browser.drawer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val DrawerWidth = 320.dp
private val EdgeSwipeWidth = 20.dp
private const val ScrimAlpha = 0.45f
private const val SettleThreshold = 0.4f
private const val SlideMillis = 240

/**
 * Two sliding panes over [content], matching the reference app's `DrawerLayout` with a
 * left and a right drawer. [tabsPane] and [bookmarksPane] are placed on the side picked by
 * the caller, so the sides can be swapped without rebuilding either pane.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TwoPaneDrawer(
    controller: DrawerController,
    tabsSide: DrawerSide,
    onBack: () -> Boolean,
    tabsPane: @Composable () -> Unit,
    bookmarksPane: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }

    fun goal(target: DrawerTarget): Float = when (target) {
        DrawerTarget.NONE -> 0f
        DrawerTarget.START -> -1f
        DrawerTarget.END -> 1f
    }

    LaunchedEffect(controller.target) {
        progress.animateTo(goal(controller.target), tween(SlideMillis))
    }

    BackHandler(enabled = controller.isOpen) {
        if (!onBack()) controller.close()
    }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val width = DrawerWidth.coerceAtMost(maxWidth * 0.86f)
        val widthPx = with(LocalDensity.current) { width.toPx() }
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val leftInset = with(density) {
            WindowInsets.systemGestures.getLeft(density, layoutDirection).toDp()
        }
        val rightInset = with(density) {
            WindowInsets.systemGestures.getRight(density, layoutDirection).toDp()
        }

        fun settle() {
            val value = progress.value
            val target = when {
                value < -SettleThreshold -> DrawerTarget.START
                value > SettleThreshold -> DrawerTarget.END
                else -> DrawerTarget.NONE
            }
            if (target == DrawerTarget.NONE) controller.close() else controller.open(target)
            scope.launch { progress.animateTo(goal(controller.target), tween(SlideMillis)) }
        }

        val panelDrag = rememberDraggableState { delta ->
            scope.launch { progress.snapTo((progress.value + delta / widthPx).coerceIn(-1f, 1f)) }
        }
        val startEdgeDrag = rememberDraggableState { delta ->
            scope.launch { progress.snapTo((progress.value - delta / widthPx).coerceIn(-1f, 0f)) }
        }
        val endEdgeDrag = rememberDraggableState { delta ->
            scope.launch { progress.snapTo((progress.value - delta / widthPx).coerceIn(0f, 1f)) }
        }

        content()

        val openness = abs(progress.value).coerceIn(0f, 1f)
        if (openness > 0.001f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = ScrimAlpha * openness))
                    .pointerInput(Unit) { detectTapGestures { controller.close() } }
            )
        }

        DrawerPanel(
            side = DrawerSide.START,
            openness = (-progress.value).coerceIn(0f, 1f),
            width = width,
            widthPx = widthPx,
            dragState = panelDrag,
            onDragStopped = ::settle
        ) {
            if (tabsSide == DrawerSide.START) tabsPane() else bookmarksPane()
        }

        DrawerPanel(
            side = DrawerSide.END,
            openness = progress.value.coerceIn(0f, 1f),
            width = width,
            widthPx = widthPx,
            dragState = panelDrag,
            onDragStopped = ::settle
        ) {
            if (tabsSide == DrawerSide.END) tabsPane() else bookmarksPane()
        }

        if (!controller.locked && !controller.isOpen) {
            val startWidth = (EdgeSwipeWidth - leftInset).coerceAtLeast(0.dp)
            val endWidth = (EdgeSwipeWidth - rightInset).coerceAtLeast(0.dp)
            if (startWidth > 0.dp) {
                EdgeSwipeStrip(
                    modifier = Modifier.align(Alignment.CenterStart).width(startWidth),
                    dragState = startEdgeDrag,
                    onDragStopped = ::settle
                )
            }
            if (endWidth > 0.dp) {
                EdgeSwipeStrip(
                    modifier = Modifier.align(Alignment.CenterEnd).width(endWidth),
                    dragState = endEdgeDrag,
                    onDragStopped = ::settle
                )
            }
        }
    }
}

@Composable
private fun BoxScope.DrawerPanel(
    side: DrawerSide,
    openness: Float,
    width: Dp,
    widthPx: Float,
    dragState: androidx.compose.foundation.gestures.DraggableState,
    onDragStopped: () -> Unit,
    content: @Composable () -> Unit
) {
    val translation = when (side) {
        DrawerSide.START -> -widthPx * (1f - openness)
        DrawerSide.END -> widthPx * (1f - openness)
    }
    Box(
        Modifier
            .align(if (side == DrawerSide.START) Alignment.CenterStart else Alignment.CenterEnd)
            .fillMaxHeight()
            .width(width)
            .offset { IntOffset(translation.roundToInt(), 0) }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = dragState,
                    onDragStopped = { onDragStopped() }
                ),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                content()
            }
        }
    }
}

@Composable
private fun EdgeSwipeStrip(
    modifier: Modifier,
    dragState: androidx.compose.foundation.gestures.DraggableState,
    onDragStopped: () -> Unit
) {
    Box(
        modifier
            .fillMaxHeight()
            .draggable(
                orientation = Orientation.Horizontal,
                state = dragState,
                onDragStopped = { onDragStopped() }
            )
    )
}
