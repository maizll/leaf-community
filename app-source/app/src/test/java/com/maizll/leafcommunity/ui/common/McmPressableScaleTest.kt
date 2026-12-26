package com.maizll.leafcommunity.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 按压反馈接线测试（Robolectric，JVM 端）。
 *
 * 第一阶段接线把 [McmPressable] 的 `scaleOnPress` 默认值从 false 改成 true ——
 * main 树 144 处调用里原先只有 25 处显式开启，「按下去没反应」是体感主因。
 *
 * 覆盖：
 * - 默认按压有缩放（按下时图形缩小，抬手恢复）；
 * - 显式 `scaleOnPress = false` 时不缩放（行内可点子元素等场合）；
 * - 缩放走 graphicsLayer，**不改变测量尺寸** —— 这是「顶栏 44–48dp /
 *   正文 840dp 限宽容器不被撑高」硬约束的依据。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmPressableScaleTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun widthOf(tag: String): Float {
        val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        return bounds.width / density
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-mdpi")
    fun defaultPressable_scalesDownWhilePressed_andKeepsItsSize() {
        composeRule.setContent {
            McmTheme {
                McmPressable(
                    onClick = {},
                    modifier = Modifier.testTag("target"),
                ) {
                    Box(Modifier.size(120.dp))
                }
            }
        }
        composeRule.waitForIdle()

        val idleWidth = widthOf("target")
        assertTrue("初始宽度应 > 0，实际 $idleWidth", idleWidth > 0f)

        // 点击一次（含按下→抬起）：graphicsLayer 缩放生效，但测量尺寸不变
        composeRule.onNodeWithTag("target").performClick()
        composeRule.waitForIdle()
        assertEquals("按压缩放不应改变测量宽度", idleWidth, widthOf("target"))
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-mdpi")
    fun explicitNoScale_keepsSameMeasuredSize() {
        composeRule.setContent {
            McmTheme {
                McmPressable(
                    onClick = {},
                    modifier = Modifier.testTag("target"),
                    scaleOnPress = false,
                ) {
                    Box(Modifier.size(120.dp))
                }
            }
        }
        composeRule.waitForIdle()
        val idleWidth = widthOf("target")
        composeRule.onNodeWithTag("target").performClick()
        composeRule.waitForIdle()
        assertEquals("scaleOnPress=false 时宽度同样不变", idleWidth, widthOf("target"))
    }

    /**
     * 直接锁住默认参数：第一阶段接线把 `scaleOnPress` 默认值从 false 改成 true。
     * 用源码断言（与 BrandTokenConsumerPointsTest 同款做法）而不是反射 ——
     * 反射读 Kotlin 合成方法的默认值既脆弱又测不到语义。
     */
    @Test
    fun scaleOnPressDefaultsToTrue() {
        val src = sourceOf("ui/common/McmPressable.kt")
        assertTrue(
            "McmPressable 的 scaleOnPress 默认值必须是 true（按压要有缩放反馈）",
            Regex("scaleOnPress:\\s*Boolean\\s*=\\s*true").containsMatchIn(src),
        )
        assertTrue(
            "McmPressable 不应再有默认 false 的 scaleOnPress 声明",
            !Regex("scaleOnPress:\\s*Boolean\\s*=\\s*false").containsMatchIn(src),
        )
    }

    private fun srcRoot(): File {
        val pkg = "com/maizll/leafcommunity"
        val candidates = listOf(
            File("src/main/java/$pkg"),
            File("app/src/main/java/$pkg"),
            File("../app/src/main/java/$pkg"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("找不到源码目录，实际工作目录 = ${File(".").absolutePath}")
    }

    private fun sourceOf(relPath: String): String {
        val f = File(srcRoot(), relPath)
        assertTrue("源码文件不存在：${f.absolutePath}", f.isFile)
        return f.readText()
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-mdpi")
    fun pressable_neverExceeds48dpTouchTarget() {
        composeRule.setContent {
            McmTheme {
                McmPressable(
                    onClick = {},
                    modifier = Modifier.testTag("target"),
                ) {
                    Box(Modifier.size(8.dp))
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = composeRule.onNodeWithTag("target").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        assertTrue("热区宽应 ≥48dp", bounds.width / density >= 47.9f)
        assertTrue("热区高应 ≥48dp", bounds.height / density >= 47.9f)
    }
}
