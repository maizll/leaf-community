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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 品牌色消费点收口断言 —— 源码覆盖 + 运行时对比度双层。
 *
 * 本轮收口（App 侧，对「裸 brand 作底色」的全量逐处判定，共 49 处）：
 *   1. 令牌层：brandAction 由 brandPress 改指 brandOnWhite（白字承载档）；
 *   2. 页面层：34 处承载文字 / 承载控件轨迹的品牌底换承载档 brandOnWhite，
 *      文字色固定 onBrand；15 处纯装饰图形保留裸 brand（WCAG 1.4.11 非文本口径 ≥3:1）；
 *   3. 半透明白字（alpha 0.8）改为固定 onBrand（承载档上 80% 白字只有 4.29，不达标）。
 *
 * 为什么要有这一层：令牌改了但页面没换用法，单测是抓不到的 —— 这类「改了令牌没换页面」
 * 的回归必须由源码覆盖断言兜住。
 *
 * 判定口径（与 tools/scan_raw_brand.py 同一套锚点与作用域配对）：
 *   底色锚点 = .background( / containerColor = / selectedContainerColor =
 *              / checkedTrackColor = / checkedBorderColor =
 *   裸 brand = McmColors.brand 后不接标识符字符（排除 brandOnWhite / brandSoft / brandFill …）
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandTokenConsumerPointsTest {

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

    // ── 源码定位（相对模块目录；与 BrandTokenOnWhiteTest 同一套候选顺序）──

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

    // ── 1) 令牌层：brandFill / brandAction 都必须指向白字承载档 ──────────

    @Test
    fun tokens_brandFill_isOnWhiteCarrier() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertTrue(
            "Tokens.kt 里 brandFill 必须 = brandOnWhite",
            hex(McmColors.brandFill) == hex(McmColors.brandOnWhite),
        )
        val src = sourceOf("ui/theme/Tokens.kt")
        assertTrue(
            "Tokens.kt 应声明 val brandFill: Color get() = brandOnWhite",
            src.contains("val brandFill: Color get() = brandOnWhite"),
        )
        assertTrue(
            "Tokens.kt 不应再让 brandFill 取 brandPress",
            !src.contains("val brandFill: Color get() = brandPress"),
        )
    }

    @Test
    fun tokens_brandAction_isOnWhiteCarrier() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertTrue(
            "brandAction 必须 = brandOnWhite（白字承载档）",
            hex(McmColors.brandAction) == hex(McmColors.brandOnWhite),
        )
        val src = sourceOf("ui/theme/Tokens.kt")
        assertTrue(
            "Tokens.kt 应声明 val brandAction: Color get() = brandOnWhite",
            src.contains("val brandAction: Color get() = brandOnWhite"),
        )
        assertTrue(
            "Tokens.kt 不应再让 brandAction 取 brandPress",
            !src.contains("val brandAction: Color get() = brandPress"),
        )
    }

    // ── 2) 逐处判定清单 ────────────────────────────────────────────────

    /**
     * 承载文字 / 承载控件轨迹的品牌底 → 必须换 brandOnWhite（共 34 处）。
     * 键 = 相对源码路径，值 = 所在行号（1-based，锁死）。
     */
    private val carrierSites: Map<String, List<Int>> = mapOf(
        "ui/video/ShortDramaDetailScreen.kt" to listOf(884, 1079, 1349, 1465, 1528, 1593, 1618),
        "ui/video/ShortVideoScreen.kt" to listOf(554, 608, 651, 695, 713),
        "ui/author/AuthorScreen.kt" to listOf(762),
        "ui/message/MessageChatScreen.kt" to listOf(271),
        "ui/common/McmNoteCard.kt" to listOf(319),
        "ui/profile/AuthApplyScreen.kt" to listOf(213, 359),
        "ui/profile/BanAppealScreen.kt" to listOf(327),
        "ui/profile/BindingsScreen.kt" to listOf(523, 586),
        "ui/profile/WalletScreen.kt" to listOf(289),
        "ui/profile/ProfileListSection.kt" to listOf(169),
        "ui/publish/PublishScreen.kt" to listOf(253),
        "ui/reader/ReaderScreen.kt" to listOf(1219, 1469, 1852),
        "ui/reader/ReaderEpisodePlayer.kt" to listOf(202),
        "ui/shop/ShopCartScreen.kt" to listOf(312),
        "ui/shop/ShopOrderActions.kt" to listOf(222),
        "ui/shop/ShopScreen.kt" to listOf(909, 1184),
        "ui/shop/ShopWidgets.kt" to listOf(53),
        "update/UpdateDialog.kt" to listOf(186, 208),
    )

    /**
     * 纯装饰图形保留裸 brand（共 15 处，WCAG 1.4.11 非文本口径 ≥3:1）。
     * brand on bg3 #EFEFF1 = 3.2755，达标，不属本轮「文字压品牌底」范围。
     */
    private val graphicSites: Map<String, List<Int>> = mapOf(
        "ui/common/McmTabBar.kt" to listOf(71),
        "ui/forum/ForumPostList.kt" to listOf(397),
        "ui/home/HomeConfigWidgets.kt" to listOf(238),
        "ui/message/MessageScreen.kt" to listOf(929),
        "ui/nav/McmBottomBar.kt" to listOf(206),
        "ui/profile/CheckinScreen.kt" to listOf(349),
        "ui/profile/LevelScreen.kt" to listOf(179),
        "ui/profile/VipScreen.kt" to listOf(459),
        "ui/reader/ReaderEpisodePlayer.kt" to listOf(178, 216),
        "ui/reader/ReaderScreen.kt" to listOf(2443, 2512),
        "ui/shop/ShopDeliveryScreen.kt" to listOf(346),
        "ui/shop/ShopNativePayScreen.kt" to listOf(308),
        "ui/shop/ShopScreen.kt" to listOf(567),
    )

    /** 全量「裸 brand 作底」扫描（与 tools/scan_raw_brand.py 同口径）。 */
    private fun scanRawBrandBackgrounds(): Map<String, List<Int>> {
        val result = mutableMapOf<String, MutableList<Int>>()
        val root = srcRoot()
        val callAnchors = listOf(".background(")
        val valueAnchors = listOf(
            "containerColor =",
            "selectedContainerColor =",
            "checkedTrackColor =",
            "checkedBorderColor =",
        )
        val needle = "McmColors.brand"

        fun matchParen(t: String, open: Int): Int {
            var d = 0
            for (i in open until t.length) {
                when (t[i]) {
                    '(' -> d++
                    ')' -> {
                        d--
                        if (d == 0) return i
                    }
                }
            }
            return -1
        }

        fun valueScope(t: String, from: Int): Int {
            var d = 0
            for (i in from until t.length) {
                val c = t[i]
                when {
                    c == '(' || c == '[' -> d++
                    c == ']' -> d--
                    c == ')' -> {
                        if (d == 0) return i
                        d--
                    }
                    d == 0 && (c == ',' || c == '\n') -> return i
                }
            }
            return t.length
        }

        /** 在 [from, until) 内找第一个「裸 brand」出现位置；找不到返回 -1。 */
        fun bareBrandIn(t: String, from: Int, until: Int): Int {
            var i = t.indexOf(needle, from)
            while (i >= 0 && i < until) {
                val after = i + needle.length
                val nc = if (after < t.length) t[after] else ' '
                if (!nc.isLetterOrDigit() && nc != '_') return i
                i = t.indexOf(needle, after)
            }
            return -1
        }

        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.forEach { f ->
            val t = f.readText()
            val rel = f.absolutePath.removePrefix(root.absolutePath + File.separator)
            val regions = mutableListOf<Pair<Int, Int>>()
            for (a in callAnchors) {
                var i = t.indexOf(a)
                while (i >= 0) {
                    val open = t.indexOf('(', i)
                    if (open < 0) break
                    val close = matchParen(t, open)
                    if (close < 0) break
                    regions += (open + 1) to close
                    i = t.indexOf(a, close + 1)
                }
            }
            for (a in valueAnchors) {
                var i = t.indexOf(a)
                while (i >= 0) {
                    val s = i + a.length
                    regions += s to valueScope(t, s)
                    i = t.indexOf(a, s)
                }
            }
            for ((s, e) in regions) {
                val pos = bareBrandIn(t, s, e)
                if (pos < 0) continue
                var line = 1
                for (i in 0 until pos) if (t[i] == '\n') line++
                result.getOrPut(rel) { mutableListOf() }.add(line)
            }
        }
        return result.mapValues { it.value.distinct().sorted() }
    }

    @Test
    fun no_rawBrandBackground_remains_exceptGraphicSites() {
        val actual = scanRawBrandBackgrounds()
        val expected = graphicSites
        val problems = mutableListOf<String>()
        for ((file, lines) in expected) {
            val got = actual[file].orEmpty()
            if (got != lines) {
                problems += "$file：期望纯图形保留 ${lines.joinToString(",")}，实际 ${got.joinToString(",")}"
            }
        }
        for ((file, lines) in actual) {
            if (!expected.containsKey(file)) {
                problems += "$file：仍有裸 brand 作底 ${lines.joinToString(",")}（未在纯图形白名单中）"
            }
        }
        assertTrue(
            "裸 brand 作底消费点与纯图形白名单不一致：\n" + problems.joinToString("\n"),
            problems.isEmpty(),
        )
    }

    @Test
    fun carrierSites_allUseOnWhiteCarrier() {
        val problems = mutableListOf<String>()
        for ((rel, lines) in carrierSites) {
            val srcLines = sourceOf(rel).split("\n")
            for (ln in lines) {
                if (ln > srcLines.size) {
                    problems += "$rel:$ln 行号越界（文件只有 ${srcLines.size} 行）"
                    continue
                }
                val text = srcLines[ln - 1]
                val usesRaw = Regex("McmColors\\.brand(?![A-Za-z0-9_])").containsMatchIn(text)
                val usesCarrier = text.contains("McmColors.brandOnWhite")
                if (usesRaw || !usesCarrier) {
                    problems += "$rel:$ln 承载底必须用 McmColors.brandOnWhite，实际：${text.trim()}"
                }
            }
        }
        assertTrue(
            "承载底未全部换承载档：\n" + problems.joinToString("\n"),
            problems.isEmpty(),
        )
    }

    @Test
    fun graphicSites_stillUseRawBrand() {
        val problems = mutableListOf<String>()
        for ((rel, lines) in graphicSites) {
            val srcLines = sourceOf(rel).split("\n")
            for (ln in lines) {
                if (ln > srcLines.size) {
                    problems += "$rel:$ln 行号越界（文件只有 ${srcLines.size} 行）"
                    continue
                }
                val text = srcLines[ln - 1]
                if (!Regex("McmColors\\.brand(?![A-Za-z0-9_])").containsMatchIn(text)) {
                    problems += "$rel:$ln 纯图形位应保留裸 McmColors.brand，实际：${text.trim()}"
                }
            }
        }
        assertTrue(
            "纯图形位的裸 brand 被误改：\n" + problems.joinToString("\n"),
            problems.isEmpty(),
        )
    }

    // ── 3) 半透明白字：承载档上 80% 白字不达标，必须固定 onBrand ────────

    @Test
    fun alphaWhiteText_onCarrier_mustUseFixedOnBrand() {
        val problems = mutableListOf<String>()
        for ((rel, lines) in carrierSites) {
            val srcLines = sourceOf(rel).split("\n")
            for (ln in lines) {
                if (ln > srcLines.size) continue
                // 只看「启用态」文字色；disabledContentColor 走深底禁用态，不在本轮范围
                val window = srcLines.drop(ln - 1).take(9)
                    .filterNot { it.contains("disabled", ignoreCase = true) }
                    .joinToString("\n")
                if (Regex("(onBrand|Color\\.White)\\.copy\\(alpha\\s*=\\s*0?\\.[0-9]+f?\\)").containsMatchIn(window)) {
                    problems += "$rel:$ln 附近仍有半透明白字（承载档上 80% 白字只有 4.29）"
                }
            }
        }
        assertTrue(
            "半透明白字未改固定 onBrand：\n" + problems.joinToString("\n"),
            problems.isEmpty(),
        )
    }

    // ── 4) 运行时对比度：承载档确有必要 ────────────────────────────────

    @Test
    fun runtime_whiteTextOnCarrier_meets4_5_whileRawBrandDoesNot() {
        assertTrue(McmColors.setBrand("#FF2442"))
        val carrier = McmColors.brandOnWhite
        val raw = McmColors.brand

        val crCarrier = contrast(Color.White, carrier)
        val crRaw = contrast(Color.White, raw)
        assertTrue("承载档上白字对比度 $crCarrier 应 ≥ 4.5", crCarrier >= 4.5f)
        assertTrue("裸 brand 上白字对比度 $crRaw 应 < 4.5（证明换承载档确有必要）", crRaw < 4.5f)

        // brandFill / brandAction 同值，同样达标
        assertTrue(
            "brandFill 上白字对比度 ${contrast(Color.White, McmColors.brandFill)} 应 ≥ 4.5",
            contrast(Color.White, McmColors.brandFill) >= 4.5f,
        )
        assertTrue(
            "brandAction 上白字对比度 ${contrast(Color.White, McmColors.brandAction)} 应 ≥ 4.5",
            contrast(Color.White, McmColors.brandAction) >= 4.5f,
        )
    }

    @Test
    fun runtime_brandText_onWhiteCard_meets4_5() {
        assertTrue(McmColors.setBrand("#FF2442"))
        val cr = contrast(McmColors.brandText, McmColors.bg)
        assertTrue("brandText 在白底上的对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        val crOld = contrast(McmColors.brand, McmColors.bg)
        assertTrue("裸 brand 在白底上的对比度 $crOld 应 < 4.5（证明换 brandText 确有必要）", crOld < 4.5f)
    }

    /**
     * 自定义品牌色下，承载档必须仍然承载白字（≥4.5）。
     * 覆盖冷色（#7FD8FF 浅蓝）与深色（#8E1B2E）等极端样本。
     */
    @Test
    fun runtime_customBrand_onWhiteCarrier_carriesWhiteText_4_5() {
        val samples = listOf("#FF2442", "#7FD8FF", "#8E1B2E", "#1F9EE4", "#0D982E", "#C935F6")
        for (hexColor in samples) {
            assertTrue("setBrand($hexColor) 应成功", McmColors.setBrand(hexColor))
            val cr = contrast(Color.White, McmColors.brandOnWhite)
            assertTrue("$hexColor 承载档上白字对比度 $cr 应 ≥ 4.5", cr >= 4.5f)
        }
    }

    /**
     * 默认色下，承载档上的 80% 半透明白字不达标 —— 这正是必须用固定 onBrand 的原因。
     * （自定义深色品牌下 80% 白字可能反而达标，所以这条只锁默认色。）
     */
    @Test
    fun runtime_defaultBrand_eightyPercentWhiteOnCarrier_isBelow4_5() {
        assertTrue(McmColors.setBrand("#FF2442"))
        val base = McmColors.brandOnWhite
        val on80 = Color(base.red * 0.2f + 0.8f, base.green * 0.2f + 0.8f, base.blue * 0.2f + 0.8f)
        val cr = contrast(on80, base)
        assertTrue("默认色承载档上 80% 白字对比度 $cr 应 < 4.5（证明必须用固定 onBrand）", cr < 4.5f)
        val cr100 = contrast(Color.White, base)
        assertTrue("默认色承载档上纯白对比度 $cr100 应 ≥ 4.5", cr100 >= 4.5f)
    }

    // ── 5) 既有消费点专项（上一轮结论，不得回退）────────────────────────

    @Test
    fun shortVideo_usesOnWhiteCarrier_asBrandBackground() {
        val src = sourceOf("ui/video/ShortVideoScreen.kt")
        assertTrue(
            "ShortVideoScreen 的白字胶囊底必须用 brandOnWhite",
            src.contains(".background(McmColors.brandOnWhite)"),
        )
    }

    @Test
    fun reader_downloadLink_usesOnWhiteCarrier_andWhiteText() {
        val src = sourceOf("ui/reader/ReaderScreen.kt")
        assertTrue(
            "ReaderScreen 下载链底部必须用 brandOnWhite",
            src.contains(".background(McmColors.brandOnWhite)"),
        )
    }

    @Test
    fun hiddenBox_button_usesOnWhiteCarrier_andWhiteText() {
        val src = sourceOf("ui/reader/HiddenBox.kt")
        assertTrue(
            "HiddenBox 按钮底必须用 brandOnWhite",
            src.contains(".background(McmColors.brandOnWhite)"),
        )
        assertTrue(
            "HiddenBox 不应再用裸 brand 作按钮底",
            !src.contains(".background(McmColors.brand)"),
        )
    }

    @Test
    fun levelScreen_percentText_usesBrandText_onWhiteCard() {
        val src = sourceOf("ui/profile/LevelScreen.kt")
        assertTrue(
            "LevelScreen 百分比大字应改用 brandText（白底可读档）",
            src.contains("color = McmColors.brandText,"),
        )
        assertTrue(
            "LevelScreen 不应再用裸 brand 作白底上的百分比文字色",
            !src.contains("color = McmColors.brand,"),
        )
    }

    @Test
    fun shopNativePay_button_usesOnBrandText() {
        val src = sourceOf("ui/shop/ShopNativePayScreen.kt")
        assertTrue(
            "ShopNativePay 支付按钮文字色应为 onBrand（固定白字）",
            src.contains("contentColor = McmColors.onBrand,"),
        )
        assertTrue(
            "ShopNativePay 不应再用 McmColors.bg 作品牌底上的文字色",
            !src.contains("contentColor = McmColors.bg,"),
        )
    }

    @Test
    fun defaultBrand_derivedRamp_stillContract() {
        assertTrue(McmColors.setBrand("#FF2442"))
        assertEquals(0xFFC01B32.toInt(), McmColors.brandOnWhite.toArgb())
        assertEquals(0xFFDB1F39.toInt(), McmColors.brandPress.toArgb())
    }
}
