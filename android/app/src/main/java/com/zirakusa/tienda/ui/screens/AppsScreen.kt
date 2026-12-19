package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.familia.rememberOnline
import com.zirakusa.familia.ui.FamiliaEmptyState
import com.zirakusa.familia.ui.FamiliaErrorState
import com.zirakusa.familia.ui.FamiliaOfflineBanner
import com.zirakusa.familia.ui.FamiliaSkeletonList
import com.zirakusa.tienda.R
import com.zirakusa.tienda.ui.CatalogError
import com.zirakusa.tienda.ui.Page
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * «Apps» (or one app's «Acerca de esta app» page while it is open): «Sin conexión» on top while the phone is offline, the header with «Actualizar todo», «Recargar» and Ajustes,
 * the notices, and one row per app (pull down to reload). [onClose] is «Volver» on a catalog that could not load;
 * [online] is the phone's connection (tests give it).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AppsScreen(state: StoreState, onClose: () -> Unit = {}, online: Boolean = rememberOnline().value) {
    LaunchedEffect(online) { state.connection(online) }
    state.aboutRow?.let { AboutScreen(state, it); return }
    Column(Modifier.fillMaxSize().background(StoreColors.Background).safeDrawingPadding()) {
        FamiliaOfflineBanner(!online)
        Header(state)
        if (!state.canInstall) AllowCard(state::allowInstalls)
        val rows = state.visibleRows
        // With apps on screen (the saved catalog), the problem is a notice; with none, the whole error below.
        if (rows.isNotEmpty()) state.catalogError?.let {
            Notice(stringResource(if (it == CatalogError.NETWORK) R.string.catalog_network else R.string.catalog_invalid),
                onRetry = if (state.loading) null else state::refresh)
        }
        state.failure?.let { Notice(failureText(it), onClose = { state.failure = null }, onRetry = if (state.canRetry && !state.busy) state::retry else null) }
        if (state.wifiNeeded) Notice(stringResource(R.string.wifi_needed), onClose = { state.wifiNeeded = false })
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = state::refresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (rows.isEmpty()) item { NoRows(state, onClose) }
                items(rows, key = { it.app.packageName }) { row -> AppRowView(state, row) }
            }
        }
    }
    ScreenshotViewer(state)
    VideoViewer(state)
}

/** No row to show: the silhouette of the list while the catalog loads, the error with «Reintentar», or why it is empty. */
@Composable private fun NoRows(state: StoreState, onClose: () -> Unit) {
    val error = state.catalogError
    when {
        state.loading -> FamiliaSkeletonList(rows = 6, avatar = 52.dp)
        error != null -> FamiliaErrorState(onClose, icon = if (error == CatalogError.NETWORK) Icons.Outlined.CloudOff else Icons.Outlined.ErrorOutline,
            message = stringResource(if (error == CatalogError.NETWORK) R.string.catalog_network else R.string.catalog_invalid), onRetry = state::refresh)
        // Every app of the catalog is hidden by Ajustes › «Mostrar no instaladas».
        state.rows.isNotEmpty() -> FamiliaEmptyState(Icons.Outlined.Apps, stringResource(R.string.none_installed), stringResource(R.string.none_installed_hint),
            actionLabel = stringResource(R.string.show_all_apps), onAction = { state.changeShowNotInstalled(true) })
        else -> FamiliaEmptyState(Icons.Outlined.Apps, stringResource(R.string.empty), stringResource(R.string.empty_hint),
            actionLabel = stringResource(R.string.reload), onAction = state::refresh)
    }
}

@Composable private fun Header(state: StoreState) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.subtitle), color = StoreColors.Muted, fontSize = 14.sp)
        }
        IconButton(onClick = state::refresh, enabled = !state.loading) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.reload))
        }
        IconButton(onClick = { state.page = Page.SETTINGS }) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
        }
    }
    val count = state.updates
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (count > 0) stringResource(R.string.updates_available) else stringResource(R.string.all_up_to_date),
            Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (count > 0) Button(onClick = state::updateAll, enabled = !state.busy, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = StoreColors.Accent, contentColor = StoreColors.OnAccent,
                disabledContainerColor = StoreColors.Chip, disabledContentColor = StoreColors.Muted)) {
            Text(stringResource(R.string.update_all_short), fontWeight = FontWeight.SemiBold)
        }
    }
    Spacer(Modifier.height(4.dp))
}
