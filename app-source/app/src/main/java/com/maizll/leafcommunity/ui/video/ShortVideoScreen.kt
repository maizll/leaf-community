package com.maizll.leafcommunity.ui.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.blur
import androidx.media3.common.VideoSize
import com.maizll.leafcommunity.ui.common.McmImage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 类短剧的竖屏短视频流：上下滑动切换、ExoPlayer 播放、进度记忆、倍速/静音、点赞/评论/分享。 */
@Composable
fun ShortVideoScreen(
    items: List<PostItem>,
    startIndex: Int = 0,
    onLoadMore: (() -> Unit)? = null,
) {
    val nav = LocalMcmNavigator.current
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("没有可播放的视频", color = Color.White, fontSize = 14.sp)
        }
        return
    }
    val start = startIndex.coerceIn(0, items.lastIndex)
    val pager = rememberPagerState(initialPage = start, pageCount = { items.size })
    LaunchedEffect(pager.currentPage, items.size) {
        if (pager.currentPage >= items.size - 2) onLoadMore?.invoke()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VerticalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            ShortVideoPage(item = items[page], active = page == pager.currentPage, onBack = { nav.back() })
        }
        Row(
            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                fontSize = 30.sp,
                color = Color.White,
                modifier = Modifier.clip(CircleShape).background(Color(0x55000000)).clickable { nav.back() }.padding(horizontal = 10.dp, vertical = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            Text("短视频", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.weight(1f))
            Text("${pager.currentPage + 1}/${items.size}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun ShortVideoPage(item: PostItem, active: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val nav = LocalMcmNavigator.current
    val scope = rememberCoroutineScope()
    val episodes = remember(item.id, item.episodes, item.video) {
        if (item.episodes.isNotEmpty()) item.episodes else listOf(VideoEpisode(1, "第1集", item.video))
    }
    var epIndex by remember(item.id) { mutableIntStateOf(0) }
    val currentEp = episodes.getOrNull(epIndex) ?: episodes.first()
    val url = remember(currentEp.url, item.video) { absoluteUrl(currentEp.url.ifBlank { item.video }).trim() }
    var showEpisodes by remember(item.id) { mutableStateOf(false) }
    val prefs = remember { context.applicationContext.getSharedPreferences("mcm_video", Context.MODE_PRIVATE) }
    val key = remember(url) { "pos_" + url.hashCode() }
    var paused by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var liked by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(0f) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var aspect by remember { mutableFloatStateOf(0f) }

    DisposableEffect(url) {
        if (url.isBlank()) return@DisposableEffect onDispose { }
        val saved = prefs.getInt(key, 0).toLong()
        val p = ExoPlayer.Builder(context).build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).build())
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && epIndex < episodes.lastIndex) {
                    epIndex += 1
                }
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val r = if (videoSize.height > 0) {
                    (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                } else 0f
                if (r > 0f) aspect = r.coerceIn(0.25f, 4f)
            }
        }
        p.addListener(listener)
        p.prepare()
        if (saved > 1000) p.seekTo(saved)
        p.playWhenReady = active
        p.setPlaybackSpeed(speed)
        player = p
        onDispose {
            val pos = p.currentPosition
            if (pos > 1000 && pos < (p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE) - 1500) {
                prefs.edit().putInt(key, pos.toInt()).apply()
            } else {
                prefs.edit().remove(key).apply()
            }
            p.release()
            player = null
        }
    }
    LaunchedEffect(active, player) {
        val p = player ?: return@LaunchedEffect
        p.playWhenReady = active && !paused
        while (active && player === p) {
            position = p.currentPosition.toFloat()
            p.duration.takeIf { it > 0 }?.let { duration = it.toFloat() }
            delay(400)
        }
    }
    LaunchedEffect(paused, active, player) {
        player?.playWhenReady = active && !paused
    }
    LaunchedEffect(muted, player) { player?.volume = if (muted) 0f else 1f }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
        // 自适应：横屏/方形/竖屏都按真实比例 contain 居中，不拉伸；背景用封面模糊填充
        val cover = item.cover.ifBlank { item.thumb }
        if (cover.isNotBlank()) {
            McmImage(
                model = cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().blur(28.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                background = Color.Black,
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        }
        if (url.isNotBlank()) {
            val screenRatio = (maxWidth.value / maxHeight.value).takeIf { it > 0f } ?: 0.46f
            val safeAspect = if (aspect > 0f) aspect else 9f / 16f
            var vw: androidx.compose.ui.unit.Dp
            var vh: androidx.compose.ui.unit.Dp
            if (safeAspect < 1f) {
                // 竖屏视频：铺满屏幕（cover），多余部分裁切，和设计图一致
                vh = maxHeight
                vw = vh * safeAspect
                if (vw < maxWidth) { vw = maxWidth; vh = vw / safeAspect }
            } else {
                // 横屏/方形：contain 居中，上下/左右留白用模糊封面填充
                vw = if (safeAspect > screenRatio) maxWidth else maxHeight * safeAspect
                vh = vw / safeAspect
            }
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).also { sv ->
                        player?.setVideoSurfaceView(sv)
                        sv.setOnClickListener { paused = !paused }
                    }
                },
                update = { sv -> player?.setVideoSurfaceView(sv) },
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(vw)
                    .height(vh)
                    .pointerInput(Unit) { detectTapGestures(onTap = { paused = !paused }) },
            )
        } else {
            Text("该内容没有视频地址", color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        if (paused) {
            Text("▶", fontSize = 44.sp, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.Center))
        }
        // 底部信息
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp).padding(bottom = 28.dp),
        ) {
            Text(item.user.ifBlank { "作者" }, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (item.title.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(item.title, fontSize = 14.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (episodes.size > 1) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("第 ${epIndex + 1}/${episodes.size} 集 · ${currentEp.title}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.9f), maxLines = 1, modifier = Modifier.weight(1f))
                    if (epIndex < episodes.lastIndex) {
                        Text(
                            text = "下一集 ›",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(Color(0x66000000))
                                .clickable { epIndex += 1 }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (item.desc.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(item.desc, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (item.views > 0) "${item.views} 播放" else "", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                Spacer(Modifier.weight(1f))
                // 进度条
                Box(Modifier.width(120.dp).height(2.dp).background(Color.White.copy(alpha = 0.25f))) {
                    val frac = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Color.White))
                }
                Spacer(Modifier.width(8.dp))
                Text(formatTime(position), fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
            }
        }
        // 右侧操作列
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShortVideoAction(if (liked) "♥" else "♡", item.likes.toString()) {
                scope.launch {
                    runCatching { ReaderApi.likePost(item.id) }.onSuccess { r ->
                        liked = r.liked
                        toast.show(if (r.liked) "已点赞" else "已取消点赞")
                    }
                }
            }
            ShortVideoAction("💬", item.comments.toString()) {
                nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
            }
            ShortVideoAction("↗", "分享") {
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, item.title + "\n" + item.url)
                    }
                    context.startActivity(Intent.createChooser(send, "分享"))
                }
            }
            ShortVideoAction(if (muted) "🔇" else "🔊", if (muted) "静音" else "声音") { muted = !muted }
            ShortVideoAction("${speed}x", "倍速") {
                speed = when (speed) {
                    1f -> 1.25f
                    1.25f -> 1.5f
                    1.5f -> 2f
                    else -> 1f
                }
                player?.setPlaybackSpeed(speed)
            }
            if (episodes.size > 1) {
                ShortVideoAction("☰", "选集") { showEpisodes = true }
                if (epIndex < episodes.lastIndex) {
                    ShortVideoAction("⏭", "下一集") { epIndex += 1 }
                } else {
                    ShortVideoAction("⏭", "已看最后") { }
                }
            }
            ShortVideoAction("Aa", "详情") { nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) } }
        }
        if (showEpisodes && episodes.size > 1) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE6000000))
                    .padding(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("选集", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                    Text("关闭", fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.clickable { showEpisodes = false }.padding(6.dp))
                }
                Spacer(Modifier.height(6.dp))
                episodes.forEachIndexed { i, ep ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (i == epIndex) Color(0x33FFFFFF) else Color.Transparent)
                            .clickable { epIndex = i; showEpisodes = false }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${ep.index}", fontSize = 12.sp, color = if (i == epIndex) Color.White else Color.White.copy(alpha = 0.7f), modifier = Modifier.width(26.dp))
                        Text(ep.title, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (i == epIndex) Text("播放中", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortVideoAction(icon: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Text(icon, fontSize = 24.sp, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
    }
}

private fun formatTime(ms: Float): String {
    val s = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
