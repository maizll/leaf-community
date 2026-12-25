package com.maizll.leafcommunity.ui.common

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * McmNoteCard 接入共享交互组件（McmDoubleTapBox / McmLikeButton）后的行为测试。
 *
 * 覆盖：
 * - 单击卡片走 McmDoubleTapBox 的 onClick；
 * - 点赞入口是 McmLikeButton：点击只回调 onLike、不触发卡片 onClick；
 * - 双击受理（onLike 返回 true）才播放 burst，未受理（返回 false）不播放；
 * - onLike == null 时点赞行是纯展示：保留「未点赞」语义且没有点击动作。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmNoteCardInteractionTest {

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

    private fun post(): PostItem = PostItem(
        id = 1L,
        type = "video",
        title = "测试卡片标题",
        url = "",
        desc = "",
        thumb = "",
        cover = "",
        avatar = "",
        user = "作者",
        cat = "",
        time = "2小时前",
        views = 10,
        likes = 12,
        comments = 0,
        pay = 0,
        price = "",
        vip = 0,
        topic = "",
        plateName = "",
        video = "https://mock.local/video/1",
    )

    @Test
    fun noteCard_clickAndLikeButton_areIndependent() {
        var cardClicks = 0
        var likeCalls = 0
        composeRule.setContent {
            McmTheme {
                McmNoteCard(
                    item = post(),
                    imageRatio = 1f,
                    onClick = { cardClicks++ },
                    liked = false,
                    likeCount = 12,
                    onLike = { likeCalls++; true },
                    modifier = Modifier.testTag("card"),
                )
            }
        }

        composeRule.onNodeWithText("测试卡片标题").performClick()
        // 有 onLike（双击点赞）时单击要等过双击超时才回调 onTap
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertEquals("点卡片标题应触发 onClick", 1, cardClicks)

        composeRule.onNodeWithContentDescription("点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未点赞"))
            .performClick()
        composeRule.waitForIdle()
        assertEquals("点赞按钮应触发 onLike", 1, likeCalls)
        assertEquals("点赞按钮点击不应触发卡片 onClick", 1, cardClicks)
    }

    @Test
    fun noteCard_doubleTap_playsBurstOnlyWhenAccepted() {
        composeRule.mainClock.autoAdvance = false
        var accept = true
        var likeCalls = 0
        composeRule.setContent {
            McmTheme {
                McmNoteCard(
                    item = post(),
                    imageRatio = 1f,
                    onClick = {},
                    onLike = { likeCalls++; accept },
                    modifier = Modifier.testTag("card"),
                )
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithText("测试卡片标题").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        assertEquals("双击应触发 onLike", 1, likeCalls)
        composeRule.onNodeWithTag("mcm-double-tap-burst", useUnmergedTree = true).assertExists()

        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("mcm-double-tap-burst", useUnmergedTree = true).assertDoesNotExist()

        accept = false
        composeRule.onNodeWithText("测试卡片标题").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        repeat(6) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        assertEquals("未受理也应回调 onLike", 2, likeCalls)
        composeRule.onNodeWithTag("mcm-double-tap-burst", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun noteCard_withoutOnLike_rendersDisplayOnlyLikeRow() {
        composeRule.setContent {
            McmTheme {
                McmNoteCard(
                    item = post(),
                    imageRatio = 1f,
                    onClick = {},
                    liked = false,
                    likeCount = 12,
                    modifier = Modifier.testTag("card"),
                )
            }
        }
        // 纯展示节点不合并到卡片里：在未合并语义树里查它自己，确认没有点击动作
        composeRule.onNodeWithContentDescription("未点赞", useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未点赞"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }
}
