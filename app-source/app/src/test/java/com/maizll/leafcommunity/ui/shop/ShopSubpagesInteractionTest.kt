package com.maizll.leafcommunity.ui.shop

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.shop.ShopOrderDetail
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 商城其余子页（地址簿/地址选择弹窗/商品收藏/发货信息）接入共享交互组件后的状态映射测试（JVM，纯函数）。
 *
 * 覆盖：
 * - 地址簿列表与地址选择弹窗四态映射；
 * - 商品收藏四态映射与发货信息四态映射。
 */
@RunWith(AndroidJUnit4::class)
class ShopSubpagesInteractionTest {

    private fun mockDetail() = ShopOrderDetail(
        id = 1L,
        orderNum = "202612230001",
        status = "1",
        statusText = "待发货",
        time = "",
        payTime = "",
        price = "9.90",
        payType = "",
        productId = 2L,
        productTitle = "测试商品",
        productThumb = "",
        productCount = 1,
        consigneeName = "",
        consigneePhone = "",
        consigneeAddress = "",
        expressCompany = "",
        expressNumber = "",
        traces = emptyList(),
    )

    @Test
    fun shopAddressStates_mapStates() {
        // ── 地址簿列表 ──
        // 无地址 + 加载中 → Loading（loading 优先于错误）
        assertEquals(
            McmState.Loading,
            shopAddressListStateOf(
                loading = true, loaded = false, itemsEmpty = true, error = "旧错误",
            ),
        )
        // 无地址 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopAddressListStateOf(
                loading = false, loaded = true, itemsEmpty = true, error = "网络异常",
            ),
        )
        // 无地址 + 尚未完成首拉 → Loading
        assertEquals(
            McmState.Loading,
            shopAddressListStateOf(
                loading = false, loaded = false, itemsEmpty = true, error = null,
            ),
        )
        // 无地址 + 已加载 → Empty
        assertEquals(
            McmState.Empty,
            shopAddressListStateOf(
                loading = false, loaded = true, itemsEmpty = true, error = null,
            ),
        )
        // 有地址 → Content（残留错误不影响列表展示）
        assertEquals(
            McmState.Content(Unit),
            shopAddressListStateOf(
                loading = false, loaded = true, itemsEmpty = false, error = "旧错误",
            ),
        )

        // ── 地址选择弹窗 ──
        assertEquals(
            McmState.Loading,
            shopAddressPickerStateOf(loading = true, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            shopAddressPickerStateOf(loading = false, itemsEmpty = true, error = "网络异常"),
        )
        assertEquals(
            McmState.Empty,
            shopAddressPickerStateOf(loading = false, itemsEmpty = true, error = null),
        )
        assertEquals(
            McmState.Content(Unit),
            shopAddressPickerStateOf(loading = true, itemsEmpty = false, error = "旧错误"),
        )
    }

    @Test
    fun shopFavoritesAndDeliveryStates_mapStates() {
        // ── 商品收藏 ──
        assertEquals(
            McmState.Loading,
            shopFavoritesStateOf(
                loggedIn = false, sessionReady = false, loading = false, itemsEmpty = true, error = null,
            ),
        )
        assertEquals(
            McmState.Empty,
            shopFavoritesStateOf(
                loggedIn = false, sessionReady = true, loading = false, itemsEmpty = true, error = null,
            ),
        )
        assertEquals(
            McmState.Loading,
            shopFavoritesStateOf(
                loggedIn = true, sessionReady = true, loading = true, itemsEmpty = true, error = null,
            ),
        )
        assertEquals(
            McmState.Error("网络异常"),
            shopFavoritesStateOf(
                loggedIn = true, sessionReady = true, loading = false, itemsEmpty = true, error = "网络异常",
            ),
        )
        assertEquals(
            McmState.Empty,
            shopFavoritesStateOf(
                loggedIn = true, sessionReady = true, loading = false, itemsEmpty = true, error = null,
            ),
        )
        assertEquals(
            McmState.Content(Unit),
            shopFavoritesStateOf(
                loggedIn = true, sessionReady = true, loading = false, itemsEmpty = false, error = "旧错误",
            ),
        )

        // ── 发货信息 ──
        val detail = mockDetail()
        val content = shopDeliveryStateOf(loading = false, detail = detail, error = null)
        assertTrue(content is McmState.Content)
        assertEquals(detail, (content as McmState.Content).data)
        assertTrue(shopDeliveryStateOf(loading = true, detail = detail, error = "旧错误") is McmState.Content)
        assertEquals(
            McmState.Loading,
            shopDeliveryStateOf(loading = true, detail = null, error = null),
        )
        assertEquals(
            McmState.Error("加载发货信息失败"),
            shopDeliveryStateOf(loading = false, detail = null, error = "加载发货信息失败"),
        )
        assertEquals(
            McmState.Empty,
            shopDeliveryStateOf(loading = false, detail = null, error = null),
        )
    }
}
