package com.zirakusa.tienda.ui.screens

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zirakusa.tienda.R
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.ui.theme.StoreColors

/**
 * The app's preview video full screen on black, in a loop with Android's own controls. It plays the file Tienda
 * downloaded through Net (never a URL), so it follows the same allowed hosts as everything else. ✕ or Atrás closes.
 */
@Composable fun VideoViewer(state: StoreState) {
    val clip = state.clip ?: return
    Dialog(onDismissRequest = state::closeVideo, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            val file = clip.file
            when {
                file != null -> AndroidView({ context ->
                    VideoView(context).apply {
                        setMediaController(MediaController(context).also { it.setAnchorView(this) })
                        setOnPreparedListener { it.isLooping = true; start() }
                        setVideoPath(file.path)
                    }
                }, Modifier.fillMaxSize(), onRelease = { it.stopPlayback() })
                clip.loading -> CircularProgressIndicator(color = StoreColors.Accent)
                else -> Text(stringResource(R.string.video_failed), color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp))
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                IconButton(onClick = state::closeVideo, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                }
            }
        }
    }
}
