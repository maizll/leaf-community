package com.maizll.leafcommunity.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.api.shop.AfterSaleRecord
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopOrder
import com.maizll.leafcommunity.data.api.shop.ShopOrderDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 订单状态筛选（status 列取值对齐主题：0 待支付 / 1 已支付 / -1 已关闭 / -2 已退款）。 */
data class ShopOrderFilter(val key: String, val label: String)

internal val SHOP_ORDER_FILTERS = listOf(
    ShopOrderFilter("all", "全部"),
    ShopOrderFilter("0", "待支付"),
    ShopOrderFilter("1", "已支付"),
    ShopOrderFilter("-1", "已关闭"),
    ShopOrderFilter("-2", "已退款"),
)

data class ShopOrdersUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val items: List<ShopOrder> = emptyList(),
    val total: Int = 0,
    val error: String? = null,
    val filter: String = "all",
    /** 已展示页数（每页 PAGE_SIZE 条，客户端分页） */
    val page: Int = 1,
) {
    /** 当前筛选后的全部订单（status 与 filter 精确字符串比较） */
    fun filteredAll(): List<ShopOrder> = when (filter) {
        "all" -> items
        // 9.2 主题退款为 -2；MCP_ZIBPAY_LITE 兼容层为 2，两种都归入「已退款」
        "-2" -> items.filter { it.status == "-2" || it.status == "2" }
        else -> items.filter { it.status == filter }
    }

    /** 当前已展示的订单（前 page 页） */
    fun visible(): List<ShopOrder> = filteredAll().take(page * PAGE_SIZE)

    fun hasMorePages(): Boolean = filteredAll().size > page * PAGE_SIZE

    companion object {
        const val PAGE_SIZE = 10
    }
}

class ShopOrdersViewModel : ViewModel() {

    private val _state = MutableStateFlow(ShopOrdersUiState())
    val state: StateFlow<ShopOrdersUiState> = _state.asStateFlow()
    private var inFlight: Job? = null

    /**
     * 后端 mobile_community_get_orders 不支持 status/page 参数（固定返回最近 40 条），
     * 所以这里一次拉全量，状态筛选与分页都在客户端完成，翻页不再发请求。
     */
    fun load() {
        inFlight?.cancel()
        _state.value = _state.value.copy(
            loading = _state.value.items.isEmpty(),
            error = null,
            page = 1,
        )
        inFlight = viewModelScope.launch {
            try {
                val res = ShopApi.getOrders(page = 1)
                _state.value = _state.value.copy(
                    loading = false,
                    loaded = true,
                    items = res.items,
                    total = res.total,
                    error = null,
                    page = 1,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    loaded = true,
                    error = shopErrorMessage(e),
                )
            }
        }
    }

    /** 切换状态筛选：回到第一页。 */
    fun setFilter(filter: String) {
        if (_state.value.filter == filter) return
        _state.value = _state.value.copy(filter = filter, page = 1)
    }

    /** 加载下一页（客户端分页）。 */
    fun loadMore() {
        val s = _state.value
        if (s.page * ShopOrdersUiState.PAGE_SIZE >= s.filteredAll().size) return
        _state.value = s.copy(page = s.page + 1)
    }
}

data class ShopOrderDetailUiState(
    val loading: Boolean = false,
    val detail: ShopOrderDetail? = null,
    val error: String? = null,
    val records: List<AfterSaleRecord> = emptyList(),
    val recordsLoaded: Boolean = false,
)

class ShopOrderDetailViewModel(private val orderId: Long) : ViewModel() {

    private val _state = MutableStateFlow(ShopOrderDetailUiState())
    val state: StateFlow<ShopOrderDetailUiState> = _state.asStateFlow()
    private var inFlight: Job? = null
    private var recordsInFlight: Job? = null

    fun load() {
        inFlight?.cancel()
        _state.value = _state.value.copy(loading = true, error = null)
        inFlight = viewModelScope.launch {
            try {
                val d = ShopApi.getOrderDetail(orderId)
                _state.value = _state.value.copy(loading = false, detail = d, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = shopErrorMessage(e))
            }
        }
    }

    /** 售后记录：失败静默（与 H5 一致，不影响订单详情主体）。 */
    fun loadAfterSaleRecords() {
        recordsInFlight?.cancel()
        recordsInFlight = viewModelScope.launch {
            try {
                val list = ShopApi.getAfterSaleRecords(orderId)
                _state.value = _state.value.copy(records = list, recordsLoaded = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = _state.value.copy(recordsLoaded = true)
            }
        }
    }

    /** 评价 / 售后提交成功后刷新详情与售后记录。 */
    fun refreshAll() {
        load()
        loadAfterSaleRecords()
    }
}
