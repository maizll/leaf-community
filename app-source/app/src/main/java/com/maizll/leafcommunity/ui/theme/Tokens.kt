package com.maizll.leafcommunity.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    private val DefaultBrandSoft = Color(0xFFFFEBEF)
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

    val accentBlue = Color(0xFF3D7EFF)     // --mcm-accent-blue
    val accentGreen = Color(0xFF35D05E)    // --mcm-accent-green
    val accentOrange = Color(0xFFFF9C2E)   // --mcm-accent-orange
    val accentPurple = Color(0xFF9B6EF3)   // --mcm-accent-purple

    /** 阅读夜间模式：由阅读页进入时开启，退出阅读页恢复，避免影响其他页面。 */
    var dark by mutableStateOf(false)

    // ── 中性（夜间模式下自动切换）──
    val text: Color get() = if (dark) Color(0xFFE8E8ED) else Color(0xFF16181C)
    val text2: Color get() = if (dark) Color(0xFFC5C8D0) else Color(0xFF4A4F58)
    val text3: Color get() = if (dark) Color(0xFFA0A4AE) else Color(0xFF6E747C)
    val text4: Color get() = if (dark) Color(0xFF7C818B) else Color(0xFF8D939B)
    val bg: Color get() = if (dark) Color(0xFF121214) else Color(0xFFFFFFFF)
    val bg2: Color get() = if (dark) Color(0xFF1B1B1F) else Color(0xFFF5F6F8)
    val bg3: Color get() = if (dark) Color(0xFF26262C) else Color(0xFFF0F1F4)
    val line: Color get() = if (dark) Color(0xFF2C2C33) else Color(0xFFEBEDF0)
    val line2: Color get() = if (dark) Color(0xFF3A3A43) else Color(0xFFE2E5EA)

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
        } else {
            brandVivid = lerp(base, Color.White, 0.10f)
            brandPress = lerp(base, Color.Black, 0.14f)
            brandSoft = lerp(base, Color.White, 0.90f)
        }
        return true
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
    val gutter: Dp get() = scaled(13f)     // --mcm-gutter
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
}

/** 固定尺寸 */
object McmSize {
    val header = 48.dp                     // 二级页顶栏高度
    val tabbar = 56.dp                     // --mcm-tabbar-h（不含系统导航栏 inset）
    val iconBtn = 36.dp                    // 顶栏图标点击热区
    val avatar = 38.dp                     // --mcm-avatar

    // ── 小红书式布局新增的尺寸（只加尺寸，不加色值）──
    val homeTabs = 44.dp                   // 首页频道 tab 行高（顶栏位置改为频道条）
    val noteAvatar = 16.dp                 // 瀑布流卡片作者头像
    val noteGutter = 8.dp                  // 瀑布流左右边距 / 列间距（比正文页更窄，图片占比更大）
    val addBtn = 44.dp                     // 底栏中间「+」红色按钮
    val tabIcon = 24.dp                    // 底栏图标（小红书 24dp）
    val topBarBack = 22.dp                 // 顶栏返回箭头
}
