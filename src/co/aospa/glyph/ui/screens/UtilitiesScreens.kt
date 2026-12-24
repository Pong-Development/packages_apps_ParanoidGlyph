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

import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.Manager.AnimationManager
import co.aospa.glyph.R
import co.aospa.glyph.Utils.AnimationUtils
import co.aospa.glyph.Utils.InterfaceUtils
import co.aospa.glyph.Utils.OGGParser
import co.aospa.glyph.Utils.ResourceUtils
import co.aospa.glyph.ui.components.BusyIcon
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.ConfirmDialog
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.InfoPref
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private const val TAG = "GlyphUtilities"
private const val KEY_DEVICE = "Device"
private const val KEY_LENGTH = "Length"
private const val KEY_FILENAME = "Filename"
private const val KEY_CSV = "csv"

private val CSV_MIME = arrayOf("text/csv", "text/comma-separated-values")
private val OGG_MIME = arrayOf("audio/ogg", "application/ogg")

private data class Report(val title: String, val body: String, @DrawableRes val icon: Int)

@Composable
fun UtilitiesScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<Report?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    val pickCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "csv"
        scope.launch {
            report = withContext(Dispatchers.IO) {
                try {
                    val csv = context.contentResolver.openInputStream(uri)!!.use {
                        String(it.readAllBytes(), StandardCharsets.UTF_8)
                    }
                    val results = AnimationUtils.validateAnimationWithList(csv).toMutableList()
                    val title = if (results.isEmpty()) {
                        results += context.getString(R.string.glyph_utilities_csv_no_errors)
                        context.getString(R.string.glyph_utilities_csv_results_title)
                    } else {
                        context.resources.getQuantityString(
                            R.plurals.glyph_utilities_csv_errors_found,
                            results.size,
                            results.size,
                        )
                    }
                    results.add(
                        0,
                        context.getString(
                            R.string.glyph_utilities_csv_reading_file,
                            ResourceUtils.getFileName(context, uri) ?: "",
                        ),
                    )
                    Report(title, results.joinToString("\n"), R.drawable.ic_csv)
                } catch (e: Exception) {
                    Log.w(TAG, e)
                    Report(context.getString(R.string.glyph_utilities_csv_read_error), "", R.drawable.ic_csv)
                }
            }
            busy = null
        }
    }

    val pickOgg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "ogg"
        scope.launch {
            val meta = withContext(Dispatchers.IO) {
                try {
                    val csv = context.contentResolver.openInputStream(uri)!!.use { OGGParser(it).animation }
                    mapOf(
                        KEY_FILENAME to (ResourceUtils.getFileName(context, uri) ?: ""),
                        KEY_DEVICE to AnimationUtils.getDevice(csv),
                        KEY_LENGTH to Math.round(AnimationUtils.calcAnimPlaytime(csv)).toString(),
                        KEY_CSV to csv,
                    )
                } catch (e: Exception) {
                    Log.w(TAG, e)
                    null
                }
            }
            busy = null
            if (meta == null) {
                report = Report(context.getString(R.string.glyph_utilities_ogg_parse_error), "", R.drawable.ic_file_open)
            } else {
                AnimationUtils.Holder.oggMeta.setMap(HashMap(meta))
                navigator.push(Route.OggInfo)
            }
        }
    }

    GlyphScaffold(title = stringResource(R.string.glyph_settings_utilities_title)) {
        prefGroup("tools") {
            item("validate") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_utilities_validate_csv_title),
                    summary = stringResource(R.string.glyph_utilities_validate_csv_summary),
                    icon = R.drawable.ic_csv,
                    leading = if (busy == "csv") ({ BusyIcon() }) else null,
                    enabled = busy == null,
                    showChevron = busy != "csv",
                    onClick = { pickCsv.launch(CSV_MIME) },
                )
            }
            item("read") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_utilities_read_ogg_title),
                    summary = stringResource(R.string.glyph_settings_utilities_read_ogg_summary),
                    icon = R.drawable.ic_file_open,
                    leading = if (busy == "ogg") ({ BusyIcon() }) else null,
                    enabled = busy == null,
                    showChevron = busy != "ogg",
                    onClick = { pickOgg.launch(OGG_MIME) },
                )
            }
        }
    }

    report?.let {
        ConfirmDialog(
            title = it.title,
            text = it.body.ifEmpty { null },
            confirmText = stringResource(android.R.string.ok),
            icon = it.icon,
            onConfirm = {},
            onDismiss = { report = null },
            dismissText = null,
        )
    }
}

private fun uniqueFile(directory: String, filename: String): File {
    val dot = filename.lastIndexOf('.')
    val name = if (dot != -1) filename.substring(0, dot) else filename
    val ext = if (dot != -1) filename.substring(dot) else ""
    var file = File(directory, filename)
    var counter = 1
    while (file.exists()) {
        file = File(directory, "$name($counter)$ext")
        counter++
    }
    return file
}

@Composable
fun OggInfoScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val meta = remember { AnimationUtils.Holder.oggMeta.getMap()?.let { HashMap(it) } }

    if (meta == null) {
        LaunchedEffect(Unit) { navigator.pop() }
        return
    }
    DisposableEffect(Unit) { onDispose { AnimationUtils.Holder.oggMeta.clear() } }

    val csv = meta[KEY_CSV] ?: ""
    val fileName = meta[KEY_FILENAME] ?: ""
    val baseName = fileName.substringBeforeLast('.', fileName)
    val compatible = remember(csv) { runCatching { AnimationUtils.isCompatible(csv) }.getOrDefault(false) }

    var livePreview by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { livePreview?.cancel() } }
    var exported by remember { mutableStateOf(setOf<String>()) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)!!.use {
                        it.write(csv.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to save file", e)
                    false
                }
            }
            if (saved) {
                InterfaceUtils.showToast(context.getString(R.string.file_export_complete_message))
            }
        }
    }

    fun quickExport(key: String, path: String) {
        scope.launch {
            val target = withContext(Dispatchers.IO) {
                val file = uniqueFile("${Environment.getExternalStorageDirectory()}/$path", "$baseName.csv")
                try {
                    file.parentFile?.mkdirs()
                    file.writeText(csv)
                    file
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to quick-export file", e)
                    null
                }
            }
            if (target != null) {
                exported = exported + key
                InterfaceUtils.showToast(context.getString(R.string.ogg_csv_export_complete_message_start) + " " + target)
            } else {
                InterfaceUtils.showToast(R.string.glyph_utilities_file_save_error)
            }
        }
    }

    val deviceLabel = stringResource(
        when (meta[KEY_DEVICE]) {
            Constants.Device.PHONE1 -> R.string.metadata_device_phone1_proper
            Constants.Device.PHONE2 -> R.string.metadata_device_phone2_proper
            Constants.Device.PHONE2A -> R.string.metadata_device_phone2a_proper
            Constants.Device.PHONE3A -> R.string.metadata_device_phone3a_proper
            else -> R.string.metadata_device_unsupported
        }
    )
    val duration = remember(meta) {
        meta[KEY_LENGTH]?.toLongOrNull()?.let { AnimationUtils.toReadableDuration(it) } ?: ""
    }

    GlyphScaffold(title = stringResource(R.string.glyph_ogg_metadata_title), subtitle = fileName) {
        prefGroup("meta") {
            item("filename") { shape ->
                InfoPref(shape, stringResource(R.string.metadata_filename), fileName, R.drawable.ic_file_open)
            }
            item("device") { shape ->
                InfoPref(shape, stringResource(R.string.metadata_device), deviceLabel, R.drawable.ic_android)
            }
            item("length") { shape ->
                InfoPref(shape, stringResource(R.string.metadata_pattern_duration), duration, R.drawable.ic_hourglass_bottom)
            }
        }
        prefGroup("preview") {
            item("live") { shape ->
                val playing = livePreview != null
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_animations_live_preview_title),
                    summary = stringResource(
                        when {
                            !compatible -> R.string.glyph_settings_user_animation_incompatible
                            playing -> R.string.glyph_settings_animations_live_preview_summary_stop
                            else -> R.string.glyph_settings_animations_live_preview_summary
                        }
                    ),
                    icon = R.drawable.ic_live,
                    leading = if (playing) ({ BusyIcon() }) else null,
                    enabled = compatible,
                    onClick = {
                        if (playing) {
                            livePreview?.cancel()
                            livePreview = null
                        } else {
                            livePreview?.cancel()
                            val job = scope.launch(start = CoroutineStart.LAZY) {
                                try {
                                    delay(1000)
                                    runInterruptible(Dispatchers.IO) { AnimationManager.playExternalCsv(csv, fileName) }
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
        }
        prefGroup("export") {
            item("export") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_utilities_export_csv_from_ogg_title),
                    summary = stringResource(R.string.glyph_settings_utilities_export_csv_from_ogg_summary),
                    icon = R.drawable.ic_file_save,
                    showChevron = true,
                    onClick = { saveLauncher.launch("$baseName.csv") },
                )
            }
            if (compatible) {
                listOf(
                    Triple("call", R.string.ogg_csv_export_call_animation, R.drawable.ic_add_call) to
                            Constants.GLYPH_USER_CALL_CSV_PATH,
                    Triple("notif", R.string.ogg_csv_export_notification_animation, R.drawable.ic_notification_add) to
                            Constants.GLYPH_USER_NOTIF_CSV_PATH,
                ).forEach { (info, path) ->
                    val (key, title, icon) = info
                    item(key) { shape ->
                        val done = key in exported
                        ClickPref(
                            shape = shape,
                            title = stringResource(title),
                            summary = if (done) stringResource(R.string.file_already_exported_summary) else null,
                            icon = icon,
                            enabled = !done,
                            onClick = { quickExport(key, path) },
                        )
                    }
                }
            }
        }
    }
}
