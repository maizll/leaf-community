package com.maizll.leafcommunity.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.maizll.leafcommunity.data.PostItem
import com.maizll.leafcommunity.ui.home.homeFeaturedSplit
import java.io.File

/**
 * B 减重规则专项测试（v3.92.32）。
 *
 * 锁住七条规则的令牌层终态：① Light 字重档、② 图标线宽 1.75f、③ 尺寸收 20/24 两档、
 * ④ 底栏线性选中态、⑤ 卡片圆角 sm8 / 列距 16dp、⑥ 发丝描边 0.5dp、⑦ 图标 tint 去灰噪。
 * 另含 A 首条焦点卡的形态锁定（16:9、homeFeaturedSplit 首条拆出）。
 */
class BWeightTokensTest {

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
        assertTrue("源码文件不存在：${f.absolutePath}", f.isFile)
        return f.readText()
    }

    private fun allKtSources(): List<Pair<String, String>> =
        srcRoot().walkTopDown().filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(srcRoot()).path to it.readText() }
            .toList()

    // ── ① Light 字重档 ────────────────────────────────────────────────

    @Test
    fun lightWeightTierExistsAndIsConsumed() {
        assertEquals(11.sp, McmFont.captionLight)
        assertEquals(10.sp, McmFont.microLight)
        assertEquals(FontWeight.Light, McmWeight.light)
        val noteCard = sourceOf("ui/common/McmNoteCard.kt")
        assertTrue("McmNoteCard 计数/时间行应消费 McmWeight.light", noteCard.contains("McmWeight.light"))
        val message = sourceOf("ui/message/MessageScreen.kt")
        assertTrue("消息时间戳应消费 McmWeight.light", message.contains("McmWeight.light"))
    }

    // ── ② 图标线宽 1.75f ─────────────────────────────────────────────

    @Test
    fun handDrawnIconStrokeIs175() {
        val src = sourceOf("ui/common/McmIcons.kt")
        assertTrue("McmIcons 描边默认应为 1.75f", src.contains("width: Float = 1.75f"))
        assertFalse("不得残留 2f 描边默认值", src.contains("width: Float = 2f"))
    }

    // ── ③ 尺寸收 20/24 两档整数 ──────────────────────────────────────

    @Test
    fun iconSizesCollapseToTwoIntegerTiers() {
        assertEquals(24.dp, McmSize.tabIcon)
        assertEquals(24.dp, McmSize.topBarBack)
    }

    // ── ④ 底栏线性选中态 ─────────────────────────────────────────────

    @Test
    fun bottomBarKeepsLinearIconsWithBrandSelection() {
        val bar = sourceOf("ui/nav/McmBottomBar.kt")
        assertTrue(
            "底栏选中图标色应为品牌文字档 brandText（线性 + 品牌色 + 指示器）",
            bar.contains("selectedIconColor = McmColors.brandText"),
        )
        assertTrue(
            "底栏选中文字色应为 brandText",
            bar.contains("selectedTextColor = McmColors.brandText"),
        )
        assertFalse(
            "底栏不得再消费实心 selectedIcon（*Filled 留给点赞/收藏激活态）",
            bar.contains("tab.selectedIcon"),
        )
        val bottomTab = sourceOf("ui/nav/BottomTab.kt")
        assertTrue(
            "BottomTab 注释应说明 *Filled 的新去向",
            bottomTab.contains("底栏不再消费"),
        )
    }

    // ── ⑤ 卡片圆角 sm8 + 列距 16dp ───────────────────────────────────

    @Test
    fun cardRadiusDropsToSmallTierAndColumnGapGrowsTo16() {
        assertEquals(16.dp, McmProfile.noteColGap)
        assertTrue(
            "首页瀑布列距应消费 16dp 双列列距令牌",
            sourceOf("ui/home/HomeScreen.kt").contains("spacedBy(McmProfile.noteColGap)"),
        )
        assertTrue("McmCard 圆角应降到 sm", sourceOf("ui/common/McmCard.kt").contains("McmRadius.sm"))
        val note = sourceOf("ui/common/McmNoteCard.kt")
        assertTrue("McmNoteCard 圆角应降到 sm", note.contains("McmRadius.sm"))
        assertFalse("McmNoteCard 不得再用 md 圆角", note.contains("McmRadius.md"))
        val moment = sourceOf("ui/home/MomentCard.kt")
        assertTrue("MomentCard 圆角应降到 sm", moment.contains("McmRadius.sm"))
        // 焦点大卡升 lg16，保持分档（报告规则⑤：大卡保留 lg）
        val hybrid = sourceOf("ui/home/HomeHybridSections.kt")
        assertTrue("焦点大卡应用 lg 圆角", hybrid.contains("McmRadius.lg"))
    }

    // ── ⑥ 发丝描边 ──────────────────────────────────────────────────

    @Test
    fun cardBorderIsHairlineOnLine() {
        assertTrue(
            "主题层卡片描边入口应为 0.5dp + line",
            sourceOf("ui/theme/McmCard.kt").contains("border(0.5.dp, McmColors.line"),
        )
        val stale = allKtSources().filter { it.second.contains("border(1.dp, McmColors.line2") }
        assertTrue(
            "全树不得残留 1dp line2 描边，发现于：" + stale.joinToString { it.first },
            stale.isEmpty(),
        )
    }

    // ── ⑦ 图标 tint 去灰噪 ──────────────────────────────────────────

    @Test
    fun iconsNeverUseText4AndDefaultLiftsToText2() {
        val withText4Tint = allKtSources().filter { it.second.contains("tint = McmColors.text4") }
        assertTrue(
            "图标 tint 不得再用 text4（灰糊来源），发现于：" + withText4Tint.joinToString { it.first },
            withText4Tint.isEmpty(),
        )
    }

    // ── A 首条焦点卡 ────────────────────────────────────────────────

    @Test
    fun featuredCardIsSixteenNineAndSplitsFirstItem() {
        val hybrid = sourceOf("ui/home/HomeHybridSections.kt")
        assertTrue("焦点卡应锁定 16:9 比例", hybrid.contains("aspectRatio(16f / 9f)"))
        // homeFeaturedSplit：首条进焦点区、瀑布剔除首条、空列表安全
        val (featured, rest) = homeFeaturedSplit(emptyList())
        assertEquals(null, featured)
        assertEquals(0, rest.size)
        fun post(id: Long) = PostItem(
            id = id, type = "post", title = "T$id", url = "", desc = "", thumb = "", cover = "",
            avatar = "", user = "", cat = "", time = "", views = 0, likes = 0, comments = 0,
            pay = 0, price = "", vip = 0, topic = "", plateName = "",
        )
        val (f1, r1) = homeFeaturedSplit(listOf(post(1), post(2)))
        assertEquals(1L, f1?.id)
        assertEquals(listOf(2L), r1.map { it.id })
    }
}
