package com.maizll.leafcommunity.ui.search

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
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
 * 搜索页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 结果筛选 Tab 用共享 McmAnimatedTabs：选中语义、点选切筛选回调（全部/文章/视频/商品）；
 * - 结果区四态映射 searchResultStateOf：loading / error / empty / content。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class SearchScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun searchFilterTabs_switchViaSharedAnimatedTabs() {
        var selected by mutableStateOf("all")
        val picked = mutableListOf<String>()
        composeRule.setContent {
            McmTheme {
                SearchFilterBar(
                    filters = SEARCH_FILTERS,
                    selectedKey = selected,
                    onSelect = { selected = it; picked += it },
                )
            }
        }

        composeRule.onNode(hasText("全部") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("视频") and isSelectable()).assertIsNotSelected()

        composeRule.onNode(hasText("视频") and isSelectable()).performClick()
        composeRule.waitForIdle()

        assertEquals("点「视频」应回调 onSelect(\"video\")", listOf("video"), picked)
        composeRule.onNode(hasText("视频") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("全部") and isSelectable()).assertIsNotSelected()
    }

    @Test
    fun searchResultStateOf_mapsLoadingErrorEmptyContent() {
        assertTrue("空 + loading → Loading", searchResultStateOf(itemsEmpty = true, loading = true, error = null) is McmState.Loading)
        val error = searchResultStateOf(itemsEmpty = true, loading = false, error = "网络异常")
        assertTrue("空 + error → Error", error is McmState.Error && error.message == "网络异常")
        assertTrue("空无错 → Empty", searchResultStateOf(itemsEmpty = true, loading = false, error = null) is McmState.Empty)
        assertTrue("有内容 → Content", searchResultStateOf(itemsEmpty = false, loading = false, error = null) is McmState.Content)
        assertTrue(
            "有内容 + 底部加载更多失败 → 仍 Content",
            searchResultStateOf(itemsEmpty = false, loading = false, error = "失败") is McmState.Content,
        )
    }
}
