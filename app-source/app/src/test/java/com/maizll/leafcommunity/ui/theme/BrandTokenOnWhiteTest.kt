package com.maizll.leafcommunity.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 第七档「白字承载档」（brandOnWhite）单测。
 *
 * 问题：品牌渐变卡（签到卡 / 会员卡）用 brand → brandVivid 渐变承载白字，
 * 而默认品牌色 #FF2442 上纯白只有 3.767、半透明白字（85%）只有 3.19 —— 全部 < 4.5。
 *
 * 定稿算法（Tokens.kt ensureWhiteOnBrand）：
 *   base = brandPress（品牌 86% + 黑 14%）
 *   取**最浅**的一档 v = mixSrgb(base, Black, i/24)，使「白字 85% 叠加在 v 上」的合成色
 *   与 v 的对比度 ≥ 4.5；默认色走契约常量 #C01B32，渐变深端 = mixSrgb(brandOnWhite, Black, 0.14)。
 *
 * 承载档的实测值（9 色）：
 *   #C01B32 / #406C80 / #7A1728 / #156C9B / #0A7824 / #796449 / #92593A / #9E2AC2 / #00743A / #1766AC
 *
 * 叠加约束（对应 UI 真实结构）：
 *   HeroChip 底 = 承载档上叠黑 20%（原来是叠白 20%，白字压白底必然不达标）
 *   图标圆底   = 承载档上叠黑 18%（原来是叠白 18%）
 *   白色装饰光斑只落在圆角卡片右上 / 左下角，与直接压在承载档上的文字不重叠（见报告几何说明）。
 *
 * 运行器必须是 Robolectric（@RunWith(AndroidJUnit4)）：McmColors.setBrand() 内部调用
 * android.graphics.Color.parseColor()，纯 JUnit 下 android.jar stub 会抛 "not mocked"。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandTokenOnWhiteTest {

    /**
     * 期望值唯一来源：品牌色真值表 tools/brand-token-expected.json
     * （由 tools/gen-brand-token-expected.js 直接 eval H5 mcm.js 真实函数体生成）。
     * 本文件不再持有第二份硬编码表 —— 找不到真值表或缺字段会直接抛异常。
     */
    private val cases: List<BrandTruthTable.BrandCase> by lazy { BrandTruthTable.cases() }

    @After
    fun tearDown() {
        McmColors.dark = false
        McmColors.setBrand("#FF2442")
    }

    // ── 工具（与 Tokens.kt 同口径）──────────────────────────────────────

    private fun luminance(c: Color): Float {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    private fun hex(c: Color): String = String.format("#%06X", 0xFFFFFF and c.toArgb())

    /** 与 Tokens.kt mixSrgb 同口径：a*(1-f) + b*f。 */
    private fun mixSrgb(a: Color, b: Color, f: Float): Color {
        fun mix(x: Float, y: Float) = x * (1f - f) + y * f
        return Color(mix(a.red, b.red), mix(a.green, b.green), mix(a.blue, b.blue))
    }

    /** 半透明前景合成：fg 以 alpha 叠在 bg 上（sRGB 通道口径）。 */
    private fun over(bg: Color, fg: Color, alpha: Float): Color =
        mixSrgb(bg, fg, alpha)

    private fun diffChannels(a: String, b: String): Int {
        var worst = 0
        for (i in 0..2) {
            val av = a.substring(1 + i * 2, 3 + i * 2).toInt(16)
            val bv = b.substring(1 + i * 2, 3 + i * 2).toInt(16)
            worst = max(worst, abs(av - bv))
        }
        return worst
    }

    /**
     * 已知 float32 边界差名单（Kotlin Compose float32 与 JS double 的取整边界）。
     * 只有这些 (brand, 字段) 允许差恰好 = 1；名单外任何 Δ>0 都直接失败 —— 这样才能抓住真实漂移。
     */
    private val knownFloat32Edge = setOf(
        "#7FD8FF" to "brandOnWhite",
        "#7FD8FF" to "brandOnWhiteDeep",
        "#0D982E" to "brandOnWhite",
        "#0D982E" to "brandOnWhiteDeep",
        "#997F5C" to "brandOnWhite",
        "#C2764D" to "brandOnWhite",
        "#C935F6" to "brandOnWhite",
        "#C935F6" to "brandOnWhiteDeep",
        "#1E88E5" to "brandOnWhiteDeep",
    )

    /**
     * 逐字相等（Δ=0）；仅已知 float32 边界差名单内的 (brand, 字段) 允许恰好 Δ=1。
     */
    private fun assertOne(color: String, what: String, actual: String, expected: String) {
        val d = diffChannels(actual, expected)
        if (d == 0) return
        val allowed = (color to what) in knownFloat32Edge
        assertTrue(
            "$color $what 实测 $actual，期望 $expected，差 $d" +
                if (allowed) "（已知 float32 边界差，名单内允许恰好 1）" else "（不在已知边界差名单内，属真实漂移）",
            allowed && d == 1,
        )
    }

    /** 宽松断言：允许 Δ≤1（仅用于 Kotlin 内部自洽性比较，不用于真值表比对）。 */
    private fun assertWithinOne(color: String, what: String, actual: String, expected: String) {
        val d = diffChannels(actual, expected)
        assertTrue("$color $what 实测 $actual，复算 $expected，差 $d 应 ≤ 1", d <= 1)
    }

    /** 独立复算「最浅达标档」，用来锁算法本身而不只是锁数值表。 */
    private fun shallowestWhiteOnBrand(press: Color, alpha: Float = 0.85f): Color {
        for (i in 0..24) {
            val v = mixSrgb(press, Color.Black, i / 24f)
            if (contrast(over(v, Color.White, alpha), v) >= 4.5f) return v
        }
        return Color.Black
    }

    // ── 1) 默认色走契约常量 ─────────────────────────────────────────────

    @Test
    fun defaultBrand_onWhite_isContractConstant() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertEquals("#C01B32", hex(McmColors.brandOnWhite))
        assertEquals("#A5172B", hex(McmColors.brandOnWhiteDeep))
        // 承载档必须比按压档更深（否则白字仍不达标）
        assertTrue(
            "承载档亮度应 ≤ brandPress 亮度",
            luminance(McmColors.brandOnWhite) <= luminance(McmColors.brandPress) + 1e-6f,
        )
    }

    // ── 1b) brandFill 已改指白字承载档 ─────────────────────────────────

    @Test
    fun brandFill_pointsTo_onWhiteCarrier() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertEquals(
            "brandFill 必须与 brandOnWhite 同值（白字承载档）",
            hex(McmColors.brandOnWhite),
            hex(McmColors.brandFill),
        )
        // 承载档压白字 ≥4.5；旧值 brandPress 只有 4.9214，余量不足
        val cr = contrast(Color.White, McmColors.brandFill)
        assertTrue("brandFill 上纯白对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        // 且必须比旧承载更暗（承载档不应比 brandPress 亮）
        assertTrue(
            "brandFill 亮度应 ≤ brandPress 亮度",
            luminance(McmColors.brandFill) <= luminance(McmColors.brandPress) + 1e-6f,
        )
        // 自定义色下同样指向承载档
        assertTrue(McmColors.setBrand("#1F9EE4"))
        assertEquals(hex(McmColors.brandOnWhite), hex(McmColors.brandFill))
    }

    // ── 2) 9 色：承载档 / 渐变深端取值 ─────────────────────────────────

    @Test
    fun allBrands_onWhiteAndDeep_matchTable() {
        for (e in cases) {
            assertTrue("setBrand(${e.brand}) 应成功", McmColors.setBrand(e.brand))
            assertOne(e.brand, "brandPress", hex(McmColors.brandPress), e.press)
            assertOne(e.brand, "brandOnWhite", hex(McmColors.brandOnWhite), e.onWhite)
            assertOne(e.brand, "brandOnWhiteDeep", hex(McmColors.brandOnWhiteDeep), e.onWhiteDeep)
        }
    }

    // ── 3) 承载档 = 最浅达标档（锁算法，抓「压到最后一档 / 退回 brandPress」）──

    @Test
    fun allBrands_onWhite_isShallowestPassingStep() {
        for (e in cases) {
            assertTrue(McmColors.setBrand(e.brand))
            val expect = shallowestWhiteOnBrand(McmColors.brandPress)
            // 这里比的是「Kotlin 自己复算的最浅达标档」与「Kotlin 实现产出的承载档」，
            // 属算法自洽性检查（两端同为 Kotlin float32），与真值表数值口径不同 → 用 Δ≤1 的宽松断言。
            assertWithinOne(e.brand, "brandOnWhite(最浅达标档)", hex(McmColors.brandOnWhite), hex(expect))
            // 且必须真的达标（半透明白字 85%）
            val on = over(McmColors.brandOnWhite, Color.White, 0.85f)
            val cr = contrast(on, McmColors.brandOnWhite)
            assertTrue("${e.brand} 承载档白字 85% 对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        }
    }

    // ── 4) 承载档 / 渐变深端承载白字：裸白、85%、90% 全部 ≥4.5 ─────────

    @Test
    fun allBrands_whiteText_onCarrier_and_onDeepEnd_atLeast4_5() {
        for (e in cases) {
            assertTrue(McmColors.setBrand(e.brand))
            val carrier = McmColors.brandOnWhite
            val deep = McmColors.brandOnWhiteDeep
            for (alpha in listOf(1.0f, 0.90f, 0.85f)) {
                val cr = contrast(over(carrier, Color.White, alpha), carrier)
                assertTrue("${e.brand} 承载档白字 alpha=$alpha 对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
                val crd = contrast(over(deep, Color.White, alpha), deep)
                assertTrue("${e.brand} 渐变深端白字 alpha=$alpha 对比度 $crd 应 ≥ 4.5", crd >= 4.5f)
            }
            // 渐变深端必须不浅于承载档（更深 ⇒ 白字对比更高）
            assertTrue(
                "${e.brand} 渐变深端亮度应 ≤ 承载档亮度",
                luminance(deep) <= luminance(carrier) + 1e-6f,
            )
        }
    }

    // ── 5) HeroChip / 图标圆底：叠深色后白字仍 ≥4.5（叠白底必然不达标）──

    @Test
    fun allBrands_heroChip_and_iconCircle_whiteText_atLeast4_5() {
        for (e in cases) {
            assertTrue(McmColors.setBrand(e.brand))
            val carrier = McmColors.brandOnWhite
            // 最坏几何：文字同时压在白色装饰光斑（白 10%）上
            val onBlob = over(carrier, Color.White, 0.10f)
            // HeroChip 底 = 承载档（或光斑）上叠黑 20%
            val chip = over(onBlob, Color.Black, 0.20f)
            val crChip = contrast(over(chip, Color.White, 0.85f), chip)
            assertTrue("${e.brand} HeroChip 白字 85% 对比度 $crChip 应 ≥ 4.5", crChip >= 4.5f)
            // 图标圆底 = 叠黑 18%，图标属非文本，阈值 3.0
            val icon = over(onBlob, Color.Black, 0.18f)
            val crIcon = contrast(Color.White, icon)
            assertTrue("${e.brand} 图标圆底白图标对比度 $crIcon 应 ≥ 3.0", crIcon >= 3.0f)
        }
    }

    // ── 6) 源码覆盖：签到卡 / 会员卡必须真的用承载档（抓「改了令牌没换页面」）──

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
    fun checkinAndVip_useOnWhiteCarrier_and_darkOverlay() {
        val checkin = sourceOf("ui/profile/CheckinScreen.kt")
        val vip = sourceOf("ui/profile/VipScreen.kt")

        for ((name, src) in listOf("CheckinScreen" to checkin, "VipScreen" to vip)) {
            assertTrue(
                "$name 应使用承载档渐变 brandOnWhiteDeep → brandOnWhite",
                src.contains("McmColors.brandOnWhiteDeep") && src.contains("McmColors.brandOnWhite"),
            )
            assertTrue(
                "$name 不应再直接用 brand/brandVivid 承载白字",
                !src.contains("listOf(McmColors.brand, McmColors.brandVivid)"),
            )
        }

        // HeroChip / 图标圆底：白字承载必须叠深色，不能叠白色
        assertTrue(
            "CheckinScreen HeroChip 应叠黑 20%（叠白 20% 时白字必然 <4.5）",
            checkin.contains("Color.Black.copy(alpha = 0.20f)"),
        )
        assertTrue(
            "CheckinScreen 图标圆底应叠黑 18%",
            checkin.contains("Color.Black.copy(alpha = 0.18f)"),
        )
        assertTrue(
            "CheckinScreen 不应再用白色半透明承载白字",
            !checkin.contains("Color.White.copy(alpha = 0.20f)") &&
                !checkin.contains("Color.White.copy(alpha = 0.18f)"),
        )
        assertTrue(
            "VipScreen 图标圆底应叠黑 18%",
            vip.contains("Color.Black.copy(alpha = 0.18f)"),
        )
        // 会员卡上的小按钮（12sp 白字）也必须用承载档，不能用裸 brand
        assertTrue(
            "VipScreen 兑换按钮应改用 brandOnWhite 承载白字",
            vip.contains(".background(McmColors.brandOnWhite)"),
        )
    }
}
