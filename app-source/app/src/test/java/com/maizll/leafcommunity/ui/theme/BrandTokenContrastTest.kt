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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 品牌色令牌（第六档 brandTextOnSoft + 统一品牌文字色算法）单测。
 *
 * 运行器说明：必须用 Robolectric（@RunWith(AndroidJUnit4)）。
 * 原因：McmColors.setBrand() 内部调用 android.graphics.Color.parseColor()，
 * 而 app/build.gradle.kts 未开 testOptions.unitTests.returnDefaultValues，
 * 纯 JUnit 下 android.jar stub 会直接抛 "Method parseColor in android.graphics.Color not mocked"。
 * Robolectric 提供真实实现，才能真正调用 setBrand() 走完整派生逻辑。
 *
 * 对比度口径：与 Tokens.kt luminance()/contrast() 一致
 * （阈值 0.03928、2.4 次幂、权重 0.2126/0.7152/0.0722），与 H5 mcm.js relLum() 同口径。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandTokenContrastTest {

    /** 自定义色样本：覆盖冷色、暖色、深色、高饱和各档。 */
    private val customColors = listOf(
        "#7FD8FF", "#8E1B2E", "#1F9EE4", "#0D982E", "#997F5C",
        "#C2764D", "#C935F6", "#00AA55", "#1E88E5",
    )

    @After
    fun tearDown() {
        // 复位全局令牌，避免污染其它测试类（与 AppConfig.resetForTest() 同款做法）
        McmColors.dark = false
        McmColors.setBrand("#FF2442")
    }

    // ── 工具：与 Tokens.kt / H5 mcm.js 同口径 ─────────────────────────────

    private fun luminance(c: Color): Float {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    private fun hex(c: Color): String = String.format("#%06X", 0xFFFFFF and c.toArgb())

    // ── 1) 默认色派生档位锁定（A1）───────────────────────────────────────

    @Test
    fun defaultBrand_derivedRamp_matchesContract() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertEquals(0xFFDB1F39.toInt(), McmColors.brandPress.toArgb())
        assertEquals(0xFFFF3A55.toInt(), McmColors.brandVivid.toArgb())
        assertEquals(0xFFFFE9EC.toInt(), McmColors.brandSoft.toArgb())
    }

    // ── 2) 默认色下第五档 / 第六档取值（A2）──────────────────────────────

    @Test
    fun defaultBrand_textRamps_areContractConstants() {
        McmColors.setBrand("#FF2442")
        assertEquals(0xFFD81B33.toInt(), McmColors.brandText.toArgb())
        assertEquals(0xFFC2182E.toInt(), McmColors.brandTextOnSoft.toArgb())
    }

    // ── 3) 第六档在品牌浅底上对比度达标（≥4.5）───────────────────────────

    @Test
    fun defaultBrand_textOnSoft_contrastOnBrandSoft_isAtLeast4_5() {
        McmColors.setBrand("#FF2442")
        val cr = contrast(McmColors.brandTextOnSoft, McmColors.brandSoft)
        // 实测 5.2306（#C2182E on #FFE9EC）
        assertTrue("实际对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        // 同时记录：第五档 #D81B33 在同一底上只有 4.3931，不达标 —— 这正是新增第六档的原因
        val fifth = contrast(McmColors.brandText, McmColors.brandSoft)
        assertTrue("第五档实测 $fifth 应 < 4.5（说明第六档的必要性）", fifth < 4.5f)
    }

    // ── 4) 自定义色下两档文字色在品牌浅底上都达标（旧 PageLight 基准会漏判）──

    @Test
    fun customBrand_textRamps_contrastOnBrandSoft_isAtLeast4_5() {
        for (hexColor in customColors) {
            assertTrue("setBrand($hexColor) 应成功", McmColors.setBrand(hexColor))
            val onSoft = contrast(McmColors.brandTextOnSoft, McmColors.brandSoft)
            val onPage = contrast(McmColors.brandText, McmColors.brandSoft)
            assertTrue("$hexColor brandTextOnSoft 对比度 $onSoft 应 ≥ 4.5", onSoft >= 4.5f)
            assertTrue("$hexColor brandText 对比度 $onPage 应 ≥ 4.5", onPage >= 4.5f)
        }
    }

    // ── 5) 跨端 hex 一致性：App 派生结果 vs H5 brandTextFor() 同公式 ──────

    @Test
    fun customBrand_text_matchesH5BrandTextFor_withinOneUnit() {
        for (hexColor in customColors) {
            assertTrue(McmColors.setBrand(hexColor))
            val appText = hex(McmColors.brandText)
            val jsText = h5BrandTextFor(hexColor)
            val diff = maxOf(
                absChannel(appText, 0, jsText, 0),
                absChannel(appText, 1, jsText, 1),
                absChannel(appText, 2, jsText, 2),
            )
            // 允许 ±1/255：Compose 浮点 lerp 与 JS Math.round 取整口径差一位。
            // 实测 9 色中 4 色差 1（#7FD8FF / #1F9EE4 / #C2764D / #1E88E5），5 色差 0。
            assertTrue("$hexColor App=$appText H5=$jsText 差 $diff 应 ≤ 1", diff <= 1)
        }
    }

    /** 取 hex 字符串第 i 个通道（0=R,1=G,2=B）。 */
    private fun absChannel(a: String, i: Int, b: String, j: Int): Int {
        val av = a.substring(1 + i * 2, 3 + i * 2).toInt(16)
        val bv = b.substring(1 + j * 2, 3 + j * 2).toInt(16)
        return kotlin.math.abs(av - bv)
    }

    // ── H5 侧算法复刻（mcm.js mixHex / relLum / ensureContrast / brandTextFor）──

    /** mcm.js mixHex(hex, base, pct)：pct 是第一个参数的占比。 */
    private fun mixHex(hexColor: String, base: String, pct: Double): String {
        val p = pct / 100.0
        val out = (0..2).joinToString("") { i ->
            val c = hexColor.substring(1 + i * 2, 3 + i * 2).toInt(16)
            val t = base.substring(1 + i * 2, 3 + i * 2).toInt(16)
            val v = Math.floor(c * p + t * (1 - p) + 0.5).toInt()
            String.format("%02X", v)
        }
        return "#$out"
    }

    private fun h5RelLum(hexColor: String): Double {
        fun ch(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch(hexColor.substring(1, 3).toInt(16)) +
            0.7152 * ch(hexColor.substring(3, 5).toInt(16)) +
            0.0722 * ch(hexColor.substring(5, 7).toInt(16))
    }

    private fun h5Contrast(a: String, b: String): Double {
        val la = h5RelLum(a)
        val lb = h5RelLum(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun h5EnsureContrast(fg: String, bg: String): String {
        if (h5Contrast(fg, bg) >= 4.5) return fg
        for (i in 1..24) {
            val out = mixHex(fg, "#000000", 100.0 - i / 24.0 * 100.0)
            if (h5Contrast(out, bg) >= 4.5) return out
        }
        return "#000000"
    }

    /** mcm.js brandTextBaseBg()：派生 soft 与 #FFE9EC 中相对亮度更低者。 */
    private fun h5BrandTextBaseBg(brand: String): String {
        val soft = mixHex(brand, "#FFFFFF", 10.0)
        return if (h5RelLum(soft) < h5RelLum("#FFE9EC")) soft else "#FFE9EC"
    }

    /** mcm.js brandTextFor()：默认色直接返回 #D81B33，自定义色走 start + ensureContrast。 */
    private fun h5BrandTextFor(brand: String): String {
        if (brand.equals("#FF2442", ignoreCase = true)) return "#D81B33"
        val start = mixHex(brand, "#7D0610", 70.0)
        return h5EnsureContrast(start, h5BrandTextBaseBg(brand))
    }
}
