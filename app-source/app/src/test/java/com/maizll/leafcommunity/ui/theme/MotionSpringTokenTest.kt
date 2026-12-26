package com.maizll.leafcommunity.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 动效接线第一阶段：弹簧令牌规格测试（纯 JVM，无需 Robolectric）。
 *
 * 锁住三件事：
 * 1. 弹簧档位的取值符合规格（阻尼比 / 刚度），不被人悄悄改回 tween；
 * 2. 系统「移除动画」时弹簧降级为 tween，不留残留动画；
 * 3. 既有令牌取值未被本轮改动（令牌层既有取值不动是硬约束）。
 */
class MotionSpringTokenTest {

    // ── (c) spring 令牌取值符合规格 ───────────────────────────────────────

    @Test
    fun bounce_usesSpringWithSpecifiedDampingAndStiffness() {
        val spec = McmMotion.bounce<Float>()
        assertTrue("bounce 应为弹簧规格，实际 ${spec::class.simpleName}", spec is SpringSpec<*>)
        val spring = spec as SpringSpec<*>
        assertEquals(McmMotion.SpringBounceDamping, spring.dampingRatio, 0.0001f)
        assertEquals(McmMotion.SpringBounceStiffness, spring.stiffness, 0.0001f)
    }

    @Test
    fun critical_usesSpringWithSpecifiedDampingAndStiffness() {
        val spec = McmMotion.critical<Float>()
        assertTrue("critical 应为弹簧规格，实际 ${spec::class.simpleName}", spec is SpringSpec<*>)
        val spring = spec as SpringSpec<*>
        assertEquals(McmMotion.SpringCriticalDamping, spring.dampingRatio, 0.0001f)
        assertEquals(McmMotion.SpringCriticalStiffness, spring.stiffness, 0.0001f)
    }

    @Test
    fun confirm_usesSpringWithSpecifiedDampingAndStiffness() {
        val spec = McmMotion.confirm<Float>()
        assertTrue("confirm 应为弹簧规格，实际 ${spec::class.simpleName}", spec is SpringSpec<*>)
        val spring = spec as SpringSpec<*>
        assertEquals(McmMotion.SpringConfirmDamping, spring.dampingRatio, 0.0001f)
        assertEquals(McmMotion.SpringConfirmStiffness, spring.stiffness, 0.0001f)
    }

    @Test
    fun springDampingRatiosAreOrderedBounceMostElastic() {
        // 回弹档 < 确认档 < 临界档：阻尼比越小越「弹」
        assertTrue(
            "bounce 应比 confirm 更弹",
            McmMotion.SpringBounceDamping < McmMotion.SpringConfirmDamping,
        )
        assertTrue(
            "confirm 应比 critical 更弹",
            McmMotion.SpringConfirmDamping < McmMotion.SpringCriticalDamping,
        )
        assertEquals(1f, McmMotion.SpringCriticalDamping, 0.0001f)
    }

    // ── (b) 系统移除动画降级：不产生动画残留 ─────────────────────────────

    @Test
    fun springFallsBackToTweenWhenAnimationsDisabled() {
        val spec = McmMotion.bounce<Float>(visible = false)
        assertTrue("关闭动画时应降级为 tween，实际 ${spec::class.simpleName}", spec is TweenSpec)
        val tween = spec as TweenSpec<Float>
        assertEquals(McmMotion.State, tween.durationMillis)
    }

    @Test
    fun criticalAndConfirmAlsoFallBackToTweenWhenAnimationsDisabled() {
        assertTrue(McmMotion.critical<Float>(visible = false) is TweenSpec)
        assertTrue(McmMotion.confirm<Float>(visible = false) is TweenSpec)
    }

    @Test
    fun durationHelperZeroesOutWhenAnimationsDisabled() {
        assertEquals(0, McmMotion.duration(McmMotion.Page, animationsEnabled = false))
        assertEquals(McmMotion.Page, McmMotion.duration(McmMotion.Page, animationsEnabled = true))
    }

    // ── 既有令牌取值未被本轮改动（硬约束） ───────────────────────────────

    @Test
    fun legacyMotionTokensKeepTheirValues() {
        assertEquals(120, McmMotion.Press)
        assertEquals(160, McmMotion.State)
        assertEquals(180, McmMotion.Exit)
        assertEquals(220, McmMotion.Enter)
        assertEquals(300, McmMotion.Page)
        assertEquals(30, McmMotion.Stagger)
        assertEquals(1200, McmMotion.Shimmer)
        assertEquals(280, McmMotion.LikeBurst)
    }

    @Test
    fun legacyTweenFactoriesKeepTheirDurations() {
        assertEquals(McmMotion.State, (McmMotion.standard<Float>() as TweenSpec).durationMillis)
        assertEquals(McmMotion.Page, (McmMotion.emphasized<Float>() as TweenSpec).durationMillis)
        assertEquals(McmMotion.Exit, (McmMotion.accelerate<Float>() as TweenSpec).durationMillis)
    }

    // ── 触觉事件枚举覆盖本轮接线到的场景 ────────────────────────────────

    @Test
    fun hapticEventsCoverTheWiredScenarios() {
        // 本轮接线实际用到的触觉：Tab 切换、提交成功 / 失败
        assertEquals(McmHapticKind.Light, McmHapticEvent.TabSwitch.kind)
        assertEquals(McmHapticKind.Confirm, McmHapticEvent.SubmitSuccess.kind)
        assertEquals(McmHapticKind.Reject, McmHapticEvent.SubmitFailure.kind)
    }

    // ── LikeBurst 令牌必须被 burst 组件真实消费（修正②：此前零代码引用）────

    @Test
    fun likeBurstTokenIsConsumedByBurstComponents() {
        val like = sourceOf("ui/common/McmLikeButton.kt")
        val box = sourceOf("ui/common/McmDoubleTapBox.kt")
        assertTrue("McmLikeButton 必须消费 McmMotion.LikeBurst（回落段定长）", like.contains("McmMotion.LikeBurst"))
        assertTrue("McmDoubleTapBox 必须消费 McmMotion.LikeBurst（回落与淡出定长）", box.contains("McmMotion.LikeBurst"))
        assertTrue(
            "McmDoubleTapBox 不得再写死 durationMillis = 100（淡出已统一到 LikeBurst）",
            !Regex("durationMillis\\s*=\\s*100").containsMatchIn(box),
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
            ?: error("找不到源码目录，实际工作目录 = " + File(".").absolutePath)
    }

    private fun sourceOf(relPath: String): String {
        val f = File(srcRoot(), relPath)
        assertTrue("源码文件不存在：" + f.absolutePath, f.isFile)
        return f.readText()
    }

    @Suppress("UNUSED_VARIABLE")
    private fun unusedTypeAnchor(spec: FiniteAnimationSpec<Float>) = spec
}
