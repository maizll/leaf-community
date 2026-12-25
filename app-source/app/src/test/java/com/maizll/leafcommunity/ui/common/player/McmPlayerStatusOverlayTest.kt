package com.maizll.leafcommunity.ui.common.player

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 播放器统一缓冲/错误覆盖层（[McmPlayerStatusOverlay]）的交互测试（Robolectric，JVM 端，假后端驱动）。
 *
 * 覆盖：
 * - 缓冲中显示 28dp 进度指示，就绪后消失；
 * - 播放失败显示「播放失败」+ 原因 +「重试」，点击重试调用 controller.retry()（后端 retry 计数 + 清错 + 回到缓冲态）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmPlayerStatusOverlayTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeBackend : McmPlayerBackend {
        override val platformPlayer: Player? = null
        override var currentPositionMs: Long = 0L
        override var durationMs: Long = 0L
        override var isPlaying: Boolean = false
        override var listener: McmPlayerBackendListener? = null
        var retried = 0

        override fun prepare(url: String, startPositionMs: Long) {}
        override fun setPlayWhenReady(playWhenReady: Boolean) {}
        override fun seekTo(positionMs: Long) {}
        override fun setVolume(volume: Float) {}
        override fun setSpeed(speed: Float) {}
        override fun retry() {
            retried++
        }
        override fun release() {}
    }

    private fun settle(frames: Int = 24) {
        repeat(frames) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }

    private fun setOverlay(controller: McmPlayerController) {
        composeRule.setContent {
            McmTheme {
                Box(Modifier.size(320.dp)) {
                    McmPlayerStatusOverlay(
                        state = controller.state,
                        onRetry = { controller.retry() },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }

    @Test
    fun overlay_buffering_showsSpinner_andHidesWhenReady() {
        composeRule.mainClock.autoAdvance = false
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/a.mp4", playWhenReady = true)

        setOverlay(controller)
        settle()

        // attach 后等待就绪：显示缓冲进度，不显示错误态
        composeRule.onNodeWithTag("mcm-player-buffering").assertExists()
        composeRule.onNodeWithText("重试").assertDoesNotExist()

        // 后端回调就绪：进度指示消失
        composeRule.runOnUiThread { fake.listener!!.onBufferingChanged(false) }
        composeRule.waitForIdle()
        settle()
        composeRule.onNodeWithTag("mcm-player-buffering").assertDoesNotExist()
        composeRule.onNodeWithText("重试").assertDoesNotExist()
    }

    @Test
    fun overlay_error_showsRetry_andClickRetriesPlayer() {
        composeRule.mainClock.autoAdvance = false
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/a.mp4", playWhenReady = true)
        fake.listener!!.onBufferingChanged(false)
        fake.listener!!.onError("网络断开")

        setOverlay(controller)
        composeRule.waitForIdle()
        settle()

        composeRule.onNodeWithText("播放失败").assertExists()
        composeRule.onNodeWithText("网络断开").assertExists()

        composeRule.onNodeWithText("重试").performClick()
        composeRule.waitForIdle()
        settle()

        assertEquals("点击「重试」应调用 controller.retry() → 后端 retry 一次", 1, fake.retried)
        assertNull("重试后错误状态应清除", controller.state.error)
        composeRule.onNodeWithText("播放失败").assertDoesNotExist()
        composeRule.onNodeWithTag("mcm-player-buffering").assertExists()
    }
}
