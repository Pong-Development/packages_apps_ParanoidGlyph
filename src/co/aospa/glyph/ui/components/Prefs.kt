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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.glyph.ui.components

import android.graphics.drawable.Drawable
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import co.aospa.glyph.ui.theme.rememberGlyphShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GroupOuterRadius = 24.dp
private val GroupInnerRadius = 4.dp
private val ItemMinHeight = 68.dp
private val AppIconBitmapCache = LruCache<Drawable, ImageBitmap>(64)

@Composable
fun PrefIcon(
    painter: Painter,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
    size: Dp = 24.dp,
) {
    val colors = MaterialTheme.colorScheme
    val resolvedTint by animateColorAsState(
        targetValue = tint ?: if (active) colors.primary else colors.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "prefIconTint",
    )
    Box(
        modifier = modifier
            .size(32.dp)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
fun PrefIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
    size: Dp = 24.dp,
) = PrefIcon(painterResource(icon), modifier, active, enabled, tint, size)

@Composable
fun GlyphEmblem(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val shape = rememberGlyphShape()
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(size * 0.44f),
        )
    }
}

@Composable
fun AppIcon(
    drawable: Drawable?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    enabled: Boolean = true,
) {
    val cached = remember(drawable) { drawable?.let { AppIconBitmapCache.get(it) } }
    val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = drawable) {
        value = null
        if (drawable == null || cached != null) return@produceState
        val image = withContext(Dispatchers.Default) {
            runCatching { drawable.toBitmap(128, 128).asImageBitmap() }.getOrNull()
        }
        if (image != null) {
            AppIconBitmapCache.put(drawable, image)
        }
        value = image
    }
    val bitmap = cached ?: decoded
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                modifier = Modifier.size(size),
            )
        } else {
            Box(
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
        }
    }
}

internal fun groupShape(
    index: Int,
    count: Int,
    outer: Dp = GroupOuterRadius,
    inner: Dp = GroupInnerRadius,
): Shape {
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom,
    )
}

class PrefGroupScope internal constructor() {
    internal val entries = mutableListOf<Pair<Any, @Composable (Shape) -> Unit>>()

    fun item(key: Any, content: @Composable (Shape) -> Unit) {
        entries += key to content
    }
}

fun LazyListScope.prefGroup(
    key: String,
    @StringRes title: Int? = null,
    build: PrefGroupScope.() -> Unit,
) {
    val scope = PrefGroupScope().apply(build)
    if (scope.entries.isEmpty()) return
    item(key = "$key:header", contentType = "header") {
        if (title != null) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .animateItem()
                    .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 8.dp),
            )
        } else {
            Spacer(Modifier.animateItem().height(16.dp))
        }
    }
    val count = scope.entries.size
    scope.entries.forEachIndexed { index, (itemKey, content) ->
        item(key = "$key:item:$itemKey", contentType = "pref") {
            val shape = groupShape(index, count)
            Box(
                Modifier
                    .animateItem()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (index == count - 1) 0.dp else 2.dp)
            ) {
                content(shape)
            }
        }
    }
}

@Composable
private fun PrefTitleBlock(
    title: String,
    summary: String?,
    enabled: Boolean,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    summaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) titleColor else titleColor.copy(alpha = 0.38f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!summary.isNullOrEmpty()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) summaryColor else summaryColor.copy(alpha = 0.38f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlyphSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange?.let { callback ->
            { next ->
                view.performHapticFeedback(
                    if (next) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
                )
                callback(next)
            }
        },
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@Composable
fun PrefCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
fun SwitchPref(
    shape: Shape,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    PrefCard(shape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ItemMinHeight)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { next ->
                        view.performHapticFeedback(
                            if (next) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
                        )
                        onCheckedChange(next)
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                PrefIcon(icon, active = checked && enabled, enabled = enabled)
                Spacer(Modifier.width(14.dp))
            }
            PrefTitleBlock(
                title = title,
                summary = summary,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            GlyphSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
fun ClickPref(
    shape: Shape,
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    stateDescription: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val titleColor = if (destructive) colors.error else colors.onSurface
    val iconTint = if (destructive) colors.error else null
    PrefCard(shape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ItemMinHeight)
                .then(
                    if (stateDescription != null) {
                        Modifier.semantics { this.stateDescription = stateDescription }
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val lead = leading ?: icon?.let {
                { PrefIcon(it, enabled = enabled, tint = iconTint) }
            }
            if (lead != null) {
                lead()
                Spacer(Modifier.width(14.dp))
            }
            PrefTitleBlock(
                title = title,
                summary = summary,
                enabled = enabled,
                titleColor = titleColor,
                modifier = Modifier.weight(1f),
            )
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            } else if (showChevron) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun PrimarySwitchPref(
    shape: Shape,
    title: String,
    checked: Boolean,
    onClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    switchEnabled: Boolean = enabled,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    PrefCard(shape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ItemMinHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = ItemMinHeight)
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val lead = leading ?: icon?.let {
                    { PrefIcon(it, active = checked && enabled, enabled = enabled) }
                }
                if (lead != null) {
                    lead()
                    Spacer(Modifier.width(14.dp))
                }
                PrefTitleBlock(
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = if (enabled) 0.8f else 0.38f),
                    modifier = Modifier.size(20.dp),
                )
            }
            VerticalDivider(
                modifier = Modifier.height(32.dp),
                color = colors.outlineVariant,
            )
            Box(
                modifier = Modifier.padding(start = 12.dp, end = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlyphSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.semantics { contentDescription = title },
                    enabled = enabled && switchEnabled,
                )
            }
        }
    }
}

@Composable
fun InfoPref(
    shape: Shape,
    title: String,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    active: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    PrefCard(shape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ItemMinHeight)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val lead = leading ?: icon?.let { { PrefIcon(it, active = active) } }
            if (lead != null) {
                lead()
                Spacer(Modifier.width(14.dp))
            }
            PrefTitleBlock(
                title = title,
                summary = summary,
                enabled = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun SliderPref(
    shape: Shape,
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    valueLabel: String? = null,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    PrefCard(shape) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    PrefIcon(icon, active = enabled, enabled = enabled)
                    Spacer(Modifier.width(14.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                    modifier = Modifier.weight(1f),
                )
                if (valueLabel != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (enabled) colors.secondaryContainer else colors.surfaceContainerHigh,
                        contentColor = if (enabled) colors.onSecondaryContainer else colors.onSurfaceVariant.copy(alpha = 0.5f),
                    ) {
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Slider(
                value = value,
                onValueChange = { next ->
                    if (kotlin.math.round(next) != kotlin.math.round(value)) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onValueChange(next)
                },
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .semantics {
                        contentDescription = title
                        if (valueLabel != null) {
                            stateDescription = valueLabel
                        }
                    },
            )
        }
    }
}

@Composable
fun BusyIcon(size: Dp = 32.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        LoadingIndicator(Modifier.size(size))
    }
}

@Composable
fun FooterHint(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun MainSwitchBar(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val corner by animateDpAsState(
        targetValue = if (checked) 28.dp else 36.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "barCorner",
    )
    val bg by animateColorAsState(
        targetValue = if (checked) colors.primaryContainer else colors.surfaceContainerHighest,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "barBg",
    )
    val fg by animateColorAsState(
        targetValue = if (checked) colors.onPrimaryContainer else colors.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "barFg",
    )
    val contentAlpha = if (enabled) 1f else 0.38f
    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        contentColor = fg.copy(alpha = contentAlpha),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { next ->
                        view.performHapticFeedback(
                            if (next) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
                        )
                        onCheckedChange(next)
                    },
                )
                .padding(
                    PaddingValues(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp)
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                if (!summary.isNullOrEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg.copy(alpha = 0.82f * contentAlpha),
                    )
                }
            }
            GlyphSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}
