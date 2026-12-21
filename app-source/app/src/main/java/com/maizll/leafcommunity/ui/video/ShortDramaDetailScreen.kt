package com.maizll.leafcommunity.ui.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.VideoEpisode
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmDarkFieldColors
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private const val ACTION_FOLLOW_USER = "mobile_community_follow_user"

/**
 * 快手式短剧详情页。
 *
 * 只用于多集短剧（episodes.size > 1），普通短视频仍走 ShortVideoScreen 的竖屏 Pager。
 * 版式：顶栏 → 188dp 弹幕区（真实评论） → 16:9 视频 → 全屏观看 / 下一集
 * → 右侧头像关注/点赞/评论/收藏/分享 → 底部弹幕开关、作者、简介、剧集条、评论输入框。
 */
@Composable
fun ShortDramaDetailScreen(item: PostItem) {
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
    var danmuEnabled by remember(item.id) { mutableStateOf(true) }

    var commentsLoading by remember(item.id) { mutableStateOf(false) }
    var commentsError by remember(item.id) { mutableStateOf<String?>(null) }
    var comments by remember(item.id) { mutableStateOf<List<ReaderComment>>(emptyList()) }
    var commentCount by remember(item.id) { mutableIntStateOf(item.comments) }
    var commentsRequest by remember(item.id) { mutableIntStateOf(0) }
    var commentText by remember(item.id) { mutableStateOf("") }
    var commentSending by remember(item.id) { mutableStateOf(false) }

    var liked by remember(item.id) { mutableStateOf(false) }
    var likeCount by remember(item.id) { mutableIntStateOf(item.likes) }
    var likeBusy by remember(item.id) { mutableStateOf(false) }
    var faved by remember(item.id) { mutableStateOf(false) }
    var favCount by remember(item.id) { mutableIntStateOf(0) }
    var favCountKnown by remember(item.id) { mutableStateOf(false) }
    var favBusy by remember(item.id) { mutableStateOf(false) }
    var shareCount by remember(item.id) { mutableIntStateOf(0) }
    var shareCountKnown by remember(item.id) { mutableStateOf(false) }

    var authorId by remember(item.id) { mutableStateOf(0L) }
    var following by remember(item.id) { mutableStateOf(false) }
    var followBusy by remember(item.id) { mutableStateOf(false) }
    var authorUnavailable by remember(item.id) { mutableStateOf(false) }
    var authorName by remember(item.id) { mutableStateOf(item.user) }
    var authorAvatar by remember(item.id) { mutableStateOf(item.avatar) }

    var autoNext by remember(item.id) { mutableStateOf(true) }
    var paused by remember(item.id) { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var position by remember(item.id) { mutableStateOf(0L) }
    var player by remember(item.id) { mutableStateOf<ExoPlayer?>(null) }

    val prefs = remember { context.applicationContext.getSharedPreferences("mcm_video", Context.MODE_PRIVATE) }
    val key = remember(url) { "pos_" + url.hashCode() }

    // 输入法弹出时收起弹幕区和视频，保证常驻输入框仍在键盘上方。
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val latestAutoNext by rememberUpdatedState(autoNext)
    val latestEpIndex by rememberUpdatedState(epIndex)
    val latestEpisodeCount by rememberUpdatedState(episodes.size)

    DisposableEffect(url) {
        if (url.isBlank()) return@DisposableEffect onDispose { }
        val saved = prefs.getInt(key, 0).toLong()
        val p = ExoPlayer.Builder(context).build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).build())
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && latestAutoNext && latestEpIndex < latestEpisodeCount - 1) {
                    epIndex = latestEpIndex + 1
                }
            }
        })
        p.prepare()
        if (saved > 1000) p.seekTo(saved)
        p.playWhenReady = !paused && !fullscreen
        p.setPlaybackSpeed(speed)
        p.volume = if (muted) 0f else 1f
        player = p
        onDispose {
            val pos = p.currentPosition
            val duration = p.duration
            if (pos > 1000 && (duration <= 0 || pos < duration - 1500)) {
                prefs.edit().putInt(key, pos.toInt()).apply()
            } else {
                prefs.edit().remove(key).apply()
            }
            p.release()
            player = null
        }
    }

    LaunchedEffect(player, paused, fullscreen) {
        val p = player ?: return@LaunchedEffect
        p.playWhenReady = !paused && !fullscreen
        while (true) {
            position = p.currentPosition.coerceAtLeast(0L)
            delay(400L)
        }
    }
    LaunchedEffect(player, muted) { player?.volume = if (muted) 0f else 1f }
    LaunchedEffect(player, speed) { player?.setPlaybackSpeed(speed) }

    LaunchedEffect(item.id) {
        runCatching { ReaderApi.getPost(item.id) }
            .onSuccess { post ->
                authorId = post.authorId
                following = post.following
                authorUnavailable = post.authorId <= 0L
                authorName = post.user.ifBlank { item.user }
                authorAvatar = post.avatar.ifBlank { item.avatar }
                if (post.likes > 0) likeCount = post.likes
                if (post.raw.has("fav") || post.raw.has("favorite")) {
                    favCount = post.fav.coerceAtLeast(0)
                    favCountKnown = true
                }
                if (post.raw.has("shares") || post.raw.has("share_count") || post.raw.has("shareCount")) {
                    shareCount = post.raw.optInt(
                        "shares",
                        post.raw.optInt("share_count", post.raw.optInt("shareCount", 0)),
                    ).coerceAtLeast(0)
                    shareCountKnown = true
                }
                if (post.authorId <= 0L) {
                    toast.show("该短剧暂无可关注的作者")
                }
            }
            .onFailure {
                authorUnavailable = true
                toast.show("作者信息获取失败，暂不能关注")
            }
    }

    LaunchedEffect(item.id, commentsRequest) {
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

    val toggleFollow: () -> Unit = {
        if (authorId <= 0L) {
            toast.show("作者信息未取到，暂不能关注")
        } else if (!followBusy) {
            followBusy = true
            scope.launch {
                runCatching {
                    ApiClient.postWrite(
                        ACTION_FOLLOW_USER,
                        mapOf("id" to authorId.toString()),
                    )
                }.onSuccess { env ->
                    val obj = env.data.firstOrNull()
                    val next = obj?.optBoolean("following", !following) ?: !following
                    following = next
                    toast.show(if (next) "关注成功" else "已取消关注")
                }.onFailure {
                    toast.show(it.message?.ifBlank { "关注操作失败" } ?: "关注操作失败")
                }
                followBusy = false
            }
        }
    }

    val toggleLike: () -> Unit = {
        if (!likeBusy) {
            likeBusy = true
            scope.launch {
                runCatching { ReaderApi.likePost(item.id) }
                    .onSuccess { result ->
                        liked = result.liked
                        likeCount = when {
                            result.count > 0 -> result.count
                            result.liked -> likeCount + 1
                            else -> (likeCount - 1).coerceAtLeast(0)
                        }
                        toast.show(if (result.liked) "已点赞" else "已取消点赞")
                    }
                    .onFailure {
                        toast.show(it.message?.ifBlank { "点赞失败" } ?: "点赞失败")
                    }
                likeBusy = false
            }
        }
    }

    val toggleFavorite: () -> Unit = {
        if (!favBusy) {
            favBusy = true
            scope.launch {
                runCatching { ReaderApi.favoritePost(item.id) }
                    .onSuccess { result ->
                        faved = result.faved
                        favCountKnown = true
                        favCount = when {
                            result.count > 0 -> result.count
                            result.faved -> favCount + 1
                            else -> (favCount - 1).coerceAtLeast(0)
                        }
                        toast.show(if (result.faved) "已收藏" else "已取消收藏")
                    }
                    .onFailure {
                        toast.show(it.message?.ifBlank { "收藏失败" } ?: "收藏失败")
                    }
                favBusy = false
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

    val descLine = remember(item.id, item.desc, item.title, item.views) {
        buildList {
            val intro = item.desc.trim().ifBlank { item.title.trim() }
            if (intro.isNotBlank()) add(intro)
            if (item.views > 0) add("播放量${formatCount(item.views)}")
        }.joinToString(" · ").ifBlank { "短剧" }
    }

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
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val videoHeight = maxWidth * (9f / 16f)
                Column(Modifier.fillMaxSize()) {
                    if (!imeVisible) {
                        DramaDanmuArea(
                            comments = comments,
                            enabled = danmuEnabled,
                            onOpenEpisodes = openEpisodes,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(DramaDetailTokens.DanmuHeight),
                        )
                        DramaVideoBox(
                            item = item,
                            url = url,
                            player = player,
                            paused = paused,
                            onTogglePause = { paused = !paused },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(DramaDetailTokens.VideoAspectRatio),
                        )
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        if (!imeVisible) {
                            DramaFullscreenRow(
                                hasNext = epIndex < episodes.lastIndex,
                                onFullscreen = { fullscreen = true },
                                onNext = { if (epIndex < episodes.lastIndex) epIndex += 1 },
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }
                        DramaBottomInfo(
                            modifier = Modifier.align(Alignment.BottomStart),
                            danmuEnabled = danmuEnabled,
                            onToggleDanmu = { danmuEnabled = !danmuEnabled },
                            authorName = authorName.ifBlank { "作者" },
                            authorUnavailable = authorUnavailable,
                            descLine = descLine,
                            episodeCount = episodes.size,
                            onOpenEpisodes = openEpisodes,
                            commentText = commentText,
                            onCommentTextChange = { commentText = it },
                            commentSending = commentSending,
                            onSendComment = sendComment,
                        )
                    }
                }

                if (!imeVisible) {
                    DramaActionBar(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                top = DramaDetailTokens.DanmuHeight + videoHeight - 15.dp,
                                end = 8.dp,
                            ),
                        avatar = authorAvatar,
                        authorName = authorName.ifBlank { "作者" },
                        authorId = authorId,
                        following = following,
                        followBusy = followBusy,
                        onToggleFollow = toggleFollow,
                        liked = liked,
                        likeCount = likeCount,
                        likeBusy = likeBusy,
                        onLike = toggleLike,
                        commentCount = commentCount,
                        onComment = openComments,
                        faved = faved,
                        favCount = favCount,
                        favCountKnown = favCountKnown,
                        favBusy = favBusy,
                        onFavorite = toggleFavorite,
                        shareCount = shareCount,
                        shareCountKnown = shareCountKnown,
                        onShare = share,
                    )
                }
            }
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
                startIndex = epIndex,
                autoNext = autoNext,
                speed = speed,
                muted = muted,
                startPositionMs = position,
                onEpisodeChange = { index ->
                    epIndex = index.coerceIn(0, episodes.lastIndex)
                },
                onDismiss = { fullscreen = false },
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
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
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
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        actions = {
            IconButton(onClick = onMore) {
                Icon(
                    McmIcons.MoreVertical,
                    contentDescription = "更多",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        expandedHeight = DramaDetailTokens.NavHeight,
        windowInsets = WindowInsets.statusBars,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = DramaDetailTokens.Background,
            scrolledContainerColor = DramaDetailTokens.Background,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

@Composable
private fun DramaVideoBox(
    item: PostItem,
    url: String,
    player: ExoPlayer?,
    paused: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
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
        if (url.isNotBlank()) {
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
        if (paused && url.isNotBlank()) {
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onFullscreen),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(DramaDetailTokens.Surface)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    McmIcons.Fullscreen,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "全屏观看",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(99.dp))
                .clickable(enabled = hasNext, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(DramaDetailTokens.Surface)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasNext) "下一集 ›" else "已看最后",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasNext) Color.White else Color.White.copy(alpha = 0.45f),
                )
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
        modifier = modifier.width(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(Modifier.width(48.dp).height(48.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                McmAvatar(
                    url = avatar,
                    name = authorName,
                    size = 36.dp,
                )
            }
            if (authorId > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !followBusy, onClick = onToggleFollow)
                        .semantics {
                            contentDescription = if (following) "取消关注作者" else "关注作者"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(Modifier.padding(bottom = 5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (following) Color(0xFF2B2B30) else McmColors.brand),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (following) {
                                Icon(
                                    McmIcons.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp),
                                )
                            } else {
                                Text(
                                    text = "+",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        DramaActionButton(
            icon = if (liked) McmIcons.LikeFilled else McmIcons.Like,
            label = formatCount(likeCount),
            contentDescription = "点赞",
            tint = if (liked) McmColors.brand else Color.White,
            enabled = !likeBusy,
            onClick = onLike,
        )
        DramaActionButton(
            icon = McmIcons.CommentFilled,
            label = formatCount(commentCount),
            contentDescription = "评论",
            onClick = onComment,
        )
        DramaActionButton(
            icon = if (faved) McmIcons.StarFilled else McmIcons.Star,
            label = if (favCountKnown) formatCount(favCount) else "收藏",
            contentDescription = "收藏",
            tint = if (faved) McmColors.brand else Color.White,
            enabled = !favBusy,
            onClick = onFavorite,
        )
        DramaActionButton(
            icon = McmIcons.Share,
            label = if (shareCountKnown) formatCount(shareCount) else "分享",
            contentDescription = "分享",
            onClick = onShare,
        )
    }
}

@Composable
private fun DramaActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 2.dp),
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
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DramaBottomInfo(
    modifier: Modifier = Modifier,
    danmuEnabled: Boolean,
    onToggleDanmu: () -> Unit,
    authorName: String,
    authorUnavailable: Boolean,
    descLine: String,
    episodeCount: Int,
    onOpenEpisodes: () -> Unit,
    commentText: String,
    onCommentTextChange: (String) -> Unit,
    commentSending: Boolean,
    onSendComment: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 0.dp)
            .padding(bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clickable(onClick = onToggleDanmu)
                .semantics {
                    contentDescription = if (danmuEnabled) "关闭弹幕" else "打开弹幕"
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (danmuEnabled) McmColors.brand else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (danmuEnabled) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "弹",
                    color = if (danmuEnabled) Color.White else Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "▶ $authorName",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (authorUnavailable) {
                Text(
                    text = " · 暂不能关注",
                    color = DramaDetailTokens.SecondaryText,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = descLine,
            color = DramaDetailTokens.DescText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(end = 54.dp),
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onOpenEpisodes),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DramaDetailTokens.SeriesHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(DramaDetailTokens.Surface)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "≡ 精彩片段 · 全${episodeCount}集",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "看全集",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DramaDetailTokens.InputHeight)
                .clip(RoundedCornerShape(22.dp))
                .background(DramaDetailTokens.Input)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = commentText,
                onValueChange = onCommentTextChange,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                singleLine = true,
                cursorBrush = SolidColor(McmColors.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSendComment() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (commentText.isEmpty()) {
                            Text(
                                text = "暖评我先来，后面人跟上",
                                color = DramaDetailTokens.SecondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (commentText.isBlank()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onCommentTextChange("@") },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "@",
                        color = DramaDetailTokens.SecondaryText,
                        fontSize = 15.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onCommentTextChange("😊") },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "☺",
                        color = DramaDetailTokens.SecondaryText,
                        fontSize = 15.sp,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(enabled = !commentSending, onClick = onSendComment),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (commentSending) "发送中" else "发送",
                        color = if (commentSending) Color.White.copy(alpha = 0.5f) else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DramaFullscreenDialog(
    episodes: List<VideoEpisode>,
    startIndex: Int,
    autoNext: Boolean,
    speed: Float,
    muted: Boolean,
    startPositionMs: Long,
    onEpisodeChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var fsIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, episodes.lastIndex)) }
    val fsEpisode = episodes.getOrNull(fsIndex) ?: episodes.first()
    val fsUrl = remember(fsEpisode.url) { absoluteUrl(fsEpisode.url).trim() }
    val initialUrl = remember {
        absoluteUrl((episodes.getOrNull(startIndex) ?: episodes.first()).url).trim()
    }
    var fsPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(fsUrl) {
        if (fsUrl.isBlank()) return@DisposableEffect onDispose { }
        val p = ExoPlayer.Builder(context).build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.parse(fsUrl)).build())
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && autoNext && fsIndex < episodes.lastIndex) {
                    val next = fsIndex + 1
                    fsIndex = next
                    onEpisodeChange(next)
                }
            }
        })
        p.setPlaybackSpeed(speed)
        p.volume = if (muted) 0f else 1f
        p.prepare()
        if (fsUrl == initialUrl && startPositionMs > 1000L) p.seekTo(startPositionMs)
        p.playWhenReady = true
        fsPlayer = p
        onDispose { p.release(); fsPlayer = null }
    }

    Dialog(
        onDismissRequest = {
            onEpisodeChange(fsIndex)
            onDismiss()
        },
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
                update = { pv -> pv.player = fsPlayer },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(6.dp)
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .clickable {
                        onEpisodeChange(fsIndex)
                        onDismiss()
                    },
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
                    text = "第 ${fsIndex + 1}/${episodes.size} 集 · ${fsEpisode.title.ifBlank { "第${fsEpisode.index}集" }}",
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
                Text(
                    text = "评论 $total",
                    color = Color.White,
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
                            containerColor = DramaDetailTokens.Surface,
                            contentColor = Color.White,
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
                    textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                    shape = RoundedCornerShape(99.dp),
                    colors = McmDarkFieldColors(),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    enabled = text.isNotBlank() && !sending,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brand,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF2B2B30),
                        disabledContentColor = Color.White.copy(alpha = 0.4f),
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
                    color = Color.White,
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
            Text(
                text = comment.commentPlainText().ifBlank { comment.content },
                color = Color(0xFFD6D8DF),
                fontSize = 12.sp,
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
        contentColor = Color.White,
        dragHandleColor = Color(0xFF555555),
    ) { hide ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("选集", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                                        containerColor = McmColors.brand,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${ep.index}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "播放中",
                                            color = Color.White.copy(alpha = 0.8f),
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
                                        containerColor = DramaDetailTokens.Surface,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Text(
                                        text = "${ep.index}",
                                        color = Color.White,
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
                    color = Color(0xFFD6D8DF),
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = autoNext,
                    onCheckedChange = onAutoNextChange,
                    modifier = Modifier.semantics { contentDescription = "自动连播下一集" },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = McmColors.brand,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF3A3D45),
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
        contentColor = Color.White,
        dragHandleColor = Color(0xFF555555),
    ) { hide ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "更多",
                    color = Color.White,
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
                    color = Color(0xFFD6D8DF),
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
                            containerColor = DramaDetailTokens.Surface,
                            labelColor = Color(0xFFC9CCD4),
                            selectedContainerColor = McmColors.brand,
                            selectedLabelColor = Color.White,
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
                    color = Color(0xFFD6D8DF),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = !muted,
                    onCheckedChange = { onToggleMute() },
                    modifier = Modifier.semantics { contentDescription = "声音" },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = McmColors.brand,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF3A3D45),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            ListItem(
                headlineContent = {
                    Text("帖子详情", color = Color(0xFFD6D8DF), fontSize = 13.sp)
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

private fun formatCount(n: Int): String = when {
    n >= 10000 -> {
        val value = n / 1000.0
        val text = String.format(Locale.US, "%.1f", value)
        (if (text.endsWith(".0")) text.dropLast(2) else text) + "万"
    }
    else -> n.toString()
}
