package com.maizll.leafcommunity.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
 * 全局正文容器 [McmContentContainer] 的宽度约束测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - 宽屏（1000dp）：正文宽度被限制在 Tokens 的 contentMaxWidth（840dp）并水平居中（左右各 80dp）；
 * - 窄屏（360dp）：自动贴合屏幕，不产生额外边距；
 * - fullBleed = true：播放器/全屏类页面退出限宽，铺满整屏。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmContentContainerTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "w1000dp-h800dp-mdpi")
    fun wideScreen_contentWidthCappedAt840AndCentered() {
        composeRule.setContent {
            McmTheme {
                McmContentContainer(modifier = Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().testTag("inner"))
                }
            }
        }
        val bounds = composeRule.onNodeWithTag("inner").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        assertEquals(840f * density, bounds.width, 1f)
        assertEquals(80f * density, bounds.left, 1f)
        assertEquals(840f * density, bounds.right - 80f * density, 1f)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun narrowScreen_contentMatchesScreenWidth() {
        composeRule.setContent {
            McmTheme {
                McmContentContainer(modifier = Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().testTag("inner"))
                }
            }
        }
        val bounds = composeRule.onNodeWithTag("inner").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        assertEquals(360f * density, bounds.width, 1f)
        assertEquals(0f, bounds.left, 1f)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-mdpi")
    fun fullBleed_skipsMaxWidth() {
        composeRule.setContent {
            McmTheme {
                McmContentContainer(modifier = Modifier.fillMaxSize(), fullBleed = true) {
                    Box(Modifier.fillMaxSize().testTag("inner"))
                }
            }
        }
        val bounds = composeRule.onNodeWithTag("inner").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        assertEquals(1000f * density, bounds.width, 1f)
        assertEquals(0f, bounds.left, 1f)
    }
}
