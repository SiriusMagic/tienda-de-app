package com.zirakusa.tienda.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zirakusa.tienda.R
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/** The screenshots full screen on black: swipe between them, «n de N» at the bottom, ✕ or Atrás closes. */
@Composable fun ScreenshotViewer(state: StoreState) {
    val gallery = state.gallery ?: return
    Dialog(onDismissRequest = state::closeScreenshot, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = gallery.index) { gallery.screenshots.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val url = gallery.screenshots[page]
                val picture by produceState<ImageBitmap?>(null, url) { value = state.screenshot(url)?.asImageBitmap() }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    picture?.let {
                        Image(it, stringResource(R.string.screenshot_n, page + 1, gallery.screenshots.size), Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit)
                    } ?: CircularProgressIndicator(color = StoreColors.Accent)
                }
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                IconButton(onClick = state::closeScreenshot, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                }
                Text("${pager.currentPage + 1} / ${gallery.screenshots.size}", color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
            }
        }
    }
}
