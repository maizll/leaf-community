package com.maizll.leafcommunity.ui.profile

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.data.User
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.rememberMcmToastState
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 「我的」页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 内容 Tab 用共享 McmAnimatedTabs：选中语义、点选切 Tab；
 * - 内容区四态交给共享 McmStateView：有内容（McmNoteCard）→ 切换 Tab 进入 loading（McmSkeleton 骨架）；
 * - 空态文案照旧（如「还没有发布作品」）；
 * - 功能入口网格用共享 McmPressable：点击回调与 Button 语义不变。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ProfileScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }

    private fun mockUser(): User = User(
        logged = true,
        id = 10086L,
        login = "maizll_leaf",
        name = "麦麦同学",
        avatar = "",
        lv = 6,
        likes = 12800,
        follow = 128,
        fans = 3560,
        bg = "",
        works = 12,
        isSelf = true,
        raw = JSONObject(),
    )

    private fun mockPost(id: Long, title: String): PostItem = PostItem(
        id = id,
        type = "post",
        title = title,
        url = "",
        desc = "",
        thumb = "",
        cover = "",
        avatar = "",
        user = "麦麦同学",
        cat = "生活",
        time = "2小时前",
        views = 10,
        likes = 3,
        comments = 0,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
        images = emptyList(),
        imgCount = 0,
        video = "",
    )

    @Composable
    private fun Host(
        posts: List<PostItem>,
        onEntry: (String) -> Unit = {},
        onOpenPost: (Long) -> Unit = {},
    ) {
        val navigator = remember { McmNavigator() }
        val toast = rememberMcmToastState()
        CompositionLocalProvider(
            LocalMcmNavigator provides navigator,
            LocalMcmToast provides toast,
        ) {
            McmTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(McmColors.bg),
                ) {
                    ProfileXhsScreen(
                        user = mockUser(),
                        errorText = null,
                        refreshing = false,
                        onRefresh = {},
                        onRetryRefresh = {},
                        onLogin = {},
                        onEntry = onEntry,
                        onShare = {},
                        onOpenPost = onOpenPost,
                        previewPosts = posts,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    @Test
    fun profileTabs_switchViaSharedAnimatedTabs_andPostsEnterLoading() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Host(posts = listOf(mockPost(101L, "周末去山里走了走"), mockPost(102L, "最近在读的三本书")))
        }
        composeRule.waitForIdle()
        settle()

        composeRule.onNode(hasText("作品") and isSelectable()).assertIsSelected()
        composeRule.onNodeWithText("周末去山里走了走").assertExists()

        composeRule.onNode(hasText("收藏") and isSelectable()).performClick()
        composeRule.waitForIdle()
        settle()

        composeRule.onNode(hasText("收藏") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("作品") and isSelectable()).assertIsNotSelected()
        // 预览数据模式下切 Tab 会置 loading（原逻辑保留）：共享 McmStateView 渲染骨架
        composeRule.onNodeWithContentDescription("正在加载内容").assertExists()
    }

    @Test
    fun profileEmptyState_showsEmptyMessage_andToolsGridClickWorks() {
        composeRule.mainClock.autoAdvance = false
        val entries = mutableListOf<String>()
        composeRule.setContent {
            Host(posts = emptyList(), onEntry = { entries += it })
        }
        composeRule.waitForIdle()
        settle()

        composeRule.onNodeWithText("还没有发布作品").assertExists()

        composeRule.onNodeWithText("设置").performClick()
        composeRule.waitForIdle()
        assertEquals("点功能入口应回调 onEntry(\"settings\")", listOf("settings"), entries)
    }

    /** 手动时钟下推进足够帧数让 AnimatedContent 的 220ms 过渡走完。 */
    private fun settle(frames: Int = 24) {
        repeat(frames) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }
}
