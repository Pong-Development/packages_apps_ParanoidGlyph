/*
 * Copyright (C) 2022-2024 Paranoid Android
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

package co.aospa.glyph.ui.components

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.R
import co.aospa.glyph.Utils.AnimationUtils
import co.aospa.glyph.Utils.ResourceUtils
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "GlyphDevicePreview"
private const val FRAME_NANOS = 16_666_666L
private const val IDLE_ALPHA = 0.28f

private fun mapFrame(split: List<Int>, leds: Int): IntArray? {
    fun v(i: Int) = split[i]
    return when {
        Constants.Device.isPhone1() && split.size == 5 -> IntArray(leds) { v(it) }
        Constants.Device.isPhone2() && split.size == 5 -> intArrayOf(
            v(0), v(0), v(1), v(2), v(2), v(2), v(2), v(2), v(2), v(3), v(4)
        )
        Constants.Device.isPhone2() && split.size == 33 -> intArrayOf(
            v(0), v(1), v(2), v(3), v(19), v(20), v(21), v(22), v(23), v(25), v(24)
        )
        Constants.Device.isPhone2a() && split.size == 26 -> intArrayOf(v(0), v(25), v(24))
        Constants.Device.isPhone3a() && split.size == 36 -> intArrayOf(v(0), v(20), v(31))
        else -> null
    }?.takeIf { it.size == leds }
}

private fun brightnessToAlpha(brightness: Int): Float =
    if (brightness <= 0) IDLE_ALPHA
    else (0.4 + 0.6 * (brightness / Constants.getMaxBrightness().toDouble())).toFloat()

private fun loadFrames(name: String, reversed: Boolean, alternate: Boolean, leds: Int): List<IntArray> =
    try {
        BufferedReader(InputStreamReader(ResourceUtils.getAnimation(name))).use { reader ->
            val it = AnimationUtils.iterateCsvLines(reader, reversed && !alternate, alternate)
            val frames = ArrayList<IntArray>()
            while (it.hasNext()) {
                val line = it.next()
                if (line.isBlank()) continue
                val split = line.split(",").mapNotNull { s -> s.trim().toIntOrNull() }
                val frame = mapFrame(split, leds)
                if (frame == null) {
                    Log.d(TAG, "Animation line length mismatch | name: $name | line: $line")
                    return emptyList()
                }
                frames += frame
            }
            frames
        }
    } catch (e: Exception) {
        Log.d(TAG, "Unable to load animation $name: $e")
        emptyList()
    }

@Composable
fun rememberPreviewVisible(listState: LazyListState, key: Any): Boolean =
    remember(listState, key) {
        derivedStateOf {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return@derivedStateOf false
            if (item.size <= 0) return@derivedStateOf false
            val visibleTop = item.offset.coerceAtLeast(0)
            val visibleBottom = (item.offset + item.size).coerceAtMost(info.viewportEndOffset)
            visibleBottom - visibleTop >= item.size / 2
        }
    }.value

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlyphDevicePreview(
    animation: String?,
    play: Boolean,
    modifier: Modifier = Modifier,
    reversed: Boolean = false,
    alternate: Boolean = false,
    showHalo: Boolean = true,
    glowing: Boolean = play,
    visible: Boolean = true,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val slugs = remember { ResourceUtils.getStringArray("glyph_settings_animations_slugs") ?: emptyArray() }
    val views = remember { arrayOfNulls<ImageView>(slugs.size) }
    var viewsReady by remember { mutableIntStateOf(0) }
    var intensity by remember { mutableFloatStateOf(0f) }
    val activeJob = remember { AtomicReference<Job?>(null) }
    val currentKey = remember(animation, reversed, alternate) {
        if (animation.isNullOrEmpty()) null else "$animation|$reversed|$alternate"
    }
    var lastAutoPlayed by rememberSaveable { mutableStateOf<String?>(null) }

    val frames by produceState<List<IntArray>>(
        initialValue = emptyList(),
        key1 = animation,
        key2 = reversed,
        key3 = alternate,
    ) {
        value = if (animation.isNullOrEmpty() || slugs.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) { loadFrames(animation, reversed, alternate, slugs.size) }
        }
    }

    val halo by animateFloatAsState(
        targetValue = intensity,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "halo",
    )
    val rest by animateFloatAsState(
        targetValue = if (glowing) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "glowRest",
    )
    val primary = MaterialTheme.colorScheme.primary

    fun show(frame: IntArray?) {
        var sum = 0f
        val max = Constants.getMaxBrightness().toFloat().coerceAtLeast(1f)
        views.forEachIndexed { i, view ->
            val b = frame?.getOrNull(i) ?: 0
            view?.alpha = brightnessToAlpha(b)
            sum += (b.coerceAtLeast(0) / max)
        }
        intensity = if (views.isEmpty()) 0f else (sum / views.size).coerceIn(0f, 1f)
    }

    fun stopPlayback() {
        activeJob.getAndSet(null)?.cancel()
        show(null)
    }

    fun playOnce() {
        activeJob.getAndSet(null)?.cancel()
        if (!play || !visible || frames.isEmpty() || viewsReady == 0) {
            show(null)
            return
        }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val start = withFrameNanos { it }
                var last = -1
                while (isActive) {
                    val now = withFrameNanos { it }
                    val index = ((now - start) / FRAME_NANOS).toInt()
                    if (index >= frames.size) break
                    if (index != last) {
                        show(frames[index])
                        last = index
                    }
                }
            } finally {
                if (activeJob.compareAndSet(coroutineContext[Job], null)) {
                    show(null)
                }
            }
        }
        activeJob.set(job)
        job.start()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                stopPlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activeJob.getAndSet(null)?.cancel()
        }
    }

    LaunchedEffect(play, visible, frames, viewsReady, currentKey) {
        if (!play) {
            lastAutoPlayed = null
            stopPlayback()
            return@LaunchedEffect
        }
        if (!visible || frames.isEmpty() || viewsReady == 0 || currentKey == null) {
            stopPlayback()
            return@LaunchedEffect
        }
        if (lastAutoPlayed != currentKey) {
            lastAutoPlayed = currentKey
            playOnce()
        }
    }

    val previewDesc = stringResource(R.string.glyph_settings_preview_description)
    val replayLabel = stringResource(R.string.glyph_settings_preview_replay)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                enabled = play && visible && frames.isNotEmpty(),
                onClickLabel = replayLabel,
            ) { playOnce() }
            .semantics { contentDescription = previewDesc }
            .drawBehind {
                if (!showHalo) return@drawBehind
                val glowAlpha = (0.18f * rest + 0.55f * halo).coerceIn(0f, 1f)
                if (glowAlpha <= 0.005f) return@drawBehind
                val radius = (size.minDimension * (0.48f + 0.14f * halo)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.42f * glowAlpha),
                            primary.copy(alpha = 0.12f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height / 2f),
                )
            }
            .padding(vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                val host = FrameLayout(ctx)
                val root = LayoutInflater.from(ctx).inflate(R.layout.glyph_settings_preview_device, host, false)
                host.addView(root)
                slugs.forEachIndexed { i, slug ->
                    views[i] = root.findViewById<View>(
                        ResourceUtils.getIdentifier("preview_device_$slug", "id")
                    ) as? ImageView
                    views[i]?.alpha = IDLE_ALPHA
                }
                viewsReady++
                host
            },
        )
    }
}
