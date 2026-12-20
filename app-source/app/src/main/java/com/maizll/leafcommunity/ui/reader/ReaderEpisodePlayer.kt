package com.maizll.leafcommunity.ui.reader

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius

/** 文章详情内嵌剧集播放器：第一集/多集切换，和主题剧集模块对应。 */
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
    var fullscreen by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    DisposableEffect(url) {
        if (url.isBlank()) return@DisposableEffect onDispose { }
        val p = ExoPlayer.Builder(context).build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).build())
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && epIndex < list.lastIndex) epIndex += 1
            }
        })
        p.prepare()
        player = p
        onDispose { p.release(); player = null }
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(McmRadius.md)).background(Color.Black),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { pv -> pv.player = player },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            Text(
                "全屏观看",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    .clip(RoundedCornerShape(99.dp)).background(Color(0x66000000))
                    .clickable { fullscreen = true }.padding(horizontal = 9.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "选集 · 共 ${list.size} 集",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (epIndex < list.lastIndex) "下一集 ›" else "已看最后",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (epIndex < list.lastIndex) McmColors.brand else McmColors.text4,
                modifier = Modifier.clip(RoundedCornerShape(McmRadius.full)).background(McmColors.brandSoft)
                    .clickable(enabled = epIndex < list.lastIndex) { epIndex += 1 }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            list.forEachIndexed { i, ep ->
                Text(
                    "${ep.index}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (i == epIndex) Color.White else McmColors.text3,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (i == epIndex) McmColors.brand else McmColors.bg2)
                        .clickable { epIndex = i }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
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
