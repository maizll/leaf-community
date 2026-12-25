package com.maizll.leafcommunity.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.CommunityApi
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.McmTabCard
import com.maizll.leafcommunity.ui.common.McmContentContainer
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.home.HomeSkeleton
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmTopBar
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoUiState(
    val items: List<PostItem> = emptyList(),
    val cats: List<Pair<Long, String>> = emptyList(),
    val catId: Long = 0L,
    /** date=最新 / views=最热 */
    val sort: String = "date",
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 0,
)

/** 视频频道卡片点赞状态覆盖（列表接口不返回「我是否已赞」）。 */
data class VideoLikeUi(
    val liked: Boolean,
    val count: Int,
)

class VideoViewModel : ViewModel() {
    private val _state = MutableStateFlow(VideoUiState())
    val state: StateFlow<VideoUiState> = _state.asStateFlow()
    private var inFlight: Job? = null

    private val _likes = MutableStateFlow<Map<Long, VideoLikeUi>>(emptyMap())
    val likes: StateFlow<Map<Long, VideoLikeUi>> = _likes.asStateFlow()
    private val _likeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val likeEvents: SharedFlow<String> = _likeEvents.asSharedFlow()
    private val likeInFlight = mutableSetOf<Long>()

    /**
     * 卡片双击 / 心形按钮的点赞切换（与首页一致）。
     * @return true 表示已受理并发出请求；false 表示未登录或同一帖子请求在途。
     */
    fun toggleNoteLike(post: PostItem): Boolean {
        if (!Session.isLoggedIn) {
            _likeEvents.tryEmit("登录后才能点赞")
            return false
        }
        if (!likeInFlight.add(post.id)) return false
        viewModelScope.launch {
            try {
                val r = ReaderApi.likePost(post.id)
                _likes.update { it + (post.id to VideoLikeUi(liked = r.liked, count = r.count)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _likeEvents.tryEmit(e.message?.takeIf { it.isNotBlank() } ?: "点赞失败，请稍后再试")
            } finally {
                likeInFlight.remove(post.id)
            }
        }
        return true
    }

    init {
        viewModelScope.launch {
            runCatching { ReaderApi.getCats() }.getOrNull()?.let { cats ->
                _state.update { it.copy(cats = cats.entries.map { e -> e.key to e.value }) }
            }
        }
        reload()
    }

    fun selectCat(id: Long) {
        if (id == _state.value.catId) return
        _state.update { it.copy(catId = id, items = emptyList(), page = 0, hasMore = false, error = null, loading = true) }
        reload()
    }

    fun selectSort(sort: String) {
        if (sort == _state.value.sort) return
        _state.update { it.copy(sort = sort, items = emptyList(), page = 0, hasMore = false, error = null, loading = true) }
        reload()
    }

    fun retry() = reload()

    fun refresh() {
        if (_state.value.loading || _state.value.loadingMore) return
        _state.update { it.copy(error = null) }
        load(page = 1, replace = true)
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || !s.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(page = s.page + 1, replace = false)
    }

    private fun reload() {
        inFlight?.cancel()
        load(page = 1, replace = true)
    }

    private fun load(page: Int, replace: Boolean) {
        val s = _state.value
        val catId = s.catId
        val sort = s.sort
        inFlight = viewModelScope.launch {
            try {
                val env = CommunityApi.getList(
                    page = page,
                    type = "video",
                    tax = if (catId > 0L) catId.toString() else "",
                    perPage = 12,
                    sort = sort,
                )
                val newItems = env.data.mapNotNull { runCatching { PostItem.fromJson(it) }.getOrNull() }
                val cur = _state.value
                if (cur.catId != catId || cur.sort != sort) return@launch
                _state.update {
                    it.copy(
                        items = if (replace) newItems else (it.items + newItems).distinctBy { p -> p.id },
                        loading = false,
                        loadingMore = false,
                        error = null,
                        hasMore = env.hasMore && newItems.isNotEmpty(),
                        page = page,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = when (e) {
                    is ApiException -> e.message ?: "加载失败"
                    else -> e.message ?: "网络异常"
                }
                val cur = _state.value
                if (cur.catId != catId || cur.sort != sort) return@launch
                _state.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        error = msg,
                    )
                }
            }
        }
    }
}

/** 视频频道：类型 Tab（全部 + 站点分类）+ 最新/最热 + 双列视频卡片。 */
@Composable
fun VideoChannelScreen(vm: VideoViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val likes by vm.likes.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val gridState = rememberLazyStaggeredGridState()
    // 「热门视频」横滑条：按现有 sort=views 接口取前 6 条（不改 ViewModel；失败/为空则整块隐藏）
    var hotItems by remember { mutableStateOf<List<PostItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        runCatching { CommunityApi.getList(page = 1, type = "video", perPage = 6, sort = "views") }
            .getOrNull()
            ?.data
            ?.mapNotNull { runCatching { PostItem.fromJson(it) }.getOrNull() }
            ?.let { hotItems = it }
    }

    LaunchedEffect(vm) {
        vm.likeEvents.collect { toast.show(it) }
    }
    LaunchedEffect(state.error) {
        if (state.error != null && state.items.isNotEmpty()) {
            toast.show(state.error ?: "")
        }
    }

    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4
        }
    }
    LaunchedEffect(nearEnd, state.hasMore, state.loading, state.loadingMore, state.error) {
        // 加载更多失败后 error != null：停止自动重试，必须由用户点「重试」或切换分类/排序/下拉刷新重新触发。
        if (nearEnd && state.hasMore && !state.loading && !state.loadingMore && state.error == null) vm.loadMore()
    }

    VideoChannelContent(
        state = state,
        likes = likes,
        gridState = gridState,
        onSelectCat = vm::selectCat,
        onSelectSort = vm::selectSort,
        onRetry = vm::retry,
        onLoadMore = vm::loadMore,
        onToggleLike = { vm.toggleNoteLike(it) },
        hotItems = hotItems,
        onOpenItem = { item ->
            // 热门条里的视频可能不在当前排序的首屏列表里：此时只播这一条，不挂分页回调
            val inList = state.items.any { it.id == item.id }
            val videos = if (inList) state.items else listOf(item)
            val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
            nav.push("短视频", ownTopBar = true, fullBleed = true) {
                ShortVideoScreen(items = videos, startIndex = idx, onLoadMore = if (inList) vm::loadMore else null)
            }
        },
    )
}

/**
 * 视频频道纯展示层（无 ViewModel / 无网络副作用），供 JVM 截图测试直接注入 mock state。
 * 生产路径由 [VideoChannelScreen] 传入真实的 state 与回调，布局与行为保持不变。
 */
@Composable
internal fun VideoChannelContent(
    state: VideoUiState,
    likes: Map<Long, VideoLikeUi>,
    onSelectCat: (Long) -> Unit,
    onSelectSort: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleLike: (PostItem) -> Boolean,
    onOpenItem: (PostItem) -> Unit,
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    /** 热门横滑条数据（sort=views 前 6 条）；为空时整块不渲染。 */
    hotItems: List<PostItem> = emptyList(),
) {
    val nav = LocalMcmNavigator.current
    var showFilter by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 顶栏 52dp：返回 + 标题 20/700 + 搜索；改用 M3 TopAppBar（内部由 McmTopBar 封装）
        McmTopBar(
            title = "视频",
            onBack = { nav.back() },
            right = {
                IconButton(onClick = { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } }) {
                    Icon(
                        imageVector = McmIcons.Search,
                        contentDescription = "搜索视频",
                        tint = McmColors.text,
                    )
                }
            },
        )

        // 排序：共享 McmAnimatedTabs（内部 M3 PrimaryTabRow + Tab，16×2 短横跨 Tab 平移）。
        // 行宽 160dp（2 × 80dp）：360dp 窄屏下「最新 / 最热」不再被裁成「最」（旧 120dp 每个 Tab 仅 60dp）。
        // 列表内容不放进 McmAnimatedTabs 的 AnimatedContent：分页 / 点赞 / 骨架共用同一个 gridState，
        // 过渡期两份内容并存会让同一个 LazyStaggeredGridState 被两个网格同时挂载。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 0.6：二级 Tab 行放白卡（12 圆角 + line2 描边）
            McmTabCard(modifier = Modifier.width(SORT_TABS_WIDTH)) {
                McmAnimatedTabs(
                    tabs = VIDEO_SORT_TABS.map { it.first },
                    selected = state.sort,
                    onSelect = onSelectSort,
                    label = { key -> VIDEO_SORT_TABS.firstOrNull { it.first == key }?.second ?: key },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    tabsModifier = Modifier.height(44.dp),
                    tabModifier = { Modifier.height(44.dp) },
                    content = {},
                )
            }
            Spacer(Modifier.weight(1f))
            // 筛选胶囊（28dp 视觉高）：分类筛选走底部弹层，不再占一行 chip
            McmPressable(
                onClick = { showFilter = true },
                modifier = Modifier.height(28.dp),
                shape = RoundedCornerShape(McmRadius.full),
                minTouchSize = 28.dp,
                onClickLabel = "筛选视频分类",
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "筛选",
                    fontSize = McmFont.caption,
                    color = McmColors.text2,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.bg2)
                        .padding(horizontal = McmSpace.s3, vertical = 4.dp),
                )
            }
        }

        // 四态（loading / empty / error / content）交给共享 McmStateView：状态切换 220ms 淡入 / 180ms 淡出，
        // 内容数据变化（分页、点赞）不重播过渡（contentKey 按状态类型区分）。
        val uiState: McmState<Unit> = when {
            state.loading && state.items.isEmpty() -> McmState.Loading
            state.error != null && state.items.isEmpty() -> McmState.Error(state.error ?: "加载失败")
            state.items.isEmpty() -> McmState.Empty
            else -> McmState.Content(Unit)
        }
        // 视频频道正文列表限宽居中（顶栏、分类 chip、排序 Tab 保持全宽；播放器另在全屏 Dialog 内）
        McmContentContainer(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            McmStateView(
                state = uiState,
                modifier = Modifier.fillMaxSize(),
                onRetry = onRetry,
                loading = {
                    // 首屏同构两列瀑布流骨架：16dp 页边距、12dp 列距、16dp 行距、R12 封面
                    HomeSkeleton(
                        columns = 2,
                        hPadding = McmSpace.s4,
                        hGap = McmProfile.noteColGap,
                        vGap = McmProfile.noteRowGap,
                        coverRadius = McmRadius.md,
                    )
                },
                empty = { EmptyState("这个类型还没有视频", icon = McmIcons.Play) },
                content = {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = McmSpace.s4,
                            end = McmSpace.s4,
                            top = 4.dp,
                            bottom = McmSpace.s6,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(McmProfile.noteColGap),
                        verticalItemSpacing = McmProfile.noteRowGap,
                    ) {
                        // S2「热门视频」横滑条：无数据时整块不渲染（标题也不出现），瀑布直接从顶部开始
                        if (hotItems.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "video_hot") {
                                VideoHotSection(items = hotItems, onClick = onOpenItem)
                            }
                        }
                        items(state.items, key = { it.id }) { item ->
                            val like = likes[item.id]
                            McmNoteCard(
                                item = item,
                                imageRatio = videoNoteRatio(item.id),
                                liked = like?.liked ?: false,
                                likeCount = like?.count ?: item.likes,
                                onLike = { onToggleLike(item) },
                                onClick = { onOpenItem(item) },
                            )
                        }
                        item(span = StaggeredGridItemSpan.FullLine, key = "video_footer") {
                            VideoFooter(
                                loading = state.loadingMore,
                                hasMore = state.hasMore,
                                error = state.error,
                                onRetry = onLoadMore,
                            )
                        }
                    }
                },
            )
            }
        }
    }
    if (showFilter) {
        McmBottomSheet(onDismissRequest = { showFilter = false }) { hide ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = McmSpace.s4, end = McmSpace.s4, bottom = McmSpace.s6),
            ) {
                Text(
                    text = "筛选",
                    fontSize = McmFont.f16,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text(
                    text = "分类",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text3,
                    maxLines = 1,
                )
                Spacer(Modifier.height(McmSpace.s2))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VideoTypeChip(label = "全部", selected = state.catId == 0L) {
                        onSelectCat(0L)
                        hide()
                    }
                    state.cats.forEach { (id, name) ->
                        VideoTypeChip(label = name, selected = state.catId == id) {
                            onSelectCat(id)
                            hide()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    // M3 FilterChip：自带 selected 状态、涟漪与 48dp 最小交互热区；视觉高 32
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = McmFont.caption,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        },
        modifier = Modifier.semantics { role = Role.Tab },
        shape = RoundedCornerShape(McmRadius.full),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = McmColors.bg3,
            labelColor = McmColors.text2,
            selectedContainerColor = McmColors.brandSoft,
            selectedLabelColor = McmColors.brandTextOnSoft,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.Transparent,
            selectedBorderColor = McmColors.brand,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
    )
}

private val VIDEO_SORT_TABS = listOf("date" to "最新", "views" to "最热")

/**
 * 排序 Tab 行宽度：2 个 Tab × 80dp。
 * M3 Tab 的文字左右各 16dp 内边距，旧值 120dp（每 Tab 60dp）在 360dp 窄屏会把「最新 / 最热」裁成「最」；
 * 80dp 在 360dp 窄屏与字体放大 1.15 倍时仍能完整显示。
 */
private val SORT_TABS_WIDTH = 160.dp

@Composable
private fun VideoFooter(loading: Boolean, hasMore: Boolean, error: String?, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = McmSpace.s4),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = McmColors.text4, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(McmSpace.s2))
                Text("加载中…", fontSize = McmFont.f12, color = McmColors.text4)
            }
            error != null -> TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = McmSpace.s3, vertical = 0.dp),
            ) {
                Text(
                    text = "加载失败，点此重试",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.brandText,
                )
            }
            hasMore -> Text("继续上滑，自动加载更多", fontSize = McmFont.f12, color = McmColors.text4)
            else -> Text("没有更多了", fontSize = McmFont.f12, color = McmColors.text4)
        }
    }
}

/** 真实比例加载前的稳定回退比例（与首页同一组）：刷新/重组不跳版，图片加载后由真实比例覆盖。 */
private val VIDEO_NOTE_RATIOS = floatArrayOf(0.75f, 0.8f, 0.667f, 1f, 0.85f)

private fun videoNoteRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return VIDEO_NOTE_RATIOS[Math.floorMod(idx, VIDEO_NOTE_RATIOS.size)]
}
