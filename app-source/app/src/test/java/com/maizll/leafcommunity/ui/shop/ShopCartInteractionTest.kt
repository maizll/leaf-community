package com.maizll.leafcommunity.ui.shop

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.shop.OrderPreview
import com.maizll.leafcommunity.ui.common.McmState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 购物车与结算页接入共享交互组件后的状态映射测试（JVM，纯函数）。
 *
 * 覆盖：
 * - 购物车四态映射 shopCartStateOf：loading / error / empty / content 及旧分支顺序；
 * - 结算预览四态映射 shopCheckoutStateOf：loading / error / content 及 loading 优先。
 */
@RunWith(AndroidJUnit4::class)
class ShopCartInteractionTest {

    private fun mockPreview() = OrderPreview(
        userRequired = emptyList(),
        userEmail = "",
        payPrice = 19.8,
        payPoints = 0,
        payModo = "money",
        totalPrice = 19.8,
        discount = 0.0,
        needAddress = false,
        needEmail = false,
        emailFill = "off",
        methods = emptyList(),
        canPay = true,
    )

    @Test
    fun shopCartStateOf_mapsFourStates() {
        // 无购物车 + 加载中 → Loading
        assertEquals(
            McmState.Loading,
            shopCartStateOf(
                hasCart = false, loading = true, loaded = true, itemsEmpty = true, error = null,
            ),
        )
        // 无购物车 + 首拉未完成（!loaded）→ Loading
        assertEquals(
            McmState.Loading,
            shopCartStateOf(
                hasCart = false, loading = false, loaded = false, itemsEmpty = true, error = null,
            ),
        )
        // 无购物车 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopCartStateOf(
                hasCart = false, loading = false, loaded = true, itemsEmpty = true, error = "网络异常",
            ),
        )
        // 无购物车 + 无错已加载 → Empty（文案由 empty 槽给「购物车为空」）
        assertEquals(
            McmState.Empty,
            shopCartStateOf(
                hasCart = false, loading = false, loaded = true, itemsEmpty = true, error = null,
            ),
        )
        // 有购物车但无商品 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopCartStateOf(
                hasCart = true, loading = false, loaded = true, itemsEmpty = true, error = "网络异常",
            ),
        )
        // 有购物车但无商品 → Empty（文案「购物车还是空的」）
        assertEquals(
            McmState.Empty,
            shopCartStateOf(
                hasCart = true, loading = false, loaded = true, itemsEmpty = true, error = null,
            ),
        )
        // 有购物车且有商品 → Content（即使残留错误也展示列表，由顶部错误条提示）
        assertEquals(
            McmState.Content(Unit),
            shopCartStateOf(
                hasCart = true, loading = false, loaded = true, itemsEmpty = false, error = "旧错误",
            ),
        )
    }

    @Test
    fun shopCheckoutStateOf_mapsStates() {
        val preview = mockPreview()
        // 加载中 → Loading（旧分支中 loading 先于错误与预览）
        assertEquals(
            McmState.Loading,
            shopCheckoutStateOf(loading = true, preview = preview, error = "旧错误"),
        )
        // 不在加载 + 出错且无预览 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopCheckoutStateOf(loading = false, preview = null, error = "网络异常"),
        )
        // 有预览 → Content(preview)
        val content = shopCheckoutStateOf(loading = false, preview = preview, error = null)
        assertTrue(content is McmState.Content)
        assertEquals(preview, (content as McmState.Content).data)
        // 有预览时残留错误不影响展示预览
        assertTrue(
            shopCheckoutStateOf(loading = false, preview = preview, error = "旧错误") is McmState.Content,
        )
        // 非加载、无错、无预览 → 维持 Loading（等待预览）
        assertEquals(
            McmState.Loading,
            shopCheckoutStateOf(loading = false, preview = null, error = null),
        )
    }
}
