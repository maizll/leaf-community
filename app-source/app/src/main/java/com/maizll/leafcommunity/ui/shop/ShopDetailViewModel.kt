package com.maizll.leafcommunity.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopDetail
import com.maizll.leafcommunity.data.api.shop.ShopDiscount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ShopDetailUiState(
    val loading: Boolean = false,
    val detail: ShopDetail? = null,
    val discounts: List<ShopDiscount> = emptyList(),
    val favorite: Boolean = false,
    val error: String? = null,
)

class ShopDetailViewModel(private val productId: Long) : ViewModel() {

    private val _state = MutableStateFlow(ShopDetailUiState())
    val state: StateFlow<ShopDetailUiState> = _state.asStateFlow()
    private var inFlight: Job? = null

    /** 首次加载 / 失败重试 / 下单后刷新库存销量。已有详情时保留内容不清空。 */
    fun load() {
        inFlight?.cancel()
        _state.value = _state.value.copy(loading = true, error = null)
        inFlight = viewModelScope.launch {
            try {
                val d = ShopApi.getDetail(productId)
                val discounts = runCatching { ShopApi.getDiscounts(productId) }.getOrDefault(emptyList())
                val favorite = runCatching { ShopApi.getFavorites().any { it.id == productId } }.getOrDefault(false)
                _state.value = ShopDetailUiState(loading = false, detail = d, discounts = discounts, favorite = favorite, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = shopErrorMessage(e))
            }
        }
    }

    fun toggleFavorite(onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            try {
                val active = ShopApi.toggleFavorite(productId)
                _state.value = _state.value.copy(favorite = active)
                onResult(true, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResult(false, e.message?.ifBlank { "操作失败" } ?: "操作失败")
            }
        }
    }

}
