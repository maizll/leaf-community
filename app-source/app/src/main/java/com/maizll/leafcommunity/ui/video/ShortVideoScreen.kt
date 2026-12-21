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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.heightIn
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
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
    val selectedIndex = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val selected = items.getOrNull(selectedIndex)

    // 多集短剧走独立详情页；普通短视频继续用全屏竖屏滑动流，两种布局不混排。
    if (selected != null && selected.episodes.size > 1) {
        ShortDramaDetailScreen(item = selected)
        return
    }

    val normalItems = remember(items, selected?.id) {
        items.filter { it.episodes.size <= 1 }
    }
    if (normalItems.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("没有可播放的视频", color = Color.White, fontSize = 14.sp)
        }
        return
    }
    val start = remember(normalItems, selected?.id) {
        normalItems.indexOfFirst { it.id == selected?.id }.takeIf { it >= 0 } ?: 0
    }
    val pager = rememberPagerState(initialPage = start, pageCount = { normalItems.size })
    LaunchedEffect(pager.currentPage, normalItems.size) {
        if (pager.currentPage >= normalItems.size - 2) onLoadMore?.invoke()
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF1C1C1F))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF1C1C1F)).statusBarsPadding().height(48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 图标视觉 24dp 不变，触控热区扩到 48dp
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { nav.back() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    McmIcons.Back,
                    contentDescription = "返回",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "短视频",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${pager.currentPage + 1}/${normalItems.size}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.75f),
            )
        }
        VerticalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            beyondViewportPageCount = 1,
        ) { page ->
            ShortVideoPage(item = normalItems[page], active = page == pager.currentPage, onBack = { nav.back() })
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
    var showMore by remember(item.id) { mutableStateOf(false) }
    var showComments by remember(item.id) { mutableStateOf(false) }
    var commentsLoading by remember { mutableStateOf(false) }
    var comments by remember(item.id) { mutableStateOf<List<ReaderComment>>(emptyList()) }
    var commentText by remember { mutableStateOf("") }
    var commentCount by remember(item.id) { mutableIntStateOf(item.comments) }
    var commentSending by remember { mutableStateOf(false) }
    var faved by remember { mutableStateOf(false) }
    var autoNext by remember { mutableStateOf(true) }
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
                if (playbackState == Player.STATE_ENDED && autoNext && epIndex < episodes.lastIndex) {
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
            val exo = player
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        player = exo
                    }
                },
                update = { pv ->
                    pv.player = player
                    pv.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(vw)
                    .height(vh)
                    .pointerInput(Unit) { detectTapGestures(onTap = { paused = !paused }) }
                    .semantics {
                        contentDescription = if (paused) "已暂停，点按继续播放" else "正在播放，点按暂停"
                        onClick(label = if (paused) "继续播放" else "暂停") {
                            paused = !paused
                            true
                        }
                    },
            )
        } else {
            Text("该内容没有视频地址", color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        // 视频右上角：更多（顶栏已由页面统一承载）；视觉 36dp 圆，触控热区 48dp
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable { showMore = true },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0x55000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    McmIcons.MoreVertical,
                    contentDescription = "更多",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        // 底部信息：作者 / 标题 / 集数条 + 选集 / 下一集 / 进度条
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(item.user.ifBlank { "作者" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (item.title.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(item.title, fontSize = 13.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (episodes.size > 1) "短剧 · 第 ${epIndex + 1}/${episodes.size} 集 · 本集：${currentEp.title}" else (item.desc.ifBlank { "短视频" }),
                    fontSize = 10.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(McmRadius.full)).background(Color(0x6B000000)).padding(horizontal = 9.dp, vertical = 5.dp),
                )
                if (episodes.size > 1) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .clickable { showEpisodes = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "选集",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(McmRadius.full)).background(Color(0x33FFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .clickable(enabled = epIndex < episodes.lastIndex) { epIndex += 1 },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (epIndex < episodes.lastIndex) "下一集 ›" else "已看最后",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(McmRadius.full)).background(McmColors.brand).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val frac = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.3f))) {
                Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Color.White))
            }
        }
        // 右侧：只保留 5 个核心操作
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 140.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFD9DBDF)),
                contentAlignment = Alignment.Center,
            ) {
                Text(item.user.take(1).ifBlank { "麦" }, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3A3D42))
            }
            ShortVideoAction(McmIcons.LikeFilled, item.likes.toString(), description = "点赞", tint = Color(0xFFFF2D55), iconSize = 34.dp) {
                scope.launch {
                    runCatching { ReaderApi.likePost(item.id) }.onSuccess { r ->
                        liked = r.liked
                        toast.show(if (r.liked) "已点赞" else "已取消点赞")
                    }
                }
            }
            ShortVideoAction(McmIcons.CommentFilled, commentCount.toString(), description = "评论", iconSize = 32.dp) {
                showComments = true
                if (comments.isEmpty() && !commentsLoading) {
                    commentsLoading = true
                    scope.launch {
                        runCatching { ReaderApi.getComments(item.id, 30, page = 1) }
                            .onSuccess { page ->
                                comments = page.items
                                commentCount = page.total.coerceAtLeast(page.items.size)
                                commentsLoading = false
                            }
                            .onFailure {
                                commentsLoading = false
                                toast.show(it.message?.ifBlank { "评论加载失败" } ?: "评论加载失败")
                            }
                    }
                }
            }
            ShortVideoAction(McmIcons.StarFilled, "收藏", description = "收藏", iconSize = 32.dp) {
                scope.launch {
                    runCatching { ReaderApi.favoritePost(item.id) }.onSuccess { r ->
                        faved = r.faved
                        toast.show(if (r.faved) "已收藏" else "已取消收藏")
                    }
                }
            }
            ShortVideoAction(McmIcons.Share, "分享", description = "分享", iconSize = 32.dp) {
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, item.title + "\n" + item.url)
                    }
                    context.startActivity(Intent.createChooser(send, "分享"))
                }
            }
        }
        if (showComments) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 460.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color(0xFF17181C)).padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Box(Modifier.size(36.dp, 4.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(9.dp)).background(Color(0xFF555555)))
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("评论 $commentCount", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable { showComments = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (commentsLoading) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { Text("评论加载中…", color = Color(0xFF9AA0AD), fontSize = 12.sp) }
                } else if (comments.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { Text("还没有评论，来抢沙发", color = Color(0xFF9AA0AD), fontSize = 12.sp) }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(comments, key = { it.id }) { c ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(c.user.ifBlank { "用户" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                                Text(c.time, fontSize = 10.sp, color = Color(0xFF737780))
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(c.content, fontSize = 12.sp, color = Color(0xFFD6D8DF), modifier = Modifier.padding(start = 0.dp, top = 3.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(99.dp)).background(Color(0xFF25272E)).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        if (commentText.isEmpty()) Text("说点什么…", fontSize = 12.sp, color = Color(0xFF737780))
                        BasicTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable(enabled = commentText.isNotBlank() && !commentSending) {
                                commentSending = true
                                val text = commentText.trim()
                                scope.launch {
                                    runCatching { ReaderApi.addComment(item.id, text) }
                                        .onSuccess {
                                            commentText = ""
                                            commentSending = false
                                            runCatching { ReaderApi.getComments(item.id, 30, page = 1) }
                                                .onSuccess { page -> comments = page.items; commentCount = page.total.coerceAtLeast(page.items.size) }
                                            toast.show("评论已发送")
                                        }
                                        .onFailure {
                                            commentSending = false
                                            toast.show(it.message?.ifBlank { "评论发送失败" } ?: "评论发送失败")
                                        }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (commentSending) "发送中" else "发送",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(McmColors.brand)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        if (showEpisodes && episodes.size > 1) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color(0xFF17181C)).padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Box(Modifier.size(36.dp, 4.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(9.dp)).background(Color(0xFF555555)))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("选集", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("共 ${episodes.size} 集", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable { showEpisodes = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                    }
                }
                Spacer(Modifier.height(12.dp))
                episodes.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { ci, ep ->
                            val i = episodes.indexOf(ep)
                            // 外层 48dp 触控热区，内层保持原 42dp 视觉格
                            Box(
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable { epIndex = i; showEpisodes = false },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (i == epIndex) McmColors.brand else Color(0xFF25272E)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${ep.index}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        if (i == epIndex) Text("播放中", fontSize = 7.sp, color = Color.White.copy(alpha = 0.8f))
                                    }
                                }
                            }
                        }
                        repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("自动连播下一集", fontSize = 12.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = autoNext,
                                role = Role.Switch,
                                onValueChange = { autoNext = it },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier.width(36.dp).height(20.dp).clip(RoundedCornerShape(99.dp))
                                .background(if (autoNext) McmColors.brand else Color(0xFF3A3D45))
                                .padding(2.dp),
                            contentAlignment = if (autoNext) Alignment.CenterEnd else Alignment.CenterStart,
                        ) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
            }
        }
        if (showMore) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color(0xFF17181C)).padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Box(Modifier.size(36.dp, 4.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(9.dp)).background(Color(0xFF555555)))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("更多", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable { showMore = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("倍速", fontSize = 13.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                    listOf(1f, 1.25f, 1.5f, 2f).forEach { v ->
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .widthIn(min = 48.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { speed = v; player?.setPlaybackSpeed(v) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${v}x",
                                fontSize = 11.sp,
                                color = if (speed == v) Color.White else Color(0xFFC9CCD4),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                                    .background(if (speed == v) McmColors.brand else Color(0xFF25272E))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("声音", fontSize = 13.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { muted = !muted },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (muted) "静音" else "有声",
                            fontSize = 11.sp,
                            color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0xFF25272E)).padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .clickable {
                            showMore = false
                            nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("帖子详情", fontSize = 13.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                    Text("›", fontSize = 16.sp, color = Color(0xFF9AA0AD), modifier = Modifier.padding(horizontal = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun ShortVideoAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String = label,
    iconSize: androidx.compose.ui.unit.Dp = 30.dp,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(onClick = onClick),
    ) {
        // 图标不再重复播报名称（名称由语义提供）
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1)
    }
}

private fun formatTime(ms: Float): String {
    val s = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
