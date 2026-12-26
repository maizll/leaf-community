package com.maizll.leafcommunity.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 四态收口后的文案约束测试（Robolectric，JVM 端）。
 *
 * 用户硬约束：**所有空态都按登录状态和失败状态区分** ——
 * 未登录才出现「登录」字样和登录入口；已登录无内容用中性文案；
 * 加载失败走错误态加重试，不能落进空态让人误以为未登录。
 *
 * 覆盖：
 * - (d) 错误态不出现「登录」字样，且带「重新加载」重试入口；
 * - 空态（中性文案）不出现「登录」字样；
 * - 错误态与空态是两条互不串味的分支。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmStateViewTextTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // ── (d) 错误态不显示「登录」文案 ─────────────────────────────────────

    @Test
    fun errorState_showsRetryAndNeverMentionsLogin() {
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = McmState.Error("服务端开小差了"),
                    modifier = Modifier.fillMaxSize(),
                    onRetry = {},
                    content = { Text("内容") },
                )
            }
        }
        composeRule.waitForIdle()

        // 错误态标题与重试入口
        composeRule.onNodeWithText("网络开小差了").assertIsDisplayed()
        composeRule.onNodeWithText("重新加载").assertIsDisplayed()

        // 关键断言：错误态里不得出现任何「登录」字样
        val loginNodes = composeRule.onAllNodesWithText("去登录").fetchSemanticsNodes()
        assertEquals("错误态不应出现「去登录」", 0, loginNodes.size)
        val loginHint = composeRule.onAllNodesWithText("登录后查看消息与私聊").fetchSemanticsNodes()
        assertEquals("错误态不应出现「登录后…」提示", 0, loginHint.size)
    }

    @Test
    fun errorState_withoutRetry_stillHasNoLoginWording() {
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = McmState.Error(null),
                    modifier = Modifier.fillMaxSize(),
                    content = { Text("内容") },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("网络开小差了").assertIsDisplayed()
        assertEquals(
            "无重试的错误态也不应出现「登录」",
            0,
            composeRule.onAllNodesWithText("去登录").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun emptyState_withNeutralMessage_hasNoLoginWording() {
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = McmState.Empty,
                    modifier = Modifier.fillMaxSize(),
                    empty = { EmptyState("暂无相关消息") },
                    content = { Text("内容") },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("暂无相关消息").assertIsDisplayed()
        assertEquals(
            "已登录无内容的中性空态不应出现「登录」",
            0,
            composeRule.onAllNodesWithText("去登录").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun errorAndEmptyRenderDifferentWording() {
        // 错误态
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = McmState.Error("boom"),
                    modifier = Modifier.fillMaxSize(),
                    onRetry = {},
                    content = { Text("内容") },
                )
            }
        }
        composeRule.waitForIdle()
        val errorHasRetry = composeRule.onAllNodesWithText("重新加载").fetchSemanticsNodes().isNotEmpty()
        val errorHasEmpty = composeRule.onAllNodesWithText("暂无内容").fetchSemanticsNodes().isNotEmpty()
        assertEquals("错误态应显示重试入口", true, errorHasRetry)
        assertEquals("错误态不应显示空态文案", false, errorHasEmpty)
    }

    @Test
    fun contentState_rendersContentOnly() {
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = McmState.Content("hello"),
                    modifier = Modifier.fillMaxSize(),
                    content = { value -> Text(value) },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("hello").assertIsDisplayed()
        assertEquals(
            "内容态不应出现「网络开小差了」",
            0,
            composeRule.onAllNodesWithText("网络开小差了").fetchSemanticsNodes().size,
        )
    }

    @Suppress("unused")
    private fun unusedRootAnchor() = composeRule.onRoot()
}
