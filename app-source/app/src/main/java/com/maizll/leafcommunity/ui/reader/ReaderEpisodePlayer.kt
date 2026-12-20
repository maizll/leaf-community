package com.maizll.leafcommunity.ui.reader

import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import kotlinx.coroutines.delay

/** 文章内嵌剧集播放器：DPlayer 风格控件 + 选集页签 + 全屏/下载，对应主题网页剧集模块。 */
@Composable
fun ReaderEpisodePlayer(episodes: List<VideoEpisode>, fallbackUrl: String = "") {
    val list = remember(episodes, fallbackUrl) {
        if (episodes.isNotEmpty()) episodes
        else if (fallbackUrl.isNotBlank()) listOf(VideoEpisode(1, "第1集", fallbackUrl))
        else emptyList()
    }
    if (list.isEmpty()) return
    var epIndex by remember(list) { mutableIntStateOf(0) }
    val current = list.getOrNull(epIndex) ?: list.first()
    val url = remember(current.url) { absoluteUrl(current.url).trim() }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var paused by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var fullscreen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    DisposableEffect(url) {
        if (url.isBlank()) return@DisposableEffect onDispose { }
        val p = ExoPlayer.Builder(context).build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).build())
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && epIndex < list.lastIndex) {
                    epIndex += 1
                }
            }
        })
        p.prepare()
        p.playWhenReady = true
        player = p
        onDispose { p.release(); player = null }
    }
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            position = p.currentPosition.coerceAtLeast(0L)
            duration = p.duration.coerceAtLeast(0L)
            delay(400)
        }
    }
    LaunchedEffect(paused, player) { player?.playWhenReady = !paused }

    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(4.dp)).background(Color.Black),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { pv -> pv.player = player },
                modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(onTap = { paused = !paused })
                },
            )
            // 右上：下载
            Text(
                "下载",
                fontSize = 10.sp,
                color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    .clip(RoundedCornerShape(99.dp)).background(Color(0x66000000))
                    .clickable {
                        runCatching {
                            val req = DownloadManager.Request(Uri.parse(url))
                                .setTitle(current.title.ifBlank { "视频" })
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "mcm_${itemHash(url)}.mp4")
                            (context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                            android.widget.Toast.makeText(context, "开始下载", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }.padding(horizontal = 9.dp, vertical = 5.dp),
            )
            // 底部：播放/时间/进度/全屏
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (paused) McmIcons.Play else McmIcons.Pause,
                        contentDescription = if (paused) "播放" else "暂停",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable { paused = !paused },
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "${fmt(position)} / ${fmt(duration)}",
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        McmIcons.Fullscreen,
                        contentDescription = "全屏",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp).clickable { fullscreen = true },
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f))
                        .pointerInput(duration) {
                            detectTapGestures { off ->
                                if (duration > 0) {
                                    val frac = (off.x / size.width).coerceIn(0f, 1f)
                                    player?.seekTo((duration * frac).toLong())
                                    position = (duration * frac).toLong()
                                }
                            }
                        },
                ) {
                    val frac = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(frac).height(3.dp).background(McmColors.brand))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // 主题网页同款剧集页签
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            list.forEachIndexed { i, ep ->
                val active = i == epIndex
                Column(
                    modifier = Modifier.clickable { epIndex = i }.padding(bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ep.index}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp))
                                .background(if (active) McmColors.brand else McmColors.text4)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            ep.title.ifBlank { "第${ep.index}集" },
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) McmColors.brand else McmColors.text2,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp))
                            .background(if (active) McmColors.brand else Color.Transparent),
                    )
                }
            }
        }
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            var fsIndex by remember { mutableIntStateOf(epIndex) }
            val fsUrl = remember(fsIndex, list) { absoluteUrl((list.getOrNull(fsIndex) ?: list.first()).url).trim() }
            var fsPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
            DisposableEffect(fsUrl) {
                if (fsUrl.isBlank()) return@DisposableEffect onDispose { }
                val p = ExoPlayer.Builder(context).build()
                p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(fsUrl)).build())
                p.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED && fsIndex < list.lastIndex) fsIndex += 1
                    }
                })
                p.prepare()
                p.playWhenReady = true
                fsPlayer = p
                onDispose { p.release(); fsPlayer = null }
            }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { pv -> pv.player = fsPlayer },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    "关闭",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)
                        .clip(RoundedCornerShape(99.dp)).background(Color(0x88000000))
                        .clickable { fullscreen = false }.padding(horizontal = 12.dp, vertical = 7.dp),
                )
                if (list.size > 1) {
                    Text(
                        "第 ${fsIndex + 1}/${list.size} 集",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp)
                            .clip(RoundedCornerShape(99.dp)).background(Color(0x88000000)).padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

private fun itemHash(url: String): Int = kotlin.math.abs(url.hashCode())
