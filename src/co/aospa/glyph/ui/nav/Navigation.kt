/*
 * Copyright (C) 2024 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package co.aospa.glyph.ui.nav

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

private const val SEP = '\u001F'

sealed interface Route {
    val key: String

    data object Main : Route {
        override val key = "main"
    }

    data class Animation(
        val type: String,
        val pkg: String = "",
        val channel: String = "",
        val contact: String = "",
    ) : Route {
        override val key = listOf("anim", type, pkg, channel, contact).joinToString(SEP.toString())
    }

    data class Channels(val pkg: String) : Route {
        override val key = "channels$SEP$pkg"
    }

    data object EssentialRules : Route {
        override val key = "essential"
    }

    data class RuleEditor(val ruleId: String = "") : Route {
        override val key = "rule$SEP$ruleId"
    }

    data object Schedule : Route {
        override val key = "schedule"
    }

    data object Utilities : Route {
        override val key = "utilities"
    }

    data object OggInfo : Route {
        override val key = "ogg"
    }

    companion object {
        fun decode(key: String): Route? {
            val p = key.split(SEP)
            return when (p[0]) {
                "main" -> Main
                "anim" -> Animation(p[1], p.getOrElse(2) { "" }, p.getOrElse(3) { "" }, p.getOrElse(4) { "" })
                "channels" -> Channels(p[1])
                "essential" -> EssentialRules
                "rule" -> RuleEditor(p.getOrElse(1) { "" })
                "schedule" -> Schedule
                "utilities" -> Utilities
                "ogg" -> OggInfo
                else -> null
            }
        }
    }
}

internal data class NavTransition(
    val exiting: Route,
    val entering: Route,
    val isPop: Boolean,
    val predictiveProgress: Float = 0f,
    val predictiveEdge: Int = BackEventCompat.EDGE_LEFT,
)

@Stable
class Navigator internal constructor(initial: List<Route>) {
    val stack = mutableStateListOf<Route>().apply { addAll(initial) }
    internal var transition by mutableStateOf<NavTransition?>(null)
    internal var onExit: () -> Unit = {}

    val top: Route get() = stack.last()
    val previous: Route? get() = stack.getOrNull(stack.lastIndex - 1)
    val canPop: Boolean get() = stack.size > 1

    fun push(route: Route) {
        if (stack.lastOrNull() == route) return
        val from = stack.last()
        stack.add(route)
        transition = NavTransition(exiting = from, entering = route, isPop = false)
    }

    fun pop() = popInternal(predictiveProgress = 0f, predictiveEdge = BackEventCompat.EDGE_LEFT)

    internal fun popPredictive(progress: Float, edge: Int) =
        popInternal(predictiveProgress = progress, predictiveEdge = edge)

    private fun popInternal(predictiveProgress: Float, predictiveEdge: Int) {
        if (stack.size > 1) {
            val from = stack.removeAt(stack.lastIndex)
            val to = stack.last()
            transition = NavTransition(
                exiting = from,
                entering = to,
                isPop = true,
                predictiveProgress = predictiveProgress,
                predictiveEdge = predictiveEdge,
            )
        } else {
            onExit()
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }

@Composable
fun rememberNavigator(start: List<Route>): Navigator = rememberSaveable(
    saver = listSaver(
        save = { nav -> nav.stack.map { it.key } },
        restore = { keys -> Navigator(keys.mapNotNull(Route::decode).ifEmpty { start }) },
    )
) { Navigator(start) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlyphNavHost(
    navigator: Navigator,
    onExit: () -> Unit,
    content: @Composable (Route) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    SideEffect {
        navigator.onExit = onExit
    }

    var gestureKey by remember { mutableStateOf<String?>(null) }
    var gestureProgress by remember { mutableFloatStateOf(0f) }
    var gestureEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var settlingKey by remember { mutableStateOf<String?>(null) }

    val motion = MaterialTheme.motionScheme
    val effects = motion.defaultEffectsSpec<Float>()
    val fastSpatial = motion.fastSpatialSpec<Float>()
    val layoutDirection = LocalLayoutDirection.current
    val rtlSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f

    val shownProgress by animateFloatAsState(
        targetValue = if (gestureKey != null) gestureProgress else 0f,
        animationSpec = if (gestureKey != null) snap() else fastSpatial,
        finishedListener = { if (gestureKey == null) settlingKey = null },
        label = "backProgress",
    )

    val transition = navigator.transition
    val transitionProgress = remember { Animatable(1f) }
    var animatedTransition by remember { mutableStateOf<NavTransition?>(null) }

    LaunchedEffect(transition) {
        if (transition == null) {
            animatedTransition = null
            return@LaunchedEffect
        }
        transitionProgress.snapTo(0f)
        animatedTransition = transition
        transitionProgress.animateTo(1f, animationSpec = effects)
        if (navigator.transition === transition) {
            navigator.transition = null
        }
    }

    PredictiveBackHandler(enabled = navigator.canPop) { events ->
        navigator.transition = null
        gestureProgress = 0f
        gestureKey = navigator.top.key
        settlingKey = null
        try {
            events.collect { e ->
                gestureProgress = e.progress
                gestureEdge = e.swipeEdge
            }
            val finalProgress = gestureProgress
            val finalEdge = gestureEdge
            gestureKey = null
            settlingKey = null
            navigator.popPredictive(finalProgress, finalEdge)
        } catch (e: CancellationException) {
            settlingKey = gestureKey
            gestureKey = null
            throw e
        }
    }

    val peeking = (gestureKey != null || settlingKey != null) && shownProgress > 0f
    val rawLayers = when {
        peeking -> listOfNotNull(navigator.previous, navigator.top)
        transition != null && transition.isPop -> listOf(transition.entering, transition.exiting)
        transition != null -> listOf(transition.exiting, transition.entering)
        else -> listOf(navigator.top)
    }
    val layers = rawLayers.distinctBy { it.key }
    val t = if (transition != null && animatedTransition === transition) transitionProgress.value else 0f

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        for (route in layers) {
            key(route.key) {
                DisposableEffect(route.key) {
                    onDispose {
                        if (navigator.stack.none { it.key == route.key }) {
                            holder.removeState(route.key)
                        }
                    }
                }

                val isPeekUnder = peeking && route.key == navigator.previous?.key
                val isPeekTop = peeking && route.key == navigator.top.key
                val isExitingLayer = !peeking && transition != null && route.key == transition.exiting.key
                val blockInput = isPeekUnder || isExitingLayer
                val isPredictivePopUnder = !peeking && transition != null && transition.isPop &&
                        transition.predictiveProgress > 0f && route.key == transition.entering.key
                val scrimAlpha = when {
                    isPeekUnder -> 0.16f * (1f - shownProgress)
                    isPredictivePopUnder && transition != null ->
                        0.16f * (1f - transition.predictiveProgress) * (1f - t.coerceIn(0f, 1f))
                    else -> 0f
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (blockInput) {
                                Modifier.pointerInput(route.key) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes
                                                .forEach { it.consume() }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                        .graphicsLayer {
                            val clampedT = t.coerceIn(0f, 1f)
                            when {
                                isPeekUnder -> {
                                    val s = 0.94f + 0.06f * shownProgress
                                    scaleX = s
                                    scaleY = s
                                }

                                isPeekTop -> {
                                    val direction = if (gestureEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                    val s = 1f - 0.1f * shownProgress
                                    scaleX = s
                                    scaleY = s
                                    translationX = direction * shownProgress * 32.dp.toPx()
                                    shape = RoundedCornerShape((28 * shownProgress).dp)
                                    clip = true
                                }

                                transition != null && transition.isPop && transition.predictiveProgress > 0f -> {
                                    val p0 = transition.predictiveProgress
                                    if (route.key == transition.entering.key) {
                                        val s = (0.94f + 0.06f * p0) + (0.06f * (1f - p0)) * clampedT
                                        scaleX = s
                                        scaleY = s
                                    } else {
                                        val direction = if (transition.predictiveEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                        val s = (1f - 0.1f * p0) - 0.06f * clampedT
                                        scaleX = s
                                        scaleY = s
                                        translationX = direction * (p0 * 32.dp.toPx() + clampedT * size.width * 0.25f)
                                        shape = RoundedCornerShape((28 * p0 + 12 * clampedT).dp)
                                        clip = true
                                        alpha = (1f - clampedT * 1.25f).coerceIn(0f, 1f)
                                    }
                                }

                                transition != null && transition.isPop -> {
                                    if (route.key == transition.entering.key) {
                                        translationX = -rtlSign * (1f - clampedT) * size.width / 6f
                                        alpha = (clampedT * 1.5f).coerceIn(0f, 1f)
                                    } else {
                                        val s = 1f - 0.08f * clampedT
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f - clampedT * 1.4f).coerceIn(0f, 1f)
                                    }
                                }

                                transition != null -> {
                                    if (route.key == transition.entering.key) {
                                        translationX = rtlSign * (1f - clampedT) * size.width / 3f
                                        alpha = (clampedT * 1.6f).coerceIn(0f, 1f)
                                    } else {
                                        translationX = -rtlSign * clampedT * size.width / 8f
                                        alpha = (1f - clampedT * 1.2f).coerceIn(0f, 1f)
                                    }
                                }
                            }
                        }
                ) {
                    holder.SaveableStateProvider(route.key) { content(route) }
                    if (scrimAlpha > 0f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = scrimAlpha))
                        )
                    }
                }
            }
        }
    }
}
