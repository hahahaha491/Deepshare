package com.deepshare.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.deepshare.app.data.Plan
import com.deepshare.app.data.Post
import com.deepshare.app.data.PostType
import com.deepshare.app.data.Repository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlanBadge(plan: Plan) {
    val badge = plan.badge ?: return
    Text(
        badge,
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(plan.badgeColor))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun FeedScreen(
    vm: AppViewModel,
    onOpenPost: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { if (vm.feed.isEmpty()) vm.refreshFeed() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Beranda", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.refreshFeed() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang")
            }
        }
        if (vm.loading && vm.feed.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
        if (vm.feed.isEmpty() && !vm.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Belum ada post. Jadilah yang pertama upload!")
            }
            return
        }
        val showAds = shouldShowAd(vm.activePlan, vm.session)
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        ) {
            itemsIndexed(vm.feed, key = { _, p -> p.id }) { index, post ->
                Column {
                    PostCard(
                        post = post,
                        onOpen = { onOpenPost(post) },
                        onLike = { vm.toggleLike(post) },
                        onComment = { onOpenComments(post) },
                        onShare = {
                            val link = if (post.mediaKey.isNotEmpty()) Repository.mediaUrl(post) else ""
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "${post.title} — oleh @${post.author} di DeepShare\n${post.text}\n$link",
                                )
                            }
                            context.startActivity(Intent.createChooser(send, "Bagikan post"))
                        },
                    )
                    // Iklan banner setiap 4 post untuk paket yang masih kena iklan
                    if (showAds && index % 4 == 3) {
                        Spacer(Modifier.height(10.dp))
                        BannerAd(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCard(
    post: Post,
    onOpen: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "@${post.author}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.width(6.dp))
                PlanBadge(post.authorPlan)
                Spacer(Modifier.weight(1f))
                Text(
                    SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(post.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(post.title, style = MaterialTheme.typography.titleMedium)
            if (post.text.isNotBlank()) {
                Text(post.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
            }
            when (post.type) {
                PostType.IMAGE -> {
                    Spacer(Modifier.height(8.dp))
                    AsyncImage(
                        model = Repository.mediaUrl(post),
                        contentDescription = post.title,
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpen),
                    )
                }
                PostType.VIDEO -> {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.fillMaxWidth().height(200.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black)
                            .clickable(onClick = onOpen),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow, contentDescription = "Putar",
                            tint = Color.White, modifier = Modifier.size(64.dp),
                        )
                    }
                }
                PostType.TEXT -> Unit
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike) {
                    Icon(
                        if (post.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Suka",
                        tint = if (post.likedByMe) Color.Red else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text("${post.likeCount}")
                Spacer(Modifier.width(12.dp))
                IconButton(onClick = onComment) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Komentar")
                }
                Text("${post.commentCount}")
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = "Bagikan")
                }
            }
        }
    }
}
