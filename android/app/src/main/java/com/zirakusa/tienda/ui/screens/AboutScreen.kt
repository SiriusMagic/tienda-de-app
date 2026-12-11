package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.Compat
import com.zirakusa.tienda.data.Compatibility
import com.zirakusa.tienda.data.Formats
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * «Acerca de esta app», full screen like Google Play's: the summary in large type, the whole description, the category
 * and tags, «Información de la app» (permissions behind «Ver más»), «Compatibilidad para este dispositivo» and
 * «Seguridad de los datos». Every part the catalog leaves empty is left out. Back (arrow or gesture) closes it.
 */
@Composable fun AboutScreen(state: StoreState, row: AppRow) {
    val app = row.app
    Column(Modifier.fillMaxSize().background(StoreColors.Background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = state::closeAbout) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            AppIcon(state, row, 40.dp, null)
            Column(Modifier.padding(start = 12.dp)) {
                Text(app.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(stringResource(R.string.about_app), color = StoreColors.Muted, fontSize = 13.sp)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp, 20.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (app.summary.isNotBlank()) Text(app.summary, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
            if (app.description.isNotBlank()) Text(app.description, fontSize = 15.sp, lineHeight = 22.sp)
            Tags(listOf(app.category) + app.tags)
            Info(row)
            CompatSection(state, row)
            SafetySection(app.safety)
        }
    }
}

/** «Información de la app»: one line per thing the catalog knows; the permissions open with «Ver más». */
@Composable private fun Info(row: AppRow) {
    val app = row.app
    val lines = listOfNotNull(
        stringResource(R.string.info_version) to app.versionName,
        Formats.date(app.updated).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_updated) to it },
        Formats.size(app.size).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_size) to it },
        Formats.android(app.minSdk).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_android) to stringResource(R.string.info_android_value, it) },
        app.offeredBy.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_offered_by) to it },
        Formats.date(app.released).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_released) to it },
        app.license.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_license) to it },
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(stringResource(R.string.app_info))
        lines.forEach { (label, value) -> Line(label, value) }
        Permissions(app.permissions)
    }
}

@Composable private fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.weight(1f), color = StoreColors.Muted, fontSize = 14.sp)
    Text(value, fontSize = 14.sp)
}

/** «Permisos de la app»: a count, and the plain-language list behind «Ver más». Absent when the catalog has none listed. */
@Composable private fun Permissions(names: List<String>) {
    if (names.isEmpty()) return
    val lines = Permissions.lines(names).map { if (it is Int) stringResource(it) else it.toString() }
    var open by remember(names) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.info_permissions), Modifier.weight(1f), color = StoreColors.Muted, fontSize = 14.sp)
        Text(stringResource(if (open) R.string.see_less else R.string.see_more), color = StoreColors.AccentText,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
    if (open) Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { Text("• $it", fontSize = 14.sp, lineHeight = 20.sp) }
    }
}

/** «Compatibilidad para este dispositivo», from the app's minimum Android and its processor builds (ABIs). */
@Composable private fun CompatSection(state: StoreState, row: AppRow) {
    val app = row.app
    val result = Compatibility.check(state.device, app.minSdk, app.abis)
    val text = when (result) {
        Compat.WORKS -> stringResource(R.string.compat_works)
        Compat.OLD_ANDROID -> stringResource(R.string.compat_old, Formats.android(app.minSdk), Formats.android(state.device.sdk))
        Compat.WRONG_CPU -> stringResource(R.string.compat_cpu)
        Compat.UNKNOWN -> stringResource(R.string.compat_unknown)
    }
    val color = when (result) { Compat.WORKS -> StoreColors.Green; Compat.UNKNOWN -> StoreColors.Muted; else -> StoreColors.Danger }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(stringResource(R.string.compat_title))
        Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
