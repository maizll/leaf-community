package com.maizll.leafcommunity.ui.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.forum.ForumApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 版块页排序栏（对齐 mcm.js boardTabs / BOARD_SORTS）：
 * 最新 → latest；最多回复 → comment；最多浏览 → views。
 * H5 的「最热」与「最多回复」都映射 comment，这里合并为一项。
 */
val ForumBoardSorts: List<Pair<String, String>> = listOf(
    "latest" to "最新",
    "comment" to "最多回复",
    "views" to "最多浏览",
)

data class ForumBoardUiState(
    val sortKey: String = ForumBoardSorts.first().first,
    val followed: Boolean = false,
    val following: Boolean = false,
    val posts: PostListUiState = PostListUiState(loading = true),
)

/**
 * 版块内帖子列表 ViewModel。
 * 对照 mcm.js openBoard()：get_list(type=forum, tax=版块ID, per_page=10, sort=...)。
 */
class ForumBoardViewModel(private val plateId: Long) : ViewModel() {

    private val _state = MutableStateFlow(ForumBoardUiState())
    val state: StateFlow<ForumBoardUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var followJob: Job? = null

    init {
        observeConfig()
        loadFirst(showLoading = true)
    }

    /** per_page 变化时按新页大小从第 1 页重载版块列表（首次默认值不触发）。 */
    private fun observeConfig() {
        viewModelScope.launch {
            AppConfig.state
                .map { it.perPage }
                .distinctUntilChanged()
                .drop(1)
                .collect { loadFirst(showLoading = true) }
        }
    }

    /** 切换排序：清空旧列表重新从第 1 页拉取。 */
    fun selectSort(key: String) {
        if (key == _state.value.sortKey) return
        if (key !in ForumBoardSorts.map { it.first }) return
        _state.update { it.copy(sortKey = key) }
        loadFirst(showLoading = true)
    }

    fun refresh() {
        val p = _state.value.posts
        if (p.loading || p.refreshing || p.loadingMore) return
        _state.update { it.copy(posts = it.posts.copy(refreshing = true, error = null)) }
        launchFetch(page = 1, replace = true)
    }

    fun retry() {
        val p = _state.value.posts
        _state.update {
            it.copy(
                posts = it.posts.copy(
                    loading = p.items.isEmpty(),
                    refreshing = false,
                    loadingMore = false,
                    error = null,
                    loadMoreError = null,
                ),
            )
        }
        launchFetch(page = 1, replace = true)
    }

    fun loadMore() {
        val p = _state.value.posts
        if (p.loading || p.refreshing || p.loadingMore || !p.hasMore) return
        _state.update {
            it.copy(posts = it.posts.copy(loadingMore = true, loadMoreError = null))
        }
        launchFetch(page = p.page + 1, replace = false)
    }

    /** 关注 / 取消关注版块（写接口，需要登录与 nonce）。 */
    fun toggleFollow(
        onDone: (Boolean) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_state.value.following) return
        _state.update { it.copy(following = true) }
        followJob?.cancel()
        followJob = viewModelScope.launch {
            try {
                val followed = ForumApi.followPlate(plateId)
                _state.update { it.copy(following = false, followed = followed) }
                onDone(followed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(following = false) }
                onError(forumErrorMessage(e))
            }
        }
    }

    private fun loadFirst(showLoading: Boolean) {
        _state.update {
            it.copy(
                posts = it.posts.copy(
                    items = emptyList(),
                    loading = showLoading,
                    refreshing = false,
                    loadingMore = false,
                    error = null,
                    loadMoreError = null,
                    hasMore = false,
                    page = 0,
                ),
            )
        }
        launchFetch(page = 1, replace = true)
    }

    private fun launchFetch(page: Int, replace: Boolean) {
        job?.cancel()
        val sortKey = _state.value.sortKey
        job = viewModelScope.launch {
            try {
                val res = ForumApi.getBoardPosts(plateId = plateId, page = page, sort = sortKey)
                if (_state.value.sortKey != sortKey) return@launch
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
                if (_state.value.sortKey != sortKey) return@launch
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
}
