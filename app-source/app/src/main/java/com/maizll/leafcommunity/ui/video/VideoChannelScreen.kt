package com.maizll.leafcommunity.ui.video

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        // 顶栏 52dp：返回 + 标题 20/700 + 搜索；图标 22dp、热区 48dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(McmSize.header)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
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
                fontSize = McmFont.display,
                lineHeight = McmFont.displayLine,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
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

        // 分类 chip：高 32、选中墨底纸字 / 未选描边，点击热区 44；右缘 26dp 渐隐；左右 16dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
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

        // 排序：T15，选中 600 + 16×2 墨色短横，行高 44；删掉无信息的「视频列表」
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = McmSpace.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            VideoSortTab(label = "最新", selected = state.sort == "date") { vm.selectSort("date") }
            VideoSortTab(label = "最热", selected = state.sort == "views") { vm.selectSort("views") }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                // 首屏同构两列瀑布流骨架：16dp 页边距、12dp 列距、16dp 行距、R12 封面
                state.loading && state.items.isEmpty() -> HomeSkeleton(
                    columns = 2,
                    hPadding = McmSpace.s4,
                    hGap = McmProfile.noteColGap,
                    vGap = McmProfile.noteRowGap,
                    coverRadius = McmRadius.md,
                )
                state.error != null && state.items.isEmpty() -> StateView(
                    StateUi.Error(state.error ?: "加载失败"),
                    onRetry = { vm.retry() },
                )
                state.items.isEmpty() -> StateView(
                    StateUi.Empty("这个类型还没有视频"),
                    icon = McmIcons.Play,
                )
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
                    horizontalArrangement = Arrangement.spacedBy(McmProfile.noteColGap),
                    verticalItemSpacing = McmProfile.noteRowGap,
                ) {
                    items(state.items, key = { it.id }) { item ->
                        val like = likes[item.id]
                        McmNoteCard(
                            item = item,
                            imageRatio = videoNoteRatio(item.id),
                            liked = like?.liked ?: false,
                            likeCount = like?.count ?: item.likes,
                            onLike = { vm.toggleNoteLike(item) },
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
    val shape = RoundedCornerShape(McmRadius.sm)
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(if (selected) McmColors.text else Color.Transparent)
                .then(
                    if (selected) Modifier
                    else Modifier.border(1.dp, McmColors.line2, shape),
                )
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = McmFont.caption,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) McmColors.bg else McmColors.text3,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VideoSortTab(label: String, selected: Boolean, onClick: () -> Unit) {
    // 最小 48×48 触控热区（文字宽度不足 44dp 时由 widthIn 补齐）
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(McmRadius.sm))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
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
