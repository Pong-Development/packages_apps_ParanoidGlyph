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

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.Data
import co.aospa.glyph.R
import co.aospa.glyph.ui.components.AppMultiChoiceSheet
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.ConfirmDialog
import co.aospa.glyph.ui.components.FooterHint
import co.aospa.glyph.ui.components.GlyphEmblem
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.PrefCard
import co.aospa.glyph.ui.components.PrefIcon
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.state.rememberTicker
import co.aospa.glyph.ui.theme.GlyphShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun ruleSummary(ctx: Context, rule: Data.EssentialRule): String {
    val apps = rule.packages().size
    val words = rule.keywords().size
    val appsText = if (apps > 0) {
        ctx.resources.getQuantityString(R.plurals.glyph_settings_essential_rule_app_count, apps, apps)
    } else {
        ctx.getString(R.string.glyph_settings_essential_rule_any_apps)
    }
    val wordsText = if (words > 0) {
        ctx.resources.getQuantityString(R.plurals.glyph_settings_essential_rule_keyword_count, words, words)
    } else {
        ctx.getString(R.string.glyph_settings_essential_rule_any_keywords)
    }
    return ctx.getString(R.string.glyph_settings_essential_rule_summary, appsText, wordsText)
}

@Composable
fun EssentialRulesScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val ticker = rememberTicker()
    var rulesVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val listener = Runnable { rulesVersion++ }
        Data.EssentialRule.addListener(listener)
        onDispose { Data.EssentialRule.removeListener(listener) }
    }
    val rules = remember(ticker.value, rulesVersion) { Data.EssentialRule.getRules() }

    GlyphScaffold(
        title = stringResource(R.string.glyph_settings_notifs_sub_essential_title),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navigator.push(Route.RuleEditor()) },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(stringResource(R.string.glyph_settings_essential_rule_editor_new_rule_title))
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) {
        if (rules.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.glyph_settings_essential_rule_list_no_rules_title),
                    summary = stringResource(R.string.glyph_settings_essential_rule_list_no_rules_summary),
                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                )
            }
        } else {
            prefGroup("rules", R.string.glyph_settings_essential_rules_category_title) {
                rules.forEach { rule ->
                    item(rule.ruleId()) { shape ->
                        ClickPref(
                            shape = shape,
                            title = rule.name() ?: "",
                            summary = ruleSummary(context, rule),
                            icon = R.drawable.ic_stack_star,
                            showChevron = true,
                            onClick = { navigator.push(Route.RuleEditor(rule.ruleId())) },
                        )
                    }
                }
            }
            item(key = "fab_space") { Spacer(Modifier.height(88.dp)) }
        }
    }
}

@Composable
private fun EmptyState(title: String, summary: String, modifier: Modifier = Modifier) {
    val twist = remember { Animatable(-2 * GlyphShape.LOBE_DEGREES) }
    val slowSpatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        twist.animateTo(0f, slowSpatial)
    }
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlyphEmblem(
            icon = R.drawable.ic_essential_notification,
            size = 112.dp,
            modifier = Modifier.graphicsLayer { rotationZ = twist.value },
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun parseKeywords(raw: String): LinkedHashSet<String> =
    raw.split(",").map { it.trim() }.filterTo(LinkedHashSet()) { it.isNotEmpty() }

@Composable
fun RuleEditorScreen(route: Route.RuleEditor) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val ruleId = route.ruleId.takeIf { it != "0" } ?: ""
    val existing = ruleId.isNotEmpty()
    val prefName = Constants.Essential.GLYPH_ESSENTIAL_RULE_PREFIX + ruleId

    val initial = remember(ruleId) {
        if (!existing) Triple("", emptySet<String>(), "")
        else {
            val sp = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            Triple(
                sp.getString(Constants.Essential.GLYPH_ESSENTIAL_RULE_NAME, "") ?: "",
                sp.getStringSet(Constants.Essential.GLYPH_ESSENTIAL_RULE_PACKAGES, emptySet())!!.toSet(),
                sp.getStringSet(Constants.Essential.GLYPH_ESSENTIAL_RULE_KEYWORDS, emptySet())!!.joinToString(", "),
            )
        }
    }
    var name by rememberSaveable { mutableStateOf(initial.first) }
    var packages by rememberSaveable { mutableStateOf(initial.second.toList()) }
    var keywords by rememberSaveable { mutableStateOf(initial.third) }
    var showApps by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val canSave = !saving && name.isNotBlank() && (packages.isNotEmpty() || parseKeywords(keywords).isNotEmpty())
    val any = stringResource(R.string.glyph_settings_essential_rule_editor_any_summary)
    val appSummary by produceState(initialValue = if (packages.isEmpty()) any else "", key1 = packages) {
        value = if (packages.isEmpty()) {
            any
        } else {
            withContext(Dispatchers.IO) {
                packages.joinToString(", ") { Data.ApplicationData.getApplication(context, it)?.label() ?: it }
            }
        }
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    fun leave() {
        focus.clearFocus()
        keyboard?.hide()
        navigator.pop()
    }

    fun save() {
        if (saving) return
        saving = true
        val id = ruleId.ifEmpty { System.currentTimeMillis().toString() }
        val trimmedName = name.trim()
        val pkgSet = packages.toSet()
        val kwSet = parseKeywords(keywords)
        scope.launch {
            withContext(Dispatchers.IO) {
                context.getSharedPreferences(Constants.Essential.GLYPH_ESSENTIAL_RULE_PREFIX + id, Context.MODE_PRIVATE)
                    .edit()
                    .putString(Constants.Essential.GLYPH_ESSENTIAL_RULE_NAME, trimmedName)
                    .putStringSet(Constants.Essential.GLYPH_ESSENTIAL_RULE_PACKAGES, pkgSet)
                    .putStringSet(Constants.Essential.GLYPH_ESSENTIAL_RULE_KEYWORDS, kwSet)
                    .commit()
                Data.EssentialRule.reloadRules()
            }
            leave()
        }
    }

    GlyphScaffold(
        title = stringResource(
            if (existing) R.string.glyph_settings_essential_rule_editor_edit_rule_title
            else R.string.glyph_settings_essential_rule_editor_new_rule_title
        ),
    ) {
        prefGroup("fields") {
            item("name") { shape ->
                PrefCard(shape) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        PrefIcon(R.drawable.ic_label, active = name.isNotBlank())
                        Spacer(Modifier.width(14.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.glyph_settings_essential_rule_editor_name_title)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                },
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item("apps") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_essential_rule_editor_packages_title),
                    summary = appSummary,
                    leading = { PrefIcon(R.drawable.ic_apps, active = packages.isNotEmpty()) },
                    showChevron = true,
                    onClick = { showApps = true },
                )
            }
            item("keywords") { shape ->
                PrefCard(shape) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        PrefIcon(R.drawable.ic_match_word, active = parseKeywords(keywords).isNotEmpty())
                        Spacer(Modifier.width(14.dp))
                        OutlinedTextField(
                            value = keywords,
                            onValueChange = { keywords = it },
                            label = { Text(stringResource(R.string.glyph_settings_essential_rule_editor_keywords_title)) },
                            supportingText = {
                                Text(stringResource(R.string.glyph_settings_essential_rule_editor_keywords_dialog_message))
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                },
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (!canSave && !saving) {
            item(key = "validation_hint") {
                FooterHint(stringResource(R.string.glyph_settings_essential_rule_editor_validation_hint))
            }
        }

        item(key = "actions") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                if (existing) {
                    OutlinedButton(
                        onClick = { showDelete = true },
                        enabled = !saving,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(R.string.glyph_settings_essential_rule_editor_delete_rule_title),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                Button(onClick = { save() }, enabled = canSave, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Filled.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.glyph_settings_essential_rule_editor_save_rule_title),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    if (showApps) {
        AppMultiChoiceSheet(
            title = stringResource(R.string.glyph_settings_app_list_title),
            initial = packages.toSet(),
            loader = { Data.ApplicationData.get(context.applicationContext).toChoices() },
            onConfirm = { packages = it.toList() },
            onDismiss = { showApps = false },
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = stringResource(R.string.glyph_settings_essential_rule_editor_delete_confirm_title),
            text = stringResource(R.string.glyph_settings_essential_rule_editor_delete_dialog_message),
            confirmText = stringResource(android.R.string.ok),
            icon = R.drawable.ic_delete_forever,
            destructive = true,
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        context.deleteSharedPreferences(prefName)
                        Data.EssentialRule.reloadRules()
                    }
                    leave()
                }
            },
            onDismiss = { showDelete = false },
        )
    }
}
