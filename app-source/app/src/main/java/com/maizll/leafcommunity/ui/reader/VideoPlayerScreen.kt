package com.maizll.leafcommunity.ui.reader

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 全屏视频播放：系统 VideoView + 进度记忆 + 倍速（1.0/1.5/2.0）。 */
@Composable
fun VideoPlayerScreen(url: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val full = remember(url) { absoluteUrl(url).trim() }
    val prefs = remember { context.applicationContext.getSharedPreferences("mcm_video", Context.MODE_PRIVATE) }
    val key = remember(full) { "pos_" + full.hashCode() }
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var speed by remember { mutableStateOf(1.0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            val saved = prefs.getInt(key, 0)
                            if (saved > 1000) seekTo(saved)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
                            }
                            start()
                        }
                        setOnCompletionListener {
                            prefs.edit().remove(key).apply()
                        }
                        val mc = MediaController(ctx)
                        mc.setAnchorView(this)
                        setMediaController(mc)
                        if (full.isNotBlank()) setVideoURI(Uri.parse(full))
                        videoView = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            // 顶部 48dp 返回条：返回热区 48dp、标题 15/600 单行省略
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmPressable(
                    onClick = { savePosition(videoView, prefs, key); onDismiss() },
                    shape = RoundedCornerShape(McmRadius.full),
                    minTouchSize = 48.dp,
                ) {
                    Text(
                        text = "‹ 返回",
                        fontSize = McmFont.f15,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(Color(0x66000000))
                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                    )
                }
                Text(
                    text = title.take(20),
                    fontSize = McmFont.noteTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = McmSpace.s1),
                )
            }
            // 底部控制区：倍速 chip 视觉 32dp、热区 48dp
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("倍速", fontSize = McmFont.caption, color = Color.White.copy(alpha = 0.75f))
                listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                    McmPressable(
                        onClick = {
                            speed = s
                            videoView?.let { v -> setVideoSpeed(v, s) }
                        },
                        shape = RoundedCornerShape(McmRadius.full),
                        minTouchSize = 48.dp,
                    ) {
                        Text(
                            text = if (s == 1f) "1x" else "${s}x",
                            fontSize = McmFont.caption,
                            color = if (speed == s) Color.Black else Color.White,
                            fontWeight = if (speed == s) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(if (speed == s) Color.White else Color(0x66000000))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { savePosition(videoView, prefs, key) }
    }
}

private fun savePosition(v: VideoView?, prefs: android.content.SharedPreferences, key: String) {
    runCatching {
        val pos = v?.currentPosition ?: 0
        if (pos > 1000) prefs.edit().putInt(key, pos).apply() else prefs.edit().remove(key).apply()
    }
}

private fun setVideoSpeed(v: VideoView, speed: Float) {
    runCatching {
        val f = VideoView::class.java.getDeclaredField("mMediaPlayer")
        f.isAccessible = true
        val mp = f.get(v) as? MediaPlayer ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mp.playbackParams = mp.playbackParams.setSpeed(speed)
        }
    }
}
