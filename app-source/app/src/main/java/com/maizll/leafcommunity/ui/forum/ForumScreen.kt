package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.data.api.forum.ForumTab
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.McmTabCard
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.profile.LoginScreen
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
 * 顶栏由 McmApp 统一提供，这里只铺内容区；下拉刷新、触底加载更多、空/错/加载四态都在内容区完成
 * （四态走共享 McmStateView，栏目条走共享 McmAnimatedTabs，骨架走共享 McmSkeleton）。
 */
@Composable
fun ForumScreen(
    modifier: Modifier = Modifier,
    vm: ForumViewModel = viewModel(),
) {
    val state by vm.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val cfg by AppConfig.state.collectAsState()
    val session by Session.state.collectAsState()
    val likes by vm.likes.collectAsState()
    val toast = LocalMcmToast.current
    var showFilterSheet by remember { mutableStateOf(false) }
    // 点赞轻提示（未登录 / 接口失败回滚）
    LaunchedEffect(vm) {
        vm.likeEvents.collect { msg -> toast.show(msg) }
    }
    val showTabs = "tabs" in cfg.forumBlocks
    val showPlates = "plates" in cfg.forumBlocks
    val showPosts = "posts" in cfg.forumBlocks

    // 栏目配置首拉：未回来前展示骨架；回来后渲染栏目条 + 当前栏目内容区（接口失败回退默认「综合」栏）。
    val tabsState: McmState<Unit> = if (state.tabs.isEmpty()) {
        McmState.Loading
    } else {
        McmState.Content(Unit)
    }
    McmStateView(
        state = tabsState,
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        loading = { ForumHomeSkeleton() },
        content = {
            Column(modifier = Modifier.fillMaxSize()) {
                if (showTabs) {
                    // 0.6：栏目条 44 放白卡（12 圆角 + line2 描边）承载
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = McmSpace.s1),
                    ) {
                        McmTabCard {
                            ForumTabBar(
                                tabs = state.tabs,
                                selectedIndex = state.selectedIndex,
                                onSelect = { index -> vm.selectTab(index) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    if (state.isPlateTab) {
                        if (showPlates) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // S2 快捷白卡：我关注的版块 / 版主中心（两行 52dp）
                                ForumQuickCard(
                                    onFollowPlates = { nav.push("关注版块") { FollowPlatesScreen() } },
                                    onModerator = { nav.push("版主中心") { ModeratorScreen() } },
                                )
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
                            val plateTabIndex = state.tabs.indexOfFirst { it.type == "plate" }
                            val postTab = state.currentTab
                            val isFollowTab = postTab?.type == "follow"
                            val followEmpty: (@Composable () -> Unit)? = if (isFollowTab) {
                                {
                                    FollowTabEmpty(
                                        loggedIn = session.user != null,
                                        onLogin = { nav.push("登录") { LoginScreen() } },
                                    )
                                }
                            } else {
                                null
                            }
                            ForumPostList(
                                state = state.posts,
                                onRefresh = { vm.refresh() },
                                onRetry = { vm.retry() },
                                onLoadMore = { vm.loadMore() },
                                onPostClick = { post ->
                                    nav.push("帖子详情") { ReaderScreen.Open(postId = post.id) }
                                },
                                header = {
                                    // S2 热门版块横滑 + 「最新帖子」标题行（筛选胶囊 → McmBottomSheet）
                                    ForumHomeHeader(
                                        hotPlates = state.hotPlates,
                                        onPlateClick = { plate ->
                                            nav.push("版块") { ForumBoardScreen(plate = plate) }
                                        },
                                        showAllPlates = plateTabIndex >= 0,
                                        onAllPlates = { if (plateTabIndex >= 0) vm.selectTab(plateTabIndex) },
                                        title = if (state.filterEssence) "精华帖子" else "最新帖子",
                                        showFilter = true,
                                        onFilter = { showFilterSheet = true },
                                    )
                                },
                                emptyContent = followEmpty,
                                likes = likes,
                                onToggleLike = { vm.toggleLike(it) },
                                onDoubleTapLike = { vm.likeOnDoubleTap(it) },
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("帖子列表已关闭", fontSize = McmFont.f13, color = McmColors.text4)
                            }
                        }
                    }
                }
            }
        },
    )

    if (showFilterSheet) {
        ForumSortSheet(
            selectedSort = if (state.filterEssence) {
                "essence"
            } else {
                state.sortOverride.ifBlank { state.currentTab?.orderby?.ifBlank { "latest" } ?: "latest" }
            },
            onSelect = { sort ->
                vm.selectSort(sort)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false },
        )
    }
}

/**
 * 论坛首页综合栏的头部（S2 + 标题行）：
 *  - 「热门版块」横滑白卡 132×52（图标 32 + 版块名 13/600 + 帖数 11 text3），无数据整块不渲染；
 *  - 「最新帖子」15/700 + 右侧「筛选」胶囊（26dp 视觉 / 44dp 热区）→ McmBottomSheet。
 */
@Composable
private fun ForumHomeHeader(
    hotPlates: List<ForumPlate>,
    onPlateClick: (ForumPlate) -> Unit,
    showAllPlates: Boolean,
    onAllPlates: () -> Unit,
    title: String = "最新帖子",
    showFilter: Boolean,
    onFilter: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (hotPlates.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = McmSpace.s1, bottom = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "热门版块",
                    fontSize = McmFont.noteTitle,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                )
                Spacer(Modifier.weight(1f))
                if (showAllPlates) {
                    McmPressable(
                        onClick = onAllPlates,
                        shape = RoundedCornerShape(McmRadius.sm),
                        minTouchSize = 44.dp,
                    ) {
                        Text(
                            text = "全部版块 ›",
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                items(hotPlates, key = { it.id }) { plate ->
                    McmPressable(
                        onClick = { onPlateClick(plate) },
                        shape = RoundedCornerShape(McmRadius.md),
                        minTouchSize = 48.dp,
                        scaleOnPress = true,
                    ) {
                        Row(
                            modifier = Modifier
                                .width(132.dp)
                                .height(52.dp)
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(McmRadius.sm))
                                    .background(McmColors.bg2),
                                contentAlignment = Alignment.Center,
                            ) {
                                McmImage(
                                    model = plate.imageUrl,
                                    contentDescription = plate.name,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(McmRadius.sm),
                                    background = McmColors.bg2,
                                    errorPlaceholder = {
                                        Icon(
                                            imageVector = McmIcons.Forum,
                                            contentDescription = null,
                                            tint = McmColors.text2,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                            Spacer(Modifier.width(McmSpace.s2))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plate.name.ifBlank { "未命名版块" },
                                    fontSize = McmFont.f13,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (plate.count > 0) "${plate.count} 帖" else "暂无帖子",
                                    fontSize = McmFont.f11,
                                    color = McmColors.text3,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(McmSpace.s3))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = McmSpace.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            Spacer(Modifier.weight(1f))
            if (showFilter) {
                McmPressable(
                    onClick = onFilter,
                    shape = RoundedCornerShape(McmRadius.full),
                    minTouchSize = 44.dp,
                    onClickLabel = "筛选帖子排序",
                ) {
                    Text(
                        text = "筛选",
                        fontSize = McmFont.caption,
                        color = McmColors.text2,
                        maxLines = 1,
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.bg2)
                            .padding(horizontal = 10.dp),
                    )
                }
            }
        }
    }
}

/** 论坛首页版块栏快捷白卡（S2）：我关注的版块 / 版主中心，两行 52dp。 */
@Composable
private fun ForumQuickCard(
    onFollowPlates: () -> Unit,
    onModerator: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = McmSpace.s2)
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape),
    ) {
        ForumQuickRow(
            icon = McmIcons.Draft,
            title = "我关注的版块",
            trailing = "",
            onClick = onFollowPlates,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp)
                .height(1.dp)
                .background(McmColors.line),
        )
        ForumQuickRow(
            icon = McmIcons.Settings,
            title = "版主中心",
            trailing = "审核 · 管理",
            onClick = onModerator,
        )
    }
}

@Composable
private fun ForumQuickRow(
    icon: ImageVector,
    title: String,
    trailing: String,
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
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .background(McmColors.bg2),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = McmColors.text2,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(McmSpace.s3))
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                modifier = Modifier.weight(1f),
            )
            if (trailing.isNotBlank()) {
                Text(trailing, fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.width(McmSpace.s1))
            }
            Icon(
                imageVector = McmIcons.ChevronRight,
                contentDescription = null,
                tint = McmColors.text2,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** follow 栏目空态：未登录 → 登录引导 + 去登录；已登录 → 中性空态「还没有关注动态」。 */
@Composable
private fun FollowTabEmpty(loggedIn: Boolean, onLogin: () -> Unit) {
    if (loggedIn) {
        EmptyState("还没有关注动态")
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = McmSpace.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(McmColors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Forum,
                contentDescription = null,
                tint = McmColors.brand,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text(
            text = "登录后查看关注内容",
            fontSize = McmFont.noteTitle,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text2,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "关注喜欢的版块，他们的更新会出现在这里",
            fontSize = McmFont.caption,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s4))
        McmPressable(
            onClick = onLogin,
            shape = RoundedCornerShape(McmRadius.full),
            scaleOnPress = true,
        ) {
            Text(
                text = "去登录",
                fontSize = McmFont.noteTitle,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.onBrand,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.brandFill)
                    .padding(horizontal = McmSpace.s7, vertical = McmSpace.s3),
            )
        }
    }
}

/** 「最新帖子」筛选弹层：复用现有 sort 参数（latest / comment / views），行高 52dp。 */
@Composable
private fun ForumSortSheet(
    selectedSort: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    McmBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text(
                text = "筛选",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            Spacer(Modifier.height(McmSpace.s2))
            // 精华走 get_list 的 filter=essence（sort 白名单不支持 essence）
            val options = listOf(
                "latest" to "最新",
                "comment" to "最多回复",
                "views" to "最多浏览",
                "essence" to "精华",
            )
            options.forEachIndexed { index, (key, label) ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
                }
                McmPressable(
                    onClick = { onSelect(key) },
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
                        Text(
                            text = label,
                            fontSize = McmFont.noteTitle,
                            fontWeight = if (selectedSort == key) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selectedSort == key) McmColors.brandText else McmColors.text,
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedSort == key) {
                            Icon(
                                imageVector = McmIcons.Check,
                                contentDescription = "已选中",
                                tint = McmColors.brandText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 论坛首页首屏骨架：栏目条 + 帖子卡片，使用共享 [McmSkeleton] 扫光。 */
@Composable
private fun ForumHomeSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = McmSpace.s1)
                .height(McmSize.homeTabs)
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                .padding(horizontal = McmSpace.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s4),
        ) {
            repeat(4) {
                McmSkeleton(
                    modifier = Modifier
                        .width(44.dp)
                        .height(18.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = McmSpace.s2),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            repeat(3) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg)
                        .padding(McmSpace.s2),
                ) {
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        shape = RoundedCornerShape(McmRadius.sm),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(13.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}

/**
 * 论坛栏目条：改用共享 [McmAnimatedTabs]（内部 M3 PrimaryTabRow / PrimaryScrollableTabRow + Tab，
 * 16×2 品牌色短横随选中项平移）。
 * 栏目数量与标题来自 get_forum_tabs；[selectedIndex] 传 -1 时保持无选中。
 *
 * 栏目 ≥5 个时改用横滑（M3 PrimaryScrollableTabRow）：Tab 按内容宽度、不省略，选中项自动滚入可视区；
 * 少栏目保持等分外观（避免线上 9 个栏目在 390dp 下每格仅约 43dp、文字全被截成「…」）。
 */
@Composable
internal fun ForumTabBar(
    tabs: List<ForumTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val selected = tabs.getOrElse(selectedIndex) { tabs.first() }
    McmAnimatedTabs(
        tabs = tabs,
        selected = selected,
        onSelect = { tab -> onSelect(tabs.indexOf(tab)) },
        label = { it.title },
        modifier = modifier.height(44.dp),
        selectedIndex = selectedIndex,
        indicatorColor = McmColors.brand,
        tabsModifier = Modifier.height(48.dp),
        tabModifier = { Modifier.height(44.dp) },
        scrollable = tabs.size >= 5,
        content = {},
    )
}
