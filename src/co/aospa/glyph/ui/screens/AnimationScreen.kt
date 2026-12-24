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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.glyph.ui.screens

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.Data
import co.aospa.glyph.Manager.AnimationManager
import co.aospa.glyph.Manager.SettingsManager
import co.aospa.glyph.R
import co.aospa.glyph.Utils.AnimationUtils
import co.aospa.glyph.Utils.InterfaceUtils
import co.aospa.glyph.Utils.ResourceUtils
import co.aospa.glyph.Utils.ServiceUtils
import co.aospa.glyph.ui.components.AppIcon
import co.aospa.glyph.ui.components.BusyIcon
import co.aospa.glyph.ui.components.Choice
import co.aospa.glyph.ui.components.ChoiceSheet
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.ConfirmDialog
import co.aospa.glyph.ui.components.FooterHint
import co.aospa.glyph.ui.components.GlyphDevicePreview
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.MainSwitchBar
import co.aospa.glyph.ui.components.PrimarySwitchPref
import co.aospa.glyph.ui.components.SwitchPref
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.components.rememberPreviewVisible
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.state.rememberTicker
import java.util.Locale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

object AnimType {
    const val NOTIFS = "NOTIFS"
    const val CALL = "CALL"
    const val FLIP = "FLIP"
}

private class AnimConfig(route: Route.Animation) {
    val type = route.type.uppercase()
    val pkg = route.pkg
    val channel = route.channel
    val contact = route.contact

    val isContact = contact.isNotEmpty()
    val isApp = pkg.isNotEmpty()
    val isChannel = isApp && channel.isNotEmpty()

    val valid = type in setOf(AnimType.NOTIFS, AnimType.CALL, AnimType.FLIP) &&
            !(isContact && type != AnimType.CALL) && !(channel.isNotEmpty() && !isApp)

    val isNotif = type == AnimType.NOTIFS
    val isCall = type == AnimType.CALL
    val isFlip = type == AnimType.FLIP
    val isGlobal = !isApp && !isContact

    val prefsName: String? = when {
        isNotif && isChannel -> SettingsManager.buildAppChannelPrefName(pkg, channel)
        isNotif && isApp -> SettingsManager.buildAppNotifsPrefName(pkg)
        isCall && isApp -> Constants.GLYPH_CALL_APP_PREF_PREFIX + pkg
        isCall && isContact -> Constants.GLYPH_CALL_CONTACT_PREF_PREFIX + contact
        else -> null
    }

    val enableKey = when (type) {
        AnimType.NOTIFS -> Constants.GLYPH_NOTIFS_SUB_ENABLE
        AnimType.CALL -> Constants.GLYPH_CALL_SUB_ENABLE
        else -> Constants.GLYPH_FLIP_SUB_ENABLE
    }
    val listKey = when (type) {
        AnimType.NOTIFS -> Constants.GLYPH_NOTIFS_SUB_ANIMATIONS
        AnimType.CALL -> Constants.GLYPH_CALL_SUB_ANIMATIONS
        else -> Constants.GLYPH_FLIP_SUB_ANIMATIONS
    }
    val reverseKey = when (type) {
        AnimType.NOTIFS -> Constants.GLYPH_NOTIFS_REVERSE_ANIMATION_ENABLE
        AnimType.CALL -> Constants.GLYPH_CALL_REVERSE_ANIMATION_ENABLE
        else -> Constants.GLYPH_FLIP_REVERSE_ANIMATION_ENABLE
    }
    val userPrefix =
        if (isCall) Constants.GLYPH_USER_CALL_CSV_PREFIX else Constants.GLYPH_USER_NOTIF_CSV_PREFIX

    val listDefault: String? = when (type) {
        AnimType.NOTIFS -> ResourceUtils.getString("glyph_settings_notifs_animations_default")
        AnimType.CALL -> ResourceUtils.getString("glyph_settings_call_animations_default")
        else -> null
    }

    val hasMainSwitch = isFlip || (isNotif && (isGlobal || isChannel)) || (isCall && !isContact)
    val hasDelete = (isNotif && isChannel) || (isCall && (isApp || isContact))
    val hasAppList = isGlobal && !isFlip

    fun prefs(ctx: Context): SharedPreferences =
        prefsName?.let { ctx.getSharedPreferences(it, Context.MODE_PRIVATE) }
            ?: PreferenceManager.getDefaultSharedPreferences(ctx)

    fun animation(): String = when {
        isNotif && isChannel -> SettingsManager.Notification.getChannelAnimation(pkg, channel)
        isNotif && isApp -> SettingsManager.getGlyphNotifsAnimation(pkg)
        isNotif -> SettingsManager.getGlyphNotifsAnimation()
        isCall && isContact -> SettingsManager.getGlyphCallAnimation(contact.toInt())
        isCall && isApp -> SettingsManager.getGlyphCallAnimation(pkg)
        isCall -> SettingsManager.getGlyphCallAnimation()
        else -> SettingsManager.getGlyphFlipAnimation().let {
            if (it == Constants.GLYPH_NOTIF_ANIMATION_ALTERNATE) SettingsManager.getGlyphNotifsAnimation() else it
        }
    }

    fun enabled(): Boolean = when {
        isNotif && isChannel -> SettingsManager.Notification.isChannelAnimationEnabled(pkg, channel)
        isNotif && isApp -> SettingsManager.isGlyphNotifsEnabled(pkg)
        isNotif -> SettingsManager.isGlyphNotifsEnabled()
        isCall && isApp -> SettingsManager.isGlyphCallEnabled(pkg)
        isCall -> SettingsManager.isGlyphCallEnabled()
        else -> SettingsManager.isGlyphFlipEnabled() && SettingsManager.isGlyphFlipAnimationEnabled()
    }

    fun setEnabled(state: Boolean) {
        when {
            isNotif && isChannel -> SettingsManager.Notification.setChannelAnimationEnabled(state, pkg, channel)
            isNotif && isApp -> SettingsManager.setGlyphNotifsEnabled(pkg, state)
            isNotif -> SettingsManager.setGlyphNotifsEnabled(state)
            isCall && isApp -> SettingsManager.setGlyphCallEnabled(pkg, state)
            isCall -> SettingsManager.setGlyphCallEnabled(state)
            else -> SettingsManager.setGlyphFlipEnabled(state)
        }
    }

    fun appEnabled(app: String) =
        if (isNotif) SettingsManager.isGlyphNotifsEnabled(app) else SettingsManager.isGlyphCallEnabled(app)

    fun setAppEnabled(app: String, state: Boolean) =
        if (isNotif) SettingsManager.setGlyphNotifsEnabled(app, state)
        else SettingsManager.setGlyphCallEnabled(app, state)

    fun appSummary(ctx: Context, app: String): String? {
        if (isNotif && !SettingsManager.Notification.isGlobalAppAnimationEnabled(app)) {
            val count = Data.ApplicationData.getApplication(ctx, app)?.channels()
                ?.count { SettingsManager.Notification.channelNotifsConfigExists(app, it.id) } ?: 0
            if (count == 0) return null
            return ctx.resources.getQuantityString(
                R.plurals.glyph_settings_notif_app_channel_count,
                count,
                count,
            )
        }
        val hasConfig =
            if (isNotif) SettingsManager.appHasGlyphNotifsConfig(app) else SettingsManager.appHasGlyphCallConfig(app)
        if (!hasConfig) return null
        val name = (if (isNotif) SettingsManager.getGlyphNotifsAnimation(app) else SettingsManager.getGlyphCallAnimation(app))
            .replace(userPrefix, "")
        val reversed =
            if (isNotif) SettingsManager.isGlyphNotifsAnimationReversed(app) else SettingsManager.isGlyphCallAnimationReversed(app)
        return if (reversed) "$name (${ctx.getString(R.string.glyph_settings_animation_is_reversed)})" else name
    }
}

private data class AppRow(
    val pkg: String,
    val label: String,
    val icon: Drawable?,
    val enabled: Boolean,
    val summary: String?,
)

private fun animationChoices(ctx: Context, cfg: AnimConfig): List<Choice> {
    val bundled = if (cfg.isCall) ResourceUtils.getBundledCallAnimations() else ResourceUtils.getBundledNotificationAnimations()
    val user = if (cfg.isCall) ResourceUtils.getUserCallAnimations() else ResourceUtils.getUserNotificationAnimations()
    val list = (bundled.map { Choice(it, it) } + user.map { Choice(cfg.userPrefix + it, it) })
        .sortedBy { it.label }
        .toMutableList()
    if (cfg.isFlip) {
        list.add(
            0,
            Choice(
                Constants.GLYPH_NOTIF_ANIMATION_ALTERNATE,
                ctx.getString(R.string.glyph_settings_flip_animation_option_follow_notification),
            ),
        )
        if (ResourceUtils.hasFlipCsv()) {
            list.add(0, Choice("flip", ctx.getString(R.string.glyph_settings_default_option)))
        }
    }
    return list
}

private fun defaultDialer(ctx: Context): String =
    ctx.packageManager.resolveActivity(Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName ?: ""

private data class HeaderMeta(
    val ready: Boolean = false,
    val appLabel: String? = null,
    val channelName: String? = null,
    val contactName: String? = null,
)

@Composable
fun AnimationScreen(route: Route.Animation) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val cfg = remember(route) { AnimConfig(route) }

    if (!cfg.valid) {
        LaunchedEffect(Unit) {
            InterfaceUtils.showToast(R.string.glyph_settings_invalid_parameters)
            navigator.pop()
        }
        return
    }

    val prefs = remember(cfg) { cfg.prefs(context) }
    val ticker = rememberTicker(
        prefFiles = listOfNotNull(cfg.prefsName),
        secureKeys = listOf(
            Constants.GLYPH_ENABLE, Constants.GLYPH_NOTIFS_ENABLE,
            Constants.GLYPH_CALL_ENABLE, Constants.GLYPH_FLIP_ENABLE,
        ),
    )
    val scope = rememberCoroutineScope()

    val headerMeta by produceState(
        initialValue = HeaderMeta(ready = !cfg.isApp && !cfg.isContact),
        key1 = cfg,
    ) {
        if (!cfg.isApp && !cfg.isContact) return@produceState
        value = withContext(Dispatchers.IO) {
            HeaderMeta(
                ready = true,
                appLabel = if (cfg.isApp) Data.ApplicationData.getApplication(context, cfg.pkg)?.label() ?: cfg.pkg else null,
                channelName = if (cfg.isChannel) Data.ApplicationData.Notification.getChannelName(context, cfg.pkg, cfg.channel) ?: "" else null,
                contactName = if (cfg.isContact) ResourceUtils.getContactName(context, cfg.contact) else null,
            )
        }
    }
    val appLabel = headerMeta.appLabel
    val channelName = headerMeta.channelName
    val contactName = headerMeta.contactName
    val choices by produceState<List<Choice>>(initialValue = emptyList(), key1 = cfg) {
        value = withContext(Dispatchers.IO) { animationChoices(context, cfg) }
    }

    LaunchedEffect(cfg, headerMeta, choices) {
        if (headerMeta.ready) {
            if (cfg.isContact && contactName == null) {
                context.getSharedPreferences(Constants.GLYPH_CALL_CONTACT_PREF_PREFIX + cfg.contact, Context.MODE_PRIVATE)
                    .edit().clear().apply()
                InterfaceUtils.showToast(R.string.glyph_settings_contact_missing)
                navigator.pop()
                return@LaunchedEffect
            }
            if (cfg.isChannel && channelName.isNullOrEmpty()) {
                navigator.pop()
                return@LaunchedEffect
            }
        }
        if (choices.isEmpty()) return@LaunchedEffect
        val editor = prefs.edit()
        val values = choices.map { it.value }
        val current = prefs.getString(cfg.listKey, null) ?: cfg.listDefault
        if (current == null || current !in values) {
            editor.putString(
                cfg.listKey,
                if (cfg.isFlip) SettingsManager.getGlyphFlipAnimation() else cfg.listDefault ?: "",
            )
        } else if (!prefs.contains(cfg.listKey)) {
            editor.putString(cfg.listKey, current)
        }
        if (!prefs.contains(cfg.reverseKey)) editor.putBoolean(cfg.reverseKey, false)
        if (cfg.prefsName != null && cfg.hasMainSwitch) editor.putBoolean(cfg.enableKey, cfg.enabled())
        if (cfg.isFlip && !prefs.contains(Constants.GLYPH_FLIP_SUB_RINGER_MODE)) {
            editor.putString(Constants.GLYPH_FLIP_SUB_RINGER_MODE, "-1")
        }
        editor.apply()
    }

    data class Snapshot(
        val enabled: Boolean,
        val mainChecked: Boolean,
        val value: String,
        val animation: String,
        val reverse: Boolean,
        val toneSync: Boolean,
        val flipPlay: Boolean,
        val ringer: String,
        val stopOnSilence: Boolean,
    )

    val snap = remember(ticker.value) {
        Snapshot(
            enabled = cfg.enabled(),
            mainChecked = if (cfg.isFlip) SettingsManager.isGlyphFlipEnabled() else cfg.enabled(),
            value = prefs.getString(cfg.listKey, null) ?: cfg.listDefault ?: SettingsManager.getGlyphFlipAnimation(),
            animation = cfg.animation(),
            reverse = prefs.getBoolean(cfg.reverseKey, false),
            toneSync = prefs.getBoolean(Constants.GLYPH_NOTIFS_TONE_SYNC, false),
            flipPlay = prefs.getBoolean(Constants.GLYPH_FLIP_SUB_ANIMATION_ENABLE, true),
            ringer = prefs.getString(Constants.GLYPH_FLIP_SUB_RINGER_MODE, "-1") ?: "-1",
            stopOnSilence = prefs.getBoolean(Constants.GLYPH_CALL_STOP_ON_SILENCE, true),
        )
    }
    val alternate = cfg.isFlip && snap.value == Constants.GLYPH_NOTIF_ANIMATION_ALTERNATE
    val playable by produceState(initialValue = true, key1 = snap.animation) {
        value = withContext(Dispatchers.IO) { isPreviewPlayable(snap.animation) }
    }

    var livePreview by remember { mutableStateOf<Job?>(null) }
    fun stopLivePreview() {
        livePreview?.cancel()
        livePreview = null
    }
    DisposableEffect(Unit) { onDispose { stopLivePreview() } }

    val cachedApps by produceState<Map<String, Data.ApplicationData>?>(initialValue = null, key1 = cfg) {
        if (!cfg.hasAppList) return@produceState
        val appContext = context.applicationContext
        value = withContext(Dispatchers.IO) {
            if (cfg.isCall) {
                Data.ApplicationData.getCallApps(appContext).toMutableMap().apply { remove(defaultDialer(context)) }
            } else {
                Data.ApplicationData.getNotificationApps(appContext)
            }
        }
    }

    var appRows by remember(cfg) { mutableStateOf<List<AppRow>?>(null) }
    LaunchedEffect(cfg, cachedApps, ticker.value) {
        val apps = cachedApps ?: return@LaunchedEffect
        appRows = withContext(Dispatchers.IO) {
            apps.map { (pkg, data) ->
                val on = cfg.appEnabled(pkg)
                AppRow(pkg, data.label() ?: pkg, data.icon(), on, if (on) cfg.appSummary(context, pkg) else null)
            }
        }
    }

    var appQuery by rememberSaveable(cfg.type) { mutableStateOf("") }
    val filteredAppRows = remember(appRows, appQuery) {
        val list = appRows ?: return@remember null
        val q = appQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) list
        else list.filter {
            it.label.lowercase(Locale.getDefault()).contains(q) ||
                it.pkg.lowercase(Locale.getDefault()).contains(q)
        }
    }

    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showRinger by rememberSaveable { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                navigator.push(Route.Animation(AnimType.CALL, contact = c.getString(0)))
            }
        }
    }

    val baseTitle = when {
        cfg.isFlip -> stringResource(R.string.glyph_settings_flip_toggle_title)
        cfg.isCall -> stringResource(R.string.glyph_settings_call_toggle_title)
        else -> stringResource(R.string.glyph_settings_notifs_toggle_title)
    }
    val subtitle = when {
        cfg.isChannel -> if (appLabel != null && !channelName.isNullOrEmpty()) "$appLabel · $channelName" else null
        cfg.isApp -> appLabel
        cfg.isContact -> contactName
        else -> null
    }

    val listState = rememberLazyListState()
    val previewVisible = rememberPreviewVisible(listState, "preview")

    GlyphScaffold(title = baseTitle, subtitle = subtitle, listState = listState) {
        if (playable) {
            item(key = "preview", contentType = "preview") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .animateItem(),
                ) {
                    GlyphDevicePreview(
                        animation = snap.animation,
                        play = snap.enabled,
                        reversed = snap.reverse && !alternate,
                        alternate = alternate,
                        visible = previewVisible,
                    )
                }
            }
        }

        if (cfg.hasMainSwitch) {
            item(key = "main_switch", contentType = "main_switch") {
                MainSwitchBar(
                    title = when {
                        cfg.isFlip -> stringResource(R.string.glyph_settings_flip_toggle_title)
                        cfg.isCall -> stringResource(R.string.glyph_settings_call_sub_toggle_title)
                        else -> stringResource(R.string.glyph_settings_notifs_sub_toggle_title)
                    },
                    checked = snap.mainChecked,
                    onCheckedChange = { checked ->
                        cfg.setEnabled(checked)
                        if (cfg.prefsName != null) prefs.edit().putBoolean(cfg.enableKey, checked).apply()
                        ServiceUtils.checkGlyphService()
                        ticker.bump()
                    },
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .animateItem(),
                )
            }
        }

        prefGroup("pattern") {
            if (cfg.isNotif && cfg.isGlobal) {
                item("tone_sync") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_notifs_ogg_sync_toggle_title),
                        summary = stringResource(R.string.glyph_settings_notifs_ogg_sync_toggle_summary),
                        icon = R.drawable.ic_sync,
                        checked = snap.toneSync,
                        onCheckedChange = {
                            prefs.edit().putBoolean(Constants.GLYPH_NOTIFS_TONE_SYNC, it).apply()
                            ServiceUtils.checkGlyphService()
                        },
                    )
                }
            }
            item("pattern") { shape ->
                ClickPref(
                    shape = shape,
                    title = when {
                        cfg.isFlip -> stringResource(R.string.glyph_settings_flip_sub_animations_title)
                        cfg.isNotif && cfg.isGlobal && snap.toneSync ->
                            stringResource(R.string.glyph_settings_sub_animations_title_sync_enabled)
                        else -> stringResource(R.string.glyph_settings_sub_animations_title)
                    },
                    summary = choices.firstOrNull { it.value == snap.value }?.label
                        ?: snap.value.replace(cfg.userPrefix, ""),
                    icon = R.drawable.ic_animation,
                    showChevron = true,
                    onClick = { showPicker = true },
                )
            }
            item("live") { shape ->
                val playing = livePreview != null
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_animations_live_preview_title),
                    summary = stringResource(
                        if (playing) R.string.glyph_settings_animations_live_preview_summary_stop
                        else R.string.glyph_settings_animations_live_preview_summary
                    ),
                    icon = R.drawable.ic_live,
                    leading = if (playing) ({ BusyIcon() }) else null,
                    onClick = {
                        if (playing) {
                            stopLivePreview()
                        } else {
                            val reverse = snap.reverse && !alternate
                            stopLivePreview()
                            val job = scope.launch(start = CoroutineStart.LAZY) {
                                try {
                                    delay(1000)
                                    runInterruptible(Dispatchers.IO) {
                                        AnimationManager.playCsv(context, cfg.animation(), false, reverse, alternate)
                                    }
                                } finally {
                                    if (livePreview === coroutineContext[Job]) livePreview = null
                                }
                            }
                            livePreview = job
                            job.start()
                        }
                    },
                )
            }
            if (cfg.isFlip) {
                item("flip_play") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_flip_sub_animation_toggle_title),
                        summary = stringResource(R.string.glyph_settings_flip_sub_animation_toggle_summary),
                        icon = R.drawable.ic_play,
                        checked = snap.flipPlay,
                        onCheckedChange = {
                            prefs.edit().putBoolean(Constants.GLYPH_FLIP_SUB_ANIMATION_ENABLE, it).apply()
                        },
                    )
                }
            }
            if (!alternate) {
                item("reverse") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_sub_animations_reverse_toggle_title),
                        summary = stringResource(R.string.glyph_settings_sub_animations_reverse_toggle_summary),
                        icon = R.drawable.ic_rewind,
                        checked = snap.reverse,
                        onCheckedChange = { prefs.edit().putBoolean(cfg.reverseKey, it).apply() },
                    )
                }
            }
            if (cfg.isFlip) {
                item("ringer") { shape ->
                    val entries = stringArrayResource(R.array.glyph_flip_ringer_mode_entries)
                    val values = stringArrayResource(R.array.glyph_flip_ringer_mode_values)
                    ClickPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_flip_ringer_mode_title),
                        summary = entries.getOrNull(values.indexOf(snap.ringer)),
                        icon = R.drawable.ic_notification_settings,
                        showChevron = true,
                        onClick = { showRinger = true },
                    )
                }
            }
            if (cfg.isCall && cfg.isGlobal) {
                item("stop_on_silence") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_call_stop_on_silence_toggle_title),
                        summary = stringResource(R.string.glyph_settings_call_stop_on_silence_toggle_summary),
                        icon = R.drawable.ic_ring_volume,
                        checked = snap.stopOnSilence,
                        onCheckedChange = {
                            prefs.edit().putBoolean(Constants.GLYPH_CALL_STOP_ON_SILENCE, it).apply()
                        },
                    )
                }
                item("contact") { shape ->
                    ClickPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_call_sub_contact_select_title),
                        summary = stringResource(R.string.glyph_settings_call_sub_contact_select_summary),
                        icon = R.drawable.ic_account_box,
                        showChevron = true,
                        onClick = { contactPicker.launch(null) },
                    )
                }
            }
        }

        if (cfg.isGlobal && !cfg.isFlip) {
            item(key = "hint", contentType = "hint") {
                FooterHint(
                    stringResource(
                        if (cfg.isCall) R.string.glyph_settings_call_additional_hint
                        else R.string.glyph_settings_notifs_additional_hint
                    ),
                    Modifier.animateItem(),
                )
            }
        }

        if (cfg.hasAppList) {
            val allRows = appRows
            val rows = filteredAppRows
            if (allRows == null || rows == null) {
                item(key = "apps_loading") {
                    Column(Modifier.fillMaxWidth().padding(32.dp)) {
                        LoadingIndicator(Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            } else if (allRows.isNotEmpty()) {
                if (allRows.size > 8) {
                    item(key = "apps_search", contentType = "search") {
                        OutlinedTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (appQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { appQuery = "" }) {
                                        Icon(
                                            Icons.Filled.Clear,
                                            contentDescription = stringResource(R.string.glyph_settings_clear_search),
                                        )
                                    }
                                }
                            } else null,
                            placeholder = { Text(stringResource(R.string.glyph_settings_app_list_search_hint)) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                if (rows.isEmpty() && appQuery.isNotBlank()) {
                    item(key = "apps_empty", contentType = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(R.string.glyph_settings_app_list_no_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { appQuery = "" },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(stringResource(R.string.glyph_settings_clear_search))
                            }
                        }
                    }
                } else if (rows.isNotEmpty()) {
                    prefGroup(
                        "apps",
                        if (cfg.isCall) R.string.glyph_settings_call_sub_title else R.string.glyph_settings_notifs_sub_title,
                    ) {
                        rows.forEach { row ->
                            item(row.pkg) { shape ->
                                PrimarySwitchPref(
                                    shape = shape,
                                    title = row.label,
                                    summary = row.summary,
                                    checked = row.enabled,
                                    leading = { AppIcon(row.icon, size = 36.dp) },
                                    onClick = {
                                        navigator.push(
                                            if (cfg.isNotif) Route.Channels(row.pkg)
                                            else Route.Animation(AnimType.CALL, pkg = row.pkg)
                                        )
                                    },
                                    onCheckedChange = {
                                        cfg.setAppEnabled(row.pkg, it)
                                        ticker.bump()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (cfg.hasDelete) {
            prefGroup("delete") {
                item("delete") { shape ->
                    ClickPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_delete_title),
                        icon = R.drawable.ic_delete_forever,
                        destructive = true,
                        onClick = { showDelete = true },
                    )
                }
            }
        }
    }

    if (showPicker) {
        ChoiceSheet(
            title = stringResource(R.string.glyph_settings_sub_animations_title),
            choices = choices,
            selected = snap.value,
            onSelect = { value ->
                val alt = cfg.isFlip && value == Constants.GLYPH_NOTIF_ANIMATION_ALTERNATE
                val name = if (alt) SettingsManager.getGlyphNotifsAnimation() else value
                if (name.startsWith(cfg.userPrefix) && !AnimationUtils.checkUserAnimation(name)) {
                    return@ChoiceSheet
                }
                prefs.edit().putString(cfg.listKey, value).apply()
                stopLivePreview()
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { isPreviewPlayable(name) }
                    if (!ok) {
                        InterfaceUtils.showToast(R.string.glyph_settings_user_animation_is_complex)
                    }
                }
                ticker.bump()
            },
            onDismiss = { showPicker = false },
        )
    }

    if (showRinger) {
        val entries = stringArrayResource(R.array.glyph_flip_ringer_mode_entries)
        val values = stringArrayResource(R.array.glyph_flip_ringer_mode_values)
        ChoiceSheet(
            title = stringResource(R.string.glyph_settings_flip_ringer_mode_title),
            choices = values.zip(entries).map { (v, l) -> Choice(v, l) },
            selected = snap.ringer,
            onSelect = { prefs.edit().putString(Constants.GLYPH_FLIP_SUB_RINGER_MODE, it).apply() },
            onDismiss = { showRinger = false },
        )
    }

    if (showDelete) {
        val target = when {
            cfg.isChannel -> "$appLabel ($channelName)"
            cfg.isApp -> appLabel
            else -> contactName
        } ?: ""
        ConfirmDialog(
            title = stringResource(R.string.glyph_settings_delete_confirm_title),
            text = stringResource(R.string.glyph_settings_delete_confirm_message, target),
            confirmText = stringResource(android.R.string.ok),
            icon = R.drawable.ic_delete_forever,
            destructive = true,
            onConfirm = {
                cfg.prefsName?.let { context.deleteSharedPreferences(it) }
                navigator.pop()
            },
            onDismiss = { showDelete = false },
        )
    }
}
