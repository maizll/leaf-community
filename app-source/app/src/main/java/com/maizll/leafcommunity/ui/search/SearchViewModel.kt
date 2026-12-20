package com.maizll.leafcommunity.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.search.SearchApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 搜索页状态。
 *
 * - [searched] 为 false 时展示搜索落地页（历史记录 + 热门搜索）
 * - [searched] 为 true 后按 items / loading / error 展示结果三态
 * - 历史记录由本地 SharedPreferences 维护，最多 10 条
 */
data class SearchUiState(
    /** 当前已提交搜索的关键词。 */
    val keyword: String = "",
    val items: List<PostItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    /** 当前错误；首屏失败时 items 为空，加载更多失败时 items 保留。 */
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 0,
    val searched: Boolean = false,
    val history: List<String> = emptyList(),
    val hotWords: List<String> = emptyList(),
)

/**
 * 搜索页 ViewModel：
 *  - 启动即读取本地历史并异步拉热门搜索（失败不阻塞页面）
 *  - [search] 记录历史并重置结果分页
 *  - [loadMore] 按 get_list 的 page 递增翻页
 */
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val historyStore = SearchHistoryStore(application)

    private val _state = MutableStateFlow(
        SearchUiState(history = historyStore.load()),
    )
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadHotSearch()
    }

    /** 页面重新进入时回到落地页；保留历史和热词。 */
    fun reset() {
        searchJob?.cancel()
        searchJob = null
        _state.value = _state.value.copy(
            keyword = "",
            items = emptyList(),
            loading = false,
            loadingMore = false,
            error = null,
            hasMore = false,
            page = 0,
            searched = false,
        )
    }

    /** 提交搜索：空关键词直接忽略（由页面负责提示），非空词先落入本地历史。 */
    fun search(raw: String) {
        val keyword = raw.trim()
        if (keyword.isEmpty()) return

        searchJob?.cancel()
        val history = historyStore.add(keyword)
        _state.value = _state.value.copy(
            keyword = keyword,
            items = emptyList(),
            loading = true,
            loadingMore = false,
            error = null,
            hasMore = false,
            page = 0,
            searched = true,
            history = history,
        )
        launchFetch(keyword = keyword, page = 1, replace = true)
    }

    /** 失败重试：首屏失败重搜当前词，加载更多失败重试下一页。 */
    fun retry() {
        val cur = _state.value
        if (!cur.searched || cur.keyword.isBlank()) return
        if (cur.items.isEmpty()) search(cur.keyword) else loadMore()
    }

    /** 加载下一页；已无更多、正在加载或尚未搜索时直接返回。 */
    fun loadMore() {
        val cur = _state.value
        if (cur.keyword.isBlank() || cur.loading || cur.loadingMore || !cur.hasMore) return
        _state.value = cur.copy(loadingMore = true, error = null)
        launchFetch(keyword = cur.keyword, page = cur.page + 1, replace = false)
    }

    fun clearHistory() {
        _state.value = _state.value.copy(history = historyStore.clear())
    }

    private fun launchFetch(keyword: String, page: Int, replace: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            try {
                val result = SearchApi.search(keyword = keyword, page = page)
                if (_state.value.keyword != keyword) return@launch

                if (replace) {
                    val ordered = result.items.distinctBy { it.id }
                    _state.value = _state.value.copy(
                        items = ordered,
                        loading = false,
                        loadingMore = false,
                        error = null,
                        hasMore = result.hasMore && ordered.isNotEmpty(),
                        page = page,
                    )
                } else {
                    val cur = _state.value
                    val merged = (cur.items + result.items).distinctBy { it.id }
                    val grew = merged.size > cur.items.size
                    _state.value = cur.copy(
                        items = merged,
                        loading = false,
                        loadingMore = false,
                        error = null,
                        hasMore = result.hasMore && result.items.isNotEmpty() && grew,
                        page = page,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.keyword != keyword) return@launch
                val cur = _state.value
                _state.value = cur.copy(
                    loading = false,
                    loadingMore = false,
                    error = errorMessage(e),
                    hasMore = if (replace) false else cur.hasMore,
                )
            }
        }
    }

    private fun loadHotSearch() {
        viewModelScope.launch {
            val words = try {
                SearchApi.getHotSearch()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (words.isNotEmpty()) {
                _state.value = _state.value.copy(hotWords = words)
            }
        }
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is ApiException -> e.message.orEmpty().ifBlank { "接口错误" }
        else -> e.message.orEmpty().ifBlank { "网络异常" }
    }
}
