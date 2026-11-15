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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalTextApi::class)

package co.aospa.glyph.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.graphics.shapes.RoundedPolygon

object GlyphShape {
    val polygon: RoundedPolygon
        get() = MaterialShapes.Cookie9Sided

    const val LOBE_DEGREES = 360f / 9f
}

@Composable
fun rememberGlyphShape(): Shape = GlyphShape.polygon.toShape()

@SuppressLint("DiscouragedApi")
private fun Context.resolveSystemFontFamily(normalKey: String, mediumKey: String): FontFamily {
    val normalId = resources.getIdentifier(normalKey, "string", "android")
    val mediumId = resources.getIdentifier(mediumKey, "string", "android")
    val normal = if (normalId != 0) resources.getString(normalId) else ""
    val medium = if (mediumId != 0) resources.getString(mediumId) else ""
    if (normal.isEmpty() && medium.isEmpty()) return FontFamily.Default
    val resolvedNormal = normal.ifEmpty { medium }
    val resolvedMedium = medium.ifEmpty { normal }
    return FontFamily(
        Font(DeviceFontFamilyName(resolvedNormal), FontWeight.Normal),
        Font(DeviceFontFamilyName(resolvedMedium), FontWeight.Medium),
        Font(DeviceFontFamilyName(resolvedMedium), FontWeight.SemiBold),
    )
}

@Composable
private fun rememberGlyphTypography(): Typography {
    val context = LocalContext.current
    return remember(context) {
        val brand = context.resolveSystemFontFamily(
            "config_headlineFontFamily",
            "config_headlineFontFamilyMedium",
        )
        val plain = context.resolveSystemFontFamily(
            "config_bodyFontFamily",
            "config_bodyFontFamilyMedium",
        )
        val base = Typography()
        Typography(
            displayLarge = base.displayLarge.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            displayMedium = base.displayMedium.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            displaySmall = base.displaySmall.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineLarge = base.headlineLarge.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineMedium = base.headlineMedium.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineSmall = base.headlineSmall.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleLarge = base.titleLarge.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleMedium = base.titleMedium.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleSmall = base.titleSmall.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            bodyLarge = base.bodyLarge.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            bodyMedium = base.bodyMedium.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            bodySmall = base.bodySmall.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelLarge = base.labelLarge.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelMedium = base.labelMedium.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelSmall = base.labelSmall.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            displayLargeEmphasized = base.displayLargeEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            displayMediumEmphasized = base.displayMediumEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            displaySmallEmphasized = base.displaySmallEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineLargeEmphasized = base.headlineLargeEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineMediumEmphasized = base.headlineMediumEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            headlineSmallEmphasized = base.headlineSmallEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleLargeEmphasized = base.titleLargeEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleMediumEmphasized = base.titleMediumEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            titleSmallEmphasized = base.titleSmallEmphasized.copy(fontFamily = brand, hyphens = Hyphens.Auto),
            bodyLargeEmphasized = base.bodyLargeEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            bodyMediumEmphasized = base.bodyMediumEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            bodySmallEmphasized = base.bodySmallEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelLargeEmphasized = base.labelLargeEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelMediumEmphasized = base.labelMediumEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
            labelSmallEmphasized = base.labelSmallEmphasized.copy(fontFamily = plain, hyphens = Hyphens.Auto),
        )
    }
}

@Composable
fun GlyphTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colorScheme = remember(context, dark) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> darkColorScheme()
            else -> lightColorScheme()
        }
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = rememberGlyphTypography(),
        content = content,
    )
}
