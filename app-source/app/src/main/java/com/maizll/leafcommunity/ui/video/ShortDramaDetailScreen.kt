package com.maizll.leafcommunity.ui.video

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.ui.common.HtmlContent
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.player.McmPlayerController
import com.maizll.leafcommunity.ui.common.player.McmPlayerProgress
import com.maizll.leafcommunity.ui.common.player.McmPlayerState
import com.maizll.leafcommunity.ui.common.player.McmPlayerStatusOverlay
import com.maizll.leafcommunity.ui.common.player.rememberMcmPlayerLifecycle
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.author.AuthorScreen
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.Locale


/**
 * 快手式短剧详情页。
 *
 * 只用于多集短剧（episodes.size > 1），普通短视频仍走 ShortVideoScreen 的竖屏 Pager。
 * 版式：顶栏（短剧标题 + 返回 + 更多） → 竖版优先的视频区（弹幕叠层 / 全屏观看 / 右侧头像关注与点赞评论收藏分享）
 * → 视频下方信息区（作者信息 → 剧集卡片 → 弹幕开关 + 评论输入框）。
 *
 * 颜色 / 圆角 / 间距取主题令牌（McmColors / McmRadius / McmSpace），浅色深色自适应；
 * 点赞 / 收藏 / 关注 / 弹幕开关由 [ShortDramaViewModel] 持有，页面只订阅状态并转发点击。
 */
@Composable
fun ShortDramaDetailScreen(
    item: PostItem,
    /** 仅测试/截图使用：跳过 ExoPlayer 创建与网络请求，视频位渲染静态占位。 */
    preview: Boolean = false,
    /** 仅测试/截图使用：预览模式下的弹幕/评论数据（不请求 ReaderApi.getComments）。 */
    previewComments: List<ReaderComment> = emptyList(),
) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val nav = LocalMcmNavigator.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val episodes = remember(item.id, item.episodes, item.video) {
        if (item.episodes.isNotEmpty()) item.episodes else listOf(VideoEpisode(1, "第1集", item.video))
    }
    var epIndex by remember(item.id) { mutableIntStateOf(0) }
    val currentEp = episodes.getOrNull(epIndex) ?: episodes.first()
    val url = remember(currentEp.url, item.video) {
        absoluteUrl(currentEp.url.ifBlank { item.video }).trim()
    }

    var showEpisodes by remember(item.id) { mutableStateOf(false) }
    var showMore by remember(item.id) { mutableStateOf(false) }
    var showComments by remember(item.id) { mutableStateOf(false) }
    var fullscreen by remember(item.id) { mutableStateOf(false) }

    var commentsLoading by remember(item.id) { mutableStateOf(false) }
    var commentsError by remember(item.id) { mutableStateOf<String?>(null) }
    var comments by remember(item.id) {
        mutableStateOf(if (preview) previewComments else emptyList())
    }
    var commentCount by remember(item.id) { mutableIntStateOf(item.comments) }
    var commentsRequest by remember(item.id) { mutableIntStateOf(0) }
    var commentText by remember(item.id) { mutableStateOf("") }
    var commentSending by remember(item.id) { mutableStateOf(false) }

    // 交互状态（点赞 / 收藏 / 关注 / 弹幕开关）统一由 ViewModel 持有，页面只订阅
    val vm: ShortDramaViewModel = viewModel(key = "short-drama-${item.id}")
    val ui by vm.state.collectAsState()
    LaunchedEffect(vm) { vm.events.collect { msg -> toast.show(msg) } }
    LaunchedEffect(item.id, preview) { vm.bind(item, preview) }
    val liked = ui.liked
    val likeCount = ui.likeCount
    val likeBusy = ui.likeBusy
    val faved = ui.faved
    val favCount = ui.favCount
    val favCountKnown = ui.favCountKnown
    val favBusy = ui.favBusy
    val shareCount = ui.shareCount
    val shareCountKnown = ui.shareCountKnown
    val following = ui.following
    val followBusy = ui.followBusy
    val authorId = ui.authorId
    val authorUnavailable = ui.authorUnavailable
    val authorName = ui.authorName
    val authorAvatar = ui.authorAvatar

    var autoNext by remember(item.id) { mutableStateOf(true) }
    var paused by remember(item.id) { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    // 全屏期间统一播放器继续播放（paused 暂置 false），退出时恢复进入前的暂停态（保持原「全屏自动播放、退出按竖屏暂停态」语义）
    var pausedBeforeFullscreen by remember(item.id) { mutableStateOf(false) }
    val player = remember { McmPlayerController() }
    val boundPlayer = player.platformPlayer
    rememberMcmPlayerLifecycle(player, enabled = !preview)

    val prefs = remember { context.applicationContext.getSharedPreferences("mcm_video", Context.MODE_PRIVATE) }
    val key = remember(url) { "pos_" + url.hashCode() }

    // 输入法弹出时收起弹幕区和视频，保证常驻输入框仍在键盘上方。
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val latestAutoNext by rememberUpdatedState(autoNext)
    val latestEpIndex by rememberUpdatedState(epIndex)
    val latestEpisodeCount by rememberUpdatedState(episodes.size)

    // 播放器生命周期统一交给共享 McmPlayerController（内联与全屏共用同一控制器/同一 ExoPlayer）
    DisposableEffect(url) {
        // 预览/截图（JVM 无 ExoPlayer）或无视频地址时不创建播放器
        if (preview || url.isBlank()) return@DisposableEffect onDispose { }
        val saved = prefs.getInt(key, 0).toLong()
        player.onEnded = {
            if (latestAutoNext && latestEpIndex < latestEpisodeCount - 1) {
                epIndex = latestEpIndex + 1
            }
        }
        player.attach(
            context = context,
            url = url,
            playWhenReady = !paused,
            startPositionMs = if (saved > 1000) saved else 0L,
        )
        player.setSpeed(speed)
        player.setVolume(if (muted) 0f else 1f)
        onDispose {
            // 释放前先同步一次进度；进度记忆只从 state 读取
            player.syncProgress()
            val pos = player.state.positionMs
            val duration = player.state.durationMs
            if (McmPlayerProgress.shouldSave(pos, duration)) {
                prefs.edit().putInt(key, pos.toInt()).apply()
            } else {
                prefs.edit().remove(key).apply()
            }
            player.release()
        }
    }

    LaunchedEffect(url, player) {
        if (preview || url.isBlank()) return@LaunchedEffect
        while (true) {
            player.syncProgress()
            delay(400L)
        }
    }
    LaunchedEffect(paused, url, player) {
        if (!preview && url.isNotBlank()) player.setPlayWhenReady(!paused)
    }
    LaunchedEffect(muted, url, player) {
        if (!preview && url.isNotBlank()) player.setVolume(if (muted) 0f else 1f)
    }
    LaunchedEffect(speed, url, player) {
        if (!preview && url.isNotBlank()) player.setSpeed(speed)
    }

    // 退出全屏：回传全屏进度（同一控制器，进度连续），并恢复进入全屏前的竖屏暂停态
    val closeFullscreen: () -> Unit = {
        player.exitFullscreen()
        paused = pausedBeforeFullscreen
        player.setPlayWhenReady(!pausedBeforeFullscreen)
        fullscreen = false
    }

    LaunchedEffect(item.id, commentsRequest) {
        if (preview) return@LaunchedEffect
        commentsLoading = true
        commentsError = null
        runCatching { ReaderApi.getComments(item.id, 30, page = 1) }
            .onSuccess { page ->
                comments = page.items
                commentCount = page.total.coerceAtLeast(page.items.size)
            }
            .onFailure {
                commentsError = it.message?.ifBlank { "评论加载失败" } ?: "评论加载失败"
            }
        commentsLoading = false
    }

    val sendComment: () -> Unit = {
        val text = commentText.trim()
        if (text.isNotEmpty() && !commentSending) {
            commentSending = true
            scope.launch {
                runCatching { ReaderApi.addComment(item.id, text) }
                    .onSuccess { result ->
                        commentText = ""
                        commentSending = false
                        commentCount = if (result.comments >= 0) result.comments else commentCount + 1
                        focusManager.clearFocus()
                        toast.show("评论已发送")
                        commentsRequest += 1
                    }
                    .onFailure {
                        commentSending = false
                        toast.show(it.message?.ifBlank { "评论发送失败" } ?: "评论发送失败")
                    }
            }
        }
    }

    val share: () -> Unit = {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, item.title + "\n" + item.url)
            }
            context.startActivity(Intent.createChooser(send, "分享"))
        }.onFailure { toast.show("没有可用的分享应用") }
    }

    val openEpisodes: () -> Unit = {
        focusManager.clearFocus()
        showComments = false
        showMore = false
        showEpisodes = true
    }
    val openComments: () -> Unit = {
        focusManager.clearFocus()
        showEpisodes = false
        showMore = false
        showComments = true
    }
    val openMore: () -> Unit = {
        focusManager.clearFocus()
        showComments = false
        showEpisodes = false
        showMore = true
    }
    val closeComments: () -> Unit = {
        focusManager.clearFocus()
        showComments = false
    }
    val closeEpisodes: () -> Unit = {
        showEpisodes = false
    }
    val closeMore: () -> Unit = {
        showMore = false
    }

    val openAuthor: () -> Unit = {
        if (authorId > 0L) {
            nav.push("作者主页") { AuthorScreen.Open(uid = authorId.toInt()) }
        } else {
            toast.show("作者信息未取到，暂不能进入作者主页")
        }
    }
    // 作者行第二行：播放量 + 发布时间
    val authorMeta = remember(item.id, item.views, item.time) {
        buildList {
            if (item.views > 0) add("播放量${formatCount(item.views)}")
            item.time.trim().takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ").ifBlank { "暂无播放数据" }
    }
    val displayAuthor = authorName.ifBlank { item.user.ifBlank { "作者" } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DramaDetailTokens.Background)
            .imePadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            DramaTopBar(
                title = item.title.ifBlank { "短剧" },
                onBack = { nav.back() },
                onMore = openMore,
            )
            if (!imeVisible) {
                // 视频区占满顶栏与底部信息区之间的全部高度；PlayerView 用 FIT 居中，竖版短剧铺满高度、不再出现上下大黑边
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                ) {
                    if (!fullscreen) {
                        DramaVideoBox(
                            item = item,
                            url = url,
                            player = boundPlayer,
                            playerState = player.state,
                            onRetry = { player.retry() },
                            paused = paused,
                            preview = preview,
                            onTogglePause = { paused = !paused },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        // 全屏时内联 PlayerView 退出组合，确保同一时刻只有一个 PlayerView 绑定共享控制器
                        Box(Modifier.fillMaxSize().background(Color.Black))
                    }
                    // 弹幕叠在视频顶部（关闭或无弹幕时不显示，不单独占上方空白块）
                    DramaDanmuArea(
                        comments = comments,
                        enabled = ui.danmuEnabled,
                        animated = !preview,
                        overlay = true,
                        areaHeight = DramaDetailTokens.DanmuOverlayHeight,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(DramaDetailTokens.DanmuOverlayHeight),
                    )
                    DramaFullscreenRow(
                        hasNext = epIndex < episodes.lastIndex,
                        onFullscreen = {
                            pausedBeforeFullscreen = paused
                            paused = false
                            player.enterFullscreen()
                            player.setPlayWhenReady(true)
                            fullscreen = true
                        },
                        onNext = { if (epIndex < episodes.lastIndex) epIndex += 1 },
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                    DramaActionBar(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp),
                        avatar = authorAvatar,
                        authorName = displayAuthor,
                        authorId = authorId,
                        following = following,
                        followBusy = followBusy,
                        onToggleFollow = { vm.toggleFollow() },
                        onAvatarClick = openAuthor,
                        liked = liked,
                        likeCount = likeCount,
                        likeBusy = likeBusy,
                        onLike = { vm.toggleLike(item.id) },
                        commentCount = commentCount,
                        onComment = openComments,
                        faved = faved,
                        favCount = favCount,
                        favCountKnown = favCountKnown,
                        favBusy = favBusy,
                        onFavorite = { vm.toggleFavorite(item.id) },
                        shareCount = shareCount,
                        shareCountKnown = shareCountKnown,
                        onShare = share,
                    )
                }
            } else {
                // 输入法弹出时让出视频区，评论输入框贴键盘上方
                Spacer(Modifier.weight(1f))
            }
            DramaBottomInfo(
                modifier = Modifier.fillMaxWidth(),
                danmuEnabled = ui.danmuEnabled,
                onToggleDanmu = { vm.setDanmu(!ui.danmuEnabled) },
                authorName = displayAuthor,
                authorAvatar = authorAvatar,
                authorMeta = authorMeta,
                following = following,
                followBusy = followBusy,
                followEnabled = authorId > 0L,
                onToggleFollow = { vm.toggleFollow() },
                onOpenAuthor = openAuthor,
                episodeCount = episodes.size,
                currentEpisode = epIndex + 1,
                onOpenEpisodes = openEpisodes,
                commentText = commentText,
                onCommentTextChange = { commentText = it },
                commentSending = commentSending,
                onSendComment = sendComment,
            )
        }

        if (showComments) {
            DramaCommentsSheet(
                comments = comments,
                total = commentCount,
                loading = commentsLoading,
                error = commentsError,
                sending = commentSending,
                text = commentText,
                onTextChange = { commentText = it },
                onSend = sendComment,
                onRetry = { commentsRequest += 1 },
                onDismiss = closeComments,
            )
        }
        if (showEpisodes) {
            DramaEpisodesSheet(
                episodes = episodes,
                epIndex = epIndex,
                autoNext = autoNext,
                onAutoNextChange = { autoNext = it },
                // 选中后由面板内部播放 M3 收起动画，再回调 onDismiss 置 false
                onSelect = { epIndex = it },
                onDismiss = closeEpisodes,
            )
        }
        if (showMore) {
            DramaMoreSheet(
                speed = speed,
                muted = muted,
                authorUnavailable = authorUnavailable,
                onSpeedChange = { speed = it },
                onToggleMute = { muted = !muted },
                onOpenPost = {
                    showMore = false
                    nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                },
                onDismiss = closeMore,
            )
        }
        if (fullscreen) {
            DramaFullscreenDialog(
                episodes = episodes,
                episodeIndex = epIndex,
                controller = player,
                onDismiss = closeFullscreen,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaTopBar(title: String, onBack: () -> Unit, onMore: () -> Unit) {
    // 深色顶栏改用 M3 CenterAlignedTopAppBar：48dp 高度，状态栏 inset 由官方组件处理
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = title,
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.fillMaxWidth(),
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    McmIcons.Back,
                    contentDescription = "返回",
                    tint = McmColors.text,
                    modifier = Modifier.size(McmSize.topBarBack),
                )
            }
        },
        actions = {
            IconButton(onClick = onMore) {
                Icon(
                    McmIcons.MoreVertical,
                    contentDescription = "更多",
                    tint = McmColors.text,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        expandedHeight = DramaDetailTokens.NavHeight,
        windowInsets = WindowInsets.statusBars,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = DramaDetailTokens.Background,
            scrolledContainerColor = DramaDetailTokens.Background,
            titleContentColor = McmColors.text,
            navigationIconContentColor = McmColors.text,
            actionIconContentColor = McmColors.text,
        ),
    )
}

@Composable
private fun DramaVideoBox(
    item: PostItem,
    url: String,
    player: Player?,
    playerState: McmPlayerState,
    onRetry: () -> Unit,
    paused: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black),
    ) {
        // 背景用封面模糊填充；真正的 PlayerView 仍然 16:9 contain 居中，不裁切、不拉伸。
        val cover = item.cover.ifBlank { item.thumb }
        if (cover.isNotBlank()) {
            McmImage(
                model = cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().blur(24.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                background = Color.Black,
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))
        }
        if (preview) {
            // JVM 截图占位：与真实 PlayerView 同为 16:9、fillMaxSize 的画面区域，不创建 ExoPlayer
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = McmIcons.Play,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "视频画面（JVM 占位）",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                    )
                }
            }
        } else if (url.isNotBlank()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                update = { pv ->
                    pv.player = player
                    pv.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { onTogglePause() }) }
                    .semantics {
                        contentDescription = if (paused) "已暂停，点按继续播放" else "正在播放，点按暂停"
                        onClick(label = if (paused) "继续播放" else "暂停") {
                            onTogglePause()
                            true
                        }
                    },
            )
        } else {
            Text(
                text = "该内容没有视频地址",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        McmPlayerStatusOverlay(
            state = playerState,
            onRetry = onRetry,
            modifier = Modifier.align(Alignment.Center),
            preview = preview,
        )
        if (paused && url.isNotBlank() && !preview) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    McmIcons.Play,
                    contentDescription = "继续播放",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun DramaFullscreenRow(
    hasNext: Boolean,
    onFullscreen: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(start = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        McmPressable(
            onClick = onFullscreen,
            modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp),
            shape = RoundedCornerShape(McmRadius.full),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.coverBadgeScrim)
                    .border(1.dp, McmColors.onCover.copy(alpha = 0.28f), RoundedCornerShape(McmRadius.full))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    McmIcons.Fullscreen,
                    contentDescription = null,
                    tint = McmColors.onCover,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "全屏观看",
                    fontSize = McmFont.f11,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.onCover,
                )
            }
        }
        // 只有还有下一集时才显示「下一集」；删掉无法理解的「已看最后」文案
        if (hasNext) {
            McmPressable(
                onClick = onNext,
                modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp),
                shape = RoundedCornerShape(McmRadius.full),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.coverBadgeScrim)
                        .border(1.dp, McmColors.onCover.copy(alpha = 0.28f), RoundedCornerShape(McmRadius.full))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "下一集 ›",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.onCover,
                    )
                }
            }
        }
    }
}

@Composable
private fun DramaActionBar(
    modifier: Modifier = Modifier,
    avatar: String,
    authorName: String,
    authorId: Long,
    following: Boolean,
    followBusy: Boolean,
    onToggleFollow: () -> Unit,
    onAvatarClick: () -> Unit,
    liked: Boolean,
    likeCount: Int,
    likeBusy: Boolean,
    onLike: () -> Unit,
    commentCount: Int,
    onComment: () -> Unit,
    faved: Boolean,
    favCount: Int,
    favCountKnown: Boolean,
    favBusy: Boolean,
    onFavorite: () -> Unit,
    shareCount: Int,
    shareCountKnown: Boolean,
    onShare: () -> Unit,
) {
    Column(
        modifier = modifier.width(DramaDetailTokens.ActionBarWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 头像：点击进入作者主页；去掉右下角「+」角标，避免和关注语义混淆
        McmPressable(
            onClick = onAvatarClick,
            shape = CircleShape,
            scaleOnPress = true,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                McmAvatar(
                    url = avatar,
                    name = authorName,
                    size = 38.dp,
                )
            }
        }
        // 关注按钮：未关注 / 已关注 / 关注中（following + followBusy 状态驱动）
        DramaFollowButton(
            following = following,
            busy = followBusy,
            enabled = authorId > 0L,
            onClick = onToggleFollow,
            onVideo = true,
        )
        DramaActionButton(
            icon = if (liked) McmIcons.LikeFilled else McmIcons.Like,
            label = formatCount(likeCount),
            contentDescription = if (liked) "已点赞" else "点赞",
            tint = if (liked) McmColors.brand else McmColors.onCover,
            enabled = !likeBusy,
            onClick = onLike,
        )
        DramaActionButton(
            icon = McmIcons.CommentFilled,
            label = formatCount(commentCount),
            contentDescription = "评论",
            onClick = onComment,
        )
        // 收藏 = 收藏本条短剧（与剧集模块的「查看剧集列表 / 看全集」分开）
        DramaActionButton(
            icon = if (faved) McmIcons.StarFilled else McmIcons.Star,
            label = if (favCountKnown) formatCount(favCount) else "收藏",
            contentDescription = if (faved) "已收藏" else "收藏",
            tint = if (faved) McmColors.brand else McmColors.onCover,
            enabled = !favBusy,
            onClick = onFavorite,
        )
        // 分享只保留右侧栏这一个入口
        DramaActionButton(
            icon = McmIcons.Share,
            label = if (shareCountKnown) formatCount(shareCount) else "分享",
            contentDescription = "分享",
            onClick = onShare,
        )
    }
}

/**
 * 关注按钮：未关注 → 品牌红底「关注」；已关注 → 浅灰底「已关注」；请求中 → 「关注中…」。
 * [onVideo] = true 时叠在视频画面上，用半透明黑底 + 白字；否则用主题卡片色（浅色 / 深色自适应）。
 */
@Composable
private fun DramaFollowButton(
    following: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onVideo: Boolean = false,
) {
    val shape = RoundedCornerShape(McmRadius.full)
    McmPressable(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier,
        shape = shape,
        disabledAlpha = 1f,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when {
                busy -> "关注中…"
                following -> "已关注"
                else -> "关注"
            },
            color = when {
                !enabled -> if (onVideo) McmColors.onCover.copy(alpha = 0.55f) else McmColors.text4
                busy -> if (onVideo) McmColors.onCover.copy(alpha = 0.7f) else McmColors.text3
                following -> if (onVideo) McmColors.onCover.copy(alpha = 0.9f) else McmColors.text3
                else -> McmColors.onBrand
            },
            fontSize = McmFont.f11,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier
                .clip(shape)
                .background(
                    when {
                        !enabled || following || busy -> if (onVideo) McmColors.coverBadgeScrim else McmColors.bg3
                        else -> McmColors.brandOnWhite
                    },
                )
                .border(
                    width = 1.dp,
                    color = when {
                        !(following || busy) -> Color.Transparent
                        onVideo -> McmColors.onCover.copy(alpha = 0.24f)
                        else -> McmColors.line2
                    },
                    shape = shape,
                )
                .padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun DramaActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = McmColors.onCover,
    enabled: Boolean = true,
) {
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(48.dp).heightIn(min = 48.dp),
        shape = RoundedCornerShape(McmRadius.sm),
        disabledAlpha = 0.5f,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(DramaDetailTokens.ActionIconSize),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.onCover,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DramaBottomInfo(
    modifier: Modifier = Modifier,
    danmuEnabled: Boolean,
    onToggleDanmu: () -> Unit,
    authorName: String,
    authorAvatar: String,
    authorMeta: String,
    following: Boolean,
    followBusy: Boolean,
    followEnabled: Boolean,
    onToggleFollow: () -> Unit,
    onOpenAuthor: () -> Unit,
    episodeCount: Int,
    currentEpisode: Int,
    onOpenEpisodes: () -> Unit,
    commentText: String,
    onCommentTextChange: (String) -> Unit,
    commentSending: Boolean,
    onSendComment: () -> Unit,
) {
    Column(
        modifier = modifier
            .background(DramaDetailTokens.Background)
            .padding(horizontal = McmSpace.s4)
            .padding(top = McmSpace.s3, bottom = McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        // ① 作者信息：头像（可点进作者主页）+ 昵称 + 关注按钮 + 播放量 / 发布时间
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            McmPressable(
                onClick = onOpenAuthor,
                shape = CircleShape,
                scaleOnPress = true,
            ) {
                McmAvatar(url = authorAvatar, name = authorName, size = 36.dp)
            }
            Spacer(Modifier.width(McmSpace.s2))
            Column(Modifier.weight(1f)) {
                Text(
                    text = authorName,
                    color = McmColors.text,
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = authorMeta,
                    color = DramaDetailTokens.SecondaryText,
                    fontSize = McmFont.f11,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(McmSpace.s2))
            DramaFollowButton(
                following = following,
                busy = followBusy,
                enabled = followEnabled,
                onClick = onToggleFollow,
            )
        }

        // ② 剧集信息：独立卡片「精彩片段 · 共 N 集」+「查看剧集列表」
        McmPressable(
            onClick = onOpenEpisodes,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(McmRadius.md),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(DramaDetailTokens.Surface)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "精彩片段 · 共${episodeCount}集",
                        color = McmColors.text,
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (episodeCount > 1) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "当前第${currentEpisode.coerceIn(1, episodeCount)}集",
                            color = DramaDetailTokens.SecondaryText,
                            fontSize = McmFont.f11,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(McmSpace.s2))
                Text(
                    text = "查看剧集列表",
                    color = McmColors.brandTextOnSoftSurface,
                    fontSize = McmFont.f12,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brandSoftSurface)
                        .padding(horizontal = McmSpace.s3, vertical = 6.dp),
                )
            }
        }

        // ③ 弹幕开关（开启/关闭状态）+ 评论输入框（只保留表情入口，不再重复放分享）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val danmuShape = RoundedCornerShape(McmRadius.full)
            McmPressable(
                onClick = onToggleDanmu,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = danmuShape,
            ) {
                Row(
                    modifier = Modifier
                        .clip(danmuShape)
                        .background(if (danmuEnabled) McmColors.brandSoftSurface else McmColors.bg3)
                        .padding(horizontal = McmSpace.s2, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(if (danmuEnabled) McmColors.brandOnWhite else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (danmuEnabled) Color.Transparent else McmColors.line2,
                                shape = RoundedCornerShape(McmRadius.xs),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "弹",
                            color = if (danmuEnabled) McmColors.onBrand else McmColors.text3,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (danmuEnabled) "弹幕开启" else "弹幕关闭",
                        color = if (danmuEnabled) McmColors.brandTextOnSoftSurface else McmColors.text3,
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(McmSpace.s2))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(DramaDetailTokens.InputHeight)
                    .clip(RoundedCornerShape(22.dp))
                    .background(DramaDetailTokens.Input)
                    .padding(start = 2.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmPressable(
                    onClick = { onCommentTextChange(commentText + "😊") },
                    shape = RoundedCornerShape(McmRadius.full),
                ) {
                    Text(
                        text = "😊",
                        fontSize = 18.sp,
                    )
                }
                BasicTextField(
                    value = commentText,
                    onValueChange = onCommentTextChange,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(color = McmColors.text, fontSize = McmFont.f12),
                    singleLine = true,
                    cursorBrush = SolidColor(McmColors.brand),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendComment() }),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (commentText.isEmpty()) {
                                Text(
                                    text = "说点什么…",
                                    color = McmColors.text3,
                                    fontSize = McmFont.f12,
                                    maxLines = 1,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (commentText.isNotBlank()) {
                    McmPressable(
                        onClick = onSendComment,
                        enabled = !commentSending,
                        shape = RoundedCornerShape(McmRadius.full),
                    ) {
                        Text(
                            text = if (commentSending) "发送中" else "发送",
                            color = if (commentSending) McmColors.text4 else McmColors.brandText,
                            fontSize = McmFont.f12,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DramaFullscreenDialog(
    episodes: List<VideoEpisode>,
    episodeIndex: Int,
    controller: McmPlayerController,
    onDismiss: () -> Unit,
) {
    val episode = episodes.getOrNull(episodeIndex) ?: episodes.first()
    val boundPlayer = controller.platformPlayer
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { pv -> pv.player = boundPlayer },
                modifier = Modifier.fillMaxSize(),
            )
            McmPlayerStatusOverlay(
                state = controller.state,
                onRetry = { controller.retry() },
                modifier = Modifier.align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(6.dp)
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "关闭",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
            if (episodes.size > 1) {
                Text(
                    text = "第 ${episodeIndex + 1}/${episodes.size} 集 · ${episode.title.ifBlank { "第${episode.index}集" }}",
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaCommentsSheet(
    comments: List<ReaderComment>,
    total: Int,
    loading: Boolean,
    error: String?,
    sending: Boolean,
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 评论区：M3 ModalBottomSheet（拖拽关闭 / 遮罩点击关闭 / 返回键关闭）
    McmBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DramaDetailTokens.Panel,
        contentColor = McmColors.text,
        dragHandleColor = McmColors.line2,
    ) { hide ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "评论 $total",
                    color = McmColors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = hide) {
                    Text(
                        text = "收起",
                        color = DramaDetailTokens.SecondaryText,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("评论加载中…", color = DramaDetailTokens.SecondaryText, fontSize = 12.sp)
                }
                error != null -> Column(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(error, color = DramaDetailTokens.SecondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.bg3,
                            contentColor = McmColors.text,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("重试", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                comments.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("还没有评论，来抢沙发", color = DramaDetailTokens.SecondaryText, fontSize = 12.sp)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(comments, key = { it.id }) { comment ->
                        CommentRow(comment)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("说点什么…", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = TextStyle(color = McmColors.text, fontSize = 12.sp),
                    shape = RoundedCornerShape(99.dp),
                    colors = dramaSheetFieldColors(),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    enabled = text.isNotBlank() && !sending,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brandOnWhite,
                        contentColor = McmColors.onBrand,
                        disabledContainerColor = McmColors.bg3,
                        disabledContentColor = McmColors.text4,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = if (sending) "发送中" else "发送",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentRow(comment: ReaderComment) {
    Row(Modifier.fillMaxWidth()) {
        McmAvatar(
            url = comment.avatar,
            name = comment.user.ifBlank { "用户" },
            size = 28.dp,
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.user.ifBlank { "用户" },
                    color = McmColors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = comment.time,
                    color = DramaDetailTokens.HintText,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(3.dp))
            HtmlContent(
                html = comment.content,
                modifier = Modifier.fillMaxWidth(),
                textColor = McmColors.text2,
                fontSize = 12.sp,
                lineHeightMultiplier = 1.5f,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaEpisodesSheet(
    episodes: List<VideoEpisode>,
    epIndex: Int,
    autoNext: Boolean,
    onAutoNextChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = remember(episodes) { episodes.withIndex().chunked(5) }
    // 选集：M3 ModalBottomSheet；剧集格用 M3 Button / FilledTonalButton，连播用 M3 Switch
    McmBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DramaDetailTokens.Panel,
        contentColor = McmColors.text,
        dragHandleColor = McmColors.line2,
    ) { hide ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("选集", color = McmColors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "共 ${episodes.size} 集 · 第 ${epIndex + 1}/${episodes.size} 集",
                    color = DramaDetailTokens.SecondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = hide) {
                    Text("收起", color = DramaDetailTokens.SecondaryText, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 336.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(rows) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { indexed ->
                            val i = indexed.index
                            val ep = indexed.value
                            val select: () -> Unit = {
                                onSelect(i)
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
                                        contentColor = McmColors.onBrand,
                                    ),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${ep.index}",
                                            color = McmColors.onBrand,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "播放中",
                                            color = McmColors.onBrand,
                                            fontSize = 7.sp,
                                        )
                                    }
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = select,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = McmColors.bg3,
                                        contentColor = McmColors.text,
                                    ),
                                ) {
                                    Text(
                                        text = "${ep.index}",
                                        color = McmColors.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        repeat(5 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "自动连播下一集",
                    color = McmColors.text2,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = autoNext,
                    onCheckedChange = onAutoNextChange,
                    modifier = Modifier.semantics { contentDescription = "自动连播下一集" },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = McmColors.onBrand,
                        checkedTrackColor = McmColors.brandOnWhite,
                        uncheckedThumbColor = McmColors.bg,
                        uncheckedTrackColor = McmColors.line2,
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaMoreSheet(
    speed: Float,
    muted: Boolean,
    authorUnavailable: Boolean,
    onSpeedChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenPost: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 更多：M3 ModalBottomSheet；倍速用 FilterChip、声音用 Switch、帖子详情用 ListItem
    McmBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DramaDetailTokens.Panel,
        contentColor = McmColors.text,
        dragHandleColor = McmColors.line2,
    ) { hide ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "更多",
                    color = McmColors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = hide) {
                    Text("收起", color = DramaDetailTokens.SecondaryText, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "倍速",
                    color = McmColors.text2,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                listOf(1f, 1.25f, 1.5f, 2f).forEach { value ->
                    FilterChip(
                        selected = speed == value,
                        onClick = { onSpeedChange(value) },
                        label = { Text("${value}x", fontSize = 11.sp, maxLines = 1) },
                        modifier = Modifier.padding(start = 6.dp),
                        shape = RoundedCornerShape(99.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = McmColors.bg3,
                            labelColor = McmColors.text2,
                            selectedContainerColor = McmColors.brandOnWhite,
                            selectedLabelColor = McmColors.onBrand,
                        ),
                        border = null,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "声音",
                    color = McmColors.text2,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = !muted,
                    onCheckedChange = { onToggleMute() },
                    modifier = Modifier.semantics { contentDescription = "声音" },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = McmColors.onBrand,
                        checkedTrackColor = McmColors.brandOnWhite,
                        uncheckedThumbColor = McmColors.bg,
                        uncheckedTrackColor = McmColors.line2,
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            ListItem(
                headlineContent = {
                    Text("帖子详情", color = McmColors.text2, fontSize = 13.sp)
                },
                trailingContent = {
                    Text(
                        text = "›",
                        color = DramaDetailTokens.SecondaryText,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        hide()
                        onOpenPost()
                    }
                    .semantics { role = Role.Button },
            )
            if (authorUnavailable) {
                Text(
                    text = "作者信息未取到，暂不能关注；可稍后重试或进入帖子详情查看作者。",
                    color = DramaDetailTokens.SecondaryText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** 底部面板里的 M3 输入框配色：跟随主题（浅色白卡 / 深色深卡）。 */
@Composable
private fun dramaSheetFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = McmColors.text,
    unfocusedTextColor = McmColors.text,
    disabledTextColor = McmColors.text4,
    cursorColor = McmColors.brand,
    focusedBorderColor = McmColors.brand,
    unfocusedBorderColor = McmColors.line2,
    disabledBorderColor = McmColors.line2,
    focusedContainerColor = McmColors.bg3,
    unfocusedContainerColor = McmColors.bg3,
    disabledContainerColor = McmColors.bg3,
    focusedPlaceholderColor = McmColors.text3,
    unfocusedPlaceholderColor = McmColors.text3,
    disabledPlaceholderColor = McmColors.text4,
)

private fun formatCount(n: Int): String = when {
    n >= 10000 -> {
        val value = n / 1000.0
        val text = String.format(Locale.US, "%.1f", value)
        (if (text.endsWith(".0")) text.dropLast(2) else text) + "万"
    }
    else -> n.toString()
}
