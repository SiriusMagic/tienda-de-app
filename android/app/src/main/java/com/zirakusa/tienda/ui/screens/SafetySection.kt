package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.tienda.R
import com.zirakusa.tienda.data.DataSafety
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * «Seguridad de los datos», like Google Play's card: what the app sends to other services, what it collects, and whether
 * what it sends travels encrypted. Filled from the app's own repository (tienda/ficha.json), so the note says who wrote it.
 * [safety] null: the developer has not said yet.
 */
@Composable fun SafetySection(safety: DataSafety?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(stringResource(R.string.safety_title))
        if (safety == null) {
            Text(stringResource(R.string.safety_unknown), color = StoreColors.Muted, fontSize = 14.sp)
            return@Column
        }
        Text(stringResource(R.string.safety_note), color = StoreColors.Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Column(Modifier.fillMaxWidth().background(StoreColors.Card, RoundedCornerShape(16.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fact(Icons.Outlined.CloudUpload,
                stringResource(if (safety.shared.isEmpty()) R.string.safety_shares_none else R.string.safety_shares), safety.shared)
            Fact(Icons.Outlined.Storage,
                stringResource(if (safety.collected.isEmpty()) R.string.safety_collects_none else R.string.safety_collects), safety.collected)
            when (safety.encrypted) {
                true -> Fact(Icons.Outlined.Lock, stringResource(R.string.safety_encrypted))
                false -> Fact(Icons.Outlined.LockOpen, stringResource(R.string.safety_plain))
                null -> Fact(Icons.Outlined.CloudOff, stringResource(R.string.safety_local))
            }
        }
    }
}

/** One line of the card: an icon, the headline, and the details under it. */
@Composable private fun Fact(icon: ImageVector, title: String, details: List<String> = emptyList()) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.size(22.dp), tint = StoreColors.AccentText)
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            details.forEach { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = StoreColors.Muted) }
        }
    }
}
