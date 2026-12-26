package com.maizll.leafcommunity.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import com.maizll.leafcommunity.ui.profile.LoginScreen
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.mcmAnimateItem
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmContentContainer
import com.maizll.leafcommunity.ui.common.McmPullRefresh
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.data.AppConfigState
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.forum.ForumScreen
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.video.ShortVideoScreen
import com.maizll.leafcommunity.ui.video.VideoChannelScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmProfile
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
 *      选中黑色加粗 + 品牌红短横线、右侧搜索圆钮）。点「论坛」以普通 overlay 打开 ForumScreen
 *      （壳层给 48dp 顶栏 + 返回）；若后台「底部导航 DIY」已启用论坛 Tab，则隐藏首页入口避免重复。
 *      安全区：McmApp 的 Scaffold / 系统栏已经处理状态栏留白，这里不再叠 statusBarsPadding。
 *   2. 首屏加载 = 两列错落骨架屏（HomeSkeleton）；空态 = 图标 + 文案；整页失败 = StateView 可重试。
 *   3. 内容 = LazyVerticalStaggeredGrid(2 列)，McmNoteCard（真实封面比例 + 图上标题下），
 *      下拉刷新保留，触底自动加载更多，底部「加载中 / 点此重试 / 没有更多了」轻量文案。
 *   4. 点卡片 → ReaderScreen.Open(postId = item.id)；双击卡片或点心形 → HomeViewModel.toggleNoteLike。
 *      列表接口不返回「我是否已赞」，所以以写接口返回的 liked/count 为准，槽位状态由 ViewModel 持有，
 *      切频道 / 加载更多都不丢；未登录 / 失败通过轻提示告知。
 */
@Composable
fun HomeScreen(vm: HomeViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val noteLikes by vm.noteLikes.collectAsState()
    // 插件配置：每次配置更新都会触发重组（首页不缓存一份静态值）
    val cfg by AppConfig.state.collectAsState()
    val session by Session.state.collectAsState()
    val toast = LocalMcmToast.current

    // 点赞相关的轻提示（未登录 / 接口失败）由 ViewModel 统一发出
    LaunchedEffect(vm) {
        vm.likeEvents.collect { message -> toast.show(message) }
    }

    HomeContent(
        state = state,
        noteLikes = noteLikes,
        cfg = cfg,
        onSelectChannel = { vm.selectChannel(it) },
        onRefresh = { vm.refresh() },
        onRetry = { vm.loadFirstPage() },
        onLoadMore = { vm.loadMore() },
        onToggleLike = { vm.toggleNoteLike(it) },
        loggedIn = session.user != null,
    )
}

/**
 * 首页无状态内容（供 [HomeScreen] 与 JVM 截图测试共用）：
 * 状态/配置/回调全部由参数注入，不依赖 ViewModel 与网络；频道切换后的回顶仍用内部 gridState。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeContent(
    state: HomeUiState,
    noteLikes: Map<Long, NoteLikeUi>,
    cfg: AppConfigState,
    onSelectChannel: (Int) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleLike: (PostItem) -> Boolean,
    loggedIn: Boolean,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyStaggeredGridState()
    val scope = rememberCoroutineScope()
    val nav = LocalMcmNavigator.current

    // 首页顶部压缩为两行（对齐小红书）：主 Tab + 分类条；品牌名不再占首页顶部
    val primaryChannels = state.channels.take(3)
    val categoryChannels = state.channels.drop(3)
    val primarySelected = state.channel.takeIf { it in primaryChannels.indices }
    var showCategorySheet by remember { mutableStateOf(false) }
    fun switchChannel(index: Int) {
        if (index == state.channel || index !in state.channels.indices) return
        onSelectChannel(index)
        scope.launch { runCatching { gridState.scrollToItem(0) } }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 论坛入口：后台开关（默认开）× 底栏未启用论坛 Tab（底栏已含论坛则首页入口自动隐藏，两处互斥）
        val forumInBottomTabs = cfg.bottomTabs.any { it.key == "forum" }
        HomePrimaryHeader(
            channels = primaryChannels,
            selected = primarySelected,
            onSelect = { switchChannel(it) },
            onSearch = { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } },
            categories = categoryChannels,
            selectedChannel = state.channel,
            onSelectCategory = { switchChannel(3 + it) },
            onVideo = { nav.push("视频", ownTopBar = true, fullBleed = true) { VideoChannelScreen() } },
            onAllCategories = { showCategorySheet = true },
            showForumEntry = cfg.homeForumEntry && !forumInBottomTabs,
            onForum = { nav.push("论坛") { ForumScreen() } },
        )

        // 正文内容统一限宽容器（首页自绘顶栏不吃 maxWidth；窄屏贴合，宽屏 ≤840dp 居中）
        McmContentContainer(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
            val homeState: McmState<Unit> = homeStateOf(
                cfgLoaded = cfg.loaded,
                cfgFresh = cfg.fresh,
                itemsEmpty = state.items.isEmpty(),
                loading = state.loading,
                error = state.error,
            )
            val content: @Composable () -> Unit = {
                McmStateView(
                    state = homeState,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = onRetry,
                    loading = {
                        when {
                            // 没有快照：先居中轻量 loading，不按默认样式画大卡片骨架
                            !cfg.loaded -> McmStateLoading()
                            cfg.homeStyle == "moment" -> HomeMomentSkeleton()
                            else -> HomeSkeleton(columns = cfg.homeColumns)
                        }
                    },
                    empty = {
                        // 关注频道空态按登录态区分：未登录给登录引导 + 登录入口；已登录用中性空态，
                        // 不再出现「登录」字样（避免已登录用户误以为掉登录）。
                        val copy = homeEmptyCopy(
                            channelKey = state.currentChannel.key,
                            loggedIn = loggedIn,
                            defaultTitle = cfg.emptyTextHome.ifBlank { "这里还没有笔记" },
                        )
                        val emptyActionLabel = when {
                            copy.loginAction -> "去登录"
                            copy.discoverAction -> "去发现"
                            else -> null
                        }
                        val emptyAction: (() -> Unit)? = when {
                            copy.loginAction -> {
                                { nav.push("登录") { LoginScreen() } }
                            }
                            copy.discoverAction -> {
                                {
                                    // 「去发现」切到推荐频道（all），换频道会按当前登录态重拉列表
                                    val target = state.channels.indexOfFirst { it.key == "all" }.takeIf { it >= 0 } ?: 0
                                    if (state.channel != target) switchChannel(target)
                                }
                            }
                            else -> null
                        }
                        HomeEmptyState(
                            title = copy.title,
                            hint = copy.hint,
                            actionLabel = emptyActionLabel,
                            onAction = emptyAction,
                        )
                    },
                    content = {
                        // S2+S3 混合定稿：首条做「今日精选」16:9 大卡，并从下方瀑布按 id 剔除（不重复展示）；
                        // 列表空时整块不渲染（无占位）。数据只用现有列表，不新增接口。
                        val openPost: (PostItem) -> Unit = { item ->
                            if (item.video.isNotBlank() || item.episodes.size > 1) {
                                val videos = state.items.filter { it.video.isNotBlank() || it.episodes.size > 1 }
                                val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                nav.push("短视频", ownTopBar = true, fullBleed = true) { ShortVideoScreen(items = videos, startIndex = idx) }
                            } else {
                                nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                            }
                        }
                        val (featured, feedItems) = homeFeaturedSplit(state.items)
                        // 首屏阶梯入场的序号表（id → 下标）：瀑布流 scope 没有 itemsIndexed，
                        // 用稳定映射取下标，避免重组时计数器漂移导致延迟错位。
                        val feedIndexById = remember(feedItems) {
                            feedItems.mapIndexed { index, item -> item.id to index }.toMap()
                        }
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
                                onLoadMore()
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
                            // B 规则⑤：瀑布列距 8→16，留白降密（左右边距仍 noteGutter，不破坏图片占比）
                            horizontalArrangement = Arrangement.spacedBy(McmProfile.noteColGap),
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
                            // 「今日精选」大卡：仅在列表有首条时渲染，并从下方瀑布剔除同 id
                            if (featured != null) {
                                item(span = StaggeredGridItemSpan.FullLine, key = "home_featured") {
                                    HomeFeaturedCard(
                                        item = featured,
                                        onClick = { openPost(featured) },
                                    )
                                }
                            }
                            // 「为你推荐」区块标题（右侧「筛选」复用现有全部分类面板，不做假入口）
                            item(span = StaggeredGridItemSpan.FullLine, key = "home_section") {
                                HomeSectionHeader(
                                    title = "为你推荐",
                                    actionLabel = "筛选",
                                    onAction = { showCategorySheet = true },
                                )
                            }
                            items(feedItems, key = { it.id }) { item ->
                                val feedIndex = feedIndexById[item.id] ?: 0
                                val like = noteLikes[item.id]
                                val liked = like?.liked ?: false
                                val likeCount = like?.count ?: item.likes
                                val onClick: () -> Unit = { openPost(item) }
                                // 首屏阶梯入场 + 增删动画（第一阶段接线）
                                // 动画挂在卡片自身的 modifier 上，不额外插入布局节点 → 不影响卡片测量尺寸与占位
                                val motionModifier = mcmAnimateItem(feedIndex)
                                // 首页列表样式 DIY：moment = QQ空间式动态九宫格；waterfall = 小红书瀑布流
                                if (cfg.homeStyle == "moment") {
                                    MomentCard(
                                        item = item,
                                        liked = liked,
                                        likeCount = likeCount,
                                        onLike = { onToggleLike(item) },
                                        onClick = onClick,
                                        modifier = motionModifier.padding(horizontal = McmSize.noteGutter),
                                    )
                                } else {
                                    McmNoteCard(
                                        item = item,
                                        // 回退比例：按 id 稳定派生，真实比例由卡片内 Coil 回调修正并缓存
                                        imageRatio = noteRatio(item.id),
                                        liked = liked,
                                        likeCount = likeCount,
                                        onLike = { onToggleLike(item) },
                                        onClick = onClick,
                                        modifier = motionModifier,
                                    )
                                }
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ListFooter(
                                    state = state,
                                    onRetry = {
                                        // 列表为空时首屏错误走整页重试；这里是「已有内容」的加载更多 / 刷新失败
                                        if (state.hasMore) onLoadMore() else onRefresh()
                                    },
                                )
                            }
                        }
                    },
                )
            }
            // pullRefresh=false：不套下拉刷新容器，内容仍可滚动并通过触底加载更多
            if (cfg.pullRefresh) {
                McmPullRefresh(
                    isRefreshing = state.refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) { content() }
            } else {
                content()
            }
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
                            McmPressable(
                                onClick = {
                                    showCategorySheet = false
                                    switchChannel(3 + index)
                                },
                                shape = RoundedCornerShape(McmRadius.full),
                            ) {
                                Text(
                                    text = ch.label,
                                    fontSize = McmFont.f13,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) McmColors.brandTextOnSoft else McmColors.text2,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .background(if (active) McmColors.brandSoft else McmColors.bg2)
                                        .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                                )
                            }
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

/**
 * 首页内容区四态映射（供 [HomeScreen] 与单测共用）：
 * - 没有快照 / 有快照但未拿到最新配置 / 首屏加载（列表为空且 loading）→ Loading；
 * - 列表为空且有错误 → Error；
 * - 列表为空且加载完成 → Empty；
 * - 其余 → Content。
 */
internal fun homeStateOf(
    cfgLoaded: Boolean,
    cfgFresh: Boolean,
    itemsEmpty: Boolean,
    loading: Boolean,
    error: String?,
): McmState<Unit> = when {
    !cfgLoaded || !cfgFresh || (itemsEmpty && loading) -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 首页顶部（两行）：主 Tab 居中 + 搜索在右；第二行站点分类条（视频 + 站点分类 + 全部）。 */
@Composable
internal fun HomePrimaryHeader(
    channels: List<HomeChannel>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit,
    categories: List<HomeChannel>,
    selectedChannel: Int,
    onSelectCategory: (Int) -> Unit,
    onVideo: () -> Unit,
    onAllCategories: () -> Unit,
    showForumEntry: Boolean = true,
    onForum: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg2),
    ) {
        // 顶部两行压缩：主 Tab 行 44dp（原 48dp），分类条 32dp（原被 48dp 热区撑高），合计 76dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showForumEntry) {
                // 最左侧固定「论坛」入口（设计稿 0.4）：胶囊视觉高 32dp（图标 17 品牌红 + 「论坛」13/600、
                // 白底 + 1px line 描边），热区 44×44，不撑高 44dp 的 Tab 行；与频道 Tab 之间 1px 竖线
                McmPressable(
                    onClick = onForum,
                    shape = RoundedCornerShape(McmRadius.full),
                    minTouchSize = 44.dp,
                    onClickLabel = "打开论坛",
                ) {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.bg)
                            .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.full))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = McmIcons.Forum,
                            contentDescription = "论坛",
                            tint = McmColors.brand,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = "论坛",
                            fontSize = McmFont.f13,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                            maxLines = 1,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .width(1.dp)
                        .height(14.dp)
                        .background(McmColors.line),
                )
            }
            if (channels.isNotEmpty()) {
                val selectedTab = channels.getOrNull(selected ?: -1) ?: channels.first()
                // 主频道 Tab 改用共享 McmAnimatedTabs（内部 M3 PrimaryTabRow + Tab，选中色/短横/48dp 热区）；
                // 选中的是下方分类条时不选中任何主 Tab（selectedIndex = -1）
                McmAnimatedTabs(
                    tabs = channels,
                    selected = selectedTab,
                    onSelect = { ch -> onSelect(channels.indexOf(ch)) },
                    label = { it.label },
                    modifier = Modifier.weight(1f).height(44.dp),
                    selectedIndex = selected ?: -1,
                    tabsModifier = Modifier.height(44.dp),
                    tabModifier = { Modifier.height(44.dp) },
                    content = {},
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            McmPressable(
                onClick = onSearch,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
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
            .padding(horizontal = 14.dp),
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
    // 0.6 风格：chip 32dp；静息 bg3 底 text2；选中 brandSoft 底 + 1px brand 描边 + brandText 600
    val shape = RoundedCornerShape(McmRadius.full)
    McmPressable(
        onClick = onClick,
        shape = shape,
        minTouchSize = 32.dp,
    ) {
        Text(
            text = label,
            fontSize = McmFont.f12,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
            maxLines = 1,
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(if (selected) McmColors.brandSoft else McmColors.bg3)
                .then(if (selected) Modifier.border(1.dp, McmColors.brand, shape) else Modifier)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

/** 空态文案：关注频道未登录给登录引导；已登录给中性空态（不出现「登录」字样）。 */
internal data class HomeEmptyCopy(
    val title: String,
    val hint: String,
    val loginAction: Boolean = false,
    val discoverAction: Boolean = false,
)

internal fun homeEmptyCopy(channelKey: String, loggedIn: Boolean, defaultTitle: String): HomeEmptyCopy =
    when {
        channelKey == "follow" && !loggedIn -> HomeEmptyCopy(
            title = "登录后查看关注内容",
            hint = "关注喜欢的作者，他们的更新会出现在这里",
            loginAction = true,
        )
        channelKey == "follow" -> HomeEmptyCopy(
            title = "还没有关注动态",
            hint = "去关注喜欢的作者，他们的更新会出现在这里",
            discoverAction = true,
        )
        else -> HomeEmptyCopy(
            title = defaultTitle,
            hint = "换个频道看看，或者下拉刷新试试",
        )
    }

/** 空态：品牌浅底圆 + 图标 + 主文案 + 辅助文案（可选主按钮）；用 LazyColumn 撑满以便空态时也能下拉刷新。 */
@Composable
private fun HomeEmptyState(
    title: String,
    hint: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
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
                            // 品牌浅底上的图标：用第六档（brandTextOnSoft）并保留 65% 淡化，
                            // 原 brand@65% 在 #FFE9EC 上只有 2.392:1（图形类也需 ≥3:1），换档后 3.106:1。
                            tint = McmColors.brandTextOnSoft.copy(alpha = 0.65f),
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
                    if (actionLabel != null && onAction != null) {
                        Spacer(Modifier.height(McmSpace.s4))
                        McmPressable(
                            onClick = onAction,
                            shape = RoundedCornerShape(McmRadius.full),
                            scaleOnPress = true,
                        ) {
                            Text(
                                text = actionLabel,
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
            state.hasMore -> McmPressable(
                onClick = onRetry,
                shape = RoundedCornerShape(McmRadius.full),
            ) {
                Text(
                    text = "上拉加载更多",
                    modifier = Modifier.padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                )
            }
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
    McmPressable(
        onClick = onClick,
        shape = RoundedCornerShape(McmRadius.full),
    ) {
        Text(
            text = text,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.brandSoft)
                .padding(horizontal = McmSpace.s3, vertical = 6.dp),
            fontSize = McmFont.f12,
            color = McmColors.brandTextOnSoft,
        )
    }
}

/**
 * S2+S3 混合定稿：首页首条做「今日精选」大卡，并从下方瀑布剔除（不重复展示）。
 * 列表为空返回 (null, 空列表) → 调用方整块不渲染。
 */
internal fun homeFeaturedSplit(items: List<PostItem>): Pair<PostItem?, List<PostItem>> =
    if (items.isEmpty()) null to items else items.first() to items.drop(1)
