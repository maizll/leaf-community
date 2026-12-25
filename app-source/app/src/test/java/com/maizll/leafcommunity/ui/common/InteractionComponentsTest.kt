package com.maizll.leafcommunity.ui.common

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.maizll.leafcommunity.ui.theme.McmTheme
import com.maizll.leafcommunity.ui.theme.animationsEnabled
import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 共享交互层第一批组件的 Compose UI Test（Robolectric，JVM 端，不需要模拟器 / 真机）。
 *
 * 覆盖：
 * - McmPressable：点击回调、禁用态不触发点击且语义变为 disabled、最小 48dp 热区
 * - McmStateView：loading → content → error（点重试）→ empty 的切换与回调；
 *   Content 数据变化不重播状态过渡
 * - McmSkeleton：可渲染、可带无障碍描述（无限动画下不阻塞断言）、减动效分支
 * - McmLikeButton：点击切换点赞状态、计数 +1、外层语义（动作 + 状态，不重复播报）；
 *   点赞后立即取消 → 心形缩放复位（外观回到未点赞状态）
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InteractionComponentsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // Robolectric 默认把动画缩放读成 0（"移除动画"）；默认打开，需要测减动效的用例单独设为 0。
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }

    @Test
    fun pressable_click_invokes_callback_and_disabled_blocks_it() {
        var clicks = 0
        var enabled by mutableStateOf(true)
        composeRule.setContent {
            McmTheme {
                McmPressable(
                    onClick = { clicks++ },
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("点我")
                }
            }
        }

        composeRule.onNodeWithText("点我").performClick()
        assertEquals("启用时点击应触发一次回调", 1, clicks)

        composeRule.runOnUiThread { enabled = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("点我").assertIsNotEnabled()
        composeRule.onNodeWithText("点我").performClick()
        assertEquals("禁用时点击不应触发回调", 1, clicks)
    }

    @Test
    fun pressable_min_touch_target_is_48dp() {
        composeRule.setContent {
            McmTheme {
                McmPressable(
                    onClick = {},
                    modifier = Modifier.testTag("pressable-small"),
                ) {
                    Box(Modifier.size(8.dp))
                }
            }
        }
        val bounds = composeRule.onNodeWithTag("pressable-small").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        val widthDp = bounds.width / density
        val heightDp = bounds.height / density
        assertTrue("热区宽度应 ≥48dp，实际 ${widthDp}dp", widthDp >= 47.9f)
        assertTrue("热区高度应 ≥48dp，实际 ${heightDp}dp", heightDp >= 47.9f)
    }

    @Test
    fun stateView_switches_four_states_and_error_retry_works() {
        var state by mutableStateOf<McmState<String>>(McmState.Loading)
        var retries = 0
        composeRule.setContent {
            McmTheme {
                McmStateView(
                    state = state,
                    onRetry = { retries++ },
                    content = { value -> Text("内容: $value") },
                )
            }
        }

        composeRule.onNodeWithText("加载中…").assertExists()

        composeRule.runOnUiThread { state = McmState.Content("加载完成") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("内容: 加载完成").assertExists()

        composeRule.runOnUiThread { state = McmState.Error("网络错误") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("网络开小差了").assertExists()
        composeRule.onNodeWithText("重新加载").performClick()
        assertEquals("错误态点「重新加载」应回调 onRetry", 1, retries)

        composeRule.runOnUiThread { state = McmState.Empty }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("暂无内容").assertExists()
    }

    @Test
    fun stateView_content_change_does_not_replay_transition() {
        composeRule.mainClock.autoAdvance = false
        var state by mutableStateOf<McmState<String>>(McmState.Content("A"))
        composeRule.setContent {
            McmTheme {
                McmStateView(state = state, content = { value -> Text("内容: $value") })
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("内容: A").assertExists()

        composeRule.runOnUiThread { state = McmState.Content("B") }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("内容: B").assertExists()
        // 若数据变化重播了 220ms 的状态过渡，此刻旧的 A 仍会留在组合里（淡出中）
        composeRule.onNodeWithText("内容: A").assertDoesNotExist()
    }

    @Test
    fun skeleton_renders_and_exposes_description() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmSkeleton(
                    modifier = Modifier.size(width = 120.dp, height = 16.dp),
                    contentDescription = "正在加载占位",
                )
            }
        }
        composeRule.onNodeWithContentDescription("正在加载占位").assertExists()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.onNodeWithContentDescription("正在加载占位").assertExists()
    }

    @Test
    fun skeleton_reducedMotion_renders_without_shimmer() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmSkeleton(
                    modifier = Modifier.size(width = 120.dp, height = 16.dp),
                    contentDescription = "减动效骨架",
                )
            }
        }
        composeRule.onNodeWithContentDescription("减动效骨架").assertExists()
    }

    @Test
    fun motion_animationsEnabled_reads_system_setting() {
        val context: Context = ApplicationProvider.getApplicationContext()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertFalse("动画缩放为 0 时应判定为关闭动画", animationsEnabled(context))
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        assertTrue("动画缩放为 1 时应判定为开启动画", animationsEnabled(context))
    }

    @Test
    fun likeButton_click_toggles_state_and_updates_count() {
        var liked by mutableStateOf(false)
        var count by mutableStateOf(12)
        var clicks = 0
        composeRule.setContent {
            McmTheme {
                McmLikeButton(
                    liked = liked,
                    count = count,
                    onClick = {
                        clicks++
                        liked = !liked
                        count += if (liked) 1 else -1
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未点赞"))
        composeRule.onNodeWithText("12").performClick()
        composeRule.waitForIdle()

        assertEquals("点赞应触发一次回调", 1, clicks)
        assertTrue("点赞状态应切换为 true", liked)
        assertEquals("计数应 +1", 13, count)
        composeRule.onNodeWithContentDescription("取消点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已点赞"))
        composeRule.onNodeWithText("13").assertExists()

        composeRule.onNodeWithText("13").performClick()
        composeRule.waitForIdle()
        assertEquals("取消点赞应再触发一次回调", 2, clicks)
        assertFalse("取消点赞后状态应回到 false", liked)
        assertEquals("计数应回到 12", 12, count)
        composeRule.onNodeWithContentDescription("点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未点赞"))
    }

    @Test
    fun likeButton_displayOnly_whenOnClickNull_hasStateSemantics_andNoClickAction() {
        composeRule.setContent {
            McmTheme {
                McmLikeButton(liked = true, count = 2333, onClick = null)
            }
        }
        composeRule.onNodeWithContentDescription("已点赞")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已点赞"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun likeButton_cancel_mid_burst_resets_scale() {
        composeRule.mainClock.autoAdvance = false
        var liked by mutableStateOf(false)
        var count by mutableStateOf(12)
        composeRule.setContent {
            McmTheme {
                McmLikeButton(
                    liked = liked,
                    count = count,
                    onClick = {
                        liked = !liked
                        count += if (liked) 1 else -1
                    },
                    modifier = Modifier.testTag("like-button"),
                )
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        val beforeFile = java.io.File.createTempFile("like-before", ".png")
        val afterFile = java.io.File.createTempFile("like-after", ".png")
        try {
            composeRule.onNodeWithTag("like-button").captureRoboImage(beforeFile.absolutePath)

            // 点赞后只推进约 2 帧（burst 共 280ms，此时心形正在放大途中）
            composeRule.onNodeWithTag("like-button").performClick()
            composeRule.waitForIdle()
            repeat(2) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
            // burst 未结束时立即取消点赞：LaunchedEffect 被取消，但心形必须复位到 1.0
            composeRule.onNodeWithTag("like-button").performClick()
            composeRule.waitForIdle()
            repeat(40) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }

            assertFalse("取消后状态应回到未点赞", liked)
            assertEquals("计数应回到 12", 12, count)
            composeRule.onNodeWithTag("like-button").captureRoboImage(afterFile.absolutePath)

            val before = BitmapFactory.decodeFile(beforeFile.absolutePath)
            val after = BitmapFactory.decodeFile(afterFile.absolutePath)
            assertTrue("截图解码失败", before != null && after != null)
            assertTrue("取消点赞后心形应复位到 1.0（外观与初始未点赞一致）", before!!.sameAs(after!!))
        } finally {
            beforeFile.delete()
            afterFile.delete()
        }
    }
}
