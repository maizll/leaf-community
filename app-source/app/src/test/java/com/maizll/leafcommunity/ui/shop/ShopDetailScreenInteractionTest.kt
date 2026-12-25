package com.maizll.leafcommunity.ui.shop

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.shop.ShopDetail
import com.maizll.leafcommunity.data.api.shop.ShopInfo
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 商品详情页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 详情页四态映射 shopDetailStateOf：loading / error / empty（无资料或非商品）/ content；
 * - 规格 chips（ShopWidgets.SelectChip）与数量步进器（QtyStepper）改走共享 McmPressable 后可点且回调正确。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ShopDetailScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun mockShop() = ShopInfo(
        gallery = emptyList(),
        price = 9.9,
        originPrice = 0.0,
        unit = "money",
        sales = 3,
        stock = 5,
        specs = emptyList(),
        stockMap = emptyMap(),
        userRequired = emptyList(),
        stockType = "all",
        stockAll = 5,
    )

    private fun mockDetail(shop: ShopInfo?) = ShopDetail(
        id = 1L,
        title = "测试商品",
        cover = "",
        content = "",
        url = "",
        user = "麦麦同学",
        avatar = "",
        time = "",
        views = 0,
        likes = 0,
        comments = 0,
        shop = shop,
    )

    @Test
    fun shopDetailStateOf_mapsStates() {
        // 无资料 + 加载中 → Loading
        assertEquals(
            McmState.Loading,
            shopDetailStateOf(loading = true, detail = null, error = null),
        )
        // 无资料 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopDetailStateOf(loading = false, detail = null, error = "网络异常"),
        )
        // 无资料 + 加载中且出错 → 维持旧分支顺序：Loading 优先
        assertEquals(
            McmState.Loading,
            shopDetailStateOf(loading = true, detail = null, error = "网络异常"),
        )
        // 无资料 + 无错 + 未加载 → Empty
        assertEquals(
            McmState.Empty,
            shopDetailStateOf(loading = false, detail = null, error = null),
        )
        // 有资料但非商品（shop == null）→ Empty
        assertEquals(
            McmState.Empty,
            shopDetailStateOf(loading = false, detail = mockDetail(null), error = null),
        )
        // 有商品资料 → Content(detail)
        val detail = mockDetail(mockShop())
        val content = shopDetailStateOf(loading = false, detail = detail, error = null)
        assertTrue(content is McmState.Content)
        assertEquals(detail, (content as McmState.Content).data)
        // 有资料时即使残留错误也展示详情
        assertTrue(
            shopDetailStateOf(loading = false, detail = detail, error = "旧错误") is McmState.Content,
        )
    }

    @Test
    fun selectChipAndQtyStepper_clickViaSharedPressable() {
        var picked = 0
        var qty by mutableIntStateOf(2)
        composeRule.setContent {
            McmTheme {
                Row {
                    SelectChip(
                        label = "红色",
                        selected = picked == 1,
                        onClick = { picked = 1 },
                    )
                    QtyStepper(
                        qty = qty,
                        max = 5,
                        onChange = { qty = it },
                    )
                }
            }
        }
        composeRule.onNodeWithText("红色").performClick()
        assertEquals("点击规格 chip 应触发回调", 1, picked)

        composeRule.onNodeWithText("＋").performClick()
        assertEquals("点 + 数量应 +1", 3, qty)
        composeRule.onNodeWithText("－").performClick()
        assertEquals("点 - 数量应 -1", 2, qty)
    }
}
