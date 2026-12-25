package com.maizll.leafcommunity.ui.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.forum.ForumApi
import com.maizll.leafcommunity.data.api.forum.ForumTab
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.session.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 论坛一级页 ViewModel。
 *
 * 流程对齐 mcm.js initForum()：
 *  1. 拉 mobile_community_get_forum_tabs，按 activeIndex（1-based）选默认栏目；
 *     接口失败 / 无栏目时回退到单一「综合」栏目（H5 同样有该兜底）。
 *  2. 当前栏目 type=plate → 调 mobile_community_get_forum_plates 渲染版块网格；
 *     其它栏目 → get_list(type=forum, per_page 取 AppConfig 的 perPage，无效回退 15)，
 *     sort/filter/bbs_type/tax 跟随栏目配置。
 *  3. 切栏目清空上一栏目的内容再请求，旧响应（含被取消前后到达的）会被丢弃。
 */
class ForumViewModel : ViewModel() {

    private val _state = MutableStateFlow(ForumUiState())
    val state: StateFlow<ForumUiState> = _state.asStateFlow()

    /** 点赞状态覆盖（postId → liked/count）；与首页 [HomeViewModel.noteLikes] 同一模式。 */
    private val _likes = MutableStateFlow<Map<Long, ForumLikeUi>>(emptyMap())
    val likes: StateFlow<Map<Long, ForumLikeUi>> = _likes.asStateFlow()

    /** 点赞轻提示（未登录 / 接口失败），由 ForumScreen 订阅后提示。 */
    private val _likeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val likeEvents: SharedFlow<String> = _likeEvents.asSharedFlow()

    /** 正在请求中的帖子 id：同一帖子同时只允许一笔点赞写请求。 */
    private val likeInFlight = mutableSetOf<Long>()

    private var tabsJob: Job? = null
    private var contentJob: Job? = null
    private var hotJob: Job? = null

    init {
        observeConfig()
        loadTabs()
        loadHotPlates()
    }

    /**
     * 跟随插件配置的 per_page：值变化后从第 1 页重新加载当前帖子栏目。
     * 首次默认值与初始 state 相同，drop(1) 避免启动时多余请求；
     * 版块网格不依赖 per_page，栏目加载中则由 loadTabs() 用最新配置发起请求。
     */
    private fun observeConfig() {
        viewModelScope.launch {
            AppConfig.state
                .map { it.perPage }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (_state.value.tabsLoading) return@collect
                    if (_state.value.currentTab?.type == "plate") return@collect
                    startContentLoad()
                }
        }
    }

    /**
     * 论坛首页「热门版块」：复用现有 get_forum_plates，把所有分组里的版块按帖子数降序取前 6。
     * 失败/无数据保持空列表（页面整块不渲染，不打扰主列表）。
     */
    private fun loadHotPlates() {
        if (hotJob?.isActive == true) return
        hotJob = viewModelScope.launch {
            val plates = try {
                ForumApi.getPlates().groups
                    .flatMap { it.plates }
                    .sortedByDescending { it.count }
                    .take(6)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (plates.isNotEmpty()) {
                _state.update { it.copy(hotPlates = plates) }
            }
        }
    }

    /**
     * 「最新帖子」筛选：latest / comment / views 走 sort 参数；essence（精华）走 get_list 的
     * filter=essence（不是 sort，后端白名单不支持 sort=essence）。切换后按当前栏目重拉第一页。
     */
    fun selectSort(sort: String) {
        val essence = sort == "essence"
        val nextSort = if (essence) "latest" else sort
        val s = _state.value
        if (s.sortOverride == nextSort && s.filterEssence == essence) return
        if (s.tabsLoading || s.currentTab?.type == "plate") return
        _state.update { it.copy(sortOverride = nextSort, filterEssence = essence) }
        startContentLoad()
    }

    /**
     * 点赞切换（与首页 HomeViewModel.toggleNoteLike 同一条 ReaderApi.likePost 接口）：
     * 乐观更新 liked/count，失败回滚并发出轻提示；未登录提示「登录后才能点赞」。
     * @return true 表示已受理（双击大心形据此播放动画）
     */
    fun toggleLike(post: PostItem): Boolean {
        if (!Session.isLoggedIn) {
            _likeEvents.tryEmit("登录后才能点赞")
            return false
        }
        if (!likeInFlight.add(post.id)) return false
        val cur = _likes.value[post.id]
        val wasLiked = cur?.liked ?: false
        val baseCount = cur?.count ?: post.likes
        // 乐观更新：先翻转状态与计数
        val nextCount = (baseCount + if (wasLiked) -1 else 1).coerceAtLeast(0)
        _likes.update { it + (post.id to ForumLikeUi(liked = !wasLiked, count = nextCount)) }
        viewModelScope.launch {
            try {
                val r = ReaderApi.likePost(post.id)
                _likes.update { it + (post.id to ForumLikeUi(liked = r.liked, count = r.count)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 失败回滚到操作前状态 + 提示
                _likes.update { it + (post.id to ForumLikeUi(liked = wasLiked, count = baseCount)) }
                _likeEvents.tryEmit(e.message?.takeIf { it.isNotBlank() } ?: "点赞失败，请稍后再试")
            } finally {
                likeInFlight.remove(post.id)
            }
        }
        return true
    }

    /** 双击点赞：已赞不再取消（只返回 false 不播大心形），未赞时走 toggleLike。 */
    fun likeOnDoubleTap(post: PostItem): Boolean {
        val liked = _likes.value[post.id]?.liked ?: false
        if (liked) return false
        return toggleLike(post)
    }

    private fun loadTabs() {
        tabsJob?.cancel()
        _state.update { it.copy(tabsLoading = true) }
        tabsJob = viewModelScope.launch {
            val result = try {
                ForumApi.getTabs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val list = result?.tabs?.takeIf { it.isNotEmpty() } ?: DEFAULT_TABS
            val active = result?.activeIndex ?: 1
            val idx = (active - 1).coerceIn(0, list.lastIndex)
            _state.update {
                it.copy(
                    tabs = list,
                    selectedIndex = idx,
                    tabsLoading = false,
                )
            }
            startContentLoad()
        }
    }

    /** 切换栏目（再次点击当前栏目也重新加载，对齐 H5 的 reload/build）。 */
    fun selectTab(index: Int) {
        val s = _state.value
        if (s.tabsLoading || index !in s.tabs.indices) return
        if (s.selectedIndex != index) {
            _state.update { it.copy(selectedIndex = index, sortOverride = "", filterEssence = false) }
        }
        startContentLoad()
    }

    /** 下拉刷新当前栏目（版块网格或帖子列表）。 */
    fun refresh() {
        val s = _state.value
        val tab = s.currentTab ?: return
        loadHotPlates()
        if (tab.type == "plate") {
            val p = s.plates
            if (p.loading || p.refreshing) return
            _state.update { it.copy(plates = it.plates.copy(refreshing = true, error = null)) }
            launchPlates()
        } else {
            val p = s.posts
            if (p.loading || p.refreshing || p.loadingMore) return
            _state.update { it.copy(posts = it.posts.copy(refreshing = true, error = null)) }
            launchPosts(tab = tab, page = 1, replace = true)
        }
    }

    /** 整页错误 / 加载失败后重试当前栏目。 */
    fun retry() {
        val s = _state.value
        val tab = s.currentTab ?: return
        if (tab.type == "plate") {
            _state.update {
                it.copy(plates = it.plates.copy(loading = true, refreshing = false, error = null))
            }
            launchPlates()
        } else {
            _state.update {
                it.copy(
                    posts = it.posts.copy(
                        loading = it.posts.items.isEmpty(),
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        loadMoreError = null,
                    ),
                )
            }
            launchPosts(tab = tab, page = 1, replace = true)
        }
    }

    /** 加载更多（仅帖子栏目）。 */
    fun loadMore() {
        val s = _state.value
        val tab = s.currentTab ?: return
        if (tab.type == "plate") return
        val p = s.posts
        if (p.loading || p.refreshing || p.loadingMore || !p.hasMore) return
        _state.update {
            it.copy(posts = it.posts.copy(loadingMore = true, loadMoreError = null))
        }
        launchPosts(tab = tab, page = p.page + 1, replace = false)
    }

    /** 清空旧内容并开始加载当前栏目。 */
    private fun startContentLoad() {
        val tab = _state.value.currentTab ?: return
        if (tab.type == "plate") {
            _state.update {
                it.copy(
                    plates = PlateListUiState(loading = true),
                    posts = PostListUiState(),
                )
            }
            launchPlates()
        } else {
            _state.update {
                it.copy(
                    plates = PlateListUiState(),
                    posts = PostListUiState(loading = true),
                )
            }
            launchPosts(tab = tab, page = 1, replace = true)
        }
    }

    private fun launchPosts(tab: ForumTab, page: Int, replace: Boolean) {
        contentJob?.cancel()
        contentJob = viewModelScope.launch {
            try {
                val res = ForumApi.getForumPosts(
                    page = page,
                    tab = tab,
                    sortOverride = _state.value.sortOverride,
                    filterEssence = _state.value.filterEssence,
                )
                if (!isCurrentPostTab(tab)) return@launch
                _state.update { st ->
                    val merged = if (replace) res.items else st.posts.items + res.items
                    st.copy(
                        posts = st.posts.copy(
                            items = merged.distinctBy { it.id },
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            error = null,
                            loadMoreError = null,
                            hasMore = res.hasMore && res.items.isNotEmpty(),
                            page = page,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isCurrentPostTab(tab)) return@launch
                val msg = forumErrorMessage(e)
                _state.update { st ->
                    if (replace) {
                        st.copy(
                            posts = st.posts.copy(
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                error = msg,
                            ),
                        )
                    } else {
                        st.copy(
                            posts = st.posts.copy(
                                loadingMore = false,
                                loadMoreError = msg,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun launchPlates() {
        contentJob?.cancel()
        contentJob = viewModelScope.launch {
            try {
                val res = ForumApi.getPlates()
                if (!_state.value.isPlateTab) return@launch
                _state.update {
                    it.copy(
                        plates = PlateListUiState(
                            groups = res.groups,
                            enabled = res.enabled,
                            loading = false,
                            refreshing = false,
                            error = null,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!_state.value.isPlateTab) return@launch
                val msg = forumErrorMessage(e)
                _state.update {
                    it.copy(plates = it.plates.copy(loading = false, refreshing = false, error = msg))
                }
            }
        }
    }

    private fun isCurrentPostTab(tab: ForumTab): Boolean {
        val cur = _state.value.currentTab ?: return false
        return cur.type != "plate" && cur.key == tab.key
    }

    companion object {
        /** H5 initForum 的兜底栏目：forumTabsData 为空时 [{ key:'synthesis', title:'综合', type:'synthesis' }]。 */
        val DEFAULT_TABS: List<ForumTab> = listOf(
            ForumTab(key = "synthesis", title = "综合", type = "synthesis"),
        )
    }
}
