/*
 * Copyright (C) 2015 The CyanogenMod Project
 *               2017-2019 The LineageOS Project
 *               2020-2024 Paranoid Android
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

import android.content.Intent
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.Data
import co.aospa.glyph.Manager.AnimationManager
import co.aospa.glyph.Manager.GlyphScheduleManager
import co.aospa.glyph.Manager.SettingsManager
import co.aospa.glyph.Manager.StatusManager
import co.aospa.glyph.R
import co.aospa.glyph.Services.BatterySaverService
import co.aospa.glyph.Utils.AnimationUtils
import co.aospa.glyph.Utils.FileUtils
import co.aospa.glyph.Utils.ResourceUtils
import co.aospa.glyph.Utils.ServiceUtils
import co.aospa.glyph.ui.components.AppChoice
import co.aospa.glyph.ui.components.AppMultiChoiceSheet
import co.aospa.glyph.ui.components.Choice
import co.aospa.glyph.ui.components.ChoiceSheet
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.ConfirmDialog
import co.aospa.glyph.ui.components.GlyphDevicePreview
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.MainSwitchBar
import co.aospa.glyph.ui.components.PrefCard
import co.aospa.glyph.ui.components.PrefIcon
import co.aospa.glyph.ui.components.PrimarySwitchPref
import co.aospa.glyph.ui.components.SliderPref
import co.aospa.glyph.ui.components.SwitchPref
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.components.rememberPreviewVisible
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.state.rememberTicker
import java.io.File
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BRIGHTNESS_PREVIEW_TIMEOUT_MS = 3000L
private const val ACTION_UPDATE_MAIN_SWITCH = "co.aospa.glyph.UPDATE_MAIN_SWITCH"

private val mainHandler = Handler(Looper.getMainLooper())

private fun checkServicesSoon(delayMs: Long = 0) {
    mainHandler.postDelayed({ ServiceUtils.checkGlyphService() }, delayMs)
}

private data class MainState(
    val glyphEnabled: Boolean,
    val statusSummaryRes: Int?,
    val notifAccess: Boolean,
    val flip: Boolean,
    val call: Boolean,
    val notifs: Boolean,
    val autoBrightness: Boolean,
    val brightness: Int,
    val batterySaver: Boolean,
    val chargingLevel: Boolean,
    val powershare: Boolean,
    val volume: Boolean,
    val progress: Boolean,
    val progressMedia: Boolean,
    val mediaWhitelist: Set<String>,
    val mic: Boolean,
    val micWhitelist: Set<String>,
    val redLedMode: String,
    val visualizer: Boolean,
    val visualizerMode: String,
    val visualizerApps: Set<String>,
    val scheduleSummary: String,
    val heroAnimation: String,
)

private sealed interface PendingAccess {
    data object EnableNotifs : PendingAccess
    data object EnableProgress : PendingAccess
    data class Open(val route: Route) : PendingAccess
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val ticker = rememberTicker(
        secureKeys = listOf(
            Constants.GLYPH_ENABLE,
            Constants.GLYPH_CALL_ENABLE,
            Constants.GLYPH_NOTIFS_ENABLE,
            Constants.GLYPH_FLIP_ENABLE,
        ),
        broadcastAction = ACTION_UPDATE_MAIN_SWITCH,
    )

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            File(Environment.getExternalStorageDirectory(), Constants.GLYPH_USER_CALL_CSV_PATH).mkdirs()
            File(Environment.getExternalStorageDirectory(), Constants.GLYPH_USER_NOTIF_CSV_PATH).mkdirs()
        }
        if (!prefs.contains(Constants.GLYPH_AUTO_BRIGHTNESS_ENABLE) &&
            !ResourceUtils.getString("glyph_light_sensor").isNullOrBlank()
        ) {
            prefs.edit().putBoolean(Constants.GLYPH_AUTO_BRIGHTNESS_ENABLE, true).apply()
        }
        checkServicesSoon()
    }

    var brightnessPreviewJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            if (brightnessPreviewJob?.isActive == true) {
                brightnessPreviewJob?.cancel()
                Thread { AnimationManager.clearLEDs() }.start()
            }
        }
    }

    val s = remember(ticker.value) {
        val base = SettingsManager.isGlyphEnabledIgnoreSchedule()
        val effective = SettingsManager.isGlyphEnabled()
        val statusSummaryRes = when {
            base && !effective -> R.string.glyph_settings_summary_schedule
            StatusManager.isBatterySavingActive() -> R.string.glyph_settings_summary_battery_saving
            else -> null
        }
        val access = ServiceUtils.isNotificationServiceEnabled(context)
        MainState(
            glyphEnabled = base,
            statusSummaryRes = statusSummaryRes,
            notifAccess = access,
            flip = SettingsManager.isGlyphFlipEnabled(),
            call = SettingsManager.isGlyphCallEnabled(),
            notifs = SettingsManager.isGlyphNotifsEnabled() && access,
            autoBrightness = prefs.getBoolean(Constants.GLYPH_AUTO_BRIGHTNESS_ENABLE, true),
            brightness = SettingsManager.getGlyphBrightnessSetting(),
            batterySaver = prefs.getBoolean(Constants.GLYPH_BATTERY_SAVER_ENABLE, false),
            chargingLevel = prefs.getBoolean(Constants.GLYPH_CHARGING_LEVEL_ENABLE, false),
            powershare = prefs.getBoolean(Constants.GLYPH_CHARGING_POWERSHARE_ENABLE, false),
            volume = prefs.getBoolean(Constants.GLYPH_VOLUME_LEVEL_ENABLE, false),
            progress = prefs.getBoolean(Constants.GLYPH_PROGRESS_ENABLE, false),
            progressMedia = prefs.getBoolean(Constants.GLYPH_PROGRESS_MEDIA_ENABLE, false),
            mediaWhitelist = prefs.getStringSet(Constants.GLYPH_PROGRESS_MEDIA_WHITELIST, emptySet())!!.toSet(),
            mic = prefs.getBoolean(Constants.GLYPH_MIC_ACTIVITY_ENABLE, false),
            micWhitelist = prefs.getStringSet(Constants.GLYPH_MIC_ACTIVITY_WHITELIST, emptySet())!!.toSet(),
            redLedMode = prefs.getString(Constants.GLYPH_RED_LED_MODE, "0") ?: "0",
            visualizer = prefs.getBoolean(Constants.GLYPH_MUSIC_VISUALIZER_ENABLE, false),
            visualizerMode = prefs.getString(Constants.GLYPH_MUSIC_VISUALIZER_MODE, "0") ?: "0",
            visualizerApps = prefs.getStringSet(Constants.GLYPH_MUSIC_VISUALIZER_WHITELIST, emptySet())!!.toSet(),
            scheduleSummary = GlyphScheduleManager.getScheduleSummary(context),
            heroAnimation = SettingsManager.getGlyphNotifsAnimation(),
        )
    }

    var pendingAccess by remember { mutableStateOf<PendingAccess?>(null) }
    var askAccessFor by remember { mutableStateOf<PendingAccess?>(null) }
    var showPulseWarning by remember { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(ticker.value) {
        val pending = pendingAccess ?: return@LaunchedEffect
        if (!ServiceUtils.isNotificationServiceEnabled(context)) return@LaunchedEffect
        pendingAccess = null
        when (pending) {
            PendingAccess.EnableNotifs -> {
                SettingsManager.setGlyphNotifsEnabled(true)
                checkServicesSoon()
            }
            PendingAccess.EnableProgress -> {
                prefs.edit().putBoolean(Constants.GLYPH_PROGRESS_ENABLE, true).apply()
                ServiceUtils.startProgressService()
                checkServicesSoon(250)
            }
            is PendingAccess.Open -> navigator.push(pending.route)
        }
        ticker.bump()
    }

    fun requireAccess(then: PendingAccess, action: () -> Unit) {
        if (ServiceUtils.isNotificationServiceEnabled(context)) action() else askAccessFor = then
    }

    fun putBool(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        checkServicesSoon()
    }

    val on = s.glyphEnabled
    val levels = remember { Constants.getBrightnessLevels() }
    var sliderValue by remember { mutableFloatStateOf(s.brightness.toFloat()) }
    var draggingBrightness by remember { mutableStateOf(false) }
    LaunchedEffect(s.brightness, draggingBrightness) {
        if (!draggingBrightness) {
            sliderValue = s.brightness.toFloat()
        }
    }
    val listState = rememberLazyListState()
    val previewVisible = rememberPreviewVisible(listState, "preview")
    val previewPlayable by produceState(initialValue = true, key1 = s.heroAnimation) {
        value = withContext(Dispatchers.IO) { isPreviewPlayable(s.heroAnimation) }
    }

    GlyphScaffold(title = stringResource(R.string.glyph_settings_title), listState = listState) {
        item(key = "preview", contentType = "preview") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceBright,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GlyphDevicePreview(
                    animation = s.heroAnimation,
                    play = on && previewPlayable,
                    glowing = on,
                    visible = previewVisible,
                )
            }
        }
        item(key = "main_switch", contentType = "main_switch") {
            MainSwitchBar(
                title = stringResource(R.string.glyph_settings_enable),
                summary = s.statusSummaryRes?.let { stringResource(it) },
                checked = on,
                onCheckedChange = { checked ->
                    SettingsManager.enableGlyph(checked)
                    mainHandler.post {
                        ServiceUtils.checkGlyphService()
                        runCatching {
                            context.sendBroadcast(
                                Intent("co.aospa.glyph.UPDATE_TORCH_TILE").setPackage(context.packageName)
                            )
                        }
                        ticker.bump()
                    }
                    ticker.bump()
                },
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
        }

        prefGroup("lights") {
            if (!ResourceUtils.getString("glyph_light_sensor").isNullOrBlank()) {
                item("auto_brightness") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_auto_brightness_toggle_title),
                        summary = stringResource(R.string.glyph_settings_auto_brightness_toggle_summary),
                        icon = R.drawable.ic_auto_brightness,
                        checked = s.autoBrightness,
                        enabled = on,
                        onCheckedChange = { putBool(Constants.GLYPH_AUTO_BRIGHTNESS_ENABLE, it) },
                    )
                }
            }
            item("brightness") { shape ->
                val currentStep = sliderValue.roundToInt().coerceIn(1, levels.size)
                SliderPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_brightness),
                    icon = R.drawable.ic_light_filled,
                    value = sliderValue,
                    valueRange = 1f..levels.size.toFloat(),
                    steps = (levels.size - 2).coerceAtLeast(0),
                    enabled = on && !s.autoBrightness,
                    valueLabel = "$currentStep / ${levels.size}",
                    onValueChange = { v ->
                        draggingBrightness = true
                        val step = v.roundToInt().coerceIn(1, levels.size)
                        val prevStep = sliderValue.roundToInt().coerceIn(1, levels.size)
                        sliderValue = v
                        if (step != prevStep) {
                            prefs.edit().putInt(Constants.GLYPH_BRIGHTNESS, step).apply()
                            if (SettingsManager.isGlyphEnabled()) {
                                val raw = levels[step - 1]
                                brightnessPreviewJob?.cancel()
                                brightnessPreviewJob = scope.launch {
                                    withContext(Dispatchers.IO) {
                                        if (StatusManager.isGlyphIdle()) {
                                            FileUtils.writeAllLed(raw)
                                        }
                                    }
                                    delay(BRIGHTNESS_PREVIEW_TIMEOUT_MS)
                                    withContext(Dispatchers.IO) {
                                        AnimationManager.clearLEDs()
                                    }
                                }
                            }
                        }
                    },
                    onValueChangeFinished = {
                        draggingBrightness = false
                        sliderValue = sliderValue.roundToInt().coerceIn(1, levels.size).toFloat()
                        checkServicesSoon()
                    },
                )
            }
            item("battery_saver") { shape ->
                SwitchPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_battery_saver_toggle_title),
                    summary = stringResource(R.string.glyph_settings_battery_saver_toggle_summary),
                    icon = R.drawable.ic_battery_plus,
                    checked = s.batterySaver,
                    onCheckedChange = {
                        prefs.edit().putBoolean(Constants.GLYPH_BATTERY_SAVER_ENABLE, it).apply()
                        runCatching {
                            context.startService(
                                Intent(context, BatterySaverService::class.java)
                                    .setAction("co.aospa.glyph.UPDATE_BATTERY_SAVER")
                                    .putExtra("status", it)
                            )
                        }
                        checkServicesSoon()
                    },
                )
            }
        }

        prefGroup("events", R.string.glyph_settings_category_events) {
            item("notifs") { shape ->
                PrimarySwitchPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_notifs_toggle_title),
                    summary = stringResource(R.string.glyph_settings_notifs_toggle_summary),
                    icon = R.drawable.ic_notification_alert,
                    checked = s.notifs,
                    enabled = on,
                    onClick = {
                        val route = Route.Animation(AnimType.NOTIFS)
                        requireAccess(PendingAccess.Open(route)) { navigator.push(route) }
                    },
                    onCheckedChange = { checked ->
                        if (checked) {
                            requireAccess(PendingAccess.EnableNotifs) {
                                SettingsManager.setGlyphNotifsEnabled(true)
                                checkServicesSoon()
                            }
                        } else {
                            SettingsManager.setGlyphNotifsEnabled(false)
                            checkServicesSoon()
                        }
                        ticker.bump()
                    },
                )
            }
            item("essential") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_notifs_sub_essential_title),
                    summary = stringResource(R.string.glyph_settings_notifs_sub_essential_summary),
                    icon = R.drawable.ic_essential_notification,
                    enabled = on,
                    showChevron = true,
                    onClick = {
                        requireAccess(PendingAccess.Open(Route.EssentialRules)) {
                            navigator.push(Route.EssentialRules)
                        }
                    },
                )
            }
            item("call") { shape ->
                PrimarySwitchPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_call_toggle_title),
                    summary = stringResource(R.string.glyph_settings_call_toggle_summary),
                    icon = R.drawable.ic_ring_volume,
                    checked = s.call,
                    enabled = on,
                    onClick = { navigator.push(Route.Animation(AnimType.CALL)) },
                    onCheckedChange = {
                        SettingsManager.setGlyphCallEnabled(it)
                        checkServicesSoon()
                        ticker.bump()
                    },
                )
            }
            item("flip") { shape ->
                PrimarySwitchPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_flip_toggle_title),
                    summary = stringResource(R.string.glyph_settings_flip_toggle_summary),
                    icon = R.drawable.ic_flip,
                    checked = s.flip,
                    enabled = on,
                    onClick = { navigator.push(Route.Animation(AnimType.FLIP)) },
                    onCheckedChange = {
                        SettingsManager.setGlyphFlipEnabled(it)
                        checkServicesSoon()
                        ticker.bump()
                    },
                )
            }
        }

        prefGroup("indicators", R.string.glyph_settings_category_indicators) {
            if (!Constants.Device.isPhone2a()) {
                item("charging_level") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_charging_level_title),
                        summary = stringResource(R.string.glyph_settings_charging_level_summary),
                        icon = R.drawable.ic_battery_charging,
                        checked = s.chargingLevel,
                        enabled = on,
                        onCheckedChange = { putBool(Constants.GLYPH_CHARGING_LEVEL_ENABLE, it) },
                    )
                }
                if (Constants.isPowershareSupported()) {
                    item("powershare") { shape ->
                        SwitchPref(
                            shape = shape,
                            title = stringResource(R.string.glyph_settings_charging_powershare_title),
                            summary = stringResource(R.string.glyph_settings_charging_powershare_summary),
                            icon = R.drawable.ic_reverse_charging,
                            checked = s.powershare,
                            enabled = on,
                            onCheckedChange = { putBool(Constants.GLYPH_CHARGING_POWERSHARE_ENABLE, it) },
                        )
                    }
                }
            }
            if (!Constants.Device.isPhone1()) {
                item("volume") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_volume_level_toggle_title),
                        summary = stringResource(R.string.glyph_settings_volume_level_toggle_summary),
                        icon = R.drawable.ic_volume,
                        checked = s.volume,
                        enabled = on,
                        onCheckedChange = { putBool(Constants.GLYPH_VOLUME_LEVEL_ENABLE, it) },
                    )
                }
                item("progress") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_progress_toggle_title),
                        summary = stringResource(R.string.glyph_settings_progress_toggle_summary),
                        icon = R.drawable.ic_progress,
                        checked = s.progress,
                        enabled = on,
                        onCheckedChange = { checked ->
                            if (checked) {
                                requireAccess(PendingAccess.EnableProgress) {
                                    prefs.edit().putBoolean(Constants.GLYPH_PROGRESS_ENABLE, true).apply()
                                    ServiceUtils.startProgressService()
                                    checkServicesSoon(250)
                                }
                            } else {
                                prefs.edit().putBoolean(Constants.GLYPH_PROGRESS_ENABLE, false).apply()
                                ServiceUtils.checkGlyphService()
                            }
                        },
                    )
                }
                if (s.progress) {
                    item("progress_media") { shape ->
                        SwitchPref(
                            shape = shape,
                            title = stringResource(R.string.glyph_settings_progress_media_toggle_title),
                            summary = stringResource(R.string.glyph_settings_progress_media_toggle_summary),
                            icon = R.drawable.ic_volume_media,
                            checked = s.progressMedia,
                            enabled = on,
                            onCheckedChange = {
                                prefs.edit().putBoolean(Constants.GLYPH_PROGRESS_MEDIA_ENABLE, it).apply()
                                checkServicesSoon(100)
                            },
                        )
                    }
                    if (s.progressMedia) {
                        item("progress_media_apps") { shape ->
                            ClickPref(
                                shape = shape,
                                title = stringResource(R.string.glyph_settings_progress_media_app_whitelist_title),
                                summary = whitelistSummary(
                                    s.mediaWhitelist,
                                    stringResource(R.string.glyph_settings_progress_media_app_whitelist_summary),
                                ),
                                icon = R.drawable.ic_app_registration,
                                enabled = on,
                                showChevron = true,
                                onClick = { sheet = "media_apps" },
                            )
                        }
                    }
                }
            }
        }

        if (Constants.Device.isPhone2() || Constants.Device.isPhone1()) {
            prefGroup("red_led", R.string.glyph_settings_red_led_title) {
                item("mic") { shape ->
                    SwitchPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_mic_activity_toggle_title),
                        summary = stringResource(R.string.glyph_settings_mic_activity_toggle_summary),
                        icon = R.drawable.ic_mic,
                        checked = s.mic,
                        enabled = on,
                        onCheckedChange = { putBool(Constants.GLYPH_MIC_ACTIVITY_ENABLE, it) },
                    )
                }
                if (s.mic) {
                    item("mic_apps") { shape ->
                        ClickPref(
                            shape = shape,
                            title = stringResource(R.string.glyph_settings_mic_activity_whitelist_title),
                            summary = whitelistSummary(
                                s.micWhitelist,
                                stringResource(R.string.glyph_settings_mic_activity_whitelist_summary),
                            ),
                            icon = R.drawable.ic_app_registration,
                            enabled = on,
                            showChevron = true,
                            onClick = { sheet = "mic_apps" },
                        )
                    }
                    item("red_led_mode") { shape ->
                        RedLedModePref(
                            shape = shape,
                            selected = s.redLedMode,
                            enabled = on,
                            onSelect = {
                                prefs.edit().putString(Constants.GLYPH_RED_LED_MODE, it).apply()
                                checkServicesSoon()
                            },
                        )
                    }
                }
            }
        }

        prefGroup("visualizer", R.string.glyph_settings_music_visualizer_title) {
            item("visualizer") { shape ->
                SwitchPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_music_visualizer_toggle_title),
                    summary = stringResource(R.string.glyph_settings_music_visualizer_toggle_summary),
                    icon = R.drawable.ic_music_visualizer,
                    checked = s.visualizer,
                    enabled = on,
                    onCheckedChange = { checked ->
                        if (checked && SettingsManager.Pulse.isAnyPulseEnabled()) {
                            showPulseWarning = true
                        } else {
                            putBool(Constants.GLYPH_MUSIC_VISUALIZER_ENABLE, checked)
                        }
                    },
                )
            }
            if (s.visualizer) {
                item("visualizer_mode") { shape ->
                    val entries = stringArrayResource(R.array.glyph_music_visualizer_mode_entries)
                    val values = stringArrayResource(R.array.glyph_music_visualizer_mode_values)
                    ClickPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_music_visualizer_mode_title),
                        summary = entries.getOrNull(values.indexOf(s.visualizerMode)),
                        icon = R.drawable.ic_tune,
                        enabled = on,
                        showChevron = true,
                        onClick = { sheet = "visualizer_mode" },
                    )
                }
                item("visualizer_apps") { shape ->
                    ClickPref(
                        shape = shape,
                        title = stringResource(R.string.glyph_settings_music_visualizer_apps_title),
                        summary = whitelistSummary(
                            s.visualizerApps,
                            stringResource(R.string.glyph_settings_music_visualizer_apps_summary_all),
                        ),
                        icon = R.drawable.ic_app_registration,
                        enabled = on,
                        showChevron = true,
                        onClick = { sheet = "visualizer_apps" },
                    )
                }
            }
        }

        prefGroup("more", R.string.glyph_settings_misc_title) {
            item("schedule") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_schedule_title),
                    summary = s.scheduleSummary,
                    icon = R.drawable.ic_schedule,
                    showChevron = true,
                    onClick = { navigator.push(Route.Schedule) },
                )
            }
            item("utilities") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_utilities_title),
                    summary = stringResource(R.string.glyph_settings_utilities_summary),
                    icon = R.drawable.ic_build,
                    showChevron = true,
                    onClick = { navigator.push(Route.Utilities) },
                )
            }
        }
    }

    askAccessFor?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.glyph_settings_notifs_permission_dialog_title),
            text = stringResource(R.string.glyph_settings_notifs_permission_dialog_message),
            confirmText = stringResource(android.R.string.ok),
            icon = R.drawable.ic_notification_alert,
            onConfirm = {
                pendingAccess = target
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            onDismiss = { askAccessFor = null },
        )
    }

    if (showPulseWarning) {
        ConfirmDialog(
            title = stringResource(R.string.glyph_settings_music_visualizer_warning_title),
            text = stringResource(R.string.glyph_settings_music_visualizer_warning_message),
            confirmText = stringResource(R.string.glyph_settings_music_visualizer_disable_pulse),
            icon = R.drawable.ic_music_visualizer,
            onConfirm = { putBool(Constants.GLYPH_MUSIC_VISUALIZER_ENABLE, true) },
            onDismiss = { showPulseWarning = false },
        )
    }

    when (sheet) {
        "media_apps" -> AppMultiChoiceSheet(
            title = stringResource(R.string.glyph_settings_progress_media_app_whitelist_title),
            initial = s.mediaWhitelist,
            loader = { Data.ApplicationData.getMediaApps(context.applicationContext).toChoices() },
            onConfirm = {
                prefs.edit().putStringSet(Constants.GLYPH_PROGRESS_MEDIA_WHITELIST, it).apply()
                checkServicesSoon()
            },
            onDismiss = { sheet = null },
        )
        "mic_apps" -> AppMultiChoiceSheet(
            title = stringResource(R.string.glyph_settings_mic_activity_whitelist_title),
            initial = s.micWhitelist,
            loader = { Data.ApplicationData.getMicApps(context.applicationContext).toChoices() },
            onConfirm = {
                prefs.edit().putStringSet(Constants.GLYPH_MIC_ACTIVITY_WHITELIST, it).apply()
                checkServicesSoon()
            },
            onDismiss = { sheet = null },
        )
        "visualizer_apps" -> AppMultiChoiceSheet(
            title = stringResource(R.string.glyph_settings_music_visualizer_apps_title),
            initial = s.visualizerApps,
            loader = { Data.ApplicationData.getMediaApps(context.applicationContext).toChoices() },
            onConfirm = {
                prefs.edit().putStringSet(Constants.GLYPH_MUSIC_VISUALIZER_WHITELIST, it).apply()
            },
            onDismiss = { sheet = null },
        )
        "visualizer_mode" -> {
            val entries = stringArrayResource(R.array.glyph_music_visualizer_mode_entries)
            val values = stringArrayResource(R.array.glyph_music_visualizer_mode_values)
            ChoiceSheet(
                title = stringResource(R.string.glyph_settings_music_visualizer_mode_title),
                choices = values.zip(entries).map { (v, l) -> Choice(v, l) },
                selected = s.visualizerMode,
                onSelect = {
                    prefs.edit().putString(Constants.GLYPH_MUSIC_VISUALIZER_MODE, it).apply()
                    checkServicesSoon()
                },
                onDismiss = { sheet = null },
            )
        }
    }
}

internal fun Map<String, Data.ApplicationData>.toChoices(): List<AppChoice> =
    map { (pkg, d) -> AppChoice(pkg, d.label() ?: pkg, d.icon()) }

@Composable
private fun whitelistSummary(selected: Set<String>, fallback: String): String {
    val context = LocalContext.current
    if (selected.isEmpty()) return fallback
    val summary by produceState(initialValue = "", key1 = selected) {
        value = withContext(Dispatchers.IO) {
            selected.map { pkg ->
                runCatching {
                    context.packageManager.getApplicationInfo(pkg, 0)
                        .loadLabel(context.packageManager).toString()
                }.getOrDefault(pkg)
            }.sorted().joinToString(", ")
        }
    }
    return summary
}

@Composable
private fun RedLedModePref(
    shape: Shape,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val entries = stringArrayResource(R.array.glyph_red_led_mode_entries)
    val values = stringArrayResource(R.array.glyph_red_led_mode_values)
    PrefCard(shape) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrefIcon(R.drawable.ic_light_filled, enabled = enabled, active = enabled)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.glyph_settings_red_led_mode_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                values.forEachIndexed { index, value ->
                    ToggleButton(
                        checked = value == selected,
                        onCheckedChange = { onSelect(value) },
                        enabled = enabled,
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            values.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton },
                    ) {
                        Text(
                            text = entries.getOrElse(index) { value },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

internal fun isPreviewPlayable(animation: String?): Boolean {
    if (animation.isNullOrEmpty()) return false
    if (!animation.startsWith(Constants.GLYPH_USER_NOTIF_CSV_PREFIX) &&
        !animation.startsWith(Constants.GLYPH_USER_CALL_CSV_PREFIX)
    ) return true
    return runCatching {
        val csv = String(ResourceUtils.getAnimation(animation).readAllBytes(), StandardCharsets.UTF_8)
        !AnimationUtils.isAnimationComplex(csv)
    }.getOrDefault(true)
}
