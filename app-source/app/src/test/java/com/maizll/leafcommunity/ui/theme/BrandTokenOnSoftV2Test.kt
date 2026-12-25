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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 第六档（brandTextOnSoft）自定义色语义修正 —— 定稿公式单测。
 *
 * 定稿公式（与 H5 mcm.js 同步，唯一真值）：
 *   start  = 70% 品牌 + 30% #7D0610              （第五、六档共用同一起点）
 *   base2  = { soft10% , #FFE9EC } 中亮度更低者   （第五档基准底）
 *   base3  = { soft10% , chip12% , #FFE9EC } 中亮度更低者（第六档基准底）
 *   text5  = ensureContrast(start, base2)
 *   text6  = ensureContrast(start, base3)
 * 不变式：base3 ≤ base2 ⇒ text6 亮度 ≤ text5 亮度 ⇒ 第六档永远不浅于第五档。
 *
 * 期望值来源：node 跑 H5 mcm.js 同公式（mixHex 用 (pct/100) 与 ((100-pct)/100) 分量计算，
 * 避开 1-x 的浮点表示误差），9 色与 App Robolectric 实测逐字相同。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandTokenOnSoftV2Test {

    /**
     * 9 个自定义色的定稿期望表。
     * 顺序：vivid / press / soft / text5 / text6。
     * 默认品牌色 #FF2442 走契约常量分支（#FF3A55 / #DB1F39 / #FFE9EC / #D81B33 / #C2182E）。
     */
    private data class Expect(
        val color: String,
        val vivid: String,
        val press: String,
        val soft: String,
        val text5: String,
        val text6: String,
    )

    private val expects = listOf(
        Expect("#7FD8FF", "#8CDCFF", "#6DBADB", "#F2FBFF", "#596C82", "#596C82"),
        Expect("#8E1B2E", "#993243", "#7A1728", "#F4E8EA", "#891525", "#891525"),
        Expect("#1F9EE4", "#35A8E7", "#1B88C4", "#E9F5FC", "#396B9D", "#396B9D"),
        Expect("#0D982E", "#25A243", "#0B8328", "#E7F5EA", "#2F6C25", "#2F6C25"),
        Expect("#997F5C", "#A38C6C", "#846D4F", "#F5F2EF", "#915B45", "#915B45"),
        Expect("#C2764D", "#C8845F", "#A76542", "#F9F1ED", "#A65139", "#A65139"),
        Expect("#C935F6", "#CE49F7", "#AD2ED4", "#FAEBFE", "#B227B1", "#B227B1"),
        Expect("#00AA55", "#1AB366", "#009249", "#E6F7EE", "#267940", "#267940"),
        Expect("#1E88E5", "#3594E8", "#1A75C5", "#E9F3FC", "#3B61A5", "#3B61A5"),
    )

    /**
     * 「chip 底真正起作用」的自定义色：chip12%（品牌 12% + 白 88%）比 brandSoft 与 #FFE9EC 都暗，
     * 于是 base3 ≠ base2，第六档会被 ensureContrast 压到比第五档更深 —— 这一档能证明
     * base3 确实纳入了 chip12%（漏掉 chip 的旧实现在这三个色上对 chip 底只有 4.39~4.46 < 4.5）。
     */
    private data class ChipCase(val color: String, val text5: String, val text6: String, val chip: String)

    private val chipCases = listOf(
        ChipCase("#F420E0", "#C7179B", "#BF1695", "#FEE4FB"),
        ChipCase("#ED367F", "#CB285E", "#C3265A", "#FDE7F0"),
        ChipCase("#F71285", "#D20E62", "#C90D5E", "#FEE3F0"),
    )

    @After
    fun tearDown() {
        McmColors.dark = false
        McmColors.setBrand("#FF2442")
    }

    // ── 工具（与 Tokens.kt / H5 mcm.js 同口径）───────────────────────────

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

    /** chip12% 底 = 品牌 12% + 白 88%，与 H5 mixHex(brand, '#ffffff', 12) 等价。 */
    private fun chipBottom(brand: String): Color {
        val c = Color(android.graphics.Color.parseColor(brand))
        return mixSrgb(c, Color.White, 0.88f)
    }

    private fun diffChannels(a: String, b: String): Int {
        var worst = 0
        for (i in 0..2) {
            val av = a.substring(1 + i * 2, 3 + i * 2).toInt(16)
            val bv = b.substring(1 + i * 2, 3 + i * 2).toInt(16)
            worst = max(worst, abs(av - bv))
        }
        return worst
    }

    // ── 1) 默认色仍走契约常量（第六档公式只作用于自定义色）──────────────

    @Test
    fun defaultBrand_ramps_stayContractConstants() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertEquals("#FF3A55", hex(McmColors.brandVivid))
        assertEquals("#DB1F39", hex(McmColors.brandPress))
        assertEquals("#FFE9EC", hex(McmColors.brandSoft))
        assertEquals("#D81B33", hex(McmColors.brandText))
        assertEquals("#C2182E", hex(McmColors.brandTextOnSoft))
    }

    // ── 2) 自定义色下 vivid / press / soft == H5 mixHex 期望（抓「派生链改回常量」）──

    @Test
    fun customBrand_derivedRamp_matchesH5MixHex() {
        for (e in expects) {
            assertTrue("setBrand(${e.color}) 应成功", McmColors.setBrand(e.color))
            assertOne(e.color, "brandVivid", hex(McmColors.brandVivid), e.vivid)
            assertOne(e.color, "brandPress", hex(McmColors.brandPress), e.press)
            assertOne(e.color, "brandSoft", hex(McmColors.brandSoft), e.soft)
        }
    }

    // ── 3) 自定义色下第六档 == H5 定稿公式期望（抓「第六档语义回退」）──────

    @Test
    fun customBrand_textOnSoft_matchesH5FinalFormula() {
        for (e in expects) {
            assertTrue("setBrand(${e.color}) 应成功", McmColors.setBrand(e.color))
            assertOne(e.color, "brandTextOnSoft", hex(McmColors.brandTextOnSoft), e.text6)
            // 第五档公式未变，也要一起锁定（防止改第六档时误伤第五档）
            assertOne(e.color, "brandText", hex(McmColors.brandText), e.text5)
        }
    }

    // ── 4) 自定义色下第六档对 chip 底（品牌 12% + 白 88%）≥4.5（抓「基准底漏 chip」）──

    @Test
    fun customBrand_textOnSoft_contrastOnChipBase_isAtLeast4_5() {
        for (e in expects) {
            McmColors.setBrand(e.color)
            val cr = contrast(McmColors.brandTextOnSoft, chipBottom(e.color))
            assertTrue("${e.color} 第六档对 chip 底对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        }
        // chip 底真正决定基准底的三例：旧实现（base3 无 chip）在这些色上只有 4.39~4.46
        for (c in chipCases) {
            assertTrue("setBrand(${c.color}) 应成功", McmColors.setBrand(c.color))
            val chip = chipBottom(c.color)
            assertOne(c.color, "chip12%", hex(chip), c.chip)
            val cr = contrast(McmColors.brandTextOnSoft, chip)
            assertTrue("${c.color} 第六档对 chip 底 ${hex(chip)} 对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
            // 第五档（基准底不含 chip）在这些色上对 chip 底不达标 —— 这正是需要第六档的原因
            val cr5 = contrast(McmColors.brandText, chip)
            assertTrue("${c.color} 第五档对 chip 底对比度 $cr5 应 < 4.5（说明第六档的必要性）", cr5 < 4.5f)
        }
    }

    // ── 5) 不变式：第六档永远不浅于第五档（定稿公式的核心语义）────────────

    @Test
    fun customBrand_textOnSoft_isNeverLighterThanText() {
        for (e in expects) {
            McmColors.setBrand(e.color)
            val l5 = luminance(McmColors.brandText)
            val l6 = luminance(McmColors.brandTextOnSoft)
            assertTrue("${e.color} 第六档亮度 $l6 应 ≤ 第五档亮度 $l5", l6 <= l5 + 1e-6f)
        }
        for (c in chipCases) {
            McmColors.setBrand(c.color)
            val l5 = luminance(McmColors.brandText)
            val l6 = luminance(McmColors.brandTextOnSoft)
            assertTrue("${c.color} 第六档亮度 $l6 应 ≤ 第五档亮度 $l5", l6 <= l5 + 1e-6f)
            // chip 底纳入 base3 后，第六档必须真的比第五档更深（证明不是「同式同底」）
            assertTrue(
                "${c.color} chip 底起作用时第六档应深于第五档",
                McmColors.brandTextOnSoft.toArgb() != McmColors.brandText.toArgb(),
            )
            assertOne(c.color, "brandText", hex(McmColors.brandText), c.text5)
            assertOne(c.color, "brandTextOnSoft", hex(McmColors.brandTextOnSoft), c.text6)
        }
    }

    /** 逐字相等（允许 ±1/255 覆盖 Compose float32 与 JS double 的取整差）。 */
    private fun assertOne(color: String, what: String, actual: String, expected: String) {
        val d = diffChannels(actual, expected)
        assertTrue("$color $what 实测 $actual，期望 $expected，差 $d 应 ≤ 1", d <= 1)
    }
}
