package com.maizll.leafcommunity.ui.shop

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.shop.ShopOrderDetail
import com.maizll.leafcommunity.data.api.shop.ShopPayInfo
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 订单与支付页接入共享交互组件后的状态映射测试（JVM，纯函数）。
 *
 * 覆盖：
 * - 订单列表四态映射 shopOrderListStateOf 与订单详情四态映射 shopOrderDetailStateOf；
 * - 原生支付页四态映射 shopNativePayStateOf。
 */
@RunWith(AndroidJUnit4::class)
class ShopOrderPayInteractionTest {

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

    private fun mockPayInfo() = ShopPayInfo(
        orderId = 1L,
        orderNum = "202612230001",
        paymentId = 1L,
        price = "9.90",
        status = "0",
        canPay = true,
        method = "balance",
        overTime = "",
        methods = emptyList(),
    )

    @Test
    fun shopOrderStates_mapFourStates() {
        // ── 订单列表 ──
        // 无订单 + 加载中 → Loading（loading 优先于错误）
        assertEquals(
            McmState.Loading,
            shopOrderListStateOf(
                loading = true, loaded = false, itemsEmpty = true, visibleEmpty = true, error = "旧错误",
            ),
        )
        // 无订单 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopOrderListStateOf(
                loading = false, loaded = true, itemsEmpty = true, visibleEmpty = true, error = "网络异常",
            ),
        )
        // 无订单 + 尚未完成首拉 → Loading
        assertEquals(
            McmState.Loading,
            shopOrderListStateOf(
                loading = false, loaded = false, itemsEmpty = true, visibleEmpty = true, error = null,
            ),
        )
        // 无订单 → Empty（「还没有订单」）
        assertEquals(
            McmState.Empty,
            shopOrderListStateOf(
                loading = false, loaded = true, itemsEmpty = true, visibleEmpty = true, error = null,
            ),
        )
        // 有订单但筛选无匹配 → Empty（「没有该状态的订单」）
        assertEquals(
            McmState.Empty,
            shopOrderListStateOf(
                loading = false, loaded = true, itemsEmpty = false, visibleEmpty = true, error = null,
            ),
        )
        // 有匹配订单 → Content
        assertEquals(
            McmState.Content(Unit),
            shopOrderListStateOf(
                loading = false, loaded = true, itemsEmpty = false, visibleEmpty = false, error = "刷新失败",
            ),
        )

        // ── 订单详情 ──
        val detail = mockDetail()
        assertTrue(shopOrderDetailStateOf(loading = false, detail = detail, error = null) is McmState.Content)
        assertTrue(shopOrderDetailStateOf(loading = true, detail = detail, error = "旧错误") is McmState.Content)
        assertEquals(
            McmState.Loading,
            shopOrderDetailStateOf(loading = true, detail = null, error = null),
        )
        assertEquals(
            McmState.Error("网络异常"),
            shopOrderDetailStateOf(loading = false, detail = null, error = "网络异常"),
        )
        assertEquals(
            McmState.Empty,
            shopOrderDetailStateOf(loading = false, detail = null, error = null),
        )
    }

    @Test
    fun shopNativePayStateOf_mapsStates() {
        val info = mockPayInfo()
        // 有支付信息 → Content（即使 loading 标记仍为 true）
        assertTrue(shopNativePayStateOf(loading = true, info = info, error = null) is McmState.Content)
        // 无信息 + 加载中 → Loading
        assertEquals(
            McmState.Loading,
            shopNativePayStateOf(loading = true, info = null, error = null),
        )
        // 无信息 + 出错 → Error
        assertEquals(
            McmState.Error("加载支付信息失败"),
            shopNativePayStateOf(loading = false, info = null, error = "加载支付信息失败"),
        )
        // 无信息 + 无错 → Empty
        assertEquals(
            McmState.Empty,
            shopNativePayStateOf(loading = false, info = null, error = null),
        )
    }
}
