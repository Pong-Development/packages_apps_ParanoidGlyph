/*
 * Copyright (C) 2015-2016 The CyanogenMod Project
 *               2017 The LineageOS Project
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

package co.aospa.glyph.Settings

import android.content.ComponentName
import android.content.Intent
import co.aospa.glyph.Tiles.FlipToGlyphTileService
import co.aospa.glyph.ui.GlyphActivity
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.screens.AnimType

class SettingsActivity : GlyphActivity() {
    override fun startRoutes(): List<Route> {
        @Suppress("DEPRECATION")
        val component = intent.getParcelableExtra<ComponentName>(Intent.EXTRA_COMPONENT_NAME)
        return if (component?.className == FlipToGlyphTileService::class.java.name) {
            listOf(Route.Animation(AnimType.FLIP))
        } else {
            listOf(Route.Main)
        }
    }
}

class AnimationSettingsActivity : GlyphActivity() {
    override fun startRoutes(): List<Route>? {
        val type = intent.getStringExtra("type") ?: return null
        return listOf(
            Route.Animation(
                type = type.uppercase(),
                pkg = intent.getStringExtra("package") ?: "",
                contact = intent.getStringExtra("contact_id") ?: "",
            )
        )
    }
}

class ScheduleSettingsActivity : GlyphActivity() {
    override fun startRoutes(): List<Route> = listOf(Route.Schedule)
}

class EssentialRuleEditorActivity : GlyphActivity() {
    override fun startRoutes(): List<Route> =
        listOf(Route.RuleEditor(intent.getStringExtra("ruleId") ?: ""))
}

class SubSettingsActivity : GlyphActivity() {
    override fun startRoutes(): List<Route>? {
        val fragment = intent.getStringExtra(ARGS_FRAGMENT) ?: return null
        val args = intent.getBundleExtra("args")
        fun arg(key: String) = args?.getString(key) ?: ""
        return when (fragment.substringAfterLast('.')) {
            "EssentialRulesFragment" -> listOf(Route.EssentialRules)
            "UtilitiesFragment" -> listOf(Route.Utilities)
            "OggSettingsFragment" -> listOf(Route.OggInfo)
            "NotificationChannelsFragment" -> listOf(Route.Channels(arg("package")))
            "AnimationSettingsFragment" -> listOf(
                Route.Animation(arg("type").uppercase(), arg("package"), arg("channel_id"), arg("contact_id"))
            )
            else -> null
        }
    }

    companion object {
        const val ARGS_FRAGMENT = "fragment"
    }
}
