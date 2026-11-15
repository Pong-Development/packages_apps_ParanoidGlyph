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

package co.aospa.glyph.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import co.aospa.glyph.Constants.Constants
import co.aospa.glyph.ui.nav.GlyphNavHost
import co.aospa.glyph.ui.nav.LocalNavigator
import co.aospa.glyph.ui.nav.Route
import co.aospa.glyph.ui.nav.rememberNavigator
import co.aospa.glyph.ui.screens.AnimationScreen
import co.aospa.glyph.ui.screens.ChannelsScreen
import co.aospa.glyph.ui.screens.EssentialRulesScreen
import co.aospa.glyph.ui.screens.MainScreen
import co.aospa.glyph.ui.screens.OggInfoScreen
import co.aospa.glyph.ui.screens.RuleEditorScreen
import co.aospa.glyph.ui.screens.ScheduleScreen
import co.aospa.glyph.ui.screens.UtilitiesScreen
import co.aospa.glyph.ui.theme.GlyphTheme

abstract class GlyphActivity : ComponentActivity() {

    protected abstract fun startRoutes(): List<Route>?

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Constants.CONTEXT == null) {
            Constants.CONTEXT = applicationContext
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val start = startRoutes()
        if (start.isNullOrEmpty()) {
            finish()
            return
        }

        setContent {
            GlyphTheme {
                val navigator = rememberNavigator(start)
                CompositionLocalProvider(LocalNavigator provides navigator) {
                    GlyphNavHost(navigator, onExit = { finish() }) { route -> RouteContent(route) }
                }
            }
        }
    }
}

@Composable
private fun RouteContent(route: Route) {
    when (route) {
        Route.Main -> MainScreen()
        is Route.Animation -> AnimationScreen(route)
        is Route.Channels -> ChannelsScreen(route)
        Route.EssentialRules -> EssentialRulesScreen()
        is Route.RuleEditor -> RuleEditorScreen(route)
        Route.Schedule -> ScheduleScreen()
        Route.Utilities -> UtilitiesScreen()
        Route.OggInfo -> OggInfoScreen()
    }
}
