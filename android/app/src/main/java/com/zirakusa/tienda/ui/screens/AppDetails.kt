package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.Formats
import com.zirakusa.tienda.data.RowState
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * An app's page, like Google Play's: its screenshots in a row (a tap opens them full screen), what is new in this version,
 * «Acerca de esta app» (Ver más opens the whole text), «Información de la app», and «Desinstalar» next to the main button.
 * Every part the catalog leaves empty is left out.
 */
@Composable fun AppDetails(state: StoreState, row: AppRow, self: Boolean) {
    val app = row.app
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (app.screenshots.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(app.screenshots) { i, url -> Shot(state, url, stringResource(R.string.screenshot_n, i + 1, app.screenshots.size)) { state.openScreenshot(row, i) } }
        }
        Column(Modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title(stringResource(R.string.notes_title, app.versionName))
            Text(app.notes.ifBlank { stringResource(R.string.no_notes) }, fontSize = 14.sp, lineHeight = 20.sp)
            About(app.summary, app.description)
            Info(row)
            if (row.installed != null && !self) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pill(R.string.uninstall, outlined = true, modifier = Modifier.weight(1f), enabled = !state.busy) { state.uninstall(row) }
                Pill(if (row.state == RowState.UPDATE) R.string.update else R.string.open, modifier = Modifier.weight(1f), enabled = !state.busy) { state.act(row) }
            }
        }
    }
}

/** One screenshot, phone-shaped, in the row (grey until it loads). */
@Composable private fun Shot(state: StoreState, url: String, label: String, onClick: () -> Unit) {
    val picture by produceState<ImageBitmap?>(null, url) { value = state.screenshot(url)?.asImageBitmap() }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.width(118.dp).height(236.dp).clip(shape).background(StoreColors.Chip).clickable(onClickLabel = label, onClick = onClick)) {
        picture?.let { Image(it, label, Modifier.width(118.dp).height(236.dp), contentScale = ContentScale.Crop) }
    }
}

@Composable private fun Title(text: String) =
    Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = StoreColors.AccentText)

/** «Acerca de esta app»: the summary, and the long description cut at four lines until «Ver más». */
@Composable private fun About(summary: String, description: String) {
    if (summary.isBlank() && description.isBlank()) return
    var all by remember(description) { mutableStateOf(false) }
    var cut by remember(description) { mutableStateOf(false) }
    Title(stringResource(R.string.about_app))
    if (summary.isNotBlank()) Text(summary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    if (description.isNotBlank()) {
        Text(description, fontSize = 14.sp, lineHeight = 20.sp, maxLines = if (all) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!all) cut = it.hasVisualOverflow })
        if (cut || all) Text(stringResource(if (all) R.string.see_less else R.string.see_more), color = StoreColors.AccentText, fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { all = !all }.padding(vertical = 4.dp))
    }
}

/** «Información de la app»: version, date, size, Android needed, licence (each only when the catalog knows it). */
@Composable private fun Info(row: AppRow) {
    val app = row.app
    if (app.updated.isEmpty() && app.minSdk == 0 && app.license.isEmpty()) return   // old catalog: the row already shows version and size
    val lines = listOfNotNull(
        stringResource(R.string.info_version) to app.versionName,
        Formats.date(app.updated).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_updated) to it },
        Formats.size(app.size).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_size) to it },
        Formats.android(app.minSdk).takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_android) to stringResource(R.string.info_android_value, it) },
        app.license.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.info_license) to it },
    )
    Title(stringResource(R.string.app_info))
    lines.forEach { (label, value) ->
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), color = StoreColors.Muted, fontSize = 14.sp)
            Text(value, fontSize = 14.sp)
        }
    }
}
