package com.maizll.leafcommunity.ui.publish

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 发布页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 发布页表单四态映射 publishStateOf：配置/编辑内容的 loading、error、empty、content 及优先级；
 * - 类型/分类 chip（PublishChip）与设置行（PublishSettingRow）改走共享 McmPressable 后仍可点击回调。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class PublishScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun publishStateOf_mapsLoadingErrorEmptyContent() {
        // 配置加载失败（未加载完成）→ Error（优先于编辑加载）
        assertEquals(
            McmState.Error("发布配置加载失败"),
            publishStateOf(
                metaLoaded = false,
                metaError = "发布配置加载失败",
                editLoading = true,
                editError = null,
                typesEmpty = false,
            ),
        )
        // 待编辑内容加载中 → Loading
        assertEquals(
            McmState.Loading,
            publishStateOf(
                metaLoaded = false,
                metaError = null,
                editLoading = true,
                editError = null,
                typesEmpty = false,
            ),
        )
        // 待编辑内容加载失败 → Error
        assertEquals(
            McmState.Error("加载待编辑内容失败"),
            publishStateOf(
                metaLoaded = false,
                metaError = null,
                editLoading = false,
                editError = "加载待编辑内容失败",
                typesEmpty = false,
            ),
        )
        // 配置已加载但没有开放任何发布类型 → Empty
        assertEquals(
            McmState.Empty,
            publishStateOf(
                metaLoaded = true,
                metaError = null,
                editLoading = false,
                editError = null,
                typesEmpty = true,
            ),
        )
        // 配置已加载且有类型 → Content
        assertEquals(
            McmState.Content(Unit),
            publishStateOf(
                metaLoaded = true,
                metaError = null,
                editLoading = false,
                editError = null,
                typesEmpty = false,
            ),
        )
        // 初始态（配置尚未回来）→ Loading
        assertEquals(
            McmState.Loading,
            publishStateOf(
                metaLoaded = false,
                metaError = null,
                editLoading = false,
                editError = null,
                typesEmpty = false,
            ),
        )
        // 已加载后残留配置错误不再盖住表单
        assertEquals(
            McmState.Content(Unit),
            publishStateOf(
                metaLoaded = true,
                metaError = "旧错误",
                editLoading = false,
                editError = null,
                typesEmpty = false,
            ),
        )
    }

    @Test
    fun publishChipAndSettingRow_clickViaSharedPressable() {
        var chipClicks = 0
        var rowClicks = 0
        composeRule.setContent {
            McmTheme {
                Column {
                    PublishChip(
                        label = "分类A",
                        selected = true,
                        onClick = { chipClicks++ },
                    )
                    PublishSettingRow(
                        title = "分类",
                        value = "未选择",
                        expanded = false,
                        onClick = { rowClicks++ },
                    )
                }
            }
        }
        composeRule.onNodeWithText("分类A").performClick()
        assertEquals("点击发布页 capsule chip 应触发回调", 1, chipClicks)
        composeRule.onNodeWithText("分类").performClick()
        assertEquals("点击设置行应触发展开回调", 1, rowClicks)
    }
}
