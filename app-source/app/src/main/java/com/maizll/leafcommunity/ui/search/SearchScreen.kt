package com.maizll.leafcommunity.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.mcmAnimateItem
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.common.McmTabCard
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmTopBar
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 站内搜索页（二级 overlay 页面）。
 *
 * 推荐入口（不改 McmApp / 路由表，任何位于 McmApp 子树内的页面都可直接压栈）：
 *
 * ```kotlin
 * val nav = LocalMcmNavigator.current
 * nav.push("搜索") { SearchScreen.Open() }
 * // 预填关键词并自动搜索：
 * nav.push("搜索") { SearchScreen.Open(initialKeyword = "落叶") }
 * ```
 *
 * 顶栏由 McmApp 的 overlay 外壳统一提供，默认 [inlineTopBar] = false；
 * 独立预览/自建全屏容器传 `inlineTopBar = true` 时本页自己画 McmTopBar。
 *
 * 视觉对齐小红书：
 *  - 顶部浅灰胶囊搜索框（放大镜 + 输入 + 品牌红「搜索」文字按钮）
 *  - 落地页：历史 / 热门胶囊 chips，热门词带「热」标记
 *  - 结果页：全部 / 文章 / 商品 筛选 + 双列瀑布流笔记卡，触底自动翻页
 *  - 空态轻文案，没有结果时仍可继续搜索
 *
 * 交互与数据语义沿用原实现：本地历史最多 10 条、热门异步拉取、结果用 get_list（type=all）。
 * 商品筛选按 PostItem.type（shop_product / shop）在已加载结果里做本地筛选，不新增接口。
 */
object SearchScreen {

    const val TITLE = "搜索"

    @Composable
    fun Open(
        initialKeyword: String = "",
        modifier: Modifier = Modifier,
        inlineTopBar: Boolean = false,
    ) {
        val vm: SearchViewModel = viewModel(key = "search")
        val state by vm.state.collectAsState()
        val nav = LocalMcmNavigator.current
        val toast = LocalMcmToast.current
        val keyboard = LocalSoftwareKeyboardController.current
        var input by rememberSaveable { mutableStateOf(initialKeyword.trim()) }

        // 每次进入回到落地页（保留历史和热词）；带 initialKeyword 时立即搜索一次。
        LaunchedEffect(initialKeyword) {
            vm.reset()
            val keyword = initialKeyword.trim()
            input = keyword
            if (keyword.isNotEmpty()) {
                vm.search(keyword)
            }
        }

        val submit: () -> Unit = {
            val keyword = input.trim()
            if (keyword.isEmpty()) {
                toast.show("请输入搜索关键词")
            } else {
                input = keyword
                keyboard?.hide()
                vm.search(keyword)
            }
        }

        SearchContent(
            state = state,
            input = input,
            onInputChange = { input = it },
            onSubmit = submit,
            onPickWord = { word ->
                input = word
                keyboard?.hide()
                vm.search(word)
            },
            onClearHistory = {
                vm.clearHistory()
                toast.show("已清空搜索历史")
            },
            onRetry = vm::retry,
            onLoadMore = vm::loadMore,
            modifier = modifier,
            topBar = {
                if (inlineTopBar) {
                    McmTopBar(title = TITLE, onBack = { nav.back() })
                }
            },
        )
    }
}

/**
 * 搜索页无状态内容（供 [SearchScreen.Open] 与 JVM 截图测试共用）：
 * 状态/输入/回调全部由参数注入，不依赖 ViewModel/网络；筛选条选中态与滚动仍由内部状态管理。
 */
@Composable
internal fun SearchContent(
    state: SearchUiState,
    input: String,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onPickWord: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        topBar()

        SearchInputBar(
            input = input,
            onInputChange = onInputChange,
            onSubmit = onSubmit,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (!state.searched) {
                SearchLanding(
                    state = state,
                    onPick = onPickWord,
                    onClearHistory = onClearHistory,
                )
            } else {
                // 搜索结果四态交给共享 McmStateView（loading / error 可重试 / empty / content）
                val resultState = searchResultStateOf(
                    itemsEmpty = state.items.isEmpty(),
                    loading = state.loading,
                    error = state.error,
                )
                McmStateView(
                    state = resultState,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = onRetry,
                    loading = { McmStateLoading() },
                    empty = { SearchEmptyPage(keyword = state.keyword) },
                    content = {
                        SearchResults(
                            state = state,
                            onLoadMore = onLoadMore,
                            onRetry = onRetry,
                        )
                    },
                )
            }
        }
    }
}

/**
 * 搜索结果四态映射（供 [SearchScreen.Open] 与单测共用）：
 * 空列表 + loading → Loading；空列表 + error → Error；空列表 → Empty；其余 → Content。
 * 未发起搜索时的落地页（历史/热搜）不在此映射内，由调用方单独渲染。
 */
internal fun searchResultStateOf(
    itemsEmpty: Boolean,
    loading: Boolean,
    error: String?,
): McmState<Unit> = when {
    itemsEmpty && loading -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

// ───────────────────────────── 顶部搜索框 ─────────────────────────────

@Composable
private fun SearchInputBar(
    input: String,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg2)
            .padding(start = McmSpace.s3, end = McmSpace.s3, top = McmSpace.s1, bottom = McmSpace.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.full))
                .padding(start = McmSpace.s3, end = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = McmIcons.Search,
                contentDescription = null,
                tint = McmColors.text3,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(fontSize = McmFont.f14, color = McmColors.text),
                singleLine = true,
                cursorBrush = SolidColor(McmColors.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = cfg.searchPlaceholder.ifBlank { "搜索你感兴趣的内容" },
                                fontSize = McmFont.f14,
                                color = McmColors.text4,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
        Spacer(Modifier.width(2.dp))
        McmPressable(
            onClick = onSubmit,
            shape = RoundedCornerShape(McmRadius.full),
            minTouchSize = 36.dp,
        ) {
            Text(
                text = "搜索",
                fontSize = McmFont.f14,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.brand,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s2),
            )
        }
    }
}

// ───────────────────────────── 搜索落地页 ─────────────────────────────

@Composable
private fun SearchLanding(
    state: SearchUiState,
    onPick: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s4),
    ) {
        if (cfg.searchHistory && state.history.isNotEmpty()) {
            SearchChipSection(
                title = "最近搜索",
                words = state.history,
                actionLabel = "清空",
                onAction = onClearHistory,
                hot = false,
                onPick = onPick,
            )
            Spacer(Modifier.height(McmSpace.s6))
        }
        if (cfg.searchHot && state.hotWords.isNotEmpty()) {
            SearchChipSection(
                title = "热门搜索",
                words = state.hotWords,
                actionLabel = null,
                onAction = null,
                hot = true,
                onPick = onPick,
            )
            Spacer(Modifier.height(McmSpace.s4))
        }
        if ((!cfg.searchHistory || state.history.isEmpty()) && (!cfg.searchHot || state.hotWords.isEmpty())) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.bg3),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = McmIcons.Search,
                        contentDescription = null,
                        tint = McmColors.text3,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(McmSpace.s4))
                Text(
                    text = "搜一搜，发现更多灵感",
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.text2,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "试试热门词，或输入你想看的内容",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchChipSection(
    title: String,
    words: List<String>,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    hot: Boolean,
    onPick: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = McmFont.f13,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text3,
            )
            Spacer(Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                McmPressable(
                    onClick = onAction,
                    shape = RoundedCornerShape(McmRadius.full),
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = McmFont.f12,
                        color = McmColors.text4,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }
        }
        Spacer(Modifier.height(McmSpace.s3))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            words.forEachIndexed { index, word ->
                SearchChip(
                    word = word,
                    hot = hot,
                    hotHighlight = hot && index < 3,
                    onClick = { onPick(word) },
                )
            }
        }
    }
}

@Composable
private fun SearchChip(
    word: String,
    hot: Boolean,
    hotHighlight: Boolean,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        shape = RoundedCornerShape(McmRadius.full),
        minTouchSize = 32.dp,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg3)
                .padding(horizontal = McmSpace.s3, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hot) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .background(if (hotHighlight) McmColors.brandSoft else McmColors.bg3)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "热",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hotHighlight) McmColors.brandTextOnSoft else McmColors.text3,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = word,
                fontSize = McmFont.caption,
                color = McmColors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ───────────────────────────── 搜索结果 ─────────────────────────────

internal data class SearchFilter(
    val key: String,
    val label: String,
    val match: (PostItem) -> Boolean,
)

internal val SEARCH_FILTERS = listOf(
    SearchFilter("all", "全部") { true },
    SearchFilter("article", "文章") { it.type != "shop" && it.type != "shop_product" },
    SearchFilter("video", "视频") { it.video.isNotBlank() },
    SearchFilter("goods", "商品") { it.type == "shop" || it.type == "shop_product" },
)

@Composable
private fun SearchResults(
    state: SearchUiState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val nav = LocalMcmNavigator.current
    val gridState = rememberLazyStaggeredGridState()
    val cfg by AppConfig.state.collectAsState()
    // 搜索筛选顺序 DIY：按后台顺序排列（未在顺序表中的保持原相对顺序），显示由 searchFilters 控制
    val rank = cfg.searchFilterOrder.withIndex().associate { it.value to it.index }
    val filters = SEARCH_FILTERS.sortedBy { rank[it.key] ?: Int.MAX_VALUE }
        .filter { it.key in cfg.searchFilters }.ifEmpty { SEARCH_FILTERS }
    var filterKey by rememberSaveable(state.keyword) {
        mutableStateOf(filters.firstOrNull { it.key == cfg.searchDefaultFilter }?.key ?: filters.first().key)
    }
    LaunchedEffect(filters) { if (filters.none { it.key == filterKey }) filterKey = filters.first().key }
    val filter = filters.firstOrNull { it.key == filterKey } ?: filters.first()
    val visible = remember(state.items, filter.key) { state.items.filter(filter.match) }
    // 首屏阶梯入场的序号表（id → 下标），瀑布流 scope 没有 itemsIndexed，用稳定映射取下标
    val searchIndexById = remember(visible) {
        visible.mapIndexed { index, item -> item.id to index }.toMap()
    }

    LaunchedEffect(filter.key, state.keyword) {
        if (gridState.firstVisibleItemIndex > 0) gridState.scrollToItem(0)
    }

    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4
        }
    }

    LaunchedEffect(
        nearEnd,
        state.items.size,
        state.hasMore,
        state.loading,
        state.loadingMore,
        state.error,
    ) {
        if (nearEnd && state.hasMore && !state.loading && !state.loadingMore && state.error == null) {
            onLoadMore()
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        contentPadding = PaddingValues(
            start = McmSize.noteGutter,
            end = McmSize.noteGutter,
            top = 0.dp,
            bottom = McmSpace.s6,
        ),
        horizontalArrangement = Arrangement.spacedBy(McmSize.noteGutter),
        verticalItemSpacing = McmSpace.s4,
    ) {
        item(
            key = "search-filters",
            span = StaggeredGridItemSpan.FullLine,
        ) {
            SearchFilterBar(
                filters = filters,
                selectedKey = filter.key,
                onSelect = { key -> if (key != filterKey) filterKey = key },
            )
        }

        if (visible.isEmpty()) {
            item(
                key = "search-filter-empty",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                SearchEmptyBlock(
                    title = "这里暂时没有${filter.label}内容",
                    subtitle = if (state.hasMore) "继续加载，看看后面的结果" else "换个分类，或换个关键词再试试",
                )
            }
        } else {
            items(visible, key = { it.id }) { item ->
                // 首屏阶梯入场 + 增删动画（第一阶段接线）
                // 动画挂在卡片自身的 modifier 上，不额外插入布局节点 → 不影响卡片测量尺寸与占位
                McmNoteCard(
                    item = item,
                    imageRatio = searchNoteRatio(item.id),
                    modifier = mcmAnimateItem(searchIndexById[item.id] ?: 0),
                    onClick = { nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) } },
                )
            }
        }

        val showFooter = visible.isNotEmpty() || state.loadingMore || state.hasMore || state.error != null
        if (showFooter) {
            item(
                key = "search-result-footer",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                SearchFooter(
                    state = state,
                    onRetry = onRetry,
                    onLoadMore = onLoadMore,
                )
            }
        }
    }
}

@Composable
internal fun SearchFilterBar(
    filters: List<SearchFilter>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    val selected = filters.firstOrNull { it.key == selectedKey } ?: filters.firstOrNull() ?: return
    // 0.6：二级 Tab 行（44）放白卡（12 圆角 + 1px line2 描边）承载，去掉底部分隔线
    McmTabCard(modifier = Modifier.fillMaxWidth()) {
        McmAnimatedTabs(
            tabs = filters,
            selected = selected,
            onSelect = { onSelect(it.key) },
            label = { it.label },
            modifier = Modifier.height(44.dp),
            tabsModifier = Modifier.height(44.dp),
            tabModifier = { Modifier.height(44.dp) },
            indicatorColor = McmColors.brand,
            content = {},
        )
    }
}

@Composable
private fun SearchEmptyPage(keyword: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .padding(horizontal = McmSpace.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg3),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Search,
                contentDescription = null,
                tint = McmColors.text3,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s4))
        Text(
            text = if (keyword.isBlank()) "没有找到相关内容" else "没有找到「$keyword」相关内容",
            fontSize = McmFont.f14,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "换个关键词，再试一次",
            fontSize = McmFont.f12,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchEmptyBlock(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Search,
                contentDescription = null,
                tint = McmColors.text3,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text(
            text = title,
            fontSize = McmFont.f14,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            fontSize = McmFont.f12,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchFooter(
    state: SearchUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = McmSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = McmColors.brand,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("加载中…", fontSize = McmFont.f12, color = McmColors.text4)
            }

            state.error != null -> FooterAction(
                text = "加载失败，点击重试",
                color = McmColors.brand,
                onClick = onRetry,
            )

            state.hasMore -> FooterAction(
                text = "点击加载更多",
                color = McmColors.text3,
                onClick = onLoadMore,
            )

            else -> Text(
                text = "没有更多了",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun FooterAction(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        shape = RoundedCornerShape(McmRadius.full),
    ) {
        Text(
            text = text,
            fontSize = McmFont.f12,
            color = color,
            modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
        )
    }
}

/** 与首页 / 我的同一套比例派生：按 id 稳定取档，刷新不跳版。 */
private val SEARCH_NOTE_RATIOS = floatArrayOf(0.75f, 0.8f, 0.667f, 1f, 0.85f)

private fun searchNoteRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return SEARCH_NOTE_RATIOS[Math.floorMod(idx, SEARCH_NOTE_RATIOS.size)]
}
