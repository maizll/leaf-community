package com.maizll.leafcommunity.ui.forum

import android.content.Intent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.mcmAnimateItem
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmPullRefresh
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.home.MomentCard
import com.maizll.leafcommunity.ui.reader.ReaderImageViewer
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.launch

/**
 * 论坛帖子列表（小红书式「笔记卡片」语言）：
 * 封面（有图用图，无图灰底占位）→ 标题两行 → 头像/昵称 + 点赞/评论。
 * 版块名以浅灰胶囊压在封面左上角；话题以浅灰小胶囊跟在标题下。
 *
 * 同时用于论坛栏目列表和版块页列表，状态/回调由调用方注入；
 * 空/错走公共 StateView，首屏加载用骨架占位，下拉刷新走 PullToRefreshBox，触底自动加载更多。
 * 本文件只改视觉，不改任何业务回调。
 */
@Composable
fun ForumPostList(
    state: PostListUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onPostClick: (PostItem) -> Unit,
    modifier: Modifier = Modifier,
    emptyText: String = "这个栏目还没有帖子",
    showPlateAndTopic: Boolean = true,
    /** 列表头部（论坛首页的「热门版块」+「最新帖子」标题行）；随列表一起滚动。 */
    header: (@Composable () -> Unit)? = null,
    /** 自定义空态（如 follow 栏目未登录引导）；为空时用默认 EmptyState(emptyText)。 */
    emptyContent: (@Composable () -> Unit)? = null,
    /** 每帖点赞状态覆盖（来自 ForumViewModel.likes）。 */
    likes: Map<Long, ForumLikeUi> = emptyMap(),
    onToggleLike: ((PostItem) -> Boolean)? = null,
    onDoubleTapLike: ((PostItem) -> Boolean)? = null,
) {
    val listState = rememberLazyListState()
    val cfg by AppConfig.state.collectAsState()
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    var viewer by remember { mutableStateOf<ForumViewerRequest?>(null) }
    var actionPost by remember { mutableStateOf<PostItem?>(null) }
    var reportPost by remember { mutableStateOf<PostItem?>(null) }
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(nearEnd, state.items.size, state.hasMore, state.error, state.loadMoreError) {
        if (nearEnd && state.hasMore && !state.loading && !state.refreshing && !state.loadingMore &&
            state.error == null && state.loadMoreError == null
        ) {
            onLoadMore()
        }
    }

    val listUiState = forumPostListStateOf(
        loading = state.loading,
        refreshing = state.refreshing,
        itemsEmpty = state.items.isEmpty(),
        error = state.error,
        cfgOutdated = !cfg.fresh,
    )
    McmPullRefresh(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        McmStateView(
            state = listUiState,
            modifier = Modifier.fillMaxSize(),
            onRetry = onRetry,
            loading = {
                // 配置（论坛样式）尚未拉到最新时先显示转圈，避免按快照样式画错骨架
                if (!cfg.loaded) McmStateLoading() else ForumSkeletonList(cfg.forumStyle)
            },
            empty = { if (emptyContent != null) emptyContent() else EmptyState(emptyText) },
            content = {
                if (cfg.forumStyle == "card") {
                    // card（默认）= 圈子图文九宫格单列卡片流（对齐 H5 threadCardHtml / threadGridHtml）
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 0.dp,
                            end = 0.dp,
                            top = McmSpace.s2,
                            bottom = McmSpace.s6,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (header != null) {
                            item(key = "list_header") { header() }
                        }
                        itemsIndexed(state.items, key = { _, it -> it.id }) { listIndex, item ->
                            val like = likes[item.id]
                            // 首屏阶梯入场 + 增删动画（第一阶段接线）
                            // 动画挂在卡片自身的 modifier 上，不额外插入布局节点 → 不影响卡片测量尺寸与占位
                            val motionModifier = mcmAnimateItem(listIndex)
                            ForumCircleCard(
                                item = item,
                                liked = like?.liked ?: false,
                                likeCount = like?.count ?: item.likes,
                                modifier = motionModifier,
                                showPlateAndTopic = showPlateAndTopic,
                                onClick = { onPostClick(item) },
                                onLike = onToggleLike?.let { toggle -> { toggle(item) } },
                                onDoubleTapLike = onDoubleTapLike?.let { tap -> { tap(item) } },
                                onLongPress = { actionPost = item },
                                onCommentClick = { onPostClick(item) },
                                onImageClick = { index ->
                                    viewer = ForumViewerRequest(circlePostImages(item), index)
                                },
                            )
                        }
                        item(key = "list_footer") {
                            PostListFooter(state = state, onLoadMore = onLoadMore, onRetry = onRetry)
                        }
                    }
                } else {
                    // moment = QQ空间式动态九宫格；feed = 单列图文流（保留原样式）
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 0.dp,
                            end = 0.dp,
                            top = McmSpace.s2,
                            bottom = McmSpace.s6,
                        ),
                        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    ) {
                        if (header != null) {
                            item(key = "list_header") { header() }
                        }
                        itemsIndexed(state.items, key = { _, it -> it.id }) { listIndex, item ->
                            // 首屏阶梯入场 + 增删动画（第一阶段接线）
                            // 动画挂在卡片自身的 modifier 上，不额外插入布局节点 → 不影响卡片测量尺寸与占位
                            val motionModifier = mcmAnimateItem(listIndex)
                            when (cfg.forumStyle) {
                                "moment" -> MomentCard(
                                    item = item,
                                    likeCount = item.likes,
                                    onClick = { onPostClick(item) },
                                    modifier = motionModifier,
                                )
                                "feed" -> ForumFeedCard(
                                    item = item,
                                    modifier = motionModifier,
                                    showPlateAndTopic = showPlateAndTopic,
                                    onClick = { onPostClick(item) },
                                )
                                else -> ForumThreadCard(
                                    item = item,
                                    modifier = motionModifier,
                                    showPlateAndTopic = showPlateAndTopic,
                                    onClick = { onPostClick(item) },
                                )
                            }
                        }
                        item(key = "list_footer") {
                            PostListFooter(state = state, onLoadMore = onLoadMore, onRetry = onRetry)
                        }
                    }
                }
            },
        )
    }

    // 全屏看图（复用阅读页 ReaderImageViewer：左右切换 / 顶部返回 / 底部页码）
    viewer?.let { req ->
        ReaderImageViewer(
            images = req.images,
            initialIndex = req.index,
            onDismiss = { viewer = null },
        )
    }
    // 长按操作菜单：分享 / 举报 / 取消
    actionPost?.let { post ->
        ForumPostActionSheet(
            onShare = {
                actionPost = null
                runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, post.title)
                        putExtra(Intent.EXTRA_TEXT, post.title + "\n" + post.url)
                    }
                    context.startActivity(Intent.createChooser(send, "分享"))
                }.onFailure { toast.show("无法打开分享") }
            },
            onReport = {
                actionPost = null
                reportPost = post
            },
            onDismiss = { actionPost = null },
        )
    }
    reportPost?.let { post ->
        ForumReportSheet(post = post, onDismiss = { reportPost = null })
    }
}

/** 全屏看图请求：图片列表 + 起始下标。 */
private data class ForumViewerRequest(val images: List<String>, val index: Int)

/** 长按操作弹层：分享 / 举报 / 取消（不做「不感兴趣」：无后端接口）。 */
@Composable
private fun ForumPostActionSheet(
    onShare: () -> Unit,
    onReport: () -> Unit,
    onDismiss: () -> Unit,
) {
    McmBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text("帖子操作", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
            Spacer(Modifier.height(McmSpace.s2))
            ForumActionRow(icon = McmIcons.Share, label = "分享", onClick = onShare)
            Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
            ForumActionRow(icon = McmIcons.Flag, label = "举报", onClick = onReport)
            Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
            McmPressable(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消", fontSize = McmFont.noteTitle, color = McmColors.text3)
                }
            }
        }
    }
}

@Composable
private fun ForumActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = McmSpace.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = McmColors.text2,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(McmSpace.s3))
            Text(label, fontSize = McmFont.noteTitle, color = McmColors.text)
        }
    }
}

/** 举报弹层：原因来自主题「举报预设原因」（ReaderApi.reportReasons），提交走 submit_report。 */
@Composable
private fun ForumReportSheet(
    post: PostItem,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val toast = LocalMcmToast.current
    var reasons by remember { mutableStateOf<List<String>>(emptyList()) }
    var picked by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(post.id) {
        reasons = runCatching { ReaderApi.reportReasons() }.getOrNull().orEmpty()
    }
    McmBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text("举报内容", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
            Spacer(Modifier.height(McmSpace.s2))
            val options = reasons.ifEmpty { listOf("垃圾广告", "不实信息", "违法违规", "其他") }
            options.forEach { reason ->
                val on = picked == reason
                McmPressable(
                    onClick = { if (!busy) picked = reason },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RectangleShape,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = McmSpace.s1),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(if (on) McmColors.brand else McmColors.bg2),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .background(McmColors.bg),
                                )
                            }
                        }
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = reason,
                            fontSize = McmFont.f14,
                            color = if (on) McmColors.text else McmColors.text2,
                        )
                    }
                }
            }
            Spacer(Modifier.height(McmSpace.s2))
            OutlinedTextField(
                value = desc,
                onValueChange = { if (it.length <= 200) desc = it },
                placeholder = { Text("补充说明（选填）", fontSize = McmFont.f14, color = McmColors.text3) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                shape = RoundedCornerShape(McmRadius.md),
                minLines = 2,
            )
            Spacer(Modifier.height(McmSpace.s4))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                TextButton(onClick = { if (!busy) onDismiss() }, modifier = Modifier.height(48.dp)) {
                    Text("取消", fontSize = McmFont.f15, color = McmColors.text3)
                }
                McmLoadingButton(
                    text = "提交举报",
                    loading = busy,
                    loadingText = "提交中…",
                    onClick = {
                        if (!busy && picked.isNotBlank()) {
                            busy = true
                            scope.launch {
                                try {
                                    ReaderApi.submitReport(post.id, picked, desc.trim())
                                    toast.show("举报已提交")
                                    onDismiss()
                                } catch (e: Exception) {
                                    toast.show(e.message?.ifBlank { "提交失败" } ?: "提交失败")
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    enabled = !busy && picked.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

/**
 * 论坛帖子列表四态映射（供 [ForumPostList] 与单测共用），顺序与旧分支一致：
 * 首屏加载中（无错误）→ Loading；有帖子但论坛样式配置尚未最新 → Loading；
 * 无帖子且出错 → Error；无帖子且下拉刷新中 → Loading；无帖子 → Empty；其余 → Content。
 */
internal fun forumPostListStateOf(
    loading: Boolean,
    refreshing: Boolean,
    itemsEmpty: Boolean,
    error: String?,
    cfgOutdated: Boolean,
): McmState<Unit> = when {
    itemsEmpty && loading && error == null -> McmState.Loading
    !itemsEmpty && cfgOutdated -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty && refreshing -> McmState.Loading
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/* ---------------- 首屏骨架 ---------------- */

/** 按论坛样式选择骨架：九宫格(moment)/图文流(feed) 用小行卡片，卡片(card) 用大封面骨架。 */
@Composable
private fun ForumSkeletonList(style: String) {
    if (style == "card") {
        ForumThreadSkeletonList()
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 0.dp,
            end = 0.dp,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        items(count = 4) {
            if (style == "moment") ForumMomentSkeleton() else ForumFeedSkeleton()
        }
    }
}

@Composable
private fun ForumMomentSkeleton() {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .padding(McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmSkeleton(Modifier.size(36.dp), shape = CircleShape)
            Spacer(Modifier.width(McmSpace.s2))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                McmSkeleton(
                    Modifier.width(96.dp).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.width(64.dp).height(9.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
        McmSkeleton(
            Modifier.fillMaxWidth(0.86f).height(13.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth(0.56f).height(13.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s1)) {
            repeat(3) {
                McmSkeleton(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(McmRadius.sm),
                )
            }
        }
    }
}

@Composable
private fun ForumFeedSkeleton() {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape)
            .padding(McmSpace.s4),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth(0.78f).height(14.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth().height(12.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth(0.7f).height(12.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmSkeleton(Modifier.size(18.dp), shape = CircleShape)
            Spacer(Modifier.width(McmSpace.s1))
            McmSkeleton(
                Modifier.width(72.dp).height(10.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.weight(1f))
            McmSkeleton(
                Modifier.width(44.dp).height(10.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
        }
    }
}

@Composable
private fun ForumThreadSkeletonList() {
    // card = 圈子九宫格单列卡片骨架
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 0.dp,
            end = 0.dp,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(count = 3) { ForumCircleSkeleton() }
    }
}

@Composable
private fun ForumCircleSkeleton() {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth(0.85f).height(15.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth(0.6f).height(13.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) {
                McmSkeleton(
                    Modifier.weight(1f).aspectRatio(1f),
                    shape = RoundedCornerShape(McmRadius.sm),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmSkeleton(Modifier.size(18.dp), shape = CircleShape)
            Spacer(Modifier.width(McmSpace.s2))
            McmSkeleton(
                Modifier.width(72.dp).height(11.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.weight(1f))
            McmSkeleton(
                Modifier.width(40.dp).height(11.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
        }
    }
}

@Composable
private fun ForumThreadSkeleton() {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape)
            .padding(McmSpace.s4),
    ) {
        McmSkeleton(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
            shape = RoundedCornerShape(McmRadius.sm),
        )
        Spacer(Modifier.height(McmSpace.s2))
        McmSkeleton(
            modifier = Modifier
                .fillMaxWidth()
                .height(13.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.height(McmSpace.s1))
        McmSkeleton(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height(13.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.height(McmSpace.s3))
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmSkeleton(Modifier.size(16.dp), shape = CircleShape)
            Spacer(Modifier.width(McmSpace.s1))
            McmSkeleton(
                Modifier.width(64.dp).height(10.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.weight(1f))
            McmSkeleton(
                Modifier.width(34.dp).height(10.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.width(McmSpace.s3))
            McmSkeleton(
                Modifier.width(34.dp).height(10.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
        }
    }
}

/* ---------------- 列表底部 ---------------- */

@Composable
private fun PostListFooter(
    state: PostListUiState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = McmSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore -> CircularProgressIndicator(
                color = McmColors.brand,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
            state.error != null -> ForumRetryButton("加载失败，点击重试", onRetry)
            state.loadMoreError != null -> ForumRetryButton("加载失败，点击重试", onLoadMore)
            state.hasMore -> ForumRetryButton("点击加载更多", onLoadMore)
            else -> Text(
                text = "没有更多了",
                fontSize = McmFont.caption,
                color = McmColors.text3,
            )
        }
    }
}

/** 列表底部的胶囊重试 / 加载更多按钮（论坛包内共用）。 */
@Composable
fun ForumRetryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = McmColors.brandSoft,
            contentColor = McmColors.brandTextOnSoft,
        ),
        shape = RoundedCornerShape(McmRadius.full),
        contentPadding = PaddingValues(horizontal = McmSpace.s4, vertical = McmSpace.s1),
    ) {
        Text(text, fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold)
    }
}

/* ---------------- 帖子卡片 ---------------- */

/**
 * 小红书式论坛帖子卡片：封面为主，标题两行，底部头像 + 昵称 + 点赞/评论数。
 *
 * 视觉：白底 + 12dp 圆角 + 1dp 浅灰描边（无 Material 阴影）；
 * 版块标签走浅灰胶囊，压在封面左上角，和首页笔记卡的角标位置一致。
 */
@Composable
fun ForumThreadCard(
    item: PostItem,
    modifier: Modifier = Modifier,
    showPlateAndTopic: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    McmPressable(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        scaleOnPress = true,
        disabledAlpha = 1f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape)
                .padding(McmSpace.s4),
        ) {
            // ── 封面：有图用图，无图铺灰底占位 ──
            val cover = item.imageUrl
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .background(McmColors.bg2),
            ) {
                if (cover.isNotBlank()) {
                    McmImage(
                        model = cover,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        shape = RoundedCornerShape(McmRadius.sm),
                        background = McmColors.bg2,
                    )
                } else {
                    Icon(
                        imageVector = McmIcons.Image,
                        contentDescription = null,
                        tint = McmColors.text3,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(36.dp),
                    )
                }
                if (showPlateAndTopic) {
                    Text(
                        text = item.plateName.ifBlank { "未分类" },
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(McmSpace.s2)
                            .widthIn(max = 120.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.bg2.copy(alpha = 0.92f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            // ── 标题（最多两行）──
            Spacer(Modifier.height(McmSpace.s2))
            Text(
                text = item.title.ifBlank { "（无标题）" },
                fontSize = McmFont.f15,
                lineHeight = McmFont.f15 * 1.4f,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )

            // ── 话题：浅灰小胶囊 ──
            if (showPlateAndTopic && item.topic.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = "#${item.topic}#",
                    fontSize = McmFont.f11,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.bg2)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }

            // ── 作者 + 点赞/评论 ──
            Spacer(Modifier.height(McmSpace.s2))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmAvatar(url = item.avatar, name = item.user, size = McmSize.noteAvatar)
                Spacer(Modifier.width(McmSpace.s1))
                Text(
                    text = item.user.ifBlank { "匿名用户" },
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(McmSpace.s2))
                Icon(
                    imageVector = McmIcons.Like,
                    contentDescription = "点赞",
                    tint = McmColors.text3,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = forumCountText(item.likes),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
                Spacer(Modifier.width(McmSpace.s3))
                Icon(
                    imageVector = McmIcons.Comment,
                    contentDescription = "评论",
                    tint = McmColors.text3,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = forumCountText(item.comments),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 点赞/评论数：过万显示「1.2万」，与首页笔记卡同口径。 */
internal fun forumCountText(n: Int): String = when {
    n >= 10000 -> {
        val v = n / 1000.0
        val s = String.format(java.util.Locale.US, "%.1f", v)
        (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
    }
    else -> n.toString()
}
