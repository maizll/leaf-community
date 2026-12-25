package com.maizll.leafcommunity.ui.reader

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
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
 * 阅读页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 底部操作栏点赞/收藏改用共享 McmLikeButton：动作/状态语义（点赞/已点赞、收藏/已收藏）与点击回调、计数更新；
 * - 阅读页四态映射 readerStateOf：loading / error / empty / content。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ReaderScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun readerBottomBar_likeAndFav_useMcmLikeButton_callbacksAndSemantics() {
        var liked by mutableStateOf(false)
        var likeCount by mutableIntStateOf(4)
        var faved by mutableStateOf(false)
        var favCount by mutableIntStateOf(2)
        var likeClicks = 0
        var favClicks = 0
        composeRule.setContent {
            McmTheme {
                ReaderBottomBar(
                    liked = liked,
                    likeCount = likeCount,
                    faved = faved,
                    favCount = favCount,
                    commentCount = 1,
                    likeEnabled = true,
                    favEnabled = true,
                    onLike = {
                        likeClicks++
                        liked = !liked
                        likeCount += if (liked) 1 else -1
                    },
                    onFavorite = {
                        favClicks++
                        faved = !faved
                        favCount += if (faved) 1 else -1
                    },
                    onComment = {},
                    onSaySomething = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未点赞"))
        composeRule.onNodeWithContentDescription("收藏")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未收藏"))

        composeRule.onNodeWithText("4").performClick()
        composeRule.waitForIdle()
        assertEquals("点「4」应触发一次点赞回调", 1, likeClicks)
        composeRule.onNodeWithContentDescription("取消点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已点赞"))
        composeRule.onNodeWithText("5").assertExists()

        composeRule.onNodeWithText("2").performClick()
        composeRule.waitForIdle()
        assertEquals("点收藏计数应触发一次收藏回调", 1, favClicks)
        composeRule.onNodeWithContentDescription("取消收藏")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已收藏"))
        composeRule.onNodeWithText("3").assertExists()
    }

    @Test
    fun readerStateOf_mapsLoadingErrorEmptyContent() {
        assertTrue("无帖子 + loading → Loading", readerStateOf(loading = true, hasPost = false, error = null) is McmState.Loading)
        val error = readerStateOf(loading = false, hasPost = false, error = "加载失败")
        assertTrue("无帖子 + error → Error", error is McmState.Error && error.message == "加载失败")
        assertTrue("无帖子无错 → Empty", readerStateOf(loading = false, hasPost = false, error = null) is McmState.Empty)
        assertTrue("有帖子 → Content", readerStateOf(loading = false, hasPost = true, error = null) is McmState.Content)
        // 有帖子时即使正在刷新/带错误，也保持内容态（局部刷新不切走正文）
        assertTrue("有帖子 + loading → 仍 Content", readerStateOf(loading = true, hasPost = true, error = null) is McmState.Content)
        assertTrue("有帖子 + error → 仍 Content", readerStateOf(loading = false, hasPost = true, error = "x") is McmState.Content)
    }

    @Test
    fun readerBottomBar_primaryUnlockButton_shownWithLabel_andClickable() {
        // 模板 B：付费/登录锁定时底栏右侧为唯一主按钮「解锁」，此时不再显示「说点什么」输入条
        var clicks = 0
        composeRule.setContent {
            McmTheme {
                ReaderBottomBar(
                    liked = false,
                    likeCount = 0,
                    faved = false,
                    favCount = 0,
                    commentCount = 0,
                    likeEnabled = true,
                    favEnabled = true,
                    onLike = {},
                    onFavorite = {},
                    onComment = {},
                    onSaySomething = {},
                    primaryLabel = "解锁",
                    onPrimary = { clicks++ },
                )
            }
        }
        composeRule.onNodeWithText("解锁").assertExists()
        composeRule.onNodeWithText("解锁").performClick()
        composeRule.waitForIdle()
        assertEquals("点「解锁」应回调 onPrimary", 1, clicks)
        composeRule.onNodeWithText("说点什么…").assertDoesNotExist()
    }
}
