package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.AgeRating
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.Compat
import com.zirakusa.tienda.data.Compatibility
import com.zirakusa.tienda.data.Formats
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/** A thin line between the sections, as on Google Play. */
@Composable internal fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(StoreColors.Chip))

/** A label on the left and its value on the right. */
@Composable internal fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth()) {
    Text(label, Modifier.padding(end = 16.dp), color = StoreColors.Muted, fontSize = 14.sp)
    Text(value, Modifier.weight(1f), fontSize = 14.sp, textAlign = TextAlign.End)
}

/**
 * «Compatibilidad para dispositivos activos»: (i) explains what is compared; «Infinix X6873 (este dispositivo)» opens
 * (open from the start) to «Compatibilidad», the reason when it does not work, «Versión», «Tamaño de descarga» and «SO requerido».
 */
@Composable fun CompatSection(state: StoreState, row: AppRow) {
    val app = row.app
    val device = state.device
    val result = Compatibility.check(device, app.minSdk, app.abis)
    var info by remember { mutableStateOf(false) }
    var open by remember(app.packageName) { mutableStateOf(true) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(stringResource(R.string.compat_title), Modifier.weight(1f))
            IconButton(onClick = { info = !info }, Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Info, stringResource(R.string.compat_info_open), tint = StoreColors.Muted)
            }
        }
        if (info) Text(stringResource(R.string.compat_info), color = StoreColors.Muted, fontSize = 13.sp, lineHeight = 18.sp)
        val name = if (device.model.isBlank()) stringResource(R.string.compat_this_device_unnamed)
            else stringResource(R.string.compat_this_device, device.model)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), fontSize = 15.sp)
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = StoreColors.Muted)
        }
        if (!open) return@Column
        val verdict = when (result) {
            Compat.WORKS -> stringResource(R.string.compat_works)
            Compat.UNKNOWN -> stringResource(R.string.compat_unknown)
            else -> stringResource(R.string.compat_no)
        }
        Line(stringResource(R.string.compat_label), verdict)
        when (result) {
            Compat.OLD_ANDROID -> Line(stringResource(R.string.compat_reason),
                stringResource(R.string.compat_old, Formats.android(app.minSdk), Formats.android(device.sdk).ifEmpty { "API ${device.sdk}" }))
            Compat.WRONG_CPU -> Line(stringResource(R.string.compat_reason), stringResource(R.string.compat_cpu))
            else -> Unit
        }
        Line(stringResource(R.string.info_version), app.versionName)
        Formats.size(app.size).takeIf { it.isNotEmpty() }?.let { Line(stringResource(R.string.info_size), it) }
        Formats.android(app.minSdk).takeIf { it.isNotEmpty() }?.let {
            Line(stringResource(R.string.info_android), stringResource(R.string.info_android_value, it))
        }
    }
}

/** The developer's age rating: a badge with the age, its name, the reason, and «Más información» with who gave it. */
@Composable fun RatingBlock(rating: AgeRating) {
    var more by remember(rating) { mutableStateOf(false) }
    val label = stringResource(when (rating.age) { 10 -> R.string.rating_10; 13 -> R.string.rating_13; 17 -> R.string.rating_17; else -> R.string.rating_3 })
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp).background(StoreColors.Text, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
            Text("${rating.age}+", color = StoreColors.Background, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 15.sp)
            if (rating.reason.isNotBlank()) Text(rating.reason, color = StoreColors.Muted, fontSize = 14.sp, lineHeight = 20.sp)
            Text(stringResource(if (more) R.string.rating_less else R.string.rating_more), color = StoreColors.AccentText, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { more = !more }.padding(vertical = 4.dp))
            if (more) Text(stringResource(R.string.rating_note), color = StoreColors.Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}
