package com.maizll.leafcommunity.ui.video

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmNavigator
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 视频频道页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 排序 Tab 用共享 McmAnimatedTabs：「最新 / 最热」完整显示且切换会回调 onSelectSort、选中语义跟随
 * - 四态交给共享 McmStateView：loading（骨架）→ error（可重试）→ empty → content（卡片）切换
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class VideoChannelInteractionTest {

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

    private fun videoPost(id: Long, title: String): PostItem = PostItem(
        id = id,
        type = "video",
        title = title,
        url = "",
        desc = "",
        thumb = "",
        cover = "",
        avatar = "",
        user = "作者",
        cat = "",
        time = "2小时前",
        views = 10,
        likes = 5,
        comments = 0,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
        video = "https://mock.local/video/$id",
    )

    @Composable
    private fun Host(
        state: VideoUiState,
        onSelectSort: (String) -> Unit = {},
        onRetry: () -> Unit = {},
        hotItems: List<PostItem> = emptyList(),
    ) {
        val navigator = remember { McmNavigator() }
        CompositionLocalProvider(LocalMcmNavigator provides navigator) {
            McmTheme {
                VideoChannelContent(
                    state = state,
                    likes = emptyMap(),
                    onSelectCat = {},
                    onSelectSort = onSelectSort,
                    onRetry = onRetry,
                    onLoadMore = {},
                    onToggleLike = { false },
                    onOpenItem = {},
                    hotItems = hotItems,
                )
            }
        }
    }

    @Test
    fun videoChannel_sortTabs_showFullLabels_andSwitchSort() {
        var state by mutableStateOf(
            VideoUiState(
                items = listOf(videoPost(1L, "测试视频")),
                cats = listOf(1L to "短剧"),
                loading = false,
                sort = "date",
            ),
        )
        val selected = mutableListOf<String>()
        composeRule.setContent {
            Host(
                state = state,
                onSelectSort = {
                    selected += it
                    state = state.copy(sort = it)
                },
            )
        }

        composeRule.onNodeWithText("最新").assertIsSelected()
        composeRule.onNodeWithText("最热").assertExists()
        composeRule.onNodeWithText("最热").performClick()
        composeRule.waitForIdle()

        assertEquals("点「最热」应回调 onSelectSort(\"views\")", listOf("views"), selected)
        composeRule.onNodeWithText("最热").assertIsSelected()
        composeRule.onNodeWithText("最新").assertExists()
    }

    @Test
    fun videoChannel_switches_loading_error_empty_content() {
        composeRule.mainClock.autoAdvance = false
        var state by mutableStateOf(VideoUiState(loading = true))
        var retries = 0
        composeRule.setContent {
            Host(state = state, onRetry = { retries++ })
        }
        composeRule.waitForIdle()
        settleFrames()
        composeRule.onNodeWithContentDescription("正在加载内容").assertExists()

        // error
        composeRule.runOnUiThread { state = VideoUiState(loading = false, error = "加载失败") }
        composeRule.waitForIdle()
        settleFrames()
        composeRule.onNodeWithText("网络开小差了").assertExists()
        composeRule.onNodeWithText("重新加载").performClick()
        composeRule.waitForIdle()
        assertEquals("错误态点「重新加载」应回调 onRetry", 1, retries)

        // empty
        composeRule.runOnUiThread { state = VideoUiState(loading = false) }
        composeRule.waitForIdle()
        settleFrames()
        composeRule.onNodeWithText("这个类型还没有视频").assertExists()

        // content
        composeRule.runOnUiThread {
            state = VideoUiState(loading = false, items = listOf(videoPost(7L, "视频标题A")))
        }
        composeRule.waitForIdle()
        settleFrames()
        composeRule.onNodeWithText("视频标题A").assertExists()
    }

    @Test
    fun videoChannel_rapidStateSwitch_doesNotCrashOrLoseContent() {
        composeRule.mainClock.autoAdvance = false
        var state by mutableStateOf(
            VideoUiState(loading = false, items = listOf(videoPost(1L, "快速切换视频"))),
        )
        composeRule.setContent { Host(state = state) }
        composeRule.waitForIdle()
        settleFrames(4)
        composeRule.onNodeWithText("快速切换视频").assertExists()

        // 排序/分类切换：content → loading，随即（1 帧后）数据到达回到 content（模拟极快响应）
        composeRule.runOnUiThread { state = state.copy(items = emptyList(), loading = true) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            state = VideoUiState(loading = false, items = listOf(videoPost(2L, "快速切换后的视频")))
        }
        composeRule.waitForIdle()
        settleFrames(30)
        composeRule.onNodeWithText("快速切换后的视频").assertExists()
    }

    @Test
    fun videoChannel_hotRow_rendersOnlyWithData() {
        var state by mutableStateOf(
            VideoUiState(loading = false, items = listOf(videoPost(1L, "列表视频A"))),
        )
        var hot by mutableStateOf<List<PostItem>>(emptyList())
        composeRule.setContent { Host(state = state, hotItems = hot) }
        composeRule.waitForIdle()
        // 无热门数据：整块不渲染（标题也不出现）
        composeRule.onAllNodesWithText("热门视频").assertCountEquals(0)

        composeRule.runOnUiThread { hot = listOf(videoPost(9L, "热门视频一"), videoPost(10L, "热门视频二")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("热门视频").assertExists()
        composeRule.onNodeWithText("热门视频一").assertExists()
        composeRule.onNodeWithText("列表视频A").assertExists()
    }

    /** 手动时钟下推进足够帧数让 AnimatedContent 的 220ms 过渡走完。 */
    private fun settleFrames(frames: Int = 24) {
        repeat(frames) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }
}
