package com.maizll.leafcommunity.ui.forum

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.api.forum.ForumTab
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 论坛首页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 帖子列表四态映射 forumPostListStateOf：加载中 / 样式配置未最新 / 错误 / 刷新 / 空 / 内容；
 * - 版块网格四态映射 forumPlateListStateOf；
 * - 栏目条改用共享 McmAnimatedTabs：选中语义、点击回调 index、切换选中。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ForumScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun forumPostListStateOf_mapsStates() {
        // 首屏加载中（无错误）→ Loading
        assertEquals(
            McmState.Loading,
            forumPostListStateOf(
                loading = true, refreshing = false, itemsEmpty = true, error = null, cfgOutdated = false,
            ),
        )
        // 有帖子但论坛样式配置还没拉到最新 → Loading（先骨架，不按旧样式画错）
        assertEquals(
            McmState.Loading,
            forumPostListStateOf(
                loading = false, refreshing = false, itemsEmpty = false, error = null, cfgOutdated = true,
            ),
        )
        // 无帖子 + 出错 → Error（即使 loading 仍为 true 也先报错）
        assertEquals(
            McmState.Error("网络异常"),
            forumPostListStateOf(
                loading = false, refreshing = false, itemsEmpty = true, error = "网络异常", cfgOutdated = false,
            ),
        )
        assertEquals(
            McmState.Error("网络异常"),
            forumPostListStateOf(
                loading = true, refreshing = false, itemsEmpty = true, error = "网络异常", cfgOutdated = false,
            ),
        )
        // 无帖子 + 下拉刷新中 → Loading
        assertEquals(
            McmState.Loading,
            forumPostListStateOf(
                loading = false, refreshing = true, itemsEmpty = true, error = null, cfgOutdated = false,
            ),
        )
        // 无帖子 + 已请求完成且无错 → Empty
        assertEquals(
            McmState.Empty,
            forumPostListStateOf(
                loading = false, refreshing = false, itemsEmpty = true, error = null, cfgOutdated = false,
            ),
        )
        // 有帖子 → Content；刷新失败但有旧内容仍展示列表
        assertEquals(
            McmState.Content(Unit),
            forumPostListStateOf(
                loading = false, refreshing = false, itemsEmpty = false, error = null, cfgOutdated = false,
            ),
        )
        assertEquals(
            McmState.Content(Unit),
            forumPostListStateOf(
                loading = false, refreshing = true, itemsEmpty = false, error = "刷新失败", cfgOutdated = false,
            ),
        )
    }

    @Test
    fun circleGridSpec_matchesH5ThreadGridRules() {
        // 1–3 张横排；4–8 只露前 3 张第 3 张标「N张」；9 张 3×3 标「9张」；≥10 张标「+N」
        assertEquals(CircleGridSpec(1, 1, null, null), circleGridSpec(1))
        assertEquals(CircleGridSpec(2, 2, null, null), circleGridSpec(2))
        assertEquals(CircleGridSpec(3, 3, null, null), circleGridSpec(3))
        assertEquals(CircleGridSpec(3, 3, "4张", 2), circleGridSpec(4))
        assertEquals(CircleGridSpec(3, 3, "8张", 2), circleGridSpec(8))
        assertEquals(CircleGridSpec(9, 3, "9张", 8), circleGridSpec(9))
        assertEquals(CircleGridSpec(9, 3, "+3", 8), circleGridSpec(12))
        // 角标点击定位：4–8 → 第 4 张（下标 3）；≥10 → 第 10 张（下标 9）；9 张 → 最后一张
        assertEquals(3, circleGridBadgeTarget(4))
        assertEquals(9, circleGridBadgeTarget(12))
        assertEquals(8, circleGridBadgeTarget(9))
    }

    @Test
    fun forumCircleCard_interactions_clickLikeLongPressDoubleTap() {
        var clicks = 0
        var likes = 0
        var longs = 0
        var doubles = 0
        val item = PostItem(
            id = 501L,
            type = "post",
            title = "九宫格帖子",
            url = "https://mock.local/p/501",
            desc = "楼主摘要",
            thumb = "",
            cover = "",
            avatar = "",
            user = "阿泽",
            cat = "",
            time = "2小时前",
            views = 12,
            likes = 3,
            comments = 1,
            pay = 0,
            price = "",
            vip = 0,
            topic = "",
            plateName = "",
        )
        composeRule.setContent {
            McmTheme {
                ForumCircleCard(
                    item = item,
                    liked = false,
                    likeCount = 3,
                    onClick = { clicks++ },
                    onLike = { likes++ },
                    onDoubleTapLike = { doubles++; true },
                    onLongPress = { longs++ },
                )
            }
        }

        // 底部 ♡ 可点（48 热区）
        composeRule.onNodeWithContentDescription("点赞").performClick()
        composeRule.waitForIdle()
        assertEquals("点赞按钮应回调 onLike", 1, likes)

        // 单击卡片进详情
        composeRule.onNodeWithText("九宫格帖子").performTouchInput { click() }
        // McmDoubleTapBox 带双击检测：单击的 onTap 要等双击超时（~300ms）后才回调
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        assertEquals("单击卡片应回调 onClick", 1, clicks)

        // 长按 480ms 出操作菜单
        composeRule.onNodeWithText("九宫格帖子").performTouchInput { longClick(durationMillis = 600) }
        composeRule.waitForIdle()
        assertEquals("长按卡片应回调 onLongPress", 1, longs)

        // 双击卡片点赞
        composeRule.onNodeWithText("九宫格帖子").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        assertEquals("双击卡片应回调 onDoubleTapLike", 1, doubles)
    }

    @Test
    fun forumPlateListStateOf_mapsStates() {
        // 有分组 → Content（即使残留 loading/错误）
        assertEquals(
            McmState.Content(Unit),
            forumPlateListStateOf(loading = true, refreshing = false, hasGroups = true, error = "旧错误"),
        )
        // 无分组 + 加载中且无错误 → Loading
        assertEquals(
            McmState.Loading,
            forumPlateListStateOf(loading = true, refreshing = false, hasGroups = false, error = null),
        )
        // 无分组 + 出错 → Error（优先于 loading/refresh）
        assertEquals(
            McmState.Error("网络异常"),
            forumPlateListStateOf(loading = true, refreshing = false, hasGroups = false, error = "网络异常"),
        )
        // 无分组 + 刷新中 → Loading
        assertEquals(
            McmState.Loading,
            forumPlateListStateOf(loading = false, refreshing = true, hasGroups = false, error = null),
        )
        // 无分组 + 其余 → Empty（文案由 empty 槽按 enabled 区分）
        assertEquals(
            McmState.Empty,
            forumPlateListStateOf(loading = false, refreshing = false, hasGroups = false, error = null),
        )
    }

    @Test
    fun forumTabBar_withNineTabs_isScrollable_andAutoScrollsToSelected() {
        // 线上论坛 9 个栏目：≥5 个时走横滑（M3 PrimaryScrollableTabRow），Tab 按内容宽度、不省略
        val titles = listOf("关注", "综合", "版块", "热门", "精华", "问答", "投票", "最新回复", "最高评分")
        val tabs = titles.mapIndexed { i, t ->
            ForumTab(key = "tab_$i", title = t, type = if (i == 2) "plate" else "post")
        }
        var selectedIndex by mutableIntStateOf(0)
        var picked = -1
        composeRule.setContent {
            McmTheme {
                ForumTabBar(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    onSelect = { picked = it },
                )
            }
        }
        // 首屏：前几个栏目完整显示，选中的是「关注」
        composeRule.onNodeWithText("关注").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("综合").assertIsDisplayed()
        composeRule.onNodeWithText("版块").assertIsDisplayed()
        composeRule.onNodeWithText("热门").performClick()
        assertEquals("点击可见栏目应回调对应下标", 3, picked)

        // 选中最后一个栏目：横滑容器自动把该项滚入可视区（说明可横滑且选中项跟随）
        composeRule.runOnUiThread { selectedIndex = 8 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("最高评分").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun forumTabBar_usesMcmAnimatedTabs_selectsAndCallsBack() {
        val tabs = listOf(
            ForumTab(key = "synthesis", title = "综合", type = "synthesis"),
            ForumTab(key = "plate", title = "版块", type = "plate"),
        )
        var selectedIndex by mutableIntStateOf(0)
        var picked = -1
        composeRule.setContent {
            McmTheme {
                ForumTabBar(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    onSelect = { picked = it },
                )
            }
        }
        composeRule.onNodeWithText("综合").assertIsSelected()
        composeRule.onNodeWithText("版块").performClick()
        assertEquals("点击栏目应回调对应下标", 1, picked)

        composeRule.runOnUiThread { selectedIndex = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("版块").assertIsSelected()
        composeRule.onNodeWithText("综合").assertIsNotSelected()
    }
}
