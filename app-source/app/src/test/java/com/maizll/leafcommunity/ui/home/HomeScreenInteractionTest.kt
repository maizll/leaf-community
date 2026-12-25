package com.maizll.leafcommunity.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
 * 首页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 主频道 Tab 改用共享 McmAnimatedTabs：选中语义、点选切换回调；选中下方分类条时主 Tab 无选中；
 * - 分类条「视频」入口（McmPressable）点击回调；
 * - 首页内容区四态映射 homeStateOf：loading / error / empty / content。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class HomeScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val channels = listOf(
        HomeChannel("all", "推荐", ""),
        HomeChannel("follow", "关注", "follow"),
        HomeChannel("hot", "热榜", "", sort = "views"),
    )

    @Test
    fun homePrimaryTabs_switchViaSharedAnimatedTabs_andVideoChipClickable() {
        var selected by mutableStateOf<Int?>(0)
        val picked = mutableListOf<Int>()
        var videos = 0
        composeRule.setContent {
            McmTheme {
                HomePrimaryHeader(
                    channels = channels,
                    selected = selected,
                    onSelect = { selected = it; picked += it },
                    onSearch = {},
                    categories = emptyList(),
                    selectedChannel = selected ?: 0,
                    onSelectCategory = {},
                    onVideo = { videos++ },
                    onAllCategories = {},
                )
            }
        }

        composeRule.onNode(hasText("推荐") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("关注") and isSelectable()).assertIsNotSelected()

        composeRule.onNode(hasText("热榜") and isSelectable()).performClick()
        composeRule.waitForIdle()
        assertEquals("点「热榜」应回调 onSelect(2)", listOf(2), picked)
        composeRule.onNode(hasText("热榜") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("推荐") and isSelectable()).assertIsNotSelected()

        // 选中下方分类条时主 Tab 无选中（selected = null → selectedIndex = -1）
        composeRule.runOnUiThread { selected = null }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("热榜") and isSelectable()).assertIsNotSelected()
        composeRule.onNode(hasText("推荐") and isSelectable()).assertIsNotSelected()

        // 分类条「视频」入口（McmPressable）仍可点
        composeRule.onNodeWithText("视频").performClick()
        composeRule.waitForIdle()
        assertEquals("点「视频」分类入口应回调 onVideo", 1, videos)
    }

    @Test
    fun homeStateOf_mapsLoadingErrorEmptyContent() {
        assertTrue("无配置快照 → Loading", homeStateOf(false, false, false, false, null) is McmState.Loading)
        assertTrue("配置未 fresh → Loading", homeStateOf(true, false, false, false, null) is McmState.Loading)
        assertTrue("首屏加载（空 + loading）→ Loading", homeStateOf(true, true, true, true, null) is McmState.Loading)

        val error = homeStateOf(true, true, true, false, "网络异常")
        assertTrue("空列表 + 错误 → Error", error is McmState.Error && error.message == "网络异常")
        assertTrue("空列表无错 → Empty", homeStateOf(true, true, true, false, null) is McmState.Empty)
        assertTrue("有内容 → Content", homeStateOf(true, true, false, false, null) is McmState.Content)

        // 已有内容时，底部加载更多/刷新失败不切走内容态（错误显示在 ListFooter）
        assertTrue("有内容 + error → 仍 Content", homeStateOf(true, true, false, false, "x") is McmState.Content)
        assertTrue("有内容 + loading → 仍 Content", homeStateOf(true, true, false, true, null) is McmState.Content)
    }

    @Test
    fun homePrimaryHeader_forumEntry_clickable_andHiddenWhenBottomTabHasForum() {
        var showForum by mutableStateOf(true)
        var opened = 0
        composeRule.setContent {
            McmTheme {
                HomePrimaryHeader(
                    channels = channels,
                    selected = 0,
                    onSelect = {},
                    onSearch = {},
                    categories = emptyList(),
                    selectedChannel = 0,
                    onSelectCategory = {},
                    onVideo = {},
                    onAllCategories = {},
                    showForumEntry = showForum,
                    onForum = { opened++ },
                )
            }
        }

        // 默认配置（底栏无论坛）：首页顶栏左侧有「论坛」入口，点击回调 onForum
        composeRule.onNodeWithContentDescription("论坛").assertExists().performClick()
        composeRule.waitForIdle()
        assertEquals("点「论坛」入口应回调 onForum", 1, opened)

        // 底栏已启用论坛时：隐藏首页入口，避免重复
        composeRule.runOnUiThread { showForum = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("论坛").assertDoesNotExist()
    }

    @Test
    fun homeEmptyCopy_followChannel_dependsOnLoginState() {
        val guest = homeEmptyCopy("follow", loggedIn = false, defaultTitle = "这里还没有笔记")
        assertEquals("未登录关注频道 → 登录引导文案", "登录后查看关注内容", guest.title)
        assertTrue("未登录关注频道 → 显示登录入口", guest.loginAction)
        assertTrue("未登录提示统一用「更新」口径", guest.hint.contains("更新") && !guest.hint.contains("笔记"))

        val member = homeEmptyCopy("follow", loggedIn = true, defaultTitle = "这里还没有笔记")
        assertEquals("已登录关注频道 → 中性空态", "还没有关注动态", member.title)
        assertTrue("已登录空态文案不含「登录」", !member.title.contains("登录") && !member.hint.contains("登录"))
        assertTrue("已登录空态不显示登录按钮", !member.loginAction)
        assertTrue("已登录空态给「去发现」入口", member.discoverAction)
        assertTrue("已登录提示统一用「更新」口径", member.hint.contains("更新") && !member.hint.contains("笔记"))

        val normal = homeEmptyCopy("all", loggedIn = true, defaultTitle = "这里还没有笔记")
        assertEquals("其它频道仍用配置的空态文案", "这里还没有笔记", normal.title)
        assertTrue("其它频道不显示登录按钮", !normal.loginAction)
        assertTrue("其它频道不显示去发现按钮", !normal.discoverAction)
    }

    @Test
    fun homeFeaturedSplit_takesFirstItem_andRemovesItFromFeed() {
        val items = listOf(post(1L), post(2L), post(3L))
        val (featured, feed) = homeFeaturedSplit(items)
        assertEquals("今日精选取首条", 1L, featured?.id)
        assertEquals("瀑布剔除该条，不重复展示", listOf(2L, 3L), feed.map { it.id })

        val (none, empty) = homeFeaturedSplit(emptyList())
        assertEquals("空列表不显示精选卡", null, none)
        assertTrue("空列表瀑布为空", empty.isEmpty())
    }

    private fun post(id: Long) = com.maizll.leafcommunity.data.PostItem(
        id = id,
        type = "post",
        title = "标题$id",
        url = "",
        desc = "",
        thumb = "",
        cover = "",
        avatar = "",
        user = "作者",
        cat = "",
        time = "",
        views = 0,
        likes = 0,
        comments = 0,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
    )
}
