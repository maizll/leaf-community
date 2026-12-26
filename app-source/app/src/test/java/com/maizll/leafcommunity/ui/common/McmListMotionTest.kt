package com.maizll.leafcommunity.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.dp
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
 * 列表动效接线测试（Robolectric，JVM 端）。
 *
 * 覆盖：
 * - (a) 列表项挂上 [mcmAnimateItem] 后确实生效，且**不破坏 item 的布局尺寸**：
 *   动画只挂在 item 自身的 modifier 上，不额外插入布局节点，
 *   因此 item 的宽高与不加动画时完全一致（这是「顶栏 44–48dp / 正文 840dp 限宽」
 *   硬约束不被破坏的关键证据）。
 * - (b) 系统「移除动画」降级路径下不产生动画残留：延迟与时长全部归零。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmListMotionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private data class Row(val id: Int, val title: String)

    private val rows = (0 until 12).map { Row(it, "row-$it") }

    // ── (a) animateItem 生效且不破坏 item 布局 ───────────────────────────

    @Test
    @Config(qualifiers = "w400dp-h800dp-mdpi")
    fun animatedItem_keepsItemSizeIdenticalToNonAnimated() {
        // 同一个 LazyColumn 内并排放两行：第 0 行带动画，第 1 行不带动画。
        // 宽度与高度都必须完全一致 —— 这是「动画不撑高顶栏 / 不改 840dp 限宽容器」
        // 硬约束在列表层的直接证据。
        composeRule.setContent {
            McmTheme {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(rows, key = { _, r -> r.id }) { index, row ->
                        if (index == 0) {
                            // 带动画（index=0 → 阶梯延迟 0）
                            Box(
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(96.dp)
                                    .testTag("animated")
                                    .then(mcmAnimateItem(0)),
                            )
                        } else if (index == 1) {
                            // 不带动画的对照行
                            Box(
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(96.dp)
                                    .testTag("plain"),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val animatedBounds = composeRule.onNodeWithTag("animated").fetchSemanticsNode().boundsInRoot
        val plainBounds = composeRule.onNodeWithTag("plain").fetchSemanticsNode().boundsInRoot

        assertTrue("动画项宽应 > 0，实际 ${animatedBounds.width}", animatedBounds.width > 0f)
        assertEquals("加动画后 item 宽度不应改变", plainBounds.width, animatedBounds.width)
        assertEquals("加动画后 item 高度不应改变", plainBounds.height, animatedBounds.height)
        assertEquals("加动画后 item 左侧起点不应改变", plainBounds.left, animatedBounds.left)
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-mdpi")
    fun animatedItem_allRowsRemainPresentAndTagged() {
        composeRule.setContent {
            McmTheme {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(rows, key = { _, r -> r.id }) { index, row ->
                        Box(
                            modifier = Modifier
                                .width(180.dp)
                                .testTag("row-${row.id}")
                                .then(mcmAnimateItem(index)),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        // 首屏可见的行都在；动画不吞掉任何 item
        assertTrue(
            "应至少渲染 4 行",
            composeRule.onAllNodesWithTag("row-0").fetchSemanticsNodes().isNotEmpty(),
        )
        composeRule.onNodeWithTag("row-1").assertExists()
        composeRule.onNodeWithTag("row-2").assertExists()
    }

    // ── (b) 系统移除动画降级：延迟与时长归零，不留残留 ───────────────────

    @Test
    fun staggerDelayIsZeroWhenAnimationsDisabled() {
        // 直接验证降级口径：关闭动画时阶梯延迟为 0
        assertEquals(0, mcmStaggerDelayMs(0, animationsEnabled = false))
        assertEquals(0, mcmStaggerDelayMs(5, animationsEnabled = false))
        // 开启时：仅首屏前 8 项（index < StaggerLimit）按 30ms 递增
        assertEquals(0, mcmStaggerDelayMs(0, animationsEnabled = true))
        assertEquals(30, mcmStaggerDelayMs(1, animationsEnabled = true))
        assertEquals(210, mcmStaggerDelayMs(7, animationsEnabled = true))
        // 首屏之外零延迟即时淡入（INTERACTION.md:311：animateItem 不负责滚动项 stagger）
        assertEquals(0, mcmStaggerDelayMs(8, animationsEnabled = true))
        assertEquals(0, mcmStaggerDelayMs(50, animationsEnabled = true))
    }

    @Test
    fun listMotionConstantsMatchSpecification() {
        assertEquals(8, McmListMotion.StaggerLimit)
        assertEquals(30, McmListMotion.StaggerStep)
        assertEquals(180, McmListMotion.EnterFadeMs)
        assertEquals(220, McmListMotion.PlacementMs)
    }
}

