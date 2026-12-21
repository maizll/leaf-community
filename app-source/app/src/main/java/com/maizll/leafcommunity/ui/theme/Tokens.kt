package com.maizll.leafcommunity.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow

/**
 * 设计令牌。
 *
 * 品牌色默认是小红书主红 #FF2442，并配套给出 vivid / press / soft 三档，
 * 保证选中态、按压态、浅底徽标在同一色相上。
 * 品牌色可由插件后台配置（AppConfig.load() -> setBrand）；四个品牌色都是 Compose 状态，
 * 读取它们的 Composable 会在配置到达后自动重组。
 * 中性色语义（text / text2 / text3 / text4、bg / bg2 / bg3、line / line2）保持不变。
 */
object McmColors {
    private val DefaultBrand = Color(0xFFFF2442)
    private val DefaultBrandVivid = Color(0xFFFF3B57)
    private val DefaultBrandPress = Color(0xFFE01B36)
    private val DefaultBrandSoft = Color(0xFFFFE9EC)
    private val DefaultBrandText = Color(0xFFD81B33)
    private val PageLight = Color(0xFFF5F6F7)
    private val BrandHexRegex = Regex("^#[0-9a-fA-F]{6}$")

    // ── 品牌红（默认小红书色板；后台配置到达后可动态替换）──
    var brand by mutableStateOf(DefaultBrand)
        private set
    var brandVivid by mutableStateOf(DefaultBrandVivid)   // 亮一档：渐变、徽标、反色主色
        private set
    var brandPress by mutableStateOf(DefaultBrandPress)   // 深一档：按压态 / 强调文字
        private set
    var brandSoft by mutableStateOf(DefaultBrandSoft)     // 浅底：选中态底色、标签底
        private set

    /** 浅色模式下品牌文字的可读色：默认 #D81B33，后台换色时按与页面底对比度 ≥4.5 向黑校正。 */
    private var brandTextLight by mutableStateOf(DefaultBrandText)

    /** 品牌浅底（夜间自适应）：浅色用 brandSoft，夜间用品牌色 22% 叠加，避免夜间出现亮粉色块。 */
    val brandSoftSurface: Color get() = if (dark) brand.copy(alpha = 0.22f) else brandSoft

    /** 品牌色作为文字时的可读色：浅色 #D81B33（换色时按对比度校正）/ 夜间 brandVivid。 */
    val brandText: Color get() = if (dark) brandVivid else brandTextLight

    /** 品牌主按钮 / 角标底色：默认 #E01B36，配 [onBrand] 白字。 */
    val brandFill: Color get() = brandPress
    val brandAction: Color get() = brandPress

    /** 在线点等积极状态色。 */
    val positive: Color get() = if (dark) Color(0xFF3DBE83) else Color(0xFF2E9E6B)

    /** 品牌主按钮上的文字色：固定白色，不随夜间模式变成深色。 */
    val onBrand: Color = Color(0xFFFFFFFF)

    /** 封面兜底渐变（无封面图 / 图片加载失败）；中性灰阶，不偏暖。 */
    val coverStart: Color get() = if (dark) Color(0xFF3A3D42) else Color(0xFF6E7177)
    val coverMid: Color get() = if (dark) Color(0xFF2B2D31) else Color(0xFF9A9DA3)
    val coverEnd: Color get() = if (dark) Color(0xFF1A1B1D) else Color(0xFFC9CCD1)

    /** 封面底部压暗层（旧值，保留兼容）。 */
    val coverScrim: Color = Color(0x1F000000)

    // ── 「安静编辑感」三页共用的封面/覆盖层令牌（不写死色值，深色自适应）──
    /** 封面顶部轻压暗（约 14%），保证状态栏文字可读。 */
    val coverScrimTop: Color get() = if (dark) Color(0x400A0C10) else Color(0x240A0C10)
    /** 封面底部压暗（约 20%，自 62% 处开始）。 */
    val coverScrimStrong: Color get() = if (dark) Color(0x590A0C10) else Color(0x330A0C10)
    /** 作品卡封面底部 42dp 压暗渐变终点（约 42%）。 */
    val workScrim: Color get() = if (dark) Color(0x8F0A0C10) else Color(0x6B0A0C10)
    /** 封面/图片上的白色文字与图标。 */
    val onCover: Color = Color(0xFFFFFFFF)
    /** 封面角标底（视频 50% 黑 / 多图 55% 黑），保留原设计尺寸与观感。 */
    val coverBadgeScrim: Color = Color(0x80000000)
    val coverBadgeScrimSoft: Color = Color(0x8C000000)
    /** 轻投影色（底栏「+」：0 2px 8px rgba(15,18,24,.16)）。 */
    val shadowSoft: Color = Color(0x29151824)

    val accentBlue = Color(0xFF3D7EFF)     // --mcm-accent-blue
    val accentGreen = Color(0xFF35D05E)    // --mcm-accent-green
    val accentOrange = Color(0xFFFF9C2E)   // --mcm-accent-orange
    val accentPurple = Color(0xFF9B6EF3)   // --mcm-accent-purple

    /** 阅读夜间模式：由阅读页进入时开启，退出阅读页恢复，避免影响其他页面。 */
    var dark by mutableStateOf(false)

    // ── 中性灰白（R2 中和版：收回中性灰白，不再使用暖纸色；夜间模式下自动切换）──
    // 语义映射：page = bg2、surface = bg、sunken = bg3
    val text: Color get() = if (dark) Color(0xFFF2F3F5) else Color(0xFF17181A)
    val text2: Color get() = if (dark) Color(0xFFC7C9CE) else Color(0xFF43464C)
    val text3: Color get() = if (dark) Color(0xFF9B9EA6) else Color(0xFF6A6E76)
    val text4: Color get() = if (dark) Color(0xFF7A7E86) else Color(0xFF9AA0A8)
    val bg: Color get() = if (dark) Color(0xFF1B1C1E) else Color(0xFFFFFFFF)
    val bg2: Color get() = if (dark) Color(0xFF111214) else Color(0xFFF5F6F7)
    val bg3: Color get() = if (dark) Color(0xFF26272A) else Color(0xFFEFEFF1)
    val line: Color get() = if (dark) Color(0xFF2E3033) else Color(0xFFEAEBED)
    val line2: Color get() = if (dark) Color(0xFF3C3E42) else Color(0xFFDCDEE2)

    // 令牌里没有、但组件用到的固定值（照抄 mcm-tokens.css 的组件覆盖段）
    val badgeV = Color(0xFFE8342A)         // .mcm-badge-v 的 #e8342a

    /**
     * 应用插件后台的品牌色。只接受 #RRGGBB；非法色值返回 false 且不改动任何品牌色。
     * 默认色保持原有小红书色板四档；其它颜色由 brand 派生 vivid / press / soft。
     */
    fun setBrand(hex: String): Boolean {
        if (!BrandHexRegex.matches(hex)) return false
        val base = Color(android.graphics.Color.parseColor(hex))
        brand = base
        if (base == DefaultBrand) {
            brandVivid = DefaultBrandVivid
            brandPress = DefaultBrandPress
            brandSoft = DefaultBrandSoft
            brandTextLight = DefaultBrandText
        } else {
            brandVivid = lerp(base, Color.White, 0.10f)
            brandPress = lerp(base, Color.Black, 0.14f)
            brandSoft = lerp(base, Color.White, 0.90f)
            brandTextLight = ensureContrast(brandPress, PageLight)
        }
        return true
    }

    private fun luminance(c: Color): Float {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    private fun ensureContrast(fg: Color, bg: Color): Color {
        if (contrast(fg, bg) >= 4.5f) return fg
        var out = fg
        for (i in 1..24) {
            out = lerp(fg, Color.Black, i / 24f)
            if (contrast(out, bg) >= 4.5f) break
        }
        return out
    }

    /** 当前品牌色是否为默认小红书红。 */
    val isDefaultBrand: Boolean get() = brand == DefaultBrand
}

/** 间距刻度（4 的倍数）+ 页面左右安全边距；支持后台「全局设计令牌」整体缩放（紧凑/标准/宽松） */
object McmSpace {
    var scale by mutableStateOf(1f)
        private set
    fun applyScale(v: Float) { scale = v.coerceIn(0.8f, 1.25f) }
    private fun scaled(base: Float): Dp = (base * scale).dp
    val s1: Dp get() = scaled(4f)
    val s2: Dp get() = scaled(8f)
    val s3: Dp get() = scaled(12f)
    val s4: Dp get() = scaled(16f)
    val s5: Dp get() = scaled(20f)
    val s6: Dp get() = scaled(24f)
    val s7: Dp get() = scaled(32f)
    val s8: Dp get() = scaled(40f)
    val gutter: Dp get() = scaled(16f)     // 三页统一 16dp 页边距
}

/** 圆角刻度；支持后台圆角缩放（跟随子比主题 theme_main_radius / 8 派生） */
object McmRadius {
    var scale by mutableStateOf(1f)
        private set
    fun applyScale(v: Float) { scale = v.coerceIn(0.5f, 2f) }
    private fun scaled(base: Float): Dp = (base * scale).dp
    val xs: Dp get() = scaled(4f)
    val sm: Dp get() = scaled(8f)
    val md: Dp get() = scaled(12f)
    val lg: Dp get() = scaled(16f)
    val xl: Dp get() = scaled(20f)
    val full: Dp get() = 999.dp
}

/** 外观效果令牌：卡片风格（flat 无边框 / border 细描边 / shadow 轻投影） */
object McmFx {
    var cardStyle by mutableStateOf("flat")
        private set
    fun applyCardStyle(v: String) { cardStyle = if (v == "border" || v == "shadow") v else "flat" }
}

/** 字号刻度（sp） */
object McmFont {
    val f10 = 10.sp
    val f11 = 11.sp
    val f12 = 12.sp
    val f13 = 13.sp
    val f14 = 14.sp
    val f15 = 15.sp
    val f16 = 16.sp
    val f17 = 17.sp
    val f18 = 18.sp
    val f20 = 20.sp
    val f22 = 22.sp

    // ── 语义文字层级：「我的」/「设置」页只保留三级（主标题 / 正文 / 次要说明）──
    val title = 18.sp      // 昵称、数据数字
    val body = 14.sp       // 正文、按钮、Tab、设置行标题
    val caption = 12.sp    // 次要说明、分组标题、数值、图标标签
    val titleLine = 24.sp  // 主标题行高
    val bodyLine = 22.sp   // 正文行高（T14）

    // ── 三页统一四级字阶：20 / 15 / 14 / 12（Premium R1）──
    val display = 20.sp            // T20 页面标题、昵称、数据数字
    val displayLine = 28.sp
    val pageTitle = 20.sp          // 兼容旧调用
    val noteTitle = 15.sp          // T15 列表/卡片标题、Tab、按钮
    val noteTitleLine = 22.sp
    val bodyLine22 = 22.sp         // T14 行高
    val captionLine = 18.sp        // T12 行高
    val micro = 11.sp              // 仅遗留调用；三页内不再使用
}

/** 统一文本样式令牌（只加样式，不改字体族）。 */
object McmText {
    /** 数字等宽：计数 / 时间 / 获赞等数字文本使用，与 fontSize、fontWeight 参数并用。 */
    val tnum = TextStyle(fontFeatureSettings = "tnum")
}

/** 固定尺寸 */
object McmSize {
    val header = 52.dp                     // 顶栏高度（Premium R1）
    val topBarHit = 44.dp                  // 顶栏图标热区
    val tabbar = 56.dp                     // --mcm-tabbar-h（不含系统导航栏 inset）
    val iconBtn = 36.dp                    // 顶栏图标点击热区
    val avatar = 38.dp                     // --mcm-avatar

    // ── 小红书式布局新增的尺寸（只加尺寸，不加色值）──
    val homeTabs = 44.dp                   // 首页频道 tab 行高（顶栏位置改为频道条）
    val noteAvatar = 16.dp                 // 瀑布流卡片作者头像
    val noteGutter = 8.dp                  // 瀑布流左右边距 / 列间距（比正文页更窄，图片占比更大）
    val addBtn = 44.dp                     // 底栏中间「+」按钮
    val tabIcon = 23.dp                    // 底栏图标（1.8 描边）
    val topBarBack = 22.dp                 // 顶栏返回箭头
}

/**
 * 「我的」/「设置」页 v2 布局令牌。
 *
 * 设计稿：design-mockups/ProfileV2.html / SettingsV2.html。
 * 图上的每个数值都对应这里的同名常量，代码只引用这里的常量，不再散落硬编码。
 */
object McmProfile {
    // 页面栅格
    val gutter = 16.dp
    val blockGap = 20.dp                 // 头部 / 功能入口 / Tab 之间的块间距
    val noteGap = 12.dp                  // 双列笔记列距（旧名）
    val noteColGap = 12.dp               // 双列列距
    val noteRowGap = 16.dp               // 双列行距
    val touchMin = 48.dp                 // 最小触控目标

    // 头部
    val coverHeight = 156.dp
    val coverScrimHeight = 116.dp
    val avatar = 76.dp
    val avatarRing = 3.dp
    val avatarOverlap = 32.dp            // 头像上压封面的高度
    val nameTop = 10.dp
    val bioTop = 8.dp
    val statsTop = 12.dp
    val statsHeight = 52.dp
    val buttonTop = 12.dp
    val buttonHeight = 44.dp
    val buttonGap = 12.dp
    val buttonRadius = 12.dp

    // 功能入口白卡：5 列 × 2 行，行间 1dp 细线（数量/顺序/标签显隐仍由后台配置决定）
    val toolColsMax = 5
    val toolIcon = 24.dp
    val toolIconLabelGap = 6.dp
    val toolGap = 8.dp
    val toolCellHeight = 64.dp
    val toolCellWidth = 60.dp
    val toolTile = 40.dp
    val toolTileRadius = 12.dp
    val toolFadeWidth = 28.dp
    val toolCardRadius = 16.dp
    val toolCardPad = 8.dp
    val toolDividerHeight = 1.dp
    val toolLabelTop = 6.dp
    val toolSectionGap = 20.dp

    // 内容 Tab
    val tabHeight = 44.dp
    val tabIndicatorWidth = 16.dp
    val tabIndicatorHeight = 2.dp
    val tabDividerHeight = 1.dp

    // 设置页
    val settingsTop = 16.dp
    val rowHeight = 56.dp
    val rowIconBox = 24.dp
    val rowIcon = 20.dp
    val rowIconGap = 12.dp
    val rowValueGap = 4.dp
    val arrow = 16.dp
    val dividerInset = 52.dp             // 16 行内边距 + 24 图标盒 + 12 间距
    val dividerHeight = 1.dp
    val sectionTitleInset = 4.dp
    val rowPadV = 8.dp
    val groupTitleGap = 8.dp
    val groupGap = 24.dp
    val cardRadius = 16.dp
    val badgeHeight = 20.dp
    val badgePadH = 6.dp
    val medalSize = 18.dp
    val logoutHeight = 48.dp
    val bottomPadding = 24.dp

    /** 线性图标描边宽度（24 viewBox，所有入口图标与设置行图标共用）。 */
    const val iconStroke = 1.8f
}


/**
 * 跨页 chrome 状态：我的页沉浸封面是否仍在顶栏下方（true = 状态栏图标用浅色）。
 * ProfileXhs 写入，McmApp 读取并驱动窗口状态栏图标；退出 ME tab 时复位。
 */
object McmChrome {
    var profileOnCover by mutableStateOf(false)
}
