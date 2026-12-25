package com.maizll.leafcommunity.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 共享交互层第三批组件的 Compose UI Test（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - McmLoadingButton：正常态点击回调；loading 时禁用防重复点击、显示 spinner + loading 文案、
 *   正常态文案移出语义树、按钮宽度不变
 * - McmSnackbarHost：showUndo 显示消息与「撤销」动作，点击动作后返回 ActionPerformed
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InteractionComponentsBatch3Test {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loadingButton_click_invokes_when_idle_and_blocks_while_loading() {
        var clicks = 0
        var loading by mutableStateOf(false)
        composeRule.setContent {
            McmTheme {
                McmLoadingButton(
                    text = "保存",
                    loading = loading,
                    loadingText = "保存中…",
                    onClick = { clicks++ },
                    modifier = Modifier.testTag("loading-button"),
                )
            }
        }

        composeRule.onNodeWithText("保存").performClick()
        assertEquals("正常态点击应触发一次回调", 1, clicks)
        val idleWidth = composeRule.onNodeWithTag("loading-button").fetchSemanticsNode().boundsInRoot.width

        // spinner 是无限动画：切到手动时钟再进入 loading 态
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { loading = true }
        composeRule.waitForIdle()
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("loading-button").assertIsNotEnabled()
        composeRule.onNodeWithText("保存中…").assertExists()
        composeRule.onNodeWithText("保存").assertDoesNotExist()
        composeRule.onNodeWithTag("mcm-loading-spinner", useUnmergedTree = true).assertExists()
        val loadingWidth = composeRule.onNodeWithTag("loading-button").fetchSemanticsNode().boundsInRoot.width
        assertEquals("loading 切换不应改变按钮宽度", idleWidth, loadingWidth, 0.5f)

        composeRule.onNodeWithTag("loading-button").performClick()
        assertEquals("loading 时点击不应触发回调", 1, clicks)
    }

    @Test
    fun snackbarHost_shows_undo_and_invokes_action() {
        composeRule.mainClock.autoAdvance = false
        var result: SnackbarResult? = null
        composeRule.setContent {
            McmTheme {
                val snackbar = rememberMcmSnackbarState()
                LaunchedEffect(Unit) {
                    result = snackbar.showUndo("已删除该消息")
                }
                McmSnackbarHost(state = snackbar, modifier = Modifier.testTag("snackbar-host"))
            }
        }
        composeRule.waitForIdle()
        repeat(8) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithText("已删除该消息").assertExists()
        composeRule.onNodeWithText("撤销").performClick()
        composeRule.waitForIdle()
        repeat(8) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        assertEquals("点「撤销」应让 showUndo 返回 ActionPerformed", SnackbarResult.ActionPerformed, result)
    }
}
