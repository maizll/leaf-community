package com.maizll.leafcommunity.ui.shop

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.AppShopNavItem
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 商城首页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 商城列表四态映射 shopListStateOf：loading / error / empty / content（含旧 then 分支顺序）；
 * - 排序筛选条改用共享 McmAnimatedTabs：选中语义 + 点击回调 onSort。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ShopScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun shopFilterCount_andPriceRanges_coverBackendParams() {
        // 分类 / 价格区间 / 只看有货，各算 1 项
        assertEquals(0, shopFilterCount("", "", "", false))
        assertEquals(1, shopFilterCount("12", "", "", false))
        assertEquals(1, shopFilterCount("", "50", "", false))
        assertEquals(1, shopFilterCount("", "", "200", false))
        assertEquals(1, shopFilterCount("", "", "", true))
        assertEquals(3, shopFilterCount("12", "50", "100", true))
        // 价格区间映射到 min_price / max_price（元；空串=不限）
        assertEquals(Triple("不限", "", ""), SHOP_PRICE_RANGES[0])
        assertEquals(Triple("¥0–50", "0", "50"), SHOP_PRICE_RANGES[1])
        assertEquals(Triple("¥50–100", "50", "100"), SHOP_PRICE_RANGES[2])
        assertEquals(Triple("¥100–200", "100", "200"), SHOP_PRICE_RANGES[3])
        assertEquals(Triple("¥200 以上", "200", ""), SHOP_PRICE_RANGES[4])
    }

    @Test
    fun shopListStateOf_mapsFourStates() {
        // 有商品 → Content（即使残留 loading/错误）
        assertEquals(
            McmState.Content(Unit),
            shopListStateOf(loading = false, loaded = true, hasItems = true, error = null),
        )
        assertEquals(
            McmState.Content(Unit),
            shopListStateOf(loading = true, loaded = false, hasItems = true, error = "旧错误"),
        )
        // 无商品 + 加载中 → Loading
        assertEquals(
            McmState.Loading,
            shopListStateOf(loading = true, loaded = false, hasItems = false, error = null),
        )
        // 无商品 + 出错 → Error
        assertEquals(
            McmState.Error("网络异常"),
            shopListStateOf(loading = false, loaded = true, hasItems = false, error = "网络异常"),
        )
        // 无商品 + 首次请求未完成（loaded=false）→ Loading
        assertEquals(
            McmState.Loading,
            shopListStateOf(loading = false, loaded = false, hasItems = false, error = null),
        )
        // 无商品 + 已请求完成且无错 → Empty
        assertEquals(
            McmState.Empty,
            shopListStateOf(loading = false, loaded = true, hasItems = false, error = null),
        )
    }

    @Test
    fun shopSortBar_usesMcmAnimatedTabs_selectsAndCallsBack() {
        var picked: String? = null
        var sort by mutableStateOf("")
        composeRule.setContent {
            McmTheme {
                ShopSortBar(
                    sorts = listOf("" to "综合", "date" to "最新", "views" to "最热"),
                    sort = sort,
                    onSort = { picked = it },
                )
            }
        }
        composeRule.onNodeWithText("综合").assertIsSelected()
        composeRule.onNodeWithText("最新").performClick()
        assertEquals("点击排序项应回调 onSort(key)", "date", picked)

        // 当前 sort 由金刚区触发、不在排序栏里时，不应把第一项误高亮为选中（保持旧排序栏行为）
        composeRule.runOnUiThread { sort = "sales_volume" }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("综合").assertIsNotSelected()
        composeRule.onNodeWithText("最新").assertIsNotSelected()
    }

    /**
     * 排序栏「剔除被金刚区覆盖的项」的判定口径：
     * 只有金刚区确实渲染（nav 模块开启 且 shopNav 非空）时才去重；
     * 金刚区关掉时必须保留这些项，否则「综合/最新/销量」在界面上完全没有入口。
     */
    @Test
    fun shopSortsOf_navOn_removesCoveredSorts() {
        val nav = listOf(
            AppShopNavItem(icon = "fire", name = "热卖榜", action = "filter_hot"),
            AppShopNavItem(icon = "star", name = "新品", action = "filter_new"),
            AppShopNavItem(icon = "shop", name = "全部商品", action = "filter_all"),
        )
        val all = listOf("", "date", "views", "sales_volume", "favorite_count", "score")
        // 金刚区渲染 → 剔除 综合/最新/销量，只剩 最热/收藏/评分
        assertEquals(
            listOf("views" to "最热", "favorite_count" to "收藏", "score" to "评分"),
            shopSortsOf(all, nav, navModuleOn = true),
        )
    }

    @Test
    fun shopSortsOf_navOff_keepsCoveredSorts() {
        val nav = listOf(
            AppShopNavItem(icon = "fire", name = "热卖榜", action = "filter_hot"),
            AppShopNavItem(icon = "star", name = "新品", action = "filter_new"),
            AppShopNavItem(icon = "shop", name = "全部商品", action = "filter_all"),
        )
        val all = listOf("", "date", "views", "sales_volume", "favorite_count", "score")
        // 金刚区关掉 → 不去重，六项全保留（综合/最新/销量 不能失去入口）
        assertEquals(
            listOf(
                "" to "综合", "date" to "最新", "views" to "最热",
                "sales_volume" to "销量", "favorite_count" to "收藏", "score" to "评分",
            ),
            shopSortsOf(all, nav, navModuleOn = false),
        )
        // nav 模块开启但一条条目都没有 → 金刚区同样不渲染 → 同样不去重
        assertEquals(6, shopSortsOf(all, emptyList(), navModuleOn = true).size)
        // nav 开着但只有非筛选类条目（我的订单/我的收藏）→ 没覆盖任何排序 → 六项全保留
        val noFilter = listOf(
            AppShopNavItem(icon = "inbox", name = "我的订单", action = "go_orders"),
            AppShopNavItem(icon = "heart", name = "我的收藏", action = "go_fav"),
        )
        assertEquals(6, shopSortsOf(all, noFilter, navModuleOn = true).size)
    }
}
