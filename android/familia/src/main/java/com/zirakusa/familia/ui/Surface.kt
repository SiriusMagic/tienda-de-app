package com.zirakusa.familia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zirakusa.familia.Familia
import com.zirakusa.familia.R

/**
 * The surface styles of «Temas y personalización». Each one is a gradient, a transparency and a thin border, drawn the
 * same way on every Android version (no real background blur: Compose cannot blur what is behind a card without a
 * backdrop library). Aluminium and Chrome are metallic bands instead of glass. [NONE] keeps the app's own card.
 */
enum class SurfaceStyle(val label: String, val colors: List<Color>, val border: Color) {
    NONE("", emptyList(), Color.Transparent),
    CLEAR("Clear", listOf(Color(0x1AFFFFFFL), Color(0x0AFFFFFFL)), Color(0x40FFFFFFL)),
    FROSTED("Frosted", listOf(Color(0x38FFFFFFL), Color(0x14FFFFFFL)), Color(0x59FFFFFFL)),
    LIQUID("Liquid", listOf(Color(0x3044D1FFL), Color(0x12FF4FD8L), Color(0x0AFFFFFFL)), Color(0x66FFFFFFL)),
    SATIN("Satin", listOf(Color(0x24E8E8F0L), Color(0x0FE8E8F0L)), Color(0x4DFFFFFFL)),
    SMOKED("Smoked", listOf(Color(0x73000000L), Color(0x40000000L)), Color(0x1FFFFFFFL)),
    AMBER("Amber", listOf(Color(0x47FFB347L), Color(0x14FFB347L)), Color(0x66FFB347L)),
    PEARL("Pearl", listOf(Color(0x4DF5EFFAL), Color(0x1FF5EFFAL)), Color(0x73FFFFFFL)),
    OBSIDIAN("Obsidian", listOf(Color(0xBF000000L), Color(0x8C101018L)), Color(0x1AFFFFFFL)),
    CHROME("Chrome", listOf(Color(0xFFEEEEEEL), Color(0xFF8A8A8AL), Color(0xFFDDDDDDL), Color(0xFF666666L)), Color(0xFFBBBBBBL)),
    ALUMINIUM("Aluminium", listOf(Color(0xFFC9CDD4L), Color(0xFF8A9099L), Color(0xFFD9DDE3L), Color(0xFF7A8089L)), Color(0xFFDADDE3L));
}

/**
 * A card's background in the chosen surface style, or [fallback] (the app's own colour) for [SurfaceStyle.NONE].
 * Every app draws its cards with this, so one choice in Temas changes them all.
 */
fun Modifier.familiaSurface(style: SurfaceStyle, shape: Shape, fallback: Color): Modifier =
    if (style == SurfaceStyle.NONE) clip(shape).background(fallback)
    else clip(shape).background(Brush.verticalGradient(style.colors)).border(1.dp, style.border, shape)

/** The surface styles as chips, «Ninguno» first. */
@Composable fun SurfaceChoices() {
    val styles = SurfaceStyle.entries
    val labels = styles.map { if (it == SurfaceStyle.NONE) stringResource(R.string.familia_surface_none) else it.label }
    ThemeChoices(labels, styles.indexOf(Familia.surface)) { Familia.changeSurface(styles[it]) }
}
