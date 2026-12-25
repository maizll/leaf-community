package com.maizll.leafcommunity.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopProduct
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ShopListUiState(
    val items: List<ShopProduct> = emptyList(),
    val loading: Boolean = false,       // 首屏加载
    val refreshing: Boolean = false,    // 下拉刷新
    val loadingMore: Boolean = false,   // 加载更多
    val loaded: Boolean = false,        // 是否完成过至少一次请求
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 0,
    val sort: String = "",
    val total: Int = 0,
    /** 筛选：商城分类（shop_cat term_id，空串=全部分类）。 */
    val tax: String = "",
    /** 筛选：价格区间（元，空串=不限）。 */
    val minPrice: String = "",
    val maxPrice: String = "",
    /** 筛选：只看有货（in_stock=1）。 */
    val inStock: Boolean = false,
)

class ShopViewModel : ViewModel() {

    private val _state = MutableStateFlow(ShopListUiState())
    val state: StateFlow<ShopListUiState> = _state.asStateFlow()

    private var inFlight: Job? = null

    init {
        observeConfig()
        loadFirstPage()
    }

    /** per_page 变化时按新页大小从第 1 页重拉（首次默认值与初始 state 相同，不触发）。 */
    private fun observeConfig() {
        viewModelScope.launch {
            AppConfig.state
                .map { it.perPage }
                .distinctUntilChanged()
                .drop(1)
                .collect { loadFirstPage() }
        }
    }

    /** 切换排序（综合/最新/最热/销量…），清空后重新拉第一页。 */
    fun setSort(sort: String) {
        if (_state.value.sort == sort) return
        _state.value = _state.value.copy(
            sort = sort,
            items = emptyList(),
            page = 0,
            hasMore = false,
            error = null,
            loaded = false,
            loading = false,
            refreshing = false,
            loadingMore = false,
        )
        loadFirstPage()
    }

    /**
     * 筛选应用：分类 tax / 价格区间 minPrice~maxPrice / 只看有货 inStock。
     * 与 setSort 同一写法——清空列表重拉第 1 页；没有任何变化时直接返回。
     */
    fun setFilter(tax: String, minPrice: String, maxPrice: String, inStock: Boolean) {
        val s = _state.value
        if (s.tax == tax && s.minPrice == minPrice && s.maxPrice == maxPrice && s.inStock == inStock) return
        _state.value = s.copy(
            tax = tax,
            minPrice = minPrice,
            maxPrice = maxPrice,
            inStock = inStock,
            items = emptyList(),
            page = 0,
            hasMore = false,
            error = null,
            loaded = false,
            loading = false,
            refreshing = false,
            loadingMore = false,
        )
        loadFirstPage()
    }

    fun loadFirstPage() {
        inFlight?.cancel()
        val s = _state.value
        _state.value = s.copy(
            loading = s.items.isEmpty(),
            refreshing = s.items.isNotEmpty(),
            loadingMore = false,
            error = null,
        )
        launchFetch(page = 1, replace = true)
    }

    fun refresh() {
        inFlight?.cancel()
        val s = _state.value
        _state.value = s.copy(refreshing = true, loading = false, loadingMore = false, error = null)
        launchFetch(page = 1, replace = true)
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.refreshing || s.loadingMore || !s.hasMore) return
        _state.value = s.copy(loadingMore = true, error = null)
        launchFetch(page = s.page + 1, replace = false)
    }

    fun retry() {
        val s = _state.value
        when {
            s.items.isEmpty() -> loadFirstPage()
            s.hasMore -> loadMore()
            else -> refresh()
        }
    }

    private fun launchFetch(page: Int, replace: Boolean) {
        val sort = _state.value.sort
        val tax = _state.value.tax
        val minPrice = _state.value.minPrice
        val maxPrice = _state.value.maxPrice
        val inStock = _state.value.inStock
        // 每次请求实时读插件配置；AppConfig 解析失败时保持默认值 10
        val perPage = AppConfig.state.value.perPage
        inFlight = viewModelScope.launch {
            try {
                val res = ShopApi.getList(
                    page = page,
                    sort = sort,
                    perPage = perPage,
                    tax = tax,
                    minPrice = minPrice,
                    maxPrice = maxPrice,
                    inStock = inStock,
                )
                val cur = _state.value
                val stale = cur.sort != sort || cur.tax != tax ||
                    cur.minPrice != minPrice || cur.maxPrice != maxPrice || cur.inStock != inStock
                if (stale) return@launch
                val merged = (if (replace) res.items else cur.items + res.items).distinctBy { it.id }
                _state.value = cur.copy(
                    items = merged,
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    loaded = true,
                    error = null,
                    hasMore = res.hasMore && res.items.isNotEmpty(),
                    page = page,
                    total = res.total,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cur = _state.value
                val stale = cur.sort != sort || cur.tax != tax ||
                    cur.minPrice != minPrice || cur.maxPrice != maxPrice || cur.inStock != inStock
                if (stale) return@launch
                _state.value = cur.copy(
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    loaded = true,
                    error = shopErrorMessage(e),
                )
            }
        }
    }
}

internal fun shopErrorMessage(e: Throwable): String = when (e) {
    is ApiException -> e.message?.takeIf { it.isNotBlank() } ?: "接口错误"
    else -> e.message?.takeIf { it.isNotBlank() } ?: "网络异常"
}
