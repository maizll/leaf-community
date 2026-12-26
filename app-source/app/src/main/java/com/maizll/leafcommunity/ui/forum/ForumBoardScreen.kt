package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.McmTabCard
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 版块页（二级 overlay，从论坛「版块」网格点入），视觉对齐小红书「话题页」。
 *
 * 对照 H5 openBoard()：
 *  - 板块头：封面/图标 + 名称 + 简介 + 帖子数 + 关注按钮（品牌红实心胶囊）
 *  - 排序栏：最新 / 最多回复 / 最多浏览，轻胶囊选中态
 *  - 列表：get_list(type=forum, tax=版块ID, per_page=10, sort=排序)
 *  - 点帖子 → 阅读页：ui/reader 的 ReaderScreen.Open(postId)
 *
 * H5 版块页还有「子分类栏 / 达人堂 / 签到 / 公告置顶」等，依赖 circles/boards 接口，
 * 这里只做版块信息与帖子列表主链路。
 */
@Composable
fun ForumBoardScreen(plate: ForumPlate) {
    val vm: ForumBoardViewModel = viewModel(
        key = "forum_board_${plate.id}",
        factory = boardViewModelFactory(plate.id),
    )
    val state by vm.state.collectAsState()
    val likes by vm.likes.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    LaunchedEffect(vm) {
        vm.likeEvents.collect { msg -> toast.show(msg) }
    }
    val sorts = ForumBoardSorts
    val selectedSort = sorts.indexOfFirst { it.first == state.sortKey }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        ForumBoardHeader(
            plate = plate,
            followed = state.followed,
            following = state.following,
            onFollowClick = {
                if (!Session.isLoggedIn) {
                    toast.show("请先登录")
                } else {
                    vm.toggleFollow(
                        onDone = { followed ->
                            toast.show(if (followed) "已关注该版块" else "已取消关注")
                        },
                        onError = { msg -> toast.show(msg) },
                    )
                }
            },
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = McmSpace.s1),
        ) {
            McmTabCard {
                ForumBoardSortBar(
                    sorts = sorts,
                    selectedIndex = selectedSort,
                    onSelect = { index -> sorts.getOrNull(index)?.let { vm.selectSort(it.first) } },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            ForumPostList(
                state = state.posts,
                onRefresh = { vm.refresh() },
                onRetry = { vm.retry() },
                onLoadMore = { vm.loadMore() },
                onPostClick = { post ->
                    nav.push("帖子详情") { ReaderScreen.Open(postId = post.id) }
                },
                emptyText = "该板块暂无帖子",
                showPlateAndTopic = false,
                modifier = Modifier.fillMaxSize(),
                likes = likes,
                onToggleLike = { vm.toggleLike(it) },
                onDoubleTapLike = { vm.likeOnDoubleTap(it) },
            )
        }
    }
}

/** 版块信息卡（S2）：图标 48 + 名称 18/700 + 帖子数 + 品牌红「关注」胶囊（36 视觉 / 48 热区，本页唯一主按钮）。 */
@Composable
private fun ForumBoardHeader(
    plate: ForumPlate,
    followed: Boolean,
    following: Boolean,
    onFollowClick: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg2)
            .padding(horizontal = 12.dp)
            .padding(top = McmSpace.s3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg2),
                    contentAlignment = Alignment.Center,
                ) {
                    McmImage(
                        model = plate.imageUrl,
                        contentDescription = plate.name,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(McmRadius.md),
                        background = McmColors.bg2,
                        errorPlaceholder = {
                            Icon(
                                imageVector = McmIcons.Forum,
                                contentDescription = null,
                                tint = McmColors.text2,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                    )
                }
                Spacer(Modifier.width(McmSpace.s3))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plate.name.ifBlank { "版块" },
                        fontSize = McmFont.f18,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (plate.count > 0) "${plate.count} 帖子" else "版块",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(McmSpace.s2))
                // 关注胶囊：视觉 36dp / 热区 48dp；已关注为浅灰胶囊
                McmPressable(
                    onClick = onFollowClick,
                    enabled = !following,
                    shape = RoundedCornerShape(McmRadius.full),
                    minTouchSize = 48.dp,
                    scaleOnPress = true,
                ) {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(if (followed) McmColors.bg3 else McmColors.brandFill)
                            .padding(horizontal = McmSpace.s4),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                following -> "处理中…"
                                followed -> "已关注"
                                else -> "关注"
                            },
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = if (followed) McmColors.text3 else McmColors.onBrand,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (plate.desc.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s3))
                Text(
                    text = plate.desc,
                    fontSize = McmFont.caption,
                    lineHeight = McmFont.captionLine,
                    color = McmColors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(McmSpace.s2))
    }
}

/**
 * 话题页式排序栏：改用共享 [McmAnimatedTabs]（内部 M3 PrimaryTabRow + Tab，16×2 品牌色短横）。
 * 排序项与旧版一致（最新 / 最多回复 / 最多浏览），选中语义与点击回调 index 不变。
 */
@Composable
private fun ForumBoardSortBar(
    sorts: List<Pair<String, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    if (sorts.isEmpty()) return
    val selected = sorts.getOrElse(selectedIndex) { sorts.first() }
    // 0.6：外部已由 McmTabCard 承载（白卡 + line2 描边），这里不再叠白底与底部分隔线
    Column(modifier = Modifier.fillMaxWidth()) {
        McmAnimatedTabs(
            tabs = sorts,
            selected = selected,
            onSelect = { item -> onSelect(sorts.indexOf(item)) },
            label = { it.second },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            selectedIndex = selectedIndex,
            indicatorColor = McmColors.brand,
            tabsModifier = Modifier.height(44.dp),
            tabModifier = { Modifier.height(44.dp) },
            content = {},
        )
    }
}

private fun boardViewModelFactory(plateId: Long): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ForumBoardViewModel(plateId) as T
    }
