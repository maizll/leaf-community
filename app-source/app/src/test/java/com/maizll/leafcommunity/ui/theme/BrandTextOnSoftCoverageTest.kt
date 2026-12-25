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
 * 「品牌浅底 + 品牌文字」第六档收口单测。
 *
 * 背景：brandSoft（默认 #FFE9EC）作为浅底时，第五档 brandText（#D81B33）对比度只有
 * 4.3931（<4.5），裸品牌色 brand（#FF2442）只有 3.2453，夜间 brandVivid（#FF3A55）只有 3.0256。
 * 因此凡是把品牌色文字放在品牌浅底上的位置，一律改用第六档 brandTextOnSoft（#C2182E，5.2306）。
 *
 * 运行器必须是 Robolectric（@RunWith(AndroidJUnit4)）：McmColors.setBrand() 内部调用
 * android.graphics.Color.parseColor()，而 app/build.gradle.kts 未开 returnDefaultValues，
 * 纯 JUnit 下 android.jar stub 会抛 "Method parseColor in android.graphics.Color not mocked"。
 *
 * 对比度口径与 Tokens.kt / H5 mcm.js relLum() 一致（阈值 0.03928、2.4 次幂、权重 0.2126/0.7152/0.0722）。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandTextOnSoftCoverageTest {

    private data class Site(val file: String, val fragment: String)

    /** 自定义色样本：覆盖冷色、暖色、深色、高饱和各档。 */
    private val customColors = listOf(
        "#7FD8FF", "#8E1B2E", "#1F9EE4", "#0D982E", "#997F5C",
        "#C2764D", "#C935F6", "#00AA55", "#1E88E5",
    )

    @After
    fun tearDown() {
        McmColors.dark = false
        McmColors.setBrand("#FF2442")
    }

    // ── 工具 ────────────────────────────────────────────────────────────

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

    /**
     * 源码根目录：包根（com/maizll/leafcommunity），这样 sites 里的相对路径可直接用 "ui/xxx/Yyy.kt"。
     * Gradle 单测的工作目录是模块目录（app/），同时兼容从仓库根运行。
     */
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

    private fun allKotlinSources(): List<File> =
        srcRoot().walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.toList()

    // ── 1) 第六档令牌：与夜间模式无关 ──────────────────────────────────

    @Test
    fun brandTextOnSoft_浅色与夜间都是第六档深红() {
        McmColors.setBrand("#FF2442")
        McmColors.dark = false
        assertEquals("#C2182E", hex(McmColors.brandTextOnSoft))
        McmColors.dark = true
        // 底色 brandSoft 不随夜间切换（夜间仍是 #FFE9EC），字色必须始终是深色档：
        // 夜间若用 brandVivid(#FF3A55)，在 #FFE9EC 上只有 3.0256（不达标）。
        assertEquals("#C2182E", hex(McmColors.brandTextOnSoft))
    }

    @Test
    fun brandTextOnSoftSurface_浅色第六档_夜间亮品牌调() {
        McmColors.setBrand("#FF2442")
        McmColors.dark = false
        assertEquals("#C2182E", hex(McmColors.brandTextOnSoftSurface))
        McmColors.dark = true
        // 夜间 brandSoftSurface = 品牌色 22% 叠加的深色底（合成到页面底约 #4D1E26），
        // brandVivid #FF3A55 在该底上只有 3.916（不达标），故用「品牌色 + 白 各半」= #FF92A1 → 6.460。
        assertEquals("#FF92A1", hex(McmColors.brandTextOnSoftSurface))
    }

    // ── 2) 对比度：第六档达标，旧档不达标 ──────────────────────────────

    @Test
    fun brandTextOnSoft_在品牌浅底上达标_旧档不达标() {
        McmColors.setBrand("#FF2442")
        val soft = McmColors.brandSoft
        assertEquals("#FFE9EC", hex(soft))
        for (dark in listOf(false, true)) {
            McmColors.dark = dark
            assertTrue("夜间=$dark 第六档未达标", contrast(McmColors.brandTextOnSoft, soft) >= 4.5f)
        }
        McmColors.dark = false
        assertTrue("第五档应不达标", contrast(McmColors.brandText, soft) < 4.5f)
        assertTrue("裸品牌色应不达标", contrast(McmColors.brand, soft) < 4.5f)
    }

    @Test
    fun 自定义色_第六档在品牌浅底上均达标() {
        for (hexIn in customColors) {
            assertTrue(McmColors.setBrand(hexIn))
            val soft = McmColors.brandSoft
            for (dark in listOf(false, true)) {
                McmColors.dark = dark
                val on = contrast(McmColors.brandTextOnSoft, soft)
                assertTrue("$hexIn 夜间=$dark 对比度 $on 未达标", on >= 4.5f)
            }
        }
    }

    /**
     * 夜间自适应底（brandSoftSurface = 品牌色 22% 叠加）上的第六档字色：
     * 合成到夜间页面底（bg #1B1C1E）后仍需 ≥4.5。
     */
    @Test
    fun 夜间自适应底_第六档字色达标() {
        val nightBg = Color(0xFF1B1C1E)
        val samples: List<String> = ArrayList<String>(customColors).apply { add(0, "#FF2442") }
        for (hexIn in samples) {
            assertTrue(McmColors.setBrand(hexIn))
            McmColors.dark = true
            val surface = McmColors.brandSoftSurface
            // Compose 的 alpha 叠加：surface 以 22% 不透明度铺在夜间页面底上
            val composed = Color(
                red = surface.red * 0.22f + nightBg.red * 0.78f,
                green = surface.green * 0.22f + nightBg.green * 0.78f,
                blue = surface.blue * 0.22f + nightBg.blue * 0.78f,
            )
            val on = contrast(McmColors.brandTextOnSoftSurface, composed)
            assertTrue("$hexIn 夜间自适应底对比度 $on 未达标", on >= 4.5f)
        }
    }

    // ── 3) 源码级回归：本轮收口的每一处都必须用第六档 ──────────────────

    @Test
    fun 收口点_全部已改用第六档() {
        val missing = mutableListOf<String>()
        for (s in sites) {
            val text = sourceOf(s.file)
            if (!text.contains(s.fragment)) missing += "${s.file} :: ${s.fragment.lines().first { it.isNotBlank() }.trim()}"
        }
        assertTrue("以下收口点未使用第六档：\n" + missing.joinToString("\n"), missing.isEmpty())
    }

    /** 本轮实际改动并收口到第六档的 55 处（文件 + 唯一代码片段）。 */
    private val sites = listOf(
        Site(
            "ui/video/VideoChannelScreen.kt",
            """
            selectedLabelColor = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/video/ShortDramaDetailScreen.kt",
            """
                    color = McmColors.brandTextOnSoftSurface,
""",
        ),
        Site(
            "ui/video/ShortDramaDetailScreen.kt",
            """
                        color = if (danmuEnabled) McmColors.brandTextOnSoftSurface else McmColors.text3,
""",
        ),
        Site(
            "ui/home/HomeScreen.kt",
            """
                                    color = if (active) McmColors.brandTextOnSoft else McmColors.text2,
""",
        ),
        Site(
            "ui/home/HomeScreen.kt",
            """
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
""",
        ),
        Site(
            "ui/home/HomeScreen.kt",
            """
            color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/home/HomeScreen.kt",
            """
                            // 品牌浅底上的图标：用第六档（brandTextOnSoft）并保留 65% 淡化，
""",
        ),
        Site(
            "ui/home/HomeHybridSections.kt",
            """
                    color = McmColors.brandTextOnSoftSurface,
""",
        ),
        Site(
            "ui/home/HomeConfigWidgets.kt",
            """
            color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/search/SearchScreen.kt",
            """
                        color = if (hotHighlight) McmColors.brandTextOnSoft else McmColors.text3,
""",
        ),
        Site(
            "ui/publish/PublishComponents.kt",
            """
                    selected -> McmColors.brandTextOnSoft
""",
        ),
        Site(
            "ui/common/McmCard.kt",
            """
        color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/common/McmImage.kt",
            """
                color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/forum/ForumFeedCard.kt",
            """
                            color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/forum/ForumCircleCard.kt",
            """
                        text = if (item.isNotice) "公告" else "置顶",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 4.dp)
""",
        ),
        Site(
            "ui/forum/ForumCircleCard.kt",
            """
                        text = "楼主说",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 6.dp)
""",
        ),
        Site(
            "ui/forum/ForumCircleCard.kt",
            """
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
""",
        ),
        Site(
            "ui/forum/ForumPostList.kt",
            """
            contentColor = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/forum/PlateAdminScreen.kt",
            """
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
""",
        ),
        Site(
            "ui/profile/EarningsScreen.kt",
            """
                                            color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/EarningsScreen.kt",
            """
                color = if (canApply) McmColors.brandTextOnSoft else McmColors.text4,
""",
        ),
        Site(
            "ui/profile/MedalsScreen.kt",
            """
                        color = if (item.owned) McmColors.brandTextOnSoft else McmColors.text4,
""",
        ),
        Site(
            "ui/profile/LevelScreen.kt",
            """
                                    tint = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/LevelScreen.kt",
            """
                                    color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/ChargeScreen.kt",
            """
                                color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/DraftsScreen.kt",
            """
                    color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/LoginScreen.kt",
            """
                    color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/ProfileUi.kt",
            """
                tint = McmColors.brandTextOnSoftSurface,
""",
        ),
        Site(
            "ui/profile/AddressScreen.kt",
            """
                            color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/AddressScreen.kt",
            """
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                    )
""",
        ),
        Site(
            "ui/profile/VipScreen.kt",
            """
                                        color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/VipScreen.kt",
            """
                        Icon(ProfileIcons.Crown, null, tint = McmColors.brandTextOnSoft, modifier = Modifier.size(20.dp))
""",
        ),
        Site(
            "ui/profile/VipScreen.kt",
            """
                                if (methodPick == m.key) Text("已选", fontSize = McmFont.f11, color = McmColors.brandTextOnSoft)
""",
        ),
        Site(
            "ui/profile/VipScreen.kt",
            """
                                    fontSize = 10.sp,
                                    color = McmColors.brandTextOnSoft,
                                    maxLines = 1,
""",
        ),
        Site(
            "ui/profile/WalletScreen.kt",
            """
                color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/WalletScreen.kt",
            """
                    tint = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/profile/CheckinScreen.kt",
            """
                        color = if (state == 2) McmColors.brandTextOnSoft else McmColors.text4,
""",
        ),
        Site(
            "ui/profile/CheckinScreen.kt",
            """
                            color = if (state == 2) McmColors.brandTextOnSoft else McmColors.text3,
""",
        ),
        Site(
            "ui/shop/ShopAddressScreen.kt",
            """
                        color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/shop/ShopNativePayScreen.kt",
            """
                                        Text(m.name, fontSize = McmFont.f14, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) McmColors.brandTextOnSoft else McmColors.text)
""",
        ),
        Site(
            "ui/shop/ShopNativePayScreen.kt",
            """
                                colors = ButtonDefaults.buttonColors(containerColor = McmColors.brandSoft, contentColor = McmColors.brandTextOnSoft),
""",
        ),
        Site(
            "ui/shop/ShopDeliveryScreen.kt",
            """
                                    color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/shop/ShopDeliveryScreen.kt",
            """
                                                contentColor = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/shop/ShopDeliveryScreen.kt",
            """
        fontSize = McmFont.f11,
        color = McmColors.brandTextOnSoft,
        modifier = Modifier
""",
        ),
        Site(
            "ui/shop/ShopScreen.kt",
            """
                    color = if (active) McmColors.brandTextOnSoft else McmColors.text3,
""",
        ),
        Site(
            "ui/shop/ShopScreen.kt",
            """
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
""",
        ),
        Site(
            "ui/shop/ShopBuySheet.kt",
            """
                        color = if (soldOut) McmColors.brandTextOnSoft else McmColors.text3,
""",
        ),
        Site(
            "ui/shop/ShopCartCheckoutScreen.kt",
            """
                                    Text(err, fontSize = McmFont.f12, color = McmColors.brandTextOnSoft)
""",
        ),
        Site(
            "ui/shop/ShopCartScreen.kt",
            """
                        color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/shop/ShopDetailScreen.kt",
            """
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.brandTextOnSoft,
                                modifier = Modifier
""",
        ),
        Site(
            "ui/shop/ShopDetailScreen.kt",
            """
                                        color = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/shop/ShopDetailScreen.kt",
            """
                            color = if (active) McmColors.brandTextOnSoft else McmColors.text2,
""",
        ),
        Site(
            "ui/shop/ShopDetailScreen.kt",
            """
                contentColor = McmColors.brandTextOnSoft,
""",
        ),
        Site(
            "ui/reader/ReaderScreen.kt",
            """
                            color = if (selected) McmColors.brandTextOnSoft else McmColors.text,
""",
        ),
        Site(
            "ui/reader/ReaderScreen.kt",
            """
                            Text("已选", fontSize = McmFont.f11, color = McmColors.brandTextOnSoft)
""",
        ),
    )

    // ── 4) 源码级扫描：品牌浅底附近不得再出现裸品牌前景色 ──────────────

    @Test
    fun 品牌浅底附近_不得出现裸品牌前景色() {
        val bg = Regex("McmColors\\.brandSoft\\b|McmColors\\.brandSoftSurface\\b")
        val fg = Regex("(color|contentColor|tint|selectedLabelColor|activeColor)\\s*=\\s*[^\\n]*McmColors\\.(brand|brandText|brandPress)\\b")
        val allow = setOf(
            // 空态圆形徽标：容器内只有图标、没有文字，属 WCAG 1.4.11 图形类（要求 ≥3:1）。
            // 实测 brand #FF2442 在 brandSoft #FFE9EC 上 = 3.2453，达标，故保留品牌视觉、不改。
            "ui/message/MessageChatScreen.kt|.background(McmColors.brandSoft),|tint = McmColors.brand,",
            "ui/publish/PublishScreen.kt|.background(McmColors.brandSoft),|tint = McmColors.brand,",
            "ui/common/PlaceholderScreen.kt|.background(McmColors.brandSoft),|tint = McmColors.brand,",
            "ui/forum/ForumScreen.kt|.background(McmColors.brandSoft),|tint = McmColors.brand,",
        )
        val violations = mutableListOf<String>()
        for (file in allKotlinSources()) {
            if (file.path.contains("/ui/theme/")) continue
            val lines = file.readText().split("\n")
            val rel = file.absolutePath.removePrefix(srcRoot().absolutePath + File.separator)
                    .removePrefix("com/maizll/leafcommunity/")
            for (i in lines.indices) {
                if (!bg.containsMatchIn(lines[i])) continue
                for (j in (max(0, i - 8)..minOf(lines.size - 1, i + 8))) {
                    if (j == i) continue
                    if (!fg.containsMatchIn(lines[j])) continue
                    val key = "$rel|${lines[i].trim()}|${lines[j].trim()}"
                    if (allow.none { key.endsWith(it) }) violations += key
                }
            }
        }
        assertTrue("品牌浅底附近仍有裸品牌前景色：\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
