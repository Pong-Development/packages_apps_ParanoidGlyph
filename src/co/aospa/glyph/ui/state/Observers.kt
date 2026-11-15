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

package co.aospa.glyph.ui.state

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.preference.PreferenceManager

@Stable
class Ticker internal constructor() {
    var value by mutableIntStateOf(0)
        private set

    fun bump() {
        value++
    }
}

@Composable
fun rememberTicker(
    prefFiles: List<String> = emptyList(),
    secureKeys: List<String> = emptyList(),
    broadcastAction: String? = null,
): Ticker {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ticker = remember { Ticker() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) ticker.bump()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(prefFiles) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> ticker.bump() }
        val all = buildList {
            add(PreferenceManager.getDefaultSharedPreferences(context))
            prefFiles.forEach { add(context.getSharedPreferences(it, Context.MODE_PRIVATE)) }
        }
        all.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
        onDispose { all.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) } }
    }

    DisposableEffect(secureKeys) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) = ticker.bump()
        }
        secureKeys.forEach {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(it), false, observer
            )
        }
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    DisposableEffect(broadcastAction) {
        if (broadcastAction == null) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = ticker.bump()
        }
        context.registerReceiver(
            receiver, IntentFilter(broadcastAction), Context.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    return ticker
}
