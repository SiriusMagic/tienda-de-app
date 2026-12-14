package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.familia.Familia
import com.zirakusa.familia.ui.FamiliaLoad
import com.zirakusa.familia.ui.FamiliaSkeleton
import com.zirakusa.familia.ui.familiaSurface
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.Formats
import com.zirakusa.tienda.data.RowState
import com.zirakusa.tienda.ui.Job
import com.zirakusa.tienda.ui.Phase
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.components.SegmentBar
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * One app, like a store: its icon, name, category and version, and small chips
 * (size, «Verificada»), a segment bar while it downloads; a rounded button on the right. A tap opens its details: what is new, «Desinstalar» and the button.
 */
@Composable fun AppRowView(state: StoreState, row: AppRow) {
    val app = row.app
    val self = app.packageName == state.selfPackage
    val job = state.job?.takeIf { it.packageName == app.packageName }
    val queued = app.packageName in state.queue
    val open = state.expanded == app.packageName
    Column(Modifier.fillMaxWidth().familiaSurface(Familia.surface, RoundedCornerShape(22.dp), if (open) StoreColors.Card else Color.Transparent)
        .clickable { state.toggleNotes(row) }.padding(horizontal = 6.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppIcon(state, row, 56.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(app.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle(row, self), color = StoreColors.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        job != null -> Chip(progressText(job, app.size))
                        queued -> Chip(stringResource(R.string.queued))
                        else -> {
                            Formats.size(app.size).takeIf { it.isNotEmpty() }?.let { Chip(it) }
                            Chip(stringResource(R.string.verified), verified = true)
                        }
                    }
                }
                // Mientras se descarga, segmentos que siguen el avance real; al comprobar e instalar, solo laten.
                if (job != null) SegmentBar(job.progress.takeIf { job.phase == Phase.DOWNLOADING && it > 0f },
                    Modifier.padding(top = 4.dp), segments = 16, height = 5.dp, color = StoreColors.Accent, track = StoreColors.Chip)
            }
            when {
                job?.phase == Phase.DOWNLOADING || queued -> Pill(R.string.cancel, outlined = true, onClick = state::cancel)
                job != null -> Unit
                else -> MainButton(state, row, self)
            }
        }
        if (open) Details(state, row, self)
    }
}

/**
 * Details, like a store's app page: the real screenshots, the facts (version, size, requirements, developer), the
 * description, what is new, the permissions, and the buttons. Only what the catalog really has is shown: no download
 * counts and no ratings (Tienda has no statistics or reviews).
 */
@Composable private fun Details(state: StoreState, row: AppRow, self: Boolean) {
    val app = row.app
    Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (app.screenshots.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(app.screenshots) { url -> Screenshot(state, url, app.name) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Fact(R.string.version_label, app.versionName)
            Formats.size(app.size).takeIf { it.isNotEmpty() }?.let { Fact(R.string.size_label, it) }
            requirements(app.minSdk)?.let { Fact(R.string.requires_label, it) }
            app.developer.takeIf { it.isNotBlank() }?.let { Fact(R.string.developer_label, it) }
        }
        if (app.about.isNotBlank()) Section(stringResource(R.string.about_title)) { Body(app.about) }
        Section(stringResource(R.string.notes_title, app.versionName)) { Body(app.notes.ifBlank { stringResource(R.string.no_notes) }) }
        Section(stringResource(R.string.permissions_title)) {
            Body(if (app.permissions.isEmpty()) stringResource(R.string.no_permissions)
                 else app.permissions.joinToString("\n") { Formats.permissionName(it) })
        }
        if (row.installed != null && !self) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pill(R.string.uninstall, outlined = true, modifier = Modifier.weight(1f), enabled = !state.busy) { state.uninstall(row) }
            Pill(if (row.state == RowState.UPDATE) R.string.update else R.string.open, modifier = Modifier.weight(1f), enabled = !state.busy) { state.act(row) }
        }
    }
}

@Composable private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = StoreColors.AccentText)
        content()
    }
}

@Composable private fun Body(text: String) = Text(text, fontSize = 14.sp, lineHeight = 20.sp)

@Composable private fun Fact(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), color = StoreColors.Muted, fontSize = 14.sp)
        Text(value, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
    }
}

/** «SO requerido»: the Android version when known, else the API level; null when the catalog has none. */
@Composable private fun requirements(api: Int): String? = when {
    api <= 0 -> null
    Formats.androidVersion(api).isEmpty() -> stringResource(R.string.requires_api, api)
    else -> stringResource(R.string.requires_android, Formats.androidVersion(api))
}

/** One real screenshot, in its own shape (phones are tall); its silhouette while it loads, nothing when it cannot be fetched. */
@Composable private fun Screenshot(state: StoreState, url: String, name: String) {
    val shot by produceState<FamiliaLoad<ImageBitmap>>(FamiliaLoad.Loading, url) {
        value = state.screenshot(url)?.asImageBitmap()?.let { FamiliaLoad.Ready(it) } ?: FamiliaLoad.Empty
    }
    when (val s = shot) {
        FamiliaLoad.Loading -> FamiliaSkeleton(Modifier.height(280.dp).width(130.dp), RoundedCornerShape(14.dp))
        is FamiliaLoad.Ready -> Image(s.value, stringResource(R.string.screenshot_of, name),
            Modifier.height(280.dp).aspectRatio((s.value.width.toFloat() / s.value.height).coerceIn(0.4f, 1.2f)).clip(RoundedCornerShape(14.dp)))
        else -> Unit
    }
}

/** The real icon (installed, or the catalog's picture), or the initial on the app's colour. */
@Composable fun AppIcon(state: StoreState, row: AppRow, size: Dp) {
    val icon by produceState<ImageBitmap?>(null, row.app.id, row.app.versionCode, row.installed) { value = state.icon(row.app)?.asImageBitmap() }
    Box(Modifier.size(size + 12.dp), contentAlignment = Alignment.Center) {
        val inner = size
        val shape = RoundedCornerShape(inner * 0.24f)
        icon?.let { Image(it, row.app.name, Modifier.size(inner).clip(shape)) } ?: Box(
            Modifier.size(inner).clip(shape).background(Color(0xFF000000 or row.app.color.toLong())), contentAlignment = Alignment.Center) {
            Text(row.app.name.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun MainButton(state: StoreState, row: AppRow, self: Boolean) {
    if (self && row.state == RowState.UP_TO_DATE) return
    when (row.state) {
        RowState.NOT_INSTALLED -> Pill(R.string.install, enabled = !state.busy) { state.act(row) }
        RowState.UPDATE -> Pill(R.string.update, outlined = true, enabled = !state.busy) { state.act(row) }
        RowState.UP_TO_DATE -> Pill(R.string.open, outlined = true, enabled = !state.busy) { state.act(row) }
    }
}

/** A rounded button: filled (the main action) or outlined. */
@Composable private fun Pill(label: Int, modifier: Modifier = Modifier, outlined: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    if (outlined) OutlinedButton(onClick, modifier, enabled = enabled, shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) StoreColors.Muted else StoreColors.Chip)) {
        Text(stringResource(label), color = if (enabled) StoreColors.AccentText else StoreColors.Muted, fontWeight = FontWeight.SemiBold)
    }
    else Button(onClick, modifier, enabled = enabled, shape = CircleShape, colors = ButtonDefaults.buttonColors(
        containerColor = StoreColors.Accent, contentColor = StoreColors.OnAccent, disabledContainerColor = StoreColors.Chip,
        disabledContentColor = StoreColors.Muted)) { Text(stringResource(label), fontWeight = FontWeight.SemiBold) }
}

/** A small grey label (size, «Verificada», progress). */
@Composable private fun Chip(text: String, verified: Boolean = false) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(StoreColors.Chip).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (verified) Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(14.dp).padding(end = 2.dp), tint = StoreColors.AccentText)
        Text(text, fontSize = 12.sp, color = if (verified) StoreColors.AccentText else StoreColors.Text, maxLines = 1, softWrap = false)
    }
}

@Composable private fun subtitle(row: AppRow, self: Boolean): String {
    val app = row.app
    val version = when {
        row.state == RowState.UPDATE -> stringResource(R.string.row_update, row.installed?.versionName.orEmpty(), app.versionName)
        row.state == RowState.NOT_INSTALLED -> stringResource(R.string.row_not_installed, app.versionName)
        self -> stringResource(R.string.row_self, row.installed?.versionName.orEmpty())
        else -> stringResource(R.string.row_up_to_date, row.installed?.versionName.orEmpty())
    }
    return listOf(app.category, version).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable private fun progressText(job: Job, size: Long): String = when (job.phase) {
    Phase.DOWNLOADING -> Formats.size(size).let { total ->
        if (total.isEmpty()) stringResource(R.string.downloading, Formats.percent(job.progress))
        else stringResource(R.string.downloading_of, Formats.percent(job.progress), total)
    }
    Phase.VERIFYING -> stringResource(R.string.verifying)
    Phase.INSTALLING -> stringResource(R.string.installing)
}
