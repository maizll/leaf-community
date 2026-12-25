package com.maizll.leafcommunity.ui.profile

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 设置页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 设置分组行点击走共享 [com.maizll.leafcommunity.ui.common.McmPressable]（Button 角色 + ≥48dp 热区）；
 * - 行内 loading 态用共享 [com.maizll.leafcommunity.ui.common.McmInlineLoading]：保留原值文案、显示 14dp 进度、
 *   行禁用（点击不触发），对应「检查更新」检查中的既有行为。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun settingsRow_click_viaSharedPressable_and_touchTargetAtLeast48dp() {
        var clicks = 0
        composeRule.setContent {
            McmTheme {
                SettingsGroup(
                    title = "通用",
                    rows = listOf(
                        ProfileRowSpec(
                            title = "检查更新",
                            icon = ProfileIcons.Refresh,
                            value = "当前 3.92.13",
                            onClick = { clicks++ },
                        ),
                    ),
                )
            }
        }

        val row = composeRule.onNodeWithText("检查更新")
        row.assertHeightIsAtLeast(48.dp)
        row.performClick()
        assertEquals("点击可点行应触发回调", 1, clicks)
    }

    @Test
    fun settingsRow_loading_showsInlineSpinner_andDisablesClick() {
        composeRule.mainClock.autoAdvance = false
        var clicks = 0
        composeRule.setContent {
            McmTheme {
                SettingsGroup(
                    title = "通用",
                    rows = listOf(
                        ProfileRowSpec(
                            title = "检查更新",
                            icon = ProfileIcons.Refresh,
                            value = "检查中…",
                            enabled = false,
                            loading = true,
                            onClick = { clicks++ },
                        ),
                    ),
                )
            }
        }
        composeRule.waitForIdle()
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithText("检查中…").assertExists()
        composeRule.onNodeWithTag("mcm-inline-spinner", useUnmergedTree = true).assertExists()
        val row = composeRule.onNodeWithText("检查更新")
        row.assertIsNotEnabled()
        row.performClick()
        assertEquals("禁用行点击不应触发回调", 0, clicks)
    }

    @Test
    fun settingsGroup_switchRow_rendersToggle_andRowClickToggles() {
        // 模板 A 开关行：深色模式用 Switch 呈现，整行可点切换
        var checked by mutableStateOf(false)
        composeRule.setContent {
            McmTheme {
                SettingsGroup(
                    title = "阅读偏好",
                    rows = listOf(
                        ProfileRowSpec(
                            title = "深色模式",
                            icon = ProfileIcons.Moon,
                            switch = checked,
                            onClick = { checked = !checked },
                        ),
                    ),
                )
            }
        }
        composeRule.onNodeWithText("深色模式").assertExists()
        composeRule.onNode(isToggleable()).assertExists()
        composeRule.onNodeWithText("深色模式").performClick()
        composeRule.waitForIdle()
        assertEquals("整行点击应切换开关状态", true, checked)
    }

    @Test
    fun settingsGroup_dangerRow_flaggedInSpec() {
        // 模板 A 危险行：danger=true 由 SettingsRow 渲染为 brandText（Spec 标志位默认关闭，不影响其它页面）
        val danger = ProfileRowSpec(title = "注销账号", icon = ProfileIcons.Trash, danger = true)
        val normal = ProfileRowSpec(title = "账号资料", icon = ProfileIcons.Edit)
        assertEquals(true, danger.danger)
        assertEquals(false, normal.danger)
        assertEquals(null, normal.switch)
    }

    @Test
    fun settingsGroup_subtitleAndReadOnlyRow_renders() {
        // 模板 A 共用组件（第二组页面复用）：副标题 12sp + 只读信息行（无箭头）+ value 值
        composeRule.setContent {
            McmTheme {
                SettingsGroup(
                    title = "站点信息",
                    rows = listOf(
                        ProfileRowSpec(title = "站点名称", value = "落叶社区", showArrow = false),
                        ProfileRowSpec(
                            title = "消息通知",
                            subtitle = "关闭后不再收到该类通知",
                            switch = true,
                            onClick = {},
                        ),
                    ),
                )
            }
        }
        composeRule.onNodeWithText("站点名称").assertExists()
        composeRule.onNodeWithText("落叶社区").assertExists()
        composeRule.onNodeWithText("消息通知").assertExists()
        composeRule.onNodeWithText("关闭后不再收到该类通知").assertExists()
    }

    @Test
    fun profileSectionCard_rendersContent() {
        // 模板 A 白卡（圆角 12 + 描边 + 16 内边距）：第三组页面的摘要 / 表单块统一用它
        composeRule.setContent {
            McmTheme {
                ProfileSectionCard {
                    Text("说明文字")
                }
            }
        }
        composeRule.onNodeWithText("说明文字").assertExists()
    }
}
