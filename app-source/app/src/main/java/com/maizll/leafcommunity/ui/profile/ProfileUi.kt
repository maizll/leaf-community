package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.mcmCard

/**
 * 「我的」二级页面共用视觉件（v2 设计稿：design-mockups/ProfileV2.html / SettingsV2.html）：
 *  - 卡片：bg 底、圆角由调用方指定（设置页统一 16dp），无彩色底、无彩色图标
 *  - 列表行：24dp 图标盒 + 20dp 线性图标 + 标题（body 14sp）+ 右侧值（caption 12sp）+ 箭头，行高 56dp
 *  - 图标：全部来自 [ProfileIcons]，24 viewBox、1.8 描边、圆头圆角，由 Icon(tint) 统一着色
 *  - 文字：只取 McmFont.title / body / caption 三级
 */

/** 二级页卡片统一圆角（12dp，沿用旧页面）。设置页分组卡片用 [McmProfile.cardRadius]。 */
internal val ProfileCardShape = RoundedCornerShape(McmRadius.md)

/**
 * 「我的」/「设置」页内置线性图标（24×24 viewBox，统一 1.8 描边，不引 material-icons）。
 * 路径数据与设计稿里的 SVG symbol 一一对应，颜色统一由 Icon(tint) 着色，这里固定黑色。
 */
internal object ProfileIcons {

    private fun strokeIcon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
            strokeLineWidth = McmProfile.iconStroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val Wallet: ImageVector by lazy {
        strokeIcon(
            "pf_wallet",
            "M3.5 17.5V7.5h17v10a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2zM3.5 7.5L5.6 5h11.8L20 7.5M16.4 13.5h1",
        )
    }

    val Bell: ImageVector by lazy {
        strokeIcon(
            "pf_bell",
            "M6 16v-5a6 6 0 0 1 12 0v5l2 2H4zM10 20.4c.5.8 1.2 1.2 2 1.2s1.5-.4 2-1.2",
        )
    }

    val Lock: ImageVector by lazy {
        strokeIcon(
            "pf_lock",
            "M6.5 11h11v9h-11zM9 11V8a3 3 0 0 1 6 0v3M12 14.4v2.2",
        )
    }

    val Shield: ImageVector by lazy {
        strokeIcon(
            "pf_shield",
            "M12 3.5L19 6.5V12c0 4.2-3 7.3-7 8.5-4-1.2-7-4.3-7-8.5V6.5zM9 12l2.2 2.2L15.2 10",
        )
    }

    val Note: ImageVector by lazy {
        strokeIcon(
            "pf_note",
            "M5.5 4H15l3.5 3.5V20h-13zM15 4v3.5h3.5M8.5 12h7M8.5 15.5h5",
        )
    }

    val Pin: ImageVector by lazy {
        strokeIcon(
            "pf_pin",
            "M12 21s6-5.4 6-10.5a6 6 0 0 0-12 0C6 15.6 12 21 12 21zM12 9.2l1.3 1.2-1.3 1.3-1.3-1.3z",
        )
    }

    val Gift: ImageVector by lazy {
        strokeIcon(
            "pf_gift",
            "M4.5 10h15v10h-15zM3.5 7h17v3h-17zM12 7v13M12 7c-1.5-3-4.5-2.5-4.5-.8 0 1.2 1.5.8 4.5.8M12 7c1.5-3 4.5-2.5 4.5-.8 0 1.2-1.5.8-4.5.8",
        )
    }

    val Crown: ImageVector by lazy {
        strokeIcon(
            "pf_crown",
            "M4 18L3 8l5 4 4-7 4 7 5-4-1 10zM4.5 21h15",
        )
    }

    val Medal: ImageVector by lazy {
        strokeIcon(
            "pf_medal",
            "M8.5 4L6 8.5l3 1M15.5 4L18 8.5l-3 1M12 9.5a5 5 0 1 0 0 10 5 5 0 0 0 0-10zM12 12.4l.9 1.7 1.9.3-1.4 1.3.4 1.9-1.8-.9-1.8.9.4-1.9-1.4-1.3 1.9-.3z",
        )
    }

    val Sliders: ImageVector by lazy {
        strokeIcon(
            "pf_sliders",
            "M4 7h16M4 12h16M4 17h16M9 5.4v3.2M15 10.4v3.2M8 15.4v3.2",
        )
    }

    val Palette: ImageVector by lazy {
        strokeIcon(
            "pf_palette",
            "M12 3.8C7 3.8 3.5 7.5 3.5 12c0 4.5 3.5 8 8 8 1.5 0 2-1 2-2 0-1.5 1.5-2 3-2h1.5c2 0 2.5-1.5 2.5-3 0-5-3.5-9.2-8.5-9.2zM7.5 11h.1M10.5 8h.1M14 8.5h.1M16.5 11.5h.1",
        )
    }

    val Trash: ImageVector by lazy {
        strokeIcon(
            "pf_trash",
            "M5 7h14M9.5 7V4.8h5V7M6.6 7l1 13h8.8l1-13M10 10.5v6M14 10.5v6",
        )
    }

    val Info: ImageVector by lazy {
        strokeIcon(
            "pf_info",
            "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM12 11v5.3M12 7.8h.1",
        )
    }

    val Edit: ImageVector by lazy {
        strokeIcon(
            "pf_edit",
            "M4 20l1.2-5L15.5 4.7l3.8 3.8L9 18.8zM13.5 6.7l3.8 3.8",
        )
    }

    val Receipt: ImageVector by lazy {
        strokeIcon(
            "pf_receipt",
            "M5 3.5h14v17l-3-2-3 2-3-2-3 2-2-2zM8.5 8h7M8.5 12h7",
        )
    }

    val Card: ImageVector by lazy {
        strokeIcon(
            "pf_card",
            "M3.5 5.5h17v13h-17zM3.5 9.5h17M7 14h4",
        )
    }

    // ── v2 新增：功能入口与设置行专用线性图标 ──────────────────────────

    /** 收益：坐标轴 + 上升折线。 */
    val Trending: ImageVector by lazy {
        strokeIcon(
            "pf_trending",
            "M4 4v16h16M7 15l4-4 3 2.5L19 7M15.5 7H19v3.5",
        )
    }

    /** 购物车。 */
    val Cart: ImageVector by lazy {
        strokeIcon(
            "pf_cart",
            "M3.5 4.5h2.3l2.4 11h10.6l1.7-7H6.5M10.8 19.2a1.3 1.3 0 1 1-2.6 0 1.3 1.3 0 1 1 2.6 0zM18.8 19.2a1.3 1.3 0 1 1-2.6 0 1.3 1.3 0 1 1 2.6 0z",
        )
    }

    /** 签到：日历 + 对勾。 */
    val CalendarCheck: ImageVector by lazy {
        strokeIcon(
            "pf_calendar_check",
            "M8 3v3M16 3v3M3.5 9h17M5 5.5h14A1.5 1.5 0 0 1 20.5 7V20a1 1 0 0 1-1 1h-15a1 1 0 0 1-1-1V7A1.5 1.5 0 0 1 5 5.5zM8 14l3 3 5-5.5",
        )
    }

    /** 备用入口图标（四宫格）。 */
    val Grid: ImageVector by lazy {
        strokeIcon(
            "pf_grid",
            "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z",
        )
    }

    /** 列表行右侧箭头。 */
    val Chevron: ImageVector by lazy {
        strokeIcon(
            "pf_chevron",
            "M9 5.5L15.5 12L9 18.5",
        )
    }

    /** 身份认证：证件卡。 */
    val IdCard: ImageVector by lazy {
        strokeIcon(
            "pf_idcard",
            "M3.5 5.5h17v13h-17zM8.5 12.2a1.8 1.8 0 1 0 0-3.6 1.8 1.8 0 0 0 0 3.6zM5.7 15.4c.4-1.6 1.4-2.4 2.8-2.4s2.4.8 2.8 2.4M14 9.5h3.8M14 13h3.8",
        )
    }

    /** 封禁申诉：旗帜。 */
    val Flag: ImageVector by lazy {
        strokeIcon(
            "pf_flag",
            "M6 3.5V20.5M6 4.5h12L15.5 8 18 11.5H6",
        )
    }

    /** 黑名单：禁止。 */
    val Block: ImageVector by lazy {
        strokeIcon(
            "pf_block",
            "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM6 6l12 12",
        )
    }

    /** 阅读字号：一大一小两个 A。 */
    val TextSize: ImageVector by lazy {
        strokeIcon(
            "pf_text_size",
            "M4 18L8 6l4 12M5.5 14h5M14 18l3-8 3 8M15 15.5h4",
        )
    }

    /** 深色模式：月牙。 */
    val Moon: ImageVector by lazy {
        strokeIcon(
            "pf_moon",
            "M20.5 14.6c-1.2.8-2.7 1.3-4.3 1.3-4.6 0-8.4-3.5-8.4-7.9 0-1.8.6-3.5 1.6-4.8C5.7 4.3 3 7.9 3 12.2c0 5 4.2 9.1 9.3 9.1 3.9 0 7.3-2.4 8.2-6.7z",
        )
    }

    /** 阅读行距：多行文本 + 上下箭头。 */
    val LineSpacing: ImageVector by lazy {
        strokeIcon(
            "pf_line_spacing",
            "M4 6h11M4 10h9M4 14h11M4 18h9M19 5v14M16.5 7.5L19 5l2.5 2.5M16.5 16.5L19 19l2.5-2.5",
        )
    }

    /** 我的下载：向下箭头 + 托盘。 */
    val Download: ImageVector by lazy {
        strokeIcon(
            "pf_download",
            "M12 3.5V15M7.5 10.5L12 15l4.5-4.5M4.5 16.5V19c0 1 .7 1.5 1.7 1.5h11.6c1 0 1.7-.5 1.7-1.5v-2.5",
        )
    }

    /** 检查更新：环形刷新箭头。 */
    val Refresh: ImageVector by lazy {
        strokeIcon(
            "pf_refresh",
            "M20 8c-1.4-2.7-4.2-4.5-7.4-4.5-4.7 0-8.6 3.9-8.6 8.6s3.9 8.6 8.6 8.6c4 0 7.4-2.7 8.4-6.4M20.5 3.8v4.4h-4.4",
        )
    }

    /** 清理缓存：星芒。 */
    val Sparkles: ImageVector by lazy {
        strokeIcon(
            "pf_sparkles",
            "M12 3.5L14 10l6.5 2L14 14l-2 6.5L10 14l-6.5-2L10 10zM18.5 3.2l.7 2.1 2.1.7-2.1.7-.7 2.1-.7-2.1-2.1-.7 2.1-.7z",
        )
    }

    /** 专题：文件夹。 */
    val Folder: ImageVector by lazy {
        strokeIcon(
            "pf_folder",
            "M3.5 6.5h6l2 2h9v10h-17z",
        )
    }

    /** 站点地址：地球。 */
    val Globe: ImageVector by lazy {
        strokeIcon(
            "pf_globe",
            "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM3.5 12h17M12 3.5c-2.5 2.4-3.8 5.2-3.8 8.5s1.3 6.1 3.8 8.5c2.5-2.4 3.8-5.2 3.8-8.5S14.5 5.9 12 3.5z",
        )
    }
}

/** 设置页行定义：标题 + 线性图标 + 右侧值，点击行为由调用方给出。 */
internal data class ProfileRowSpec(
    val title: String,
    val icon: ImageVector,
    val value: String = "",
    val enabled: Boolean = true,
    val onClick: (() -> Unit)? = null,
)

/** 我的页二级页面输入框统一配色：浅灰底、透明描边，聚焦时仅光标品牌红。 */
@Composable
internal fun profileInputColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = McmColors.bg2,
    unfocusedBorderColor = McmColors.bg2,
    disabledBorderColor = McmColors.bg2,
    focusedTextColor = McmColors.text,
    unfocusedTextColor = McmColors.text,
    disabledTextColor = McmColors.text3,
    cursorColor = McmColors.brand,
    focusedContainerColor = McmColors.bg2,
    unfocusedContainerColor = McmColors.bg2,
    disabledContainerColor = McmColors.bg3,
    focusedPlaceholderColor = McmColors.text4,
    unfocusedPlaceholderColor = McmColors.text4,
)

/** 未登录引导卡：登录成功后 Session.state 变化，外层页面自动重新加载。 */
@Composable
internal fun ProfileLoginHint(
    text: String,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ProfileCardShape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, ProfileCardShape)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.brandSoftSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Me,
                contentDescription = null,
                tint = McmColors.brandText,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text(
            text = text,
            fontSize = McmFont.body,
            color = McmColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s4))
        Button(
            onClick = onLogin,
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandAction,
                contentColor = McmColors.onBrand,
            ),
            shape = RoundedCornerShape(McmRadius.full),
            modifier = Modifier.height(McmProfile.buttonHeight),
        ) {
            Text("去登录", fontSize = McmFont.body, fontWeight = FontWeight.Medium)
        }
    }
}

/** bg 底圆角 12 卡片（带 inner padding，无彩色、无阴影）。 */
@Composable
internal fun ProfileCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ProfileListCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(McmSpace.s4),
            content = content,
        )
    }
}

/** bg 底圆角 12 列表卡（不带 inner padding，行自带 16dp 左右边距）。 */
@Composable
internal fun ProfileListCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .mcmCard(shape),
        content = content,
    )
}

/**
 * 分组标题：caption 12sp 轻量灰字，左缩进 4dp。
 * 颜色用 text2 而不是 text3：设置页标题落在 bg2 底上，text3 在 #F5F6F8 上仅约 4.36:1，
 * 不满足正文 4.5:1；text2 在 bg2 上约 7.6:1（夜间约 11:1）。
 */
@Composable
internal fun ProfileSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = McmProfile.sectionTitleInset),
        fontSize = McmFont.caption,
        fontWeight = FontWeight.Normal,
        color = McmColors.text2,
        maxLines = 1,
    )
}

/** 卡片内分割线：1dp，默认左缩进 16dp；设置页传 52dp（与标题左缘对齐）。 */
@Composable
internal fun ProfileDivider(insetStart: Dp = McmSpace.s4) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = insetStart)
            .height(McmProfile.dividerHeight)
            .background(McmColors.line),
    )
}

/**
 * 设置页分组：轻量小号灰字标题 + 8dp + 统一圆角卡片，行与行之间由 1dp 分割线隔开。
 * 分组内所有行共用同一 [ProfileRowSpec] 形状，保证图标、字号、行高一致。
 */
@Composable
internal fun ProfileSettingsGroup(
    title: String,
    rows: List<ProfileRowSpec>,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        ProfileSectionTitle(title)
        Spacer(Modifier.height(McmProfile.groupTitleGap))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .mcmCard(RoundedCornerShape(McmProfile.cardRadius)),
        ) {
            rows.forEachIndexed { index, row ->
                ProfileRow(
                    title = row.title,
                    icon = row.icon,
                    value = row.value,
                    enabled = row.enabled,
                    onClick = row.onClick,
                )
                if (index < rows.lastIndex) {
                    ProfileDivider(insetStart = McmProfile.dividerInset)
                }
            }
        }
    }
}

/**
 * 列表行：左 24dp 图标盒（20dp 线性图标）+ 标题（body）+ 右侧值（caption）+ 箭头。
 * 最小高度 56dp；[onClick] 为空时整行不可点。
 */
@Composable
internal fun ProfileRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String = "",
    subtitle: String = "",
    icon: ImageVector? = null,
    showArrow: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = McmProfile.rowHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = McmProfile.gutter, vertical = McmProfile.rowPadV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.size(McmProfile.rowIconBox),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) McmColors.text3 else McmColors.text4,
                    modifier = Modifier.size(McmProfile.rowIcon),
                )
            }
            Spacer(Modifier.width(McmProfile.rowIconGap))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = McmFont.body,
                fontWeight = FontWeight.Medium,
                color = if (enabled) McmColors.text else McmColors.text4,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value.isNotBlank()) {
            Spacer(Modifier.width(McmSpace.s2))
            Text(
                text = value,
                modifier = Modifier.widthIn(max = 170.dp),
                fontSize = McmFont.caption,
                color = McmColors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(McmSpace.s1))
            trailing()
        }
        if (showArrow && trailing == null) {
            Spacer(Modifier.width(McmProfile.rowValueGap))
            Icon(
                imageVector = ProfileIcons.Chevron,
                contentDescription = null,
                tint = if (enabled) McmColors.text3 else McmColors.text4,
                modifier = Modifier.size(McmProfile.arrow),
            )
        }
    }
}

/** 主按钮：品牌实心胶囊（白字 ≥ 4.5:1），禁用为浅灰底灰字。 */
@Composable
internal fun ProfilePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = McmColors.brandAction,
            contentColor = McmColors.onBrand,
            disabledContainerColor = McmColors.bg3,
            disabledContentColor = McmColors.text4,
        ),
        shape = RoundedCornerShape(McmProfile.buttonRadius),
        modifier = modifier
            .fillMaxWidth()
            .height(McmProfile.buttonHeight),
    ) {
        Text(text, fontSize = McmFont.body, fontWeight = FontWeight.SemiBold)
    }
}

/** 次按钮：浅灰底胶囊，用于「取消 / 暂不」等次要动作。 */
@Composable
internal fun ProfileSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = McmColors.bg2,
            contentColor = McmColors.text2,
            disabledContainerColor = McmColors.bg2,
            disabledContentColor = McmColors.text4,
        ),
        shape = RoundedCornerShape(McmProfile.buttonRadius),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = McmSpace.s4),
        modifier = modifier
            .fillMaxWidth()
            .height(McmProfile.buttonHeight),
    ) {
        Text(text, fontSize = McmFont.body, fontWeight = FontWeight.Medium)
    }
}

/** 卡片式中性按钮：设置页「退出登录」用（bg 卡片 + 圆角 16dp + 48dp 高，不用品牌色）。 */
@Composable
internal fun ProfileCardButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(McmProfile.logoutHeight)
            .mcmCard(RoundedCornerShape(McmProfile.cardRadius))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = McmFont.body,
            fontWeight = FontWeight.Medium,
            color = if (enabled) McmColors.text else McmColors.text4,
            maxLines = 1,
        )
    }
}

/** 通知 / 隐私页开关统一配色：开启品牌红轨道，关闭浅灰轨道。 */
@Composable
internal fun profileSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = McmColors.onBrand,
    checkedTrackColor = McmColors.brandAction,
    checkedBorderColor = McmColors.brandAction,
    uncheckedThumbColor = McmColors.bg,
    uncheckedTrackColor = McmColors.line2,
    uncheckedBorderColor = McmColors.line2,
    disabledCheckedThumbColor = McmColors.bg,
    disabledCheckedTrackColor = McmColors.brandSoftSurface,
    disabledUncheckedThumbColor = McmColors.bg,
    disabledUncheckedTrackColor = McmColors.bg3,
    disabledUncheckedBorderColor = McmColors.line,
)

/** 行内错误提示。 */
@Composable
internal fun ProfileInlineError(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    Text(
        text = text,
        fontSize = McmFont.caption,
        color = McmColors.badgeV,
        modifier = modifier.padding(top = McmSpace.s2),
    )
}
