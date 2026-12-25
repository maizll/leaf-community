package com.maizll.leafcommunity.ui.author

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.data.api.search.AuthorProfile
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
 * 作者主页接入共享交互组件后的行为测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 作者页资料四态映射 authorStateOf：loading / error / empty / content；
 * - 关注按钮改用共享 McmLoadingButton：点击回调、忙碌态文案与禁用、已关注态文案。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class AuthorScreenInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun mockProfile() = AuthorProfile(
        id = 7L,
        name = "麦麦同学",
        avatar = "",
        bio = "摄影与手账",
        login = "maimai",
        lv = 3,
        likes = 1200,
        follow = 3,
        fans = 5,
        bg = "",
        works = 4,
        isSelf = false,
    )

    @Test
    fun authorStateOf_mapsLoadingErrorEmptyContent() {
        // 无资料 + 加载中 → Loading
        assertEquals(McmState.Loading, authorStateOf(loading = true, profile = null, error = null))
        // 无资料 + 出错 → Error（即使仍在标记 loading，错误优先于加载）
        assertEquals(
            McmState.Error("用户不存在"),
            authorStateOf(loading = true, profile = null, error = "用户不存在"),
        )
        // 无资料 + 无错 + 不在加载 → Empty
        assertEquals(McmState.Empty, authorStateOf(loading = false, profile = null, error = null))
        // 有资料 → Content
        val profile = mockProfile()
        val content = authorStateOf(loading = false, profile = profile, error = null)
        assertTrue(content is McmState.Content)
        assertEquals(profile, (content as McmState.Content).data)
        // 有资料时即使残留错误也展示资料
        assertTrue(
            authorStateOf(loading = false, profile = profile, error = "旧错误") is McmState.Content,
        )
    }

    @Test
    fun followButton_usesMcmLoadingButton_callbacksAndStates() {
        var following by mutableStateOf(false)
        var busy by mutableStateOf(false)
        var clicks = 0
        composeRule.setContent {
            McmTheme {
                FollowPillButton(
                    following = following,
                    busy = busy,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule.onNodeWithText("关注").performClick()
        assertEquals("点击关注按钮应触发回调", 1, clicks)

        // 忙碌态：文案换为「请稍候…」且按钮禁用（点击不再触发）
        composeRule.runOnUiThread { busy = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("请稍候…").assertExists().assertIsNotEnabled()
        composeRule.onNodeWithText("请稍候…").performClick()
        assertEquals("忙碌态点击不应触发回调", 1, clicks)

        // 已关注态：文案换为「已关注」，可继续点击（取消关注仍走同一回调）
        composeRule.runOnUiThread {
            busy = false
            following = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("已关注").performClick()
        assertEquals("已关注态点击应触发回调", 2, clicks)
    }
}
