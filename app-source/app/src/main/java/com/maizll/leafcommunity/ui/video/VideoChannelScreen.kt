package com.maizll.leafcommunity.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.home.HomeSkeleton
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class VideoViewModel : ViewModel() {
    private val _state = MutableStateFlow(VideoUiState())
    val state: StateFlow<VideoUiState> = _state.asStateFlow()
    private var inFlight: Job? = null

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
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val gridState = rememberLazyStaggeredGridState()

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
    LaunchedEffect(nearEnd, state.hasMore, state.loading, state.loadingMore) {
        if (nearEnd && state.hasMore && !state.loading && !state.loadingMore) vm.loadMore()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        // 顶栏：返回 + 标题 + 搜索（50dp；标题 20sp Bold；图标 22dp / 热区 40dp）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { nav.back() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = McmIcons.Back,
                    contentDescription = "返回",
                    tint = McmColors.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "视频",
                fontSize = McmFont.pageTitle,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = McmIcons.Search,
                    contentDescription = "搜索视频",
                    tint = McmColors.text,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // 分类 chip：横向滑动，右缘 26dp 渐隐；左右 16dp 页边距
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .height(30.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = McmSpace.s4),
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoTypeChip(label = "全部", selected = state.catId == 0L) { vm.selectCat(0L) }
                state.cats.forEach { (id, name) ->
                    VideoTypeChip(label = name, selected = state.catId == id) { vm.selectCat(id) }
                }
            }
            // 右缘渐隐：提示可横向滑动，不遮挡点击
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(26.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(McmColors.bg.copy(alpha = 0f), McmColors.bg),
                        ),
                    ),
            )
        }

        // 排序：选中 text 色 16×2 短横；13sp 600 / 400；右侧仅在总数确定时显示 N 个视频
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = McmSpace.s4, end = McmSpace.s4, top = McmSpace.s3, bottom = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            VideoSortTab(label = "最新", selected = state.sort == "date") { vm.selectSort("date") }
            VideoSortTab(label = "最热", selected = state.sort == "views") { vm.selectSort("views") }
            Spacer(Modifier.weight(1f))
            // 接口没有 total 字段：只有列表已到底（无更多）时数量才是真实总数，其余留空
            if (!state.loading && !state.hasMore && state.items.isNotEmpty()) {
                Text(
                    text = "${state.items.size} 个视频",
                    fontSize = McmFont.micro,
                    color = McmColors.text4,
                    style = McmText.tnum,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                // 骨架屏沿用统一组件；通过外补 8dp 使左右边距与真实瀑布流一致（16dp），列距 8 / 行距 16 不变
                state.loading && state.items.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = (McmSpace.s4 - McmSize.noteGutter).coerceAtLeast(0.dp)),
                ) {
                    HomeSkeleton(columns = 2)
                }
                state.error != null && state.items.isEmpty() -> StateView(
                    StateUi.Error(state.error ?: "加载失败"),
                    onRetry = { vm.retry() },
                )
                state.items.isEmpty() -> StateView(StateUi.Empty("这个类型还没有视频"))
                else -> LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = McmSpace.s4,
                        end = McmSpace.s4,
                        top = 4.dp,
                        bottom = McmSpace.s6,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    verticalItemSpacing = McmSpace.s4,
                ) {
                    items(state.items, key = { it.id }) { item ->
                        McmNoteCard(
                            item = item,
                            imageRatio = 0.78f,
                            onClick = {
                                val videos = state.items
                                val idx = videos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                nav.push("短视频", ownTopBar = true) {
                                    ShortVideoScreen(items = videos, startIndex = idx, onLoadMore = vm::loadMore)
                                }
                            },
                        )
                    }
                    item(span = StaggeredGridItemSpan.FullLine, key = "video_footer") {
                        VideoFooter(
                            loading = state.loadingMore,
                            hasMore = state.hasMore,
                            error = state.error,
                            onRetry = { vm.loadMore() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(McmRadius.sm))
            .background(if (selected) McmColors.text else McmColors.bg2)
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s3),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = McmFont.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) McmColors.bg else McmColors.text3,
            maxLines = 1,
        )
    }
}

@Composable
private fun VideoSortTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            fontSize = McmFont.f13,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) McmColors.text else McmColors.text3,
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .width(16.dp)
                .height(2.dp)
                .background(
                    color = if (selected) McmColors.text else Color.Transparent,
                    shape = RoundedCornerShape(McmRadius.full),
                ),
        )
    }
}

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
            error != null -> Text(
                text = "加载失败，点此重试",
                fontSize = McmFont.caption,
                fontWeight = FontWeight.Medium,
                color = McmColors.brandText,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
            )
            hasMore -> Text("上拉加载更多", fontSize = McmFont.f12, color = McmColors.text4)
            else -> Text("没有更多了", fontSize = McmFont.f12, color = McmColors.text4)
        }
    }
}
