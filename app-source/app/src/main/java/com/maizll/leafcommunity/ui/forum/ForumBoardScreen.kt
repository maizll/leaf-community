package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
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
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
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
        ForumBoardSortBar(
            sorts = sorts,
            selectedIndex = selectedSort,
            onSelect = { index -> sorts.getOrNull(index)?.let { vm.selectSort(it.first) } },
        )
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
            )
        }
    }
}

/** 小红书话题页式头部：圆角图标 + 大标题 + 帖数 + 简介 + 品牌红关注胶囊。 */
@Composable
private fun ForumBoardHeader(
    plate: ForumPlate,
    followed: Boolean,
    following: Boolean,
    onFollowClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg)
            .padding(horizontal = McmSpace.gutter),
    ) {
        Spacer(Modifier.height(McmSpace.s4))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(McmColors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                McmImage(
                    model = plate.imageUrl,
                    contentDescription = plate.name,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(16.dp),
                    background = McmColors.brandSoft,
                    errorPlaceholder = {
                        Icon(
                            imageVector = McmIcons.Forum,
                            contentDescription = null,
                            tint = McmColors.brand,
                            modifier = Modifier.size(28.dp),
                        )
                    },
                )
            }
            Spacer(Modifier.width(McmSpace.s3))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plate.name.ifBlank { "版块" },
                    fontSize = McmFont.f20,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (plate.count > 0) "${plate.count} 篇帖子" else "版块",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(McmSpace.s2))
            val followShape = RoundedCornerShape(McmRadius.full)
            Box(
                modifier = Modifier
                    .clip(followShape)
                    .background(if (followed) McmColors.bg2 else McmColors.brand)
                    .clickable(enabled = !following, onClick = onFollowClick)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        following -> "处理中…"
                        followed -> "已关注"
                        else -> "+ 关注"
                    },
                    fontSize = McmFont.f13,
                    fontWeight = FontWeight.SemiBold,
                    color = if (followed) McmColors.text3 else McmColors.bg,
                    maxLines = 1,
                )
            }
        }
        if (plate.desc.isNotBlank()) {
            Spacer(Modifier.height(McmSpace.s3))
            Text(
                text = plate.desc,
                fontSize = McmFont.f13,
                lineHeight = McmFont.f13 * 1.55f,
                color = McmColors.text3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(McmSpace.s4))
    }
}

/** 话题页式排序栏：轻胶囊，选中品牌红底 + 品牌红字。 */
@Composable
private fun ForumBoardSortBar(
    sorts: List<Pair<String, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = McmSpace.gutter, end = McmSpace.gutter, top = 2.dp, bottom = McmSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            sorts.forEachIndexed { index, item ->
                val active = index == selectedIndex
                Text(
                    text = item.second,
                    fontSize = McmFont.f13,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) McmColors.brand else McmColors.text3,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(if (active) McmColors.brandSoft else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(McmColors.line),
        )
    }
}

private fun boardViewModelFactory(plateId: Long): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ForumBoardViewModel(plateId) as T
    }
