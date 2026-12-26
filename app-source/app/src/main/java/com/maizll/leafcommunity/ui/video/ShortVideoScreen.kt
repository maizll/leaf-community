package com.maizll.leafcommunity.ui.video

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.ui.common.HtmlContent
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmDarkFieldColors
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.player.McmPlayerController
import com.maizll.leafcommunity.ui.common.player.McmPlayerProgress
import com.maizll.leafcommunity.ui.common.player.McmPlayerStatusOverlay
import com.maizll.leafcommunity.ui.common.player.rememberMcmPlayerLifecycle
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 类短剧的竖屏短视频流：上下滑动切换、ExoPlayer 播放、进度记忆、倍速/静音、点赞/评论/分享。 */
@OptIn(ExperimentalMaterial3Api::class)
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
        // 深色顶栏改用 M3 CenterAlignedTopAppBar：48dp 高度、状态栏 inset 由官方组件处理
        CenterAlignedTopAppBar(
            title = {
                Text(
                    "短视频",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            },
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = {
                IconButton(onClick = { nav.back() }) {
                    Icon(
                        McmIcons.Back,
                        contentDescription = "返回",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            actions = {
                Text(
                    "${pager.currentPage + 1}/${normalItems.size}",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(end = 12.dp),
                )
            },
            expandedHeight = 48.dp,
            windowInsets = WindowInsets.statusBars,
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color(0xFF1C1C1F),
                scrolledContainerColor = Color(0xFF1C1C1F),
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
        )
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
    val player = remember { McmPlayerController() }
    val position = player.state.positionMs.toFloat()
    val duration = player.state.durationMs.toFloat()
    val aspect = player.state.aspectRatio
    val boundPlayer = player.platformPlayer
    rememberMcmPlayerLifecycle(player)

    // 播放器生命周期统一交给共享 McmPlayerController（ExoPlayer 创建/释放、进度/缓冲/错误/宽高比状态）
    DisposableEffect(url) {
        if (url.isBlank()) return@DisposableEffect onDispose { }
        val saved = prefs.getInt(key, 0).toLong()
        player.onEnded = {
            if (autoNext && epIndex < episodes.lastIndex) {
                epIndex += 1
            }
        }
        player.attach(
            context = context,
            url = url,
            playWhenReady = active,
            startPositionMs = if (saved > 1000) saved else 0L,
        )
        player.setSpeed(speed)
        onDispose {
            // 释放前先同步一次进度；进度记忆只从 state 读取
            player.syncProgress()
            val pos = player.state.positionMs
            val dur = player.state.durationMs
            if (McmPlayerProgress.shouldSave(pos, dur)) {
                prefs.edit().putInt(key, pos.toInt()).apply()
            } else {
                prefs.edit().remove(key).apply()
            }
            player.release()
        }
    }
    LaunchedEffect(active, url, player) {
        if (url.isBlank()) return@LaunchedEffect
        player.setPlayWhenReady(active && !paused)
        while (active) {
            player.syncProgress()
            delay(400)
        }
    }
    LaunchedEffect(paused, active, url, player) {
        if (url.isNotBlank()) player.setPlayWhenReady(active && !paused)
    }
    LaunchedEffect(muted, url, player) {
        if (url.isNotBlank()) player.setVolume(if (muted) 0f else 1f)
    }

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
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setPlayer(boundPlayer)
                    }
                },
                update = { pv ->
                    pv.player = boundPlayer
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
        // 统一缓冲/错误提示（共享 McmPlayerStatusOverlay：缓冲转圈 / 失败原因 + 重试）
        McmPlayerStatusOverlay(
            state = player.state,
            onRetry = { player.retry() },
            modifier = Modifier.align(Alignment.Center),
        )
        // 视频右上角：更多（顶栏已由页面统一承载）；视觉 36dp 圆，触控热区 48dp（M3 IconButton）
        IconButton(
            onClick = { showMore = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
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
                            if (epIndex < episodes.lastIndex) "下一集 ›" else "已是最后一集",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(McmRadius.full)).background(McmColors.brandOnWhite).padding(horizontal = 12.dp, vertical = 6.dp),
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
            // 评论区：M3 ModalBottomSheet（拖拽关闭 / 遮罩点击关闭 / 返回键关闭）
            McmBottomSheet(
                onDismissRequest = { showComments = false },
                containerColor = Color(0xFF17181C),
                contentColor = Color.White,
                dragHandleColor = Color(0xFF555555),
            ) { hide ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("评论 $commentCount", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = hide) {
                            Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (commentsLoading) {
                        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            Text("评论加载中…", color = Color(0xFF9AA0AD), fontSize = 12.sp)
                        }
                    } else if (comments.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            Text("还没有评论，来抢沙发", color = Color(0xFF9AA0AD), fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(comments, key = { it.id }) { c ->
                                Row(Modifier.fillMaxWidth()) {
                                    Text(c.user.ifBlank { "用户" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                                    Text(c.time, fontSize = 10.sp, color = Color(0xFF737780))
                                }
                                HtmlContent(
                                    html = c.content,
                                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                                    textColor = Color(0xFFD6D8DF),
                                    fontSize = 12.sp,
                                    lineHeightMultiplier = 1.5f,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("说点什么…", fontSize = 12.sp) },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                            shape = RoundedCornerShape(99.dp),
                            colors = McmDarkFieldColors(),
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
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
                            enabled = commentText.isNotBlank() && !commentSending,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = McmColors.brandOnWhite,
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF2B2B30),
                                disabledContentColor = Color.White.copy(alpha = 0.4f),
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(if (commentSending) "发送中" else "发送", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (showEpisodes && episodes.size > 1) {
            McmBottomSheet(
                onDismissRequest = { showEpisodes = false },
                containerColor = Color(0xFF17181C),
                contentColor = Color.White,
                dragHandleColor = Color(0xFF555555),
            ) { hide ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("选集", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("共 ${episodes.size} 集", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = hide) {
                            Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    episodes.withIndex().chunked(5).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { indexed ->
                                val i = indexed.index
                                val ep = indexed.value
                                val select: () -> Unit = {
                                    epIndex = i
                                    hide()
                                }
                                if (i == epIndex) {
                                    Button(
                                        onClick = select,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = McmColors.brandOnWhite,
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${ep.index}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("播放中", fontSize = 7.sp, color = Color.White)
                                        }
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = select,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = Color(0xFF25272E),
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Text("${ep.index}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "自动连播下一集",
                            fontSize = 12.sp,
                            color = Color(0xFFD6D8DF),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = autoNext,
                            onCheckedChange = { autoNext = it },
                            modifier = Modifier.semantics { contentDescription = "自动连播下一集" },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = McmColors.brandOnWhite,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF3A3D45),
                                uncheckedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        }
        if (showMore) {
            McmBottomSheet(
                onDismissRequest = { showMore = false },
                containerColor = Color(0xFF17181C),
                contentColor = Color.White,
                dragHandleColor = Color(0xFF555555),
            ) { hide ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("更多", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = hide) {
                            Text("收起", fontSize = 11.sp, color = Color(0xFF9AA0AD))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("倍速", fontSize = 13.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                        listOf(1f, 1.25f, 1.5f, 2f).forEach { v ->
                            FilterChip(
                                selected = speed == v,
                                onClick = { speed = v; player.setSpeed(v) },
                                label = { Text("${v}x", fontSize = 11.sp, maxLines = 1) },
                                modifier = Modifier.padding(start = 6.dp),
                                shape = RoundedCornerShape(99.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF25272E),
                                    labelColor = Color(0xFFC9CCD4),
                                    selectedContainerColor = McmColors.brandOnWhite,
                                    selectedLabelColor = Color.White,
                                ),
                                border = null,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("声音", fontSize = 13.sp, color = Color(0xFFD6D8DF), modifier = Modifier.weight(1f))
                        Switch(
                            checked = !muted,
                            onCheckedChange = { muted = !it },
                            modifier = Modifier.semantics { contentDescription = "声音" },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = McmColors.brandOnWhite,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF3A3D45),
                                uncheckedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                    ListItem(
                        headlineContent = {
                            Text("帖子详情", fontSize = 13.sp, color = Color(0xFFD6D8DF))
                        },
                        trailingContent = {
                            Text("›", fontSize = 16.sp, color = Color(0xFF9AA0AD))
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hide()
                                nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                            }
                            .semantics { role = Role.Button },
                    )
                    Spacer(Modifier.height(8.dp))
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
