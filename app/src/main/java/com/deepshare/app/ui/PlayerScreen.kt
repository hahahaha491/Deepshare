package com.deepshare.app.ui

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.deepshare.app.data.Post
import com.deepshare.app.data.PostType
import com.deepshare.app.data.Repository

@Composable
fun PlayerScreen(vm: AppViewModel, post: Post) {
    val context = LocalContext.current

    // Interstitial saat membuka video (dilewati sesuai paket)
    LaunchedEffect(post.id) {
        (context as? Activity)?.let { showInterstitial(it, vm.activePlan, vm.session) }
    }

    Column(Modifier.fillMaxSize()) {
        when (post.type) {
            PostType.VIDEO -> {
                val url = remember(post.id) { Repository.mediaUrl(post) }
                val player = remember {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(url))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(Unit) { onDispose { player.release() } }
                AndroidView(
                    factory = { PlayerView(it).apply { this.player = player } },
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                )
            }
            PostType.IMAGE -> {
                AsyncImage(
                    model = remember(post.id) { Repository.mediaUrl(post) },
                    contentDescription = post.title,
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                )
            }
            PostType.TEXT -> Unit
        }
        Column(Modifier.padding(16.dp)) {
            Text(post.title, style = MaterialTheme.typography.titleLarge)
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("@${post.author}  ", style = MaterialTheme.typography.bodyMedium)
                PlanBadge(post.authorPlan)
            }
            if (post.text.isNotBlank()) {
                Text(post.text, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
