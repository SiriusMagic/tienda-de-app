package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.zirakusa.familia.ui.FamiliaLoad
import com.zirakusa.familia.ui.FamiliaSkeleton
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.RowState
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * An app's details, like Google Play's: its screenshots in a row (a tap opens them full screen), what is new in this
 * version, «Acerca de esta app →» (opens [AboutScreen]), and «Desinstalar» next to the main button.
 */
@Composable fun AppDetails(state: StoreState, row: AppRow, self: Boolean) {
    val app = row.app
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (app.screenshots.isNotEmpty() || app.video != null) LazyRow(contentPadding = PaddingValues(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (app.video != null) item { VideoTile(state, app.screenshots.firstOrNull(), stringResource(R.string.video_play)) { state.openVideo(row) } }
            itemsIndexed(app.screenshots) { i, url -> Shot(state, url, stringResource(R.string.screenshot_n, i + 1, app.screenshots.size)) { state.openScreenshot(row, i) } }
        }
        Column(Modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title(stringResource(R.string.notes_title, app.versionName))
            Text(app.notes.ifBlank { stringResource(R.string.no_notes) }, fontSize = 14.sp, lineHeight = 20.sp)
            AboutRow(state, row)
            if (row.installed != null && !self) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pill(R.string.uninstall, outlined = true, modifier = Modifier.weight(1f), enabled = !state.busy) { state.uninstall(row) }
                Pill(if (row.state == RowState.UPDATE) R.string.update else R.string.open, modifier = Modifier.weight(1f), enabled = !state.busy) { state.act(row) }
            }
        }
    }
}

/** The preview video first in the row, like Google Play: the first screenshot dimmed under a ▶ (dark when there is none). */
@Composable private fun VideoTile(state: StoreState, poster: String?, label: String, onClick: () -> Unit) {
    val picture by produceState<ImageBitmap?>(null, poster) { value = poster?.let { state.screenshot(it)?.asImageBitmap() } }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.width(118.dp).height(236.dp).clip(shape).background(StoreColors.Chip).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center) {
        picture?.let { Image(it, null, Modifier.width(118.dp).height(236.dp), contentScale = ContentScale.Crop, alpha = 0.55f) }
        Box(Modifier.size(52.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, label, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp))
        }
    }
}

/** One screenshot, phone-shaped, in the row: its silhouette while it loads, grey when it cannot be fetched. */
@Composable private fun Shot(state: StoreState, url: String, label: String, onClick: () -> Unit) {
    val picture by produceState<FamiliaLoad<ImageBitmap>>(FamiliaLoad.Loading, url) {
        value = state.screenshot(url)?.asImageBitmap()?.let { FamiliaLoad.Ready(it) } ?: FamiliaLoad.Empty
    }
    val shape = RoundedCornerShape(14.dp)
    if (picture == FamiliaLoad.Loading) { FamiliaSkeleton(Modifier.width(118.dp).height(236.dp), shape); return }
    Box(Modifier.width(118.dp).height(236.dp).clip(shape).background(StoreColors.Chip).clickable(onClickLabel = label, onClick = onClick)) {
        (picture as? FamiliaLoad.Ready)?.let { Image(it.value, label, Modifier.width(118.dp).height(236.dp), contentScale = ContentScale.Crop) }
    }
}

@Composable internal fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = StoreColors.AccentText)

/** «Acerca de esta app →»: the summary and its chips; a tap opens the whole page ([AboutScreen]). */
@Composable private fun AboutRow(state: StoreState, row: AppRow) {
    val app = row.app
    val open = stringResource(R.string.about_open)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = open) { state.openAbout(row) }
        .padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(stringResource(R.string.about_app), Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, open, tint = StoreColors.Muted)
        }
        val text = app.summary.ifBlank { app.description }
        if (text.isNotBlank()) Text(text, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Tags(listOf(app.category) + app.tags)
    }
}

/** The category and the app's tags as outlined chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Tags(tags: List<String>) {
    val shown = tags.filter { it.isNotBlank() }.distinct()
    if (shown.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach {
            Text(it, fontSize = 13.sp, modifier = Modifier.border(1.dp, StoreColors.Muted, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}
