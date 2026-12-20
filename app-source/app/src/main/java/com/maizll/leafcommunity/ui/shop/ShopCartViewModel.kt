package com.maizll.leafcommunity.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopCart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ShopCartUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val cart: ShopCart? = null,
    val error: String? = null,
)

class ShopCartViewModel : ViewModel() {

    private val _state = MutableStateFlow(ShopCartUiState())
    val state: StateFlow<ShopCartUiState> = _state.asStateFlow()
    private var inFlight: Job? = null

    /** 拉购物车（登录后 / 数量变化 / 删除后刷新）。 */
    fun load() {
        inFlight?.cancel()
        val cur = _state.value
        _state.value = cur.copy(loading = cur.cart == null, error = null)
        inFlight = viewModelScope.launch {
            try {
                val cart = ShopApi.getCart()
                _state.value = ShopCartUiState(loading = false, loaded = true, cart = cart, error = null)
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
}
