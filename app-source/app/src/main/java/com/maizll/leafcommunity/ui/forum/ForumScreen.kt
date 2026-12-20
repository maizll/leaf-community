package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.forum.ForumTab
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 论坛一级 tab（替换阶段 1 的占位实现）。
 *
 * 结构对齐 H5 mcm.js initForum()：
 *  - 顶部二级栏目 tab（mobile_community_get_forum_tabs → tabs / activeIndex）
 *  - type=plate 的「版块」栏目 → 版块分组网格（mobile_community_get_forum_plates）
 *  - 其它栏目 → 单列帖子列表（get_list type=forum, per_page=15，跟随栏目 sort/filter/bbs_type，关注流 tax=follow）
 *  - 点版块 → 版块页（版块信息 + 排序 + 该版块帖子列表）
 *  - 点帖子 → 阅读页：ui/reader 的 ReaderScreen.Open(postId)（McmApp 的 overlay 外壳负责顶栏/返回）
 *
 * 顶栏由 McmApp 统一提供，这里只铺内容区；下拉刷新、触底加载更多、空/错/加载三态都在内容区完成。
 * 栏目条与首页频道条同款：选中 16sp 粗体 + 品牌红短横线，未选中 15sp 灰字。
 */
@Composable
fun ForumScreen(
    modifier: Modifier = Modifier,
    vm: ForumViewModel = viewModel(),
) {
    val state by vm.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val cfg by AppConfig.state.collectAsState()
    val showTabs = "tabs" in cfg.forumBlocks
    val showPlates = "plates" in cfg.forumBlocks
    val showPosts = "posts" in cfg.forumBlocks

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        if (state.tabs.isEmpty()) {
            // 首次拉取栏目配置；接口失败会回退到默认「综合」栏，不会停在这个状态
            StateView(StateUi.Loading, Modifier.fillMaxSize())
        } else {
            if (showTabs) {
                ForumTabBar(
                    tabs = state.tabs,
                    selectedIndex = state.selectedIndex,
                    onSelect = { index -> vm.selectTab(index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(McmColors.bg),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (state.isPlateTab) {
                    if (showPlates) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(McmColors.bg)
                                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "我关注的版块",
                                    fontSize = McmFont.f13,
                                    fontWeight = FontWeight.Medium,
                                    color = McmColors.text2,
                                    modifier = Modifier.weight(1f).clickable { nav.push("关注版块") { FollowPlatesScreen() } },
                                )
                                Text(
                                    text = "版主中心 ›",
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                    modifier = Modifier.clickable { nav.push("版主中心") { ModeratorScreen() } },
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                ForumPlateGroups(
                                    state = state.plates,
                                    onRefresh = { vm.refresh() },
                                    onRetry = { vm.retry() },
                                    onPlateClick = { plate ->
                                        // 顶栏显示「版块」，内容区头部显示版块的真实名称
                                        nav.push("版块") { ForumBoardScreen(plate = plate) }
                                    },
                                )
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("版块区域已关闭", fontSize = McmFont.f13, color = McmColors.text4)
                        }
                    }
                } else {
                    if (showPosts) {
                        ForumPostList(
                            state = state.posts,
                            onRefresh = { vm.refresh() },
                            onRetry = { vm.retry() },
                            onLoadMore = { vm.loadMore() },
                            onPostClick = { post ->
                                nav.push("帖子详情") { ReaderScreen.Open(postId = post.id) }
                            },
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("帖子列表已关闭", fontSize = McmFont.f13, color = McmColors.text4)
                        }
                    }
                }
            }
        }
    }
}

/** 小红书式栏目条：选中粗体 + 下方品牌红短横线，未选中灰字（与首页 HomeChannelBar 同款）。 */
@Composable
private fun ForumTabBar(
    tabs: List<ForumTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(McmSize.homeTabs)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            val active = index == selectedIndex
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .clickable { onSelect(index) }
                    .padding(horizontal = 10.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tab.title,
                    fontSize = if (active) McmFont.f16 else McmFont.f15,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) McmColors.text else McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .padding(top = McmSpace.s1)
                        .width(16.dp)
                        .height(2.5.dp)
                        .background(
                            color = if (active) McmColors.brand else Color.Transparent,
                            shape = RoundedCornerShape(McmRadius.full),
                        ),
                )
            }
        }
    }
}
