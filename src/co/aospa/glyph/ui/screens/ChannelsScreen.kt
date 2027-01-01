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

package co.aospa.glyph.ui.screens

import android.app.NotificationChannel
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.Data
import co.aospa.glyph.Manager.SettingsManager
import co.aospa.glyph.R
import co.aospa.glyph.Utils.InterfaceUtils
import co.aospa.glyph.ui.components.AppIcon
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.MainSwitchBar
import co.aospa.glyph.ui.components.PrimarySwitchPref
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.state.rememberTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ChannelSection(val id: String, val title: String, val channels: List<NotificationChannel>)

private fun buildSections(ctx: Context, app: Data.ApplicationData?): List<ChannelSection> {
    if (app == null) return emptyList()
    val groups = app.channelGroups()
        .filter { !it.id.isNullOrEmpty() }
        .distinctBy { it.id }
        .sortedBy { it.name?.toString().orEmpty() }
    val known = groups.mapTo(HashSet()) { it.id }
    val byGroup = app.channels()
        .filter { !it.id.isNullOrEmpty() }
        .distinctBy { it.id }
        .groupBy { ch -> ch.group?.takeIf { it in known } }
    return buildList {
        groups.forEach { g ->
            byGroup[g.id]?.takeIf { it.isNotEmpty() }?.let { list ->
                val title = g.name?.toString()?.takeIf { it.isNotBlank() } ?: g.id
                add(
                    ChannelSection(
                        id = "group_${g.id}",
                        title = title,
                        channels = list.sortedBy { c -> c.name?.toString().orEmpty() },
                    )
                )
            }
        }
        byGroup[null]?.takeIf { it.isNotEmpty() }?.let { list ->
            add(
                ChannelSection(
                    id = "other",
                    title = ctx.getString(R.string.glyph_settings_channel_group_other),
                    channels = list.sortedBy { c -> c.name?.toString().orEmpty() },
                )
            )
        }
    }
}

private fun channelSummary(ctx: Context, pkg: String, channelId: String, appAnim: String): String? {
    if (!SettingsManager.Notification.channelHasGlyphNotifsConfig(pkg, channelId, appAnim)) return null
    val name = SettingsManager.Notification.getChannelAnimation(pkg, channelId)
        .replace(Constants.GLYPH_USER_NOTIF_CSV_PREFIX, "")
    return if (SettingsManager.Notification.isChannelAnimationReversed(pkg, channelId)) {
        "$name (${ctx.getString(R.string.glyph_settings_animation_is_reversed)})"
    } else name
}

@Composable
fun ChannelsScreen(route: Route.Channels) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val pkg = route.pkg

    if (pkg.isEmpty()) {
        LaunchedEffect(Unit) {
            InterfaceUtils.showToast(R.string.glyph_settings_invalid_parameters)
            navigator.pop()
        }
        return
    }

    val prefName = SettingsManager.buildAppNotifsPrefName(pkg)
    val ticker = rememberTicker(prefFiles = listOf(prefName))
    val app by produceState<Data.ApplicationData?>(initialValue = null, key1 = pkg) {
        value = withContext(Dispatchers.IO) { Data.ApplicationData.getApplication(context, pkg) }
    }
    val sections = remember(app, ticker.value) { buildSections(context, app) }
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }

    val appEnabled = remember(ticker.value) { SettingsManager.isGlyphNotifsEnabled(pkg) }
    val globalEnabled = remember(ticker.value) { SettingsManager.Notification.isGlobalAppAnimationEnabled(pkg) }
    val appAnimation = remember(ticker.value) { SettingsManager.getGlyphNotifsAnimation(pkg) }
    val globalSummary = stringResource(R.string.glyph_settings_notifs_global_animation_toggle_summary) +
            " (" + appAnimation.replace(Constants.GLYPH_USER_NOTIF_CSV_PREFIX, "") + ")"

    GlyphScaffold(title = app?.label() ?: pkg) {
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                    modifier = Modifier.size(92.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon(app?.icon(), size = 60.dp, enabled = appEnabled)
                    }
                }
            }
        }
        item(key = "app_toggle") {
            MainSwitchBar(
                title = stringResource(R.string.glyph_settings_notifs_sub_toggle_title),
                checked = appEnabled,
                onCheckedChange = {
                    SettingsManager.setGlyphNotifsEnabled(pkg, it)
                    ticker.bump()
                },
                modifier = Modifier.animateItem(),
            )
        }

        if (appEnabled) {
            prefGroup("global") {
                item("global") { shape ->
                    PrimarySwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_notifs_global_animation_toggle_title),
                        summary = globalSummary,
                        icon = R.drawable.ic_animation,
                        checked = globalEnabled,
                        onClick = { navigator.push(Route.Animation(AnimType.NOTIFS, pkg = pkg)) },
                        onCheckedChange = {
                            SettingsManager.Notification.setGlobalAppAnimationEnabled(pkg, it)
                            ticker.bump()
                        },
                    )
                }
            }

            sections.forEach { section ->
                val open = section.id in expanded
                prefGroup("section_${section.id}") {
                    item("section_header") { shape ->
                        val arrow by animateFloatAsState(
                            targetValue = if (open) 180f else 0f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "arrow",
                        )
                        val countDesc = pluralStringResource(
                            R.plurals.glyph_settings_channel_count,
                            section.channels.size,
                            section.channels.size,
                        )
                        ClickPref(
                            shape = shape,
                            title = section.title,
                            icon = R.drawable.ic_notification_settings,
                            stateDescription = stringResource(
                                if (open) R.string.glyph_settings_expanded
                                else R.string.glyph_settings_collapsed
                            ),
                            onClick = {
                                expanded = if (open) expanded - section.id else expanded + section.id
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.clearAndSetSemantics { contentDescription = countDesc },
                                    ) {
                                        Text(
                                            text = "${section.channels.size}",
                                            style = MaterialTheme.typography.labelMediumEmphasized,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.graphicsLayer { rotationZ = arrow },
                                    )
                                }
                            },
                        )
                    }
                    if (open) {
                        section.channels.forEach { ch ->
                            item("ch:${ch.id}") { shape ->
                                val checked = remember(ticker.value) {
                                    SettingsManager.Notification.isChannelAnimationEnabled(pkg, ch.id)
                                }
                                val summary = remember(ticker.value, globalEnabled, appAnimation) {
                                    if (globalEnabled) null else channelSummary(context, pkg, ch.id, appAnimation)
                                }
                                val dotColor by animateColorAsState(
                                    targetValue = if (checked && !globalEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    label = "channelDot",
                                )
                                PrimarySwitchPref(
                                    shape = shape,
                                    title = ch.name?.toString()?.takeIf { it.isNotBlank() } ?: ch.id,
                                    summary = summary,
                                    checked = checked,
                                    enabled = !globalEnabled,
                                    leading = {
                                        Box(
                                            modifier = Modifier.size(32.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                        }
                                    },
                                    onClick = {
                                        navigator.push(Route.Animation(AnimType.NOTIFS, pkg = pkg, channel = ch.id))
                                    },
                                    onCheckedChange = {
                                        SettingsManager.Notification.setChannelAnimationEnabled(it, pkg, ch.id)
                                        ticker.bump()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
