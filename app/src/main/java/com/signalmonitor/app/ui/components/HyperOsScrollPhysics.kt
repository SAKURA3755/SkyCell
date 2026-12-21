package com.signalmonitor.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * High-performance Xiaomi HyperOS 4 (Folme / MiuiX SpringBack) vertical scroll physics:
 * - Zero coroutine allocations during 120Hz finger drag (synchronous mutableFloatStateOf)
 * - Zero per-item layoutInfo scans during normal scrolling (early-return when offsetPx == 0)
 * - Progressive non-linear rubber-band resistance + momentum fling edge bounce + critically damped rebound
 * - Seamless mid-air touch interception while rebounding
 */
@Stable
class HyperOsOverscrollState(
    private val scope: CoroutineScope,
    private val maxPullPx: Float,
    private val maxFlingOvershootPx: Float
) {
    /** Live visual overscroll displacement in px (+ = pulled down at top, - = pulled up at bottom). */
    var offsetPx by mutableFloatStateOf(0f)
        private set

    private var rawDragAccumulated: Float = 0f
    private var reboundJob: Job? = null

    /** Normalized overscroll intensity in [-1f, 1f]. */
    val normalizedOverscroll: Float
        get() = (offsetPx / maxPullPx).coerceIn(-1f, 1f)

    private fun cancelRebound() {
        reboundJob?.cancel()
        reboundJob = null
    }

    private fun startRebound(initialVelocity: Float = 0f) {
        cancelRebound()
        val start = offsetPx
        if (abs(start) < 0.5f) {
            offsetPx = 0f
            return
        }
        reboundJob = scope.launch {
            val anim = Animatable(start)
            anim.animateTo(
                targetValue = 0f,
                initialVelocity = initialVelocity,
                animationSpec = HyperOsReboundSpring
            ) {
                offsetPx = value
            }
            offsetPx = 0f
        }
    }

    private fun startMomentumBounce(residualVelocityY: Float) {
        cancelRebound()
        val impulseTarget = (residualVelocityY * 0.026f)
            .coerceIn(-maxFlingOvershootPx, maxFlingOvershootPx)
        reboundJob = scope.launch {
            val anim = Animatable(offsetPx)
            anim.animateTo(
                targetValue = impulseTarget,
                initialVelocity = residualVelocityY * 0.16f,
                animationSpec = HyperOsImpactSpring
            ) {
                offsetPx = value
            }
            anim.animateTo(
                targetValue = 0f,
                animationSpec = HyperOsReboundSpring
            ) {
                offsetPx = value
            }
            offsetPx = 0f
        }
    }

    val nestedScrollConnection = object : NestedScrollConnection {

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero

            val currentOffset = offsetPx
            if (currentOffset == 0f) return Offset.Zero

            if (sign(available.y) != sign(currentOffset)) {
                cancelRebound()
                val previousRaw = if (rawDragAccumulated == 0f) {
                    inverseRubberBand(currentOffset, maxPullPx)
                } else {
                    rawDragAccumulated
                }
                val nextRaw = previousRaw + available.y
                val crossedZero = sign(nextRaw) != sign(previousRaw) || nextRaw == 0f

                return if (crossedZero) {
                    val consumedY = -previousRaw
                    rawDragAccumulated = 0f
                    offsetPx = 0f
                    Offset(0f, consumedY)
                } else {
                    rawDragAccumulated = nextRaw
                    offsetPx = rubberBand(nextRaw, maxPullPx)
                    Offset(0f, available.y)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (available.y == 0f) return Offset.Zero

            if (source == NestedScrollSource.UserInput) {
                cancelRebound()
                if (rawDragAccumulated == 0f && offsetPx != 0f) {
                    rawDragAccumulated = inverseRubberBand(offsetPx, maxPullPx)
                }
                rawDragAccumulated += available.y
                offsetPx = rubberBand(rawDragAccumulated, maxPullPx)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (abs(offsetPx) > 0.5f) {
                rawDragAccumulated = 0f
                val clampedVelocity = (available.y * 0.25f).coerceIn(-1800f, 1800f)
                startRebound(clampedVelocity)
                return Velocity(0f, available.y)
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            rawDragAccumulated = 0f
            val residualVelocityY = available.y

            if (abs(offsetPx) > 0.5f) {
                startRebound()
                return Velocity(0f, residualVelocityY)
            }

            if (abs(residualVelocityY) > 420f) {
                startMomentumBounce(residualVelocityY)
                return Velocity(0f, residualVelocityY)
            }
            return Velocity.Zero
        }
    }

    private fun rubberBand(raw: Float, maxDisp: Float): Float {
        val absRaw = abs(raw)
        val damped = maxDisp * (1f - 1f / (1f + (absRaw * 0.52f) / maxDisp))
        return sign(raw) * damped
    }

    private fun inverseRubberBand(damped: Float, maxDisp: Float): Float {
        val clamped = abs(damped).coerceAtMost(maxDisp * 0.96f)
        val raw = (maxDisp / 0.52f) * (clamped / (maxDisp - clamped))
        return sign(damped) * raw
    }

    companion object {
        val HyperOsReboundSpring = spring<Float>(
            dampingRatio = 0.88f,
            stiffness = 320f
        )
        private val HyperOsImpactSpring = spring<Float>(
            dampingRatio = 0.95f,
            stiffness = 620f
        )
    }
}

@Composable
fun rememberHyperOsOverscrollState(): HyperOsOverscrollState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxPullPx = with(density) { 124.dp.toPx() }
    val maxFlingOvershootPx = with(density) { 44.dp.toPx() }
    return remember(scope, maxPullPx, maxFlingOvershootPx) {
        HyperOsOverscrollState(
            scope = scope,
            maxPullPx = maxPullPx,
            maxFlingOvershootPx = maxFlingOvershootPx
        )
    }
}

/**
 * Disables stock Android stretch overscroll so HyperOS 4 spring physics renders cleanly.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HyperOsScrollContainer(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalOverscrollConfiguration provides null,
        content = content
    )
}

/**
 * Connects [HyperOsOverscrollState] to a LazyColumn and applies the whole-list spring bounce
 * via a single lightweight graphicsLayer translation (zero recomposition, 120 FPS).
 */
fun Modifier.hyperOsVerticalOverscroll(state: HyperOsOverscrollState): Modifier =
    this
        .nestedScroll(state.nestedScrollConnection)
        .graphicsLayer {
            translationY = state.offsetPx
        }

/**
 * Applies HyperOS 4 progressive elastic inter-card spacing ("弹性果冻间距") ONLY while overscrolling.
 * During normal scrolling (offsetPx == 0), this exits immediately with zero layoutInfo lookups,
 * keeping 60+ item lists locked at 120 FPS.
 */
fun Modifier.hyperOsCardMotion(
    listState: LazyListState,
    itemIndex: Int,
    overscrollState: HyperOsOverscrollState
): Modifier = this.graphicsLayer {
    val norm = overscrollState.normalizedOverscroll
    if (abs(norm) < 0.002f) {
        translationY = 0f
        return@graphicsLayer
    }

    val visibleItems = listState.layoutInfo.visibleItemsInfo
    val totalVisible = visibleItems.size
    if (totalVisible == 0) {
        translationY = 0f
        return@graphicsLayer
    }

    var visibleOrder = -1
    for (i in 0 until totalVisible) {
        if (visibleItems[i].index == itemIndex) {
            visibleOrder = i
            break
        }
    }
    if (visibleOrder < 0) {
        translationY = 0f
        return@graphicsLayer
    }

    val depthIndex = if (norm > 0f) {
        visibleOrder
    } else {
        (totalVisible - 1 - visibleOrder).coerceAtLeast(0)
    }
    // Cap depth at 6 so long lists still feel crisp and cohesive
    val clampedDepth = depthIndex.coerceAtMost(6)
    translationY = norm * clampedDepth * 6.5.dp.toPx()
}

/**
 * HyperOS 4 tactile spring press scale for interactive rows and tiles.
 */
fun Modifier.hyperOsPressScale(
    pressedScale: Float = 0.978f
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f
        ),
        label = "hyperos_press_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}
