package com.maizll.leafcommunity.ui.common

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 共享交互层第二批组件的 Compose UI Test（Robolectric，JVM 端，不需要模拟器 / 真机）。
 *
 * 覆盖：
 * - McmDoubleTapBox：单击只回调 onTap；双击只回调 onDoubleTap；双击期间大心形 burst 出现后消失
 * - McmAnimatedTabs：点击第二个 Tab 后选中语义、状态与内容一起切换
 * - McmSwipeRow：左滑调用 onAction 且行回弹保留；requireConfirm 模式改为调用 onConfirm
 * - McmPullRefresh：列表顶部下拉触发 onRefresh
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InteractionComponentsBatch2Test {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // Robolectric 默认把动画缩放读成 0（"移除动画"），会让 burst / 缩放动画全部跳过；
        // 这里显式打开，测试才能验证动画节点与中间态。
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }

    @Test
    fun doubleTapBox_distinguishes_single_and_double_tap() {
        var taps = 0
        var doubles = 0
        composeRule.setContent {
            McmTheme {
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onTap = { taps++ },
                    onDoubleTap = { doubles++; true },
                    showHeart = false,
                ) {
                    Text("内容")
                }
            }
        }

        composeRule.onNodeWithTag("double-tap-box").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertEquals("单击只应触发 onTap", 1, taps)
        assertEquals("单击不应触发 onDoubleTap", 0, doubles)

        composeRule.onNodeWithTag("double-tap-box").performTouchInput { doubleClick() }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertEquals("双击不应再触发 onTap", 1, taps)
        assertEquals("双击应触发 onDoubleTap", 1, doubles)
    }

    @Test
    fun doubleTapBox_shows_heart_burst_on_double_tap() {
        var doubles = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onDoubleTap = { doubles++; true },
                ) {
                    Text("内容")
                }
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("double-tap-box").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        assertEquals("双击应触发 onDoubleTap", 1, doubles)
        composeRule.onNodeWithTag("mcm-double-tap-burst").assertExists()

        // 动画总时长 280ms，推进 800ms 后大心形应已淡出移除
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("mcm-double-tap-burst").assertDoesNotExist()
    }

    @Test
    fun doubleTapBox_reducedMotion_skips_burst_but_keeps_callback() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        var doubles = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onDoubleTap = { doubles++; true },
                ) {
                    Text("内容")
                }
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("double-tap-box").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        assertEquals("减动效时双击仍应回调 onDoubleTap", 1, doubles)
        composeRule.onNodeWithTag("mcm-double-tap-burst").assertDoesNotExist()
    }

    @Test
    fun doubleTapBox_rejectedDoubleTap_doesNotBurst() {
        var doubles = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onDoubleTap = { doubles++; false },
                ) {
                    Text("内容")
                }
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("double-tap-box").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        repeat(6) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        assertEquals("onDoubleTap 应被调用", 1, doubles)
        composeRule.onNodeWithTag("mcm-double-tap-burst").assertDoesNotExist()
    }

    @Test
    fun doubleTapBox_rippleMode_exposesClickSemantics_andCallsOnTap() {
        var taps = 0
        composeRule.setContent {
            McmTheme {
                val interaction = remember { MutableInteractionSource() }
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onTap = { taps++ },
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = "查看笔记",
                ) {
                    Text("内容")
                }
            }
        }
        composeRule.onNodeWithTag("double-tap-box")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeRule.onNodeWithTag("double-tap-box").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("无障碍点击动作应回调 onTap", 1, taps)
    }

    @Test
    fun doubleTapBox_rippleMode_emitsPressInteractions() {
        val interactions = java.util.Collections.synchronizedList(mutableListOf<Any>())
        val source = MutableInteractionSource()
        composeRule.setContent {
            McmTheme {
                LaunchedEffect(source) {
                    source.interactions.collect { interactions += it }
                }
                McmDoubleTapBox(
                    modifier = Modifier.size(200.dp).testTag("double-tap-box"),
                    onTap = {},
                    interactionSource = source,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = "查看笔记",
                ) {
                    Text("内容")
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("double-tap-box").performTouchInput {
            down(center)
            up()
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertTrue(
            "按下应发出 PressInteraction.Press（ripple 依赖它）",
            interactions.any { it is PressInteraction.Press },
        )
        assertTrue(
            "抬起应发出 PressInteraction.Release",
            interactions.any { it is PressInteraction.Release },
        )
    }

    @Test
    fun animatedTabs_click_switches_selected_and_content() {
        var selected by mutableStateOf("作品")
        composeRule.setContent {
            McmTheme {
                McmAnimatedTabs(
                    tabs = listOf("作品", "收藏", "赞过"),
                    selected = selected,
                    onSelect = { selected = it },
                    label = { it },
                    modifier = Modifier.size(width = 360.dp, height = 400.dp),
                ) { tab ->
                    Text("内容: $tab")
                }
            }
        }

        composeRule.onNodeWithText("内容: 作品").assertExists()
        composeRule.onNodeWithText("收藏").performClick()
        composeRule.waitForIdle()

        assertEquals("选中状态应切换为「收藏」", "收藏", selected)
        composeRule.onNodeWithText("收藏").assertIsSelected()
        composeRule.onNodeWithText("内容: 收藏").assertExists()
    }

    @Test
    fun swipeRow_leftSwipe_invokes_action_and_row_stays() {
        var actions = 0
        composeRule.setContent {
            McmTheme {
                Box(Modifier.fillMaxWidth()) {
                    McmSwipeRow(
                        onAction = { actions++ },
                        label = "标为已读",
                        icon = McmIcons.Check,
                        modifier = Modifier.fillMaxWidth().testTag("swipe-row"),
                    ) {
                        Text(
                            "消息行",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(16.dp),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("swipe-row").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("左滑过阈值应触发一次 onAction", 1, actions)
        composeRule.onNodeWithText("消息行").assertExists()
    }

    @Test
    fun swipeRow_confirm_mode_calls_confirm_instead_of_action() {
        var actions = 0
        var confirms = 0
        composeRule.setContent {
            McmTheme {
                McmSwipeRow(
                    onAction = { actions++ },
                    requireConfirm = true,
                    onConfirm = { confirms++ },
                    label = "删除",
                    modifier = Modifier.fillMaxWidth().testTag("swipe-row-confirm"),
                ) {
                    Text(
                        "会话行",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(16.dp),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("swipe-row-confirm").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("确认模式下不应直接执行动作", 0, actions)
        assertEquals("确认模式应改为调用 onConfirm", 1, confirms)
    }

    @Test
    fun swipeRow_backgroundLabel_onlyVisibleWhileSwiping() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            McmTheme {
                McmSwipeRow(
                    onAction = {},
                    label = "标为已读",
                    icon = McmIcons.Check,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "消息行",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(16.dp),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        // 静止时背景节点不合成：行内容透明也不会透出「标为已读」
        composeRule.onNodeWithText("标为已读").assertDoesNotExist()

        // 按住向左拖动（不松手）→ 露出动作文字
        composeRule.onNodeWithText("消息行").performTouchInput {
            down(center)
            moveBy(Offset(-200f, 0f))
        }
        composeRule.waitForIdle()
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("标为已读").assertExists()

        // 松手回弹 → 背景再次隐藏
        composeRule.onNodeWithText("消息行").performTouchInput { up() }
        composeRule.waitForIdle()
        repeat(30) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("标为已读").assertDoesNotExist()
    }

    @Test
    fun pullRefresh_swipeDown_invokes_onRefresh() {
        var refreshes = 0
        composeRule.setContent {
            McmTheme {
                McmPullRefresh(
                    isRefreshing = false,
                    onRefresh = { refreshes++ },
                    modifier = Modifier.fillMaxSize().testTag("pull-refresh"),
                ) {
                    LazyColumn(Modifier.fillMaxSize().testTag("pull-list")) {
                        items(30) { index ->
                            Text(
                                "行 $index",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(16.dp),
                            )
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("pull-list").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals("下拉过阈值应触发一次 onRefresh", 1, refreshes)
    }
}
