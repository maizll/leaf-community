package com.maizll.leafcommunity.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.forum.ForumScreen
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.video.ShortVideoScreen
import com.maizll.leafcommunity.ui.video.VideoChannelScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 首页一级 tab —— 小红书式双列瀑布流。
 *
 * 结构（自上而下）：
 *   1. 频道条（最左侧固定「论坛」入口，之后是推荐 / 关注 / 分类…横向可滑频道，
 *      选中黑色加粗 + 品牌红短横线、右侧搜索圆钮）。点「论坛」以全屏子页打开 ForumScreen。
 *      安全区：McmApp 的 Scaffold / 系统栏已经处理状态栏留白，这里不再叠 statusBarsPadding。
 *   2. 首屏加载 = 两列错落骨架屏（HomeSkeleton）；空态 = 图标 + 文案；整页失败 = StateView 可重试。
 *   3. 内容 = LazyVerticalStaggeredGrid(2 列)，McmNoteCard（真实封面比例 + 图上标题下），
 *      下拉刷新保留，触底自动加载更多，底部「加载中 / 点此重试 / 没有更多了」轻量文案。
 *   4. 点卡片 → ReaderScreen.Open(postId = item.id)；双击卡片或点心形 → HomeViewModel.toggleNoteLike。
 *      列表接口不返回「我是否已赞」，所以以写接口返回的 liked/count 为准，槽位状态由 ViewModel 持有，
 *      切频道 / 加载更多都不丢；未登录 / 失败通过轻提示告知。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: HomeViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val noteLikes by vm.noteLikes.collectAsState()
    // 插件配置：每次配置更新都会触发重组（首页不缓存一份静态值）
    val cfg by AppConfig.state.collectAsState()
    val gridState = rememberLazyStaggeredGridState()
    val scope = rememberCoroutineScope()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current

    // 点赞相关的轻提示（未登录 / 接口失败）由 ViewModel 统一发出
    LaunchedEffect(vm) {
        vm.likeEvents.collect { message -> toast.show(message) }
    }

    // 首页顶部压缩为两行（对齐小红书）：主 Tab 居中 + 分类条；品牌名不再占首页顶部
    val primaryChannels = state.channels.take(3)
    val categoryChannels = state.channels.drop(3)
    val primarySelected = state.channel.takeIf { it in primaryChannels.indices }
    var showCategorySheet by remember { mutableStateOf(false) }
    fun switchChannel(index: Int) {
        if (index == state.channel || index !in state.channels.indices) return
        vm.selectChannel(index)
        scope.launch { runCatching { gridState.scrollToItem(0) } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        HomePrimaryHeader(
            channels = primaryChannels,
            selected = primarySelected,
            onSelect = { switchChannel(it) },
            onSearch = { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } },
            categories = categoryChannels,
            selectedChannel = state.channel,
            onSelectCategory = { switchChannel(3 + it) },
            onVideo = { nav.push("视频", ownTopBar = true) { VideoChannelScreen() } },
            onAllCategories = { showCategorySheet = true },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val content: @Composable () -> Unit = {
                when {
                    // 没有快照：先居中 loading，不按默认样式画大卡片骨架
                    !cfg.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { StateView(StateUi.Loading) }
                    // 有快照但还没拿到最新配置：按快照样式显示对应骨架，避免大卡片/旧样式错觉
                    !cfg.fresh -> if (cfg.homeStyle == "moment") HomeMomentSkeleton() else HomeSkeleton(columns = cfg.homeColumns)
                    state.items.isEmpty() && state.loading -> if (cfg.homeStyle == "moment") HomeMomentSkeleton() else HomeSkeleton(columns = cfg.homeColumns)
                    state.items.isEmpty() && state.error != null ->
                        StateView(StateUi.Error(state.error!!), onRetry = { vm.loadFirstPage() })
                    state.items.isEmpty() -> HomeEmptyState(
                        title = if (state.currentChannel.key == "follow") "登录后查看关注内容" else cfg.emptyTextHome.ifBlank { "这里还没有笔记" },
                        hint = if (state.currentChannel.key == "follow") {
                            "关注喜欢的作者，他们的笔记会出现在这里"
                        } else {
                            "换个频道看看，或者下拉刷新试试"
                        },
                    )
                    else -> {
                        val nearEnd by remember {
                            derivedStateOf {
                                val info = gridState.layoutInfo
                                val total = info.totalItemsCount
                                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                                total > 0 && last >= total - 4
                            }
                        }
                        LaunchedEffect(nearEnd, state.items.size, state.hasMore) {
                            if (nearEnd && state.hasMore && !state.loading && !state.refreshing && !state.loadingMore) {
                                vm.loadMore()
                            }
                        }

                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(if (cfg.homeStyle == "moment") 1 else cfg.homeColumns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = McmSize.noteGutter,
                                end = McmSize.noteGutter,
                                top = McmSpace.s2,
                                bottom = McmSpace.s6,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(McmSize.noteGutter),
                            verticalItemSpacing = McmSpace.s4,
                        ) {
                            // 首页模块：公告/频道条已由顶部两行替代；这里只保留可选的运营 Banner
                            if ("banner" in cfg.homeModules && cfg.banner.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine, key = "home_banner") {
                                    McmBannerCarousel(
                                        slides = cfg.banner,
                                        modifier = Modifier.padding(top = McmSpace.s1, bottom = McmSpace.s1),
                                    )
                                }
                            }
                            items(state.items, key = { it.id }) { item ->
                                val like = noteLikes[item.id]
                                val liked = like?.liked ?: false
                                val likeCount = like?.count ?: item.likes
                                val onClick: () -> Unit = {
                                    if (item.video.isNotBlank() || item.episodes.size > 1) {
                                        val videos = state.items.filter { it.video.isNotBlank() || it.episodes.size > 1 }
                                        val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        nav.push("短视频", ownTopBar = true) { ShortVideoScreen(items = videos, startIndex = idx) }
                                    } else {
                                        nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                                    }
                                }
                                // 首页列表样式 DIY：moment = QQ空间式动态九宫格；waterfall = 小红书瀑布流
                                if (cfg.homeStyle == "moment") {
                                    MomentCard(
                                        item = item,
                                        liked = liked,
                                        likeCount = likeCount,
                                        onLike = { vm.toggleNoteLike(item) },
                                        onClick = onClick,
                                        modifier = Modifier.padding(horizontal = McmSize.noteGutter),
                                    )
                                } else {
                                    McmNoteCard(
                                        item = item,
                                        // 回退比例：按 id 稳定派生，真实比例由卡片内 Coil 回调修正并缓存
                                        imageRatio = noteRatio(item.id),
                                        liked = liked,
                                        likeCount = likeCount,
                                        onLike = { vm.toggleNoteLike(item) },
                                        onClick = onClick,
                                    )
                                }
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ListFooter(
                                    state = state,
                                    onRetry = {
                                        // 列表为空时首屏错误走整页重试；这里是「已有内容」的加载更多 / 刷新失败
                                        if (state.hasMore) vm.loadMore() else vm.refresh()
                                    },
                                )
                            }
                        }
                    }
                }
            }
            // pullRefresh=false：不套下拉刷新容器，内容仍可滚动并通过触底加载更多
            if (cfg.pullRefresh) {
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { vm.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) { content() }
            } else {
                content()
            }
        }
    }

    if (showCategorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            sheetState = sheetState,
            containerColor = McmColors.bg,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = McmSpace.gutter, end = McmSpace.gutter, bottom = McmSpace.s6),
            ) {
                Text(
                    text = "全部分类",
                    fontSize = McmFont.f16,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                )
                Spacer(Modifier.height(McmSpace.s3))
                if (categoryChannels.isEmpty()) {
                    Text("暂无分类", fontSize = McmFont.f13, color = McmColors.text3)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    ) {
                        categoryChannels.forEachIndexed { index, ch ->
                            val active = state.channel == 3 + index
                            Text(
                                text = ch.label,
                                fontSize = McmFont.f13,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) McmColors.brand else McmColors.text2,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(if (active) McmColors.brandSoft else McmColors.bg2)
                                    .clickable {
                                        showCategorySheet = false
                                        switchChannel(3 + index)
                                    }
                                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 瀑布流卡片的回退封面比例：按帖子 id 稳定取一档（3:4 / 4:5 / 5:6 / 1:1）。
 * 不用随机数——随机会让每次重组/刷新都跳版。真实图片加载成功后由 McmNoteCard 用真实比例覆盖。
 */
private val NOTE_RATIOS = floatArrayOf(0.75f, 0.8f, 0.667f, 1f, 0.85f)

private fun noteRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return NOTE_RATIOS[Math.floorMod(idx, NOTE_RATIOS.size)]
}

/** 首页顶部（两行）：主 Tab 居中 + 搜索在右；第二行站点分类条（视频 + 站点分类 + 全部）。 */
@Composable
private fun HomePrimaryHeader(
    channels: List<HomeChannel>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit,
    categories: List<HomeChannel>,
    selectedChannel: Int,
    onSelectCategory: (Int) -> Unit,
    onVideo: () -> Unit,
    onAllCategories: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧留出与右侧搜索按钮相同的宽度，保证主 Tab 视觉居中
            Spacer(Modifier.width(40.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                channels.forEachIndexed { index, ch ->
                    val active = selected == index
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable { onSelect(index) }
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ch.label,
                            fontSize = McmFont.f16,
                            lineHeight = McmFont.f16 * 1.25f,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) McmColors.text else McmColors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(18.dp)
                                .height(3.dp)
                                .background(
                                    color = if (active) McmColors.brand else Color.Transparent,
                                    shape = RoundedCornerShape(McmRadius.full),
                                ),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = McmIcons.Search,
                    contentDescription = "搜索",
                    tint = McmColors.text,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        HomeCategoryBar(
            categories = categories,
            selectedChannel = selectedChannel,
            onSelectCategory = onSelectCategory,
            onVideo = onVideo,
            onAllCategories = onAllCategories,
        )
    }
}

@Composable
private fun HomeCategoryBar(
    categories: List<HomeChannel>,
    selectedChannel: Int,
    onSelectCategory: (Int) -> Unit,
    onVideo: () -> Unit,
    onAllCategories: () -> Unit,
) {
    // 分类少时居中（对齐设计稿）；分类多时横向滚动
    val center = categories.size <= 3
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (center) Modifier else Modifier.horizontalScroll(scroll))
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = if (center) {
            Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(6.dp)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeCategoryChip(label = "视频", selected = false, onClick = onVideo)
        categories.forEachIndexed { index, ch ->
            HomeCategoryChip(
                label = ch.label,
                selected = selectedChannel == 3 + index,
                onClick = { onSelectCategory(index) },
            )
        }
        if (categories.isNotEmpty()) {
            HomeCategoryChip(label = "全部 ›", selected = false, onClick = onAllCategories)
        }
    }
}

@Composable
private fun HomeCategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = McmFont.f12,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) McmColors.brand else McmColors.text3,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .background(if (selected) McmColors.brandSoft else McmColors.bg2)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** 频道条：小红书式顶部频道 tab（左对齐、15sp、选中加粗 + 20dp 品牌红短下划线、横向可滑）+ 右侧搜索入口。 */
@Composable
private fun HomeChannelBar(
    channels: List<HomeChannel>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(McmSize.homeTabs)
            .background(McmColors.bg)
            .padding(end = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState())
                .padding(start = 4.dp, end = McmSpace.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            channels.forEachIndexed { index, ch ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(index) }
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = ch.label,
                        fontSize = McmFont.f15,
                        lineHeight = McmFont.f15 * 1.3f,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) McmColors.text else McmColors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .width(20.dp)
                            .height(3.dp)
                            .background(
                                color = if (active) McmColors.brand else Color.Transparent,
                                shape = RoundedCornerShape(McmRadius.full),
                            ),
                    )
                }
            }
        }
    }
}

/** 空态：品牌浅底圆 + 图标 + 主文案 + 辅助文案；用 LazyColumn 撑满以便空态时也能下拉刷新。 */
@Composable
private fun HomeEmptyState(title: String, hint: String) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(horizontal = McmSpace.s7),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(McmColors.brandSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = McmIcons.Image,
                            contentDescription = null,
                            tint = McmColors.brand.copy(alpha = 0.65f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s4))
                    Text(
                        text = title,
                        fontSize = McmFont.f15,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.text2,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = hint,
                        fontSize = McmFont.f12,
                        lineHeight = McmFont.f12 * 1.4f,
                        color = McmColors.text4,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** 底部加载态：轻量小字 + 细进度条；失败给浅底可点重试；到底给「— 没有更多了 —」。 */
@Composable
private fun ListFooter(state: HomeUiState, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = McmSpace.s5),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = McmColors.text4,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(McmSpace.s2))
                Text(
                    text = "加载中…",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                )
            }
            state.error != null -> RetryPill("加载失败，点此重试", onRetry)
            state.hasMore -> Text(
                text = "上拉加载更多",
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(16.dp)
                        .height(1.dp)
                        .background(McmColors.line2),
                )
                Spacer(Modifier.width(McmSpace.s2))
                Text(
                    text = "没有更多了",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                )
                Spacer(Modifier.width(McmSpace.s2))
                Box(
                    Modifier
                        .width(16.dp)
                        .height(1.dp)
                        .background(McmColors.line2),
                )
            }
        }
    }
}

@Composable
private fun RetryPill(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .background(McmColors.brandSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s3, vertical = 6.dp),
        fontSize = McmFont.f12,
        color = McmColors.brand,
    )
}
