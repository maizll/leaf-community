package com.maizll.leafcommunity.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    // vivid / press 与 setBrand() 自定义分支的派生公式在 #FF2442 下的推导值逐字相同，
    // 且与 H5（mcm.js applyBrandVars：vivid = 品牌 90% + 白 10%、press = 品牌 86% + 黑 14%）
    // 与 CSS 令牌层静态兜底（mcm-tokens.css #FF3A55 / #DB1F39）一致。
    private val DefaultBrandVivid = Color(0xFFFF3A55)
    private val DefaultBrandPress = Color(0xFFDB1F39)
    private val DefaultBrandSoft = Color(0xFFFFE9EC)
    /** 第五档：品牌色作「页面浅底上的文字」时的可读色（默认 #D81B33）。 */
    private val DefaultBrandText = Color(0xFFD81B33)
    /**
     * 第六档：品牌色作「品牌浅底（brandSoft）上的文字」时的可读色。
     * 默认 #C2182E，对 brandSoft #FFE9EC 对比 5.231（第五档 #D81B33 只有 4.393，不达标）。
     */
    private val DefaultBrandTextOnSoft = Color(0xFFC2182E)
    /**
     * 白字承载档（brandOnWhite）：品牌色作「承载白字」的底色时的可读色。
     * 默认 #C01B32 —— 默认品牌色 #FF2442 上压纯白只有 3.767（不达标），
     * 本档是「白字（含 85% / 90% 半透明白字）对其对比 ≥4.5」的最浅一档。
     */
    private val DefaultBrandOnWhite = Color(0xFFC01B32)
    /**
     * 品牌文字色的混色基座：start = mixSrgb(#7D0610, brand, 0.70f)，即 0.7*brand + 0.3*#7D0610。
     * 默认 #FF2442 下 = #D81B33，与 [DefaultBrandText] 逐字相同。
     * 与 H5 mcm.js mixHex(brand, '#7D0610', 70) 同式（pct 是第一个参数的占比）。
     */
    private val BrandTextMixBase = Color(0xFF7D0610)
    /**
     * 品牌文字色的对比基准底候选（静态浅底 #FFE9EC）。
     * 与 H5 mcm.js brandTextBaseBg() 同口径：取「派生 brandSoft」与本值中相对亮度更低者，
     * 因为深色文字的对比度 = (L底+0.05)/(L字+0.05)，底越暗对比越低。
     */
    private val BrandTextBaseRef = Color(0xFFFFE9EC)
    /**
     * 浅色页面底（与 [bg2] 浅色值同源），保留供中性灰体系引用。
     * 注意：品牌文字色的对比基准已改用 [BrandTextBaseRef]（#FFE9EC，更暗），
     * 见 [setBrand] 注释；本常量不再承担品牌文字对比基准职责。
     */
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
    /**
     * 白字承载档：品牌色作「承载白字」的底色（签到卡 / 会员卡等品牌渐变卡）。
     * 取「白字 85% 叠加后与该底色对比 ≥4.5」的**最浅**一档；渐变深端见 [brandOnWhiteDeep]。
     */
    var brandOnWhite by mutableStateOf(DefaultBrandOnWhite)
        private set

    /** 浅色模式下品牌文字的可读色：默认 #D81B33，后台换色时按与页面底对比度 ≥4.5 向黑校正。 */
    private var brandTextLight by mutableStateOf(DefaultBrandText)

    /**
     * 浅色模式下「品牌浅底上的品牌文字」的可读色（第六档）。
     * 默认 #C2182E（对 brandSoft #FFE9EC 对比 5.231）；后台换色时按同一算法派生。
     */
    private var brandTextOnSoftLight by mutableStateOf(DefaultBrandTextOnSoft)

    /** 品牌浅底（夜间自适应）：浅色用 brandSoft，夜间用品牌色 22% 叠加，避免夜间出现亮粉色块。 */
    val brandSoftSurface: Color get() = if (dark) brand.copy(alpha = 0.22f) else brandSoft

    /** 品牌色作为文字时的可读色：浅色 #D81B33（换色时按对比度校正）/ 夜间 brandVivid。 */
    val brandText: Color get() = if (dark) brandVivid else brandTextLight

    /**
     * 品牌色作为「品牌浅底（brandSoft）上的文字」时的可读色（第六档）。
     * 浅色 #C2182E（对 #FFE9EC 对比 5.231）。
     *
     * 与夜间模式无关：底色 [brandSoft] 本身不随夜间切换（夜间仍是浅粉 #FFE9EC），
     * 所以字色必须始终是深色可读档。若夜间改用 brandVivid（#FF3A55），
     * 它在 #FFE9EC 上的对比度只有 3.026（不达标），属于把浅底配亮字。
     */
    val brandTextOnSoft: Color get() = brandTextOnSoftLight

    /**
     * 品牌色作为「品牌浅底（[brandSoftSurface]）上的文字」时的可读色（第六档 · 夜间自适应底）。
     *
     * 浅色模式：[brandSoftSurface] == [brandSoft]，与 [brandTextOnSoft] 同值（#C2182E，对 #FFE9EC 5.231）。
     *
     * 夜间模式：[brandSoftSurface] 变成「品牌色 22% 叠加」的深色底（默认品牌色下合成到页面底约 #4D1E26），
     * 此时亮档 brandVivid（#FF3A55）在该底上只有 3.916（不达标），故改用「品牌色 + 白 各半」的亮品牌调
     * （默认 #FF92A1，对 #4D1E26 为 6.460，对最亮底 #56262F 仍有 5.763；自定义色样本最差 5.173）。
     *
     * 该档是 App 端独有的夜间自适应底配套色，H5 无对应底色，不参与两端逐字一致。
     */
    val brandTextOnSoftSurface: Color get() = if (dark) mixSrgb(brand, Color.White, 0.50f) else brandTextOnSoftLight

    /**
     * 品牌主按钮 / 角标底色：默认 #C01B32（[brandOnWhite] 白字承载档），配 [onBrand] 白字。
     * 白字对比度 6.0973（≥4.5 达标）；旧值 brandPress 仅 4.9214，余量不足。
     * 自定义品牌色由 [brandOnWhite] 按 ensureWhiteOnBrand 逐档取最浅达标档。
     */
    val brandFill: Color get() = brandOnWhite

    /**
     * 品牌操作位底色（按钮 / 开关轨道）：同样指向 [brandOnWhite] 白字承载档。
     * 旧值 brandPress 只有 4.9214（余量不足），承载档为 6.0973。
     */
    val brandAction: Color get() = brandOnWhite

    /**
     * 白字承载档的渐变深端：在 [brandOnWhite] 基础上再压深一档（sRGB 通道 14% 黑）。
     * 供品牌渐变卡（签到 / 会员）作渐变另一端；白字对其对比 ≥4.5（比承载档更暗，更达标）。
     */
    val brandOnWhiteDeep: Color get() = mixSrgb(brandOnWhite, Color.Black, 0.14f)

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
            // 默认色用契约常量，不走公式：公式解出的 #CF1A31 比第五档 #D81B33 更暗，
            // 而 H5 brandTextFor() 对默认色也是直接返回 #D81B33，两端必须逐字一致。
            brandTextLight = DefaultBrandText
            brandTextOnSoftLight = DefaultBrandTextOnSoft
            // 白字承载档同样走契约常量（默认 #C01B32），与公式分支不共用一套推导。
            brandOnWhite = DefaultBrandOnWhite
        } else {
            // 派生色一律走 sRGB 通道插值（mixSrgb），与 H5 mcm.js mixHex 同口径。
            // 比例与 H5 一一对应：vivid = 品牌90%+白10%、press = 品牌86%+黑14%、soft = 品牌10%+白90%。
            brandVivid = mixSrgb(base, Color.White, 0.10f)
            brandPress = mixSrgb(base, Color.Black, 0.14f)
            brandSoft = mixSrgb(base, Color.White, 0.90f)
            // 品牌文字色统一算法（与 H5 mcm.js brandTextFor() / brandTextOnSoftFor() 同式）：
            //   start = mixSrgb(#7D0610, brand, 0.70f)  →  0.7*brand + 0.3*#7D0610
            //   base2 = 派生 brandSoft 与 #FFE9EC 中相对亮度更低者（深色文字底越暗对比越低）
            //   text  = ensureContrast(start, base2)  逐档向黑直到 ≥4.5
            // 第五档（页面底/中性浅底上的品牌字）用 base2。
            val start = mixSrgb(BrandTextMixBase, base, 0.70f)
            val base2 = if (luminance(brandSoft) < luminance(BrandTextBaseRef)) brandSoft else BrandTextBaseRef
            brandTextLight = ensureContrast(start, base2)
            // 第六档（品牌浅底上的品牌字）：与第五档**共用同一起点 start**，但基准底多取一档 chip 底。
            // 为什么必须多取 chip12%（品牌 12% + 白 88%）：品牌浅底不止品牌 soft 一种，
            // 还有「chip 底」——实测相对亮度 #FFE9EC = 0.8559，而 chip12% = 0.8312 更暗；
            // 深色文字的对比度 = (L底+0.05)/(L字+0.05)，底越暗对比越低，chip 底才是真正最不利底。
            // 旧实现（base3 缺 chip12%）在随机 20 万自定义色里漏判 1719 个（0.86%），
            // 例 #F420E0 → #c7179b on #fee4fb 只有 4.399。
            // 不变式：base3 ≤ base2（更暗）⇒ 第六档亮度 ≤ 第五档亮度 ⇒ 第六档永远不浅于第五档。
            val chip12 = mixSrgb(base, Color.White, 0.88f)
            val base3 = listOf(brandSoft, chip12, BrandTextBaseRef).minByOrNull { luminance(it) }!!
            brandTextOnSoftLight = ensureContrast(start, base3)
            // 白字承载档：以 brandPress 为起点向黑逐档，取「白字 85% 叠加后对其自身 ≥4.5」的最浅一档。
            brandOnWhite = ensureWhiteOnBrand(brandPress)
        }
        return true
    }

    /**
     * sRGB 通道线性插值，语义与 androidx.compose.ui.graphics.lerp(a, b, f) 一致：
     * 结果 = a * (1 - f) + b * f。
     *
     * 为什么要自己写而不用 Compose 的 lerp：
     * Compose 1.8 的 lerp(Color, Color, Float) 在 **Oklab** 空间插值，不是 sRGB 通道插值。
     * 实测（Robolectric）：lerp(#FF2442, White, 0.10) = #FF4A56（Oklab），
     * 而 H5 mcm.js mixHex(brand, '#ffffff', 10) 是 sRGB 通道插值 = #FF3A55，两者差 10/255 以上。
     * 品牌派生色必须与 H5 逐字一致（契约常量 #FF3A55 / #DB1F39 就是 H5 sRGB 口径的解），
     * 故本项目统一走 sRGB 通道口径。
     */
    private fun mixSrgb(a: Color, b: Color, f: Float): Color {
        fun mix(x: Float, y: Float) = x * (1f - f) + y * f
        return Color(mix(a.red, b.red), mix(a.green, b.green), mix(a.blue, b.blue))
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
            // sRGB 通道插值向黑逐档，与 H5 mcm.js ensureContrast 的 mixHex(fg,'#000000',100-i/24*100) 同口径
            out = mixSrgb(fg, Color.Black, i / 24f)
            if (contrast(out, bg) >= 4.5f) break
        }
        return out
    }

    /**
     * 取「最浅的」一档品牌底色，使白字（默认 85% 透明度）叠加在其上后与该底色的对比度 ≥4.5。
     *
     * 为什么不能直接用 brandPress：
     *   默认色 #FF2442 上纯白只有 3.767、按压档 #DB1F39 上纯白 4.941，
     *   而 85% 半透明白字只有 3.767 / 3.19 —— 一律不达标。
     * 这里以 brandPress 为起点向黑逐档（与 [ensureContrast] 同口径：mixSrgb(base, Black, i/24)），
     * 取**第一个**满足条件的档位（即最浅的一档），尽量贴近原品牌观感。
     *
     * 半透明白字在底色上的实际合成色 = 底色 ×(1-alpha) + 白色 ×alpha，
     * 对比度按合成色与底色计算（WCAG 对半透明文字按合成后实际呈现色判定）。
     */
    private fun ensureWhiteOnBrand(base: Color, alpha: Float = 0.85f): Color {
        for (i in 0..24) {
            val v = mixSrgb(base, Color.Black, i / 24f)
            val on = Color(
                v.red * (1f - alpha) + alpha,
                v.green * (1f - alpha) + alpha,
                v.blue * (1f - alpha) + alpha,
            )
            if (contrast(on, v) >= 4.5f) return v
        }
        return Color.Black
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

/**
 * 外观效果令牌：卡片风格。
 * 0.6 全站风格起只有两种形态：border（白底 + 1px line2 描边，默认）/ shadow（轻投影）。
 * 旧版后台下发的 flat（以及任何未知值）一律回落 border —— 0.6 不再提供「无描边」白卡；
 * 线上 get_circles 目前仍会下发 theme.cardStyle="flat"（插件默认值），这里统一收敛到 border。
 */
object McmFx {
    var cardStyle by mutableStateOf("border")
        private set
    fun applyCardStyle(v: String) { cardStyle = if (v == "border" || v == "shadow") v else "border" }
}

/** 字重令牌（B 减重规则①：全站此前无 Light 档，层级只能靠加粗拉，越加越沉） */
object McmWeight {
    val light: FontWeight = FontWeight.Light      // 次级信息：简介 / 时间 / 计数 / 占位
    val normal: FontWeight = FontWeight.Normal
    val medium: FontWeight = FontWeight.Medium
    val semibold: FontWeight = FontWeight.SemiBold
    val bold: FontWeight = FontWeight.Bold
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
    val captionLight = 11.sp  // 轻量说明（配 McmWeight.light）：时间戳、计数等第三层信息
    val microLight = 10.sp    // 轻量微字（配 McmWeight.light）：占位、脚注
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
    val header = 48.dp                     // 顶栏高度（全站紧凑顶栏；原 52dp）
    val topBarHit = 44.dp                  // 顶栏图标热区
    val tabbar = 56.dp                     // --mcm-tabbar-h（不含系统导航栏 inset）
    val iconBtn = 36.dp                    // 顶栏图标点击热区
    val avatar = 38.dp                     // --mcm-avatar

    /** 全局正文内容最大宽度：宽屏（平板/折叠屏横屏）正文卡在此宽度并居中，顶栏/底栏/播放器不受限。 */
    val contentMaxWidth = 840.dp

    // ── 小红书式布局新增的尺寸（只加尺寸，不加色值）──
    val homeTabs = 44.dp                   // 首页频道 tab 行高（顶栏位置改为频道条）

    // ── Tab 行指示条与横滑提示 ──
    /** Tab 选中指示条宽度（0.6 规范：16dp 品牌色短横）。 */
    val tabIndicatorWidth = 16.dp
    /**
     * Tab 选中指示条厚度（0.6 规范：2dp）。
     *
     * 注意：Material3 1.3.2 的 `TabRowDefaults.PrimaryIndicator` 在本项目 Tab 行上下文里会被裁掉
     * 1dp（实测 2.dp→1dp、4.dp→3dp，恒定少 1dp），因此指示条改为自绘 Box，见 McmAnimatedTabs。
     */
    val tabIndicatorHeight = 2.dp
    /** 横滑提示渐隐遮罩宽度（栏目条左右两端的可横滑提示）。 */
    val tabEdgeFadeWidth = 16.dp
    val noteAvatar = 16.dp                 // 瀑布流卡片作者头像
    val noteGutter = 8.dp                  // 瀑布流左右边距 / 列间距（比正文页更窄，图片占比更大）
    val addBtn = 44.dp                     // 底栏中间「+」按钮
    val tabIcon = 24.dp                    // 底栏图标（收 20/24 两档整数；1.75 描边）
    val topBarBack = 24.dp                 // 顶栏返回箭头（收 20/24 两档整数）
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
    val noteColGap = 16.dp               // 双列列距（B 规则⑤：12→16）
    val noteRowGap = 16.dp               // 双列行距
    val touchMin = 48.dp                 // 最小触控目标

    // 头部
    val coverHeight = 156.dp
    /** S2 信息卡头像（混合定稿：无封面紧凑头，头像 62）。 */
    val infoAvatar = 62.dp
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
    val toolColsMax = 4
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
