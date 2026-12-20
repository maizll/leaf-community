package com.maizll.leafcommunity.ui.forum

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.home.MomentCard
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 论坛帖子列表（小红书式「笔记卡片」语言）：
 * 封面（有图用图，无图灰底占位）→ 标题两行 → 头像/昵称 + 点赞/评论。
 * 版块名以浅灰胶囊压在封面左上角；话题以浅灰小胶囊跟在标题下。
 *
 * 同时用于论坛栏目列表和版块页列表，状态/回调由调用方注入；
 * 空/错走公共 StateView，首屏加载用骨架占位，下拉刷新走 PullToRefreshBox，触底自动加载更多。
 * 本文件只改视觉，不改任何业务回调。
 */
@OptIn(ExperimentalMaterial3Api::class)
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
) {
    val listState = rememberLazyListState()
    val cfg by AppConfig.state.collectAsState()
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

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        if (state.items.isEmpty() && state.loading && state.error == null) {
            if (!cfg.loaded) StateView(StateUi.Loading)
            else ForumSkeletonList(cfg.forumStyle)
        } else if (state.items.isNotEmpty() && !cfg.fresh) {
            // 配置（论坛样式）尚未拉到最新时先按快照样式显示对应骨架，不画大卡片
            if (!cfg.loaded) StateView(StateUi.Loading)
            else ForumSkeletonList(cfg.forumStyle)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = McmSpace.gutter,
                    end = McmSpace.gutter,
                    top = McmSpace.s2,
                    bottom = McmSpace.s6,
                ),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
            ) {
                if (state.items.isEmpty()) {
                    item(key = "empty_state") {
                        Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            when {
                                state.error != null -> StateView(
                                    state = StateUi.Error(state.error),
                                    onRetry = onRetry,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                state.refreshing -> StateView(StateUi.Loading)
                                else -> StateView(StateUi.Empty(emptyText))
                            }
                        }
                    }
                } else {
                    items(state.items, key = { it.id }) { item ->
                        // 论坛列表样式 DIY：moment = QQ空间式动态九宫格；feed = 单列图文流；card = 小红书卡片列表
                        when (cfg.forumStyle) {
                            "moment" -> MomentCard(
                                item = item,
                                likeCount = item.likes,
                                onClick = { onPostClick(item) },
                                modifier = Modifier.padding(horizontal = McmSpace.s2),
                            )
                            "feed" -> ForumFeedCard(
                                item = item,
                                showPlateAndTopic = showPlateAndTopic,
                                onClick = { onPostClick(item) },
                            )
                            else -> ForumThreadCard(
                                item = item,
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
        }
    }
}

/* ---------------- 首屏骨架 ---------------- */

/** 骨架呼吸动画的透明度（论坛包内公用，版块网格也用）。 */
@Composable
internal fun forumSkeletonAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "forum_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "forum_skeleton_alpha",
    )
    return alpha
}

/** 按论坛样式选择骨架：九宫格(moment)/图文流(feed) 用小行卡片，卡片(card) 用大封面骨架。 */
@Composable
private fun ForumSkeletonList(style: String) {
    if (style == "card") {
        ForumThreadSkeletonList()
        return
    }
    val alpha = forumSkeletonAlpha()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = McmSpace.gutter,
            end = McmSpace.gutter,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        items(count = 4) {
            if (style == "moment") ForumMomentSkeleton(alpha) else ForumFeedSkeleton(alpha)
        }
    }
}

@Composable
private fun ForumMomentSkeleton(alpha: Float) {
    val block = McmColors.bg3.copy(alpha = alpha)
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
            Box(Modifier.size(36.dp).clip(CircleShape).background(block))
            Spacer(Modifier.width(McmSpace.s2))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.width(96.dp).height(12.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
                Box(Modifier.width(64.dp).height(9.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
            }
        }
        Box(Modifier.fillMaxWidth(0.86f).height(13.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Box(Modifier.fillMaxWidth(0.56f).height(13.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s1)) {
            repeat(3) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(block),
                )
            }
        }
    }
}

@Composable
private fun ForumFeedSkeleton(alpha: Float) {
    val block = McmColors.bg3.copy(alpha = alpha)
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .padding(McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        Box(Modifier.fillMaxWidth(0.78f).height(14.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(block))
            Spacer(Modifier.width(McmSpace.s1))
            Box(Modifier.width(72.dp).height(10.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
            Spacer(Modifier.weight(1f))
            Box(Modifier.width(44.dp).height(10.dp).clip(RoundedCornerShape(McmRadius.xs)).background(block))
        }
    }
}

@Composable
private fun ForumThreadSkeletonList() {
    val alpha = forumSkeletonAlpha()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = McmSpace.gutter,
            end = McmSpace.gutter,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        items(count = 4) { ForumThreadSkeleton(alpha) }
    }
}

@Composable
private fun ForumThreadSkeleton(alpha: Float) {
    val block = McmColors.bg3.copy(alpha = alpha)
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .padding(McmSpace.s2),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(McmRadius.sm))
                .background(block),
        )
        Spacer(Modifier.height(McmSpace.s2))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(13.dp)
                .clip(RoundedCornerShape(McmRadius.xs))
                .background(block),
        )
        Spacer(Modifier.height(McmSpace.s1))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height(13.dp)
                .clip(RoundedCornerShape(McmRadius.xs))
                .background(block),
        )
        Spacer(Modifier.height(McmSpace.s3))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(block))
            Spacer(Modifier.width(McmSpace.s1))
            Box(
                Modifier
                    .width(64.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(McmRadius.xs))
                    .background(block),
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .width(34.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(McmRadius.xs))
                    .background(block),
            )
            Spacer(Modifier.width(McmSpace.s3))
            Box(
                Modifier
                    .width(34.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(McmRadius.xs))
                    .background(block),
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
            .padding(vertical = McmSpace.s4),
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
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

/** 列表底部的胶囊重试 / 加载更多按钮（论坛包内共用）。 */
@Composable
fun ForumRetryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = McmColors.brand,
            contentColor = McmColors.bg,
        ),
        shape = RoundedCornerShape(McmRadius.full),
        contentPadding = PaddingValues(horizontal = McmSpace.s4, vertical = McmSpace.s1),
    ) {
        Text(text, fontSize = McmFont.f13)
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(McmSpace.s2),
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
                    tint = McmColors.text4,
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
                fontSize = McmFont.f11,
                color = McmColors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(McmSpace.s2))
            Icon(
                imageVector = McmIcons.Like,
                contentDescription = "点赞",
                tint = McmColors.text4,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = forumCountText(item.likes),
                fontSize = McmFont.f11,
                color = McmColors.text4,
                maxLines = 1,
            )
            Spacer(Modifier.width(McmSpace.s3))
            Icon(
                imageVector = McmIcons.Comment,
                contentDescription = "评论",
                tint = McmColors.text4,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = forumCountText(item.comments),
                fontSize = McmFont.f11,
                color = McmColors.text4,
                maxLines = 1,
            )
        }
    }
}

/** 点赞/评论数：过万显示「1.2万」，与首页笔记卡同口径。 */
private fun forumCountText(n: Int): String = when {
    n >= 10000 -> {
        val v = n / 1000.0
        val s = String.format(java.util.Locale.US, "%.1f", v)
        (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
    }
    else -> n.toString()
}
