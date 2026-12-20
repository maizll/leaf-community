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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.mcmCard

/**
 * 「我的」二级页面共用视觉件，对齐小红书个人中心 / 设置页的样式：
 *  - 卡片：白底、圆角 12、0.5~1dp 浅描边，无阴影
 *  - 列表行：左图标 + 标题 + 右侧值 + 箭头，最小行高 52dp，分割线浅
 *  - 按钮：主按钮品牌红胶囊（实心圆角），次按钮浅灰底胶囊
 *  - 输入框：浅灰底、透明描边、圆角 12
 */

/** 二级页卡片统一圆角（12dp）。 */
internal val ProfileCardShape = RoundedCornerShape(McmRadius.md)

/**
 * 我的二级页面用的内置线性图标（24×24 描边，与 McmIcons 同一画法，不引 material-icons）。
 * 颜色统一由 Icon(tint = ...) 着色，这里固定黑色。
 */
internal object ProfileIcons {

    private fun strokeIcon(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    val Wallet: ImageVector by lazy {
        strokeIcon("pf_wallet") {
            moveTo(3.5f, 17.5f); lineTo(3.5f, 7.5f); lineTo(20.5f, 7.5f); lineTo(20.5f, 17.5f)
            curveTo(20.5f, 18.6f, 19.6f, 19.5f, 18.5f, 19.5f); lineTo(5.5f, 19.5f)
            curveTo(4.4f, 19.5f, 3.5f, 18.6f, 3.5f, 17.5f); close()
            moveTo(3.5f, 7.5f); lineTo(5.6f, 5f); lineTo(17.4f, 5f); lineTo(20f, 7.5f)
            moveTo(16.4f, 13.5f); lineTo(17.4f, 13.5f)
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("pf_bell") {
            moveTo(6f, 16f); lineTo(6f, 11f)
            curveTo(6f, 7.6f, 8.5f, 5f, 12f, 5f)
            curveTo(15.5f, 5f, 18f, 7.6f, 18f, 11f)
            lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
            moveTo(10f, 20.4f)
            curveTo(10.5f, 21.2f, 11.2f, 21.6f, 12f, 21.6f)
            curveTo(12.8f, 21.6f, 13.5f, 21.2f, 14f, 20.4f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("pf_lock") {
            moveTo(6.5f, 11f); lineTo(17.5f, 11f); lineTo(17.5f, 20f); lineTo(6.5f, 20f); close()
            moveTo(9f, 11f); lineTo(9f, 8f)
            curveTo(9f, 6.2f, 10.3f, 4.8f, 12f, 4.8f)
            curveTo(13.7f, 4.8f, 15f, 6.2f, 15f, 8f); lineTo(15f, 11f)
            moveTo(12f, 14.4f); lineTo(12f, 16.6f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("pf_shield") {
            moveTo(12f, 3.5f); lineTo(19f, 6.5f); lineTo(19f, 12f)
            curveTo(19f, 16.2f, 16f, 19.3f, 12f, 20.5f)
            curveTo(8f, 19.3f, 5f, 16.2f, 5f, 12f)
            lineTo(5f, 6.5f); close()
            moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.2f, 10f)
        }
    }

    val Note: ImageVector by lazy {
        strokeIcon("pf_note") {
            moveTo(5.5f, 4f); lineTo(15f, 4f); lineTo(18.5f, 7.5f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
            moveTo(15f, 4f); lineTo(15f, 7.5f); lineTo(18.5f, 7.5f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
            moveTo(8.5f, 15.5f); lineTo(13.5f, 15.5f)
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("pf_pin") {
            moveTo(12f, 21f)
            curveTo(12f, 21f, 18f, 15.6f, 18f, 10.5f)
            curveTo(18f, 7.2f, 15.3f, 4.5f, 12f, 4.5f)
            curveTo(8.7f, 4.5f, 6f, 7.2f, 6f, 10.5f)
            curveTo(6f, 15.6f, 12f, 21f, 12f, 21f); close()
            moveTo(12f, 9.4f); lineTo(13.3f, 10.6f); lineTo(12f, 11.9f); lineTo(10.7f, 10.6f); close()
        }
    }

    val Gift: ImageVector by lazy {
        strokeIcon("pf_gift") {
            moveTo(4.5f, 10f); lineTo(19.5f, 10f); lineTo(19.5f, 20f); lineTo(4.5f, 20f); close()
            moveTo(3.5f, 7f); lineTo(20.5f, 7f); lineTo(20.5f, 10f); lineTo(3.5f, 10f); close()
            moveTo(12f, 7f); lineTo(12f, 20f)
            moveTo(12f, 7f)
            curveTo(10.5f, 4f, 7.5f, 4.5f, 7.5f, 6.2f)
            curveTo(7.5f, 7.4f, 9f, 7f, 12f, 7f)
            moveTo(12f, 7f)
            curveTo(13.5f, 4f, 16.5f, 4.5f, 16.5f, 6.2f)
            curveTo(16.5f, 7.4f, 15f, 7f, 12f, 7f)
        }
    }

    val Crown: ImageVector by lazy {
        strokeIcon("pf_crown") {
            moveTo(4f, 18f); lineTo(3f, 8f); lineTo(8f, 12f); lineTo(12f, 5f)
            lineTo(16f, 12f); lineTo(21f, 8f); lineTo(20f, 18f); close()
            moveTo(4.5f, 21f); lineTo(19.5f, 21f)
        }
    }

    val Medal: ImageVector by lazy {
        strokeIcon("pf_medal") {
            moveTo(8.5f, 4f); lineTo(6f, 8.5f); lineTo(9f, 9.5f)
            moveTo(15.5f, 4f); lineTo(18f, 8.5f); lineTo(15f, 9.5f)
            moveTo(12f, 9.5f)
            curveTo(15f, 9.5f, 17f, 11.7f, 17f, 14.5f)
            curveTo(17f, 17.3f, 15f, 19.5f, 12f, 19.5f)
            curveTo(9f, 19.5f, 7f, 17.3f, 7f, 14.5f)
            curveTo(7f, 11.7f, 9f, 9.5f, 12f, 9.5f); close()
            moveTo(12f, 12.4f); lineTo(12.9f, 14.1f); lineTo(14.8f, 14.4f)
            lineTo(13.4f, 15.7f); lineTo(13.8f, 17.6f); lineTo(12f, 16.7f); lineTo(10.2f, 17.6f)
            lineTo(10.6f, 15.7f); lineTo(9.2f, 14.4f); lineTo(11.1f, 14.1f); close()
        }
    }

    val Sliders: ImageVector by lazy {
        strokeIcon("pf_sliders") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(20f, 17f)
            moveTo(9f, 5.4f); lineTo(9f, 8.6f)
            moveTo(15f, 10.4f); lineTo(15f, 13.6f)
            moveTo(8f, 15.4f); lineTo(8f, 18.6f)
        }
    }

    val Palette: ImageVector by lazy {
        strokeIcon("pf_palette") {
            moveTo(12f, 3.8f)
            curveTo(7f, 3.8f, 3.5f, 7.5f, 3.5f, 12f)
            curveTo(3.5f, 16.5f, 7f, 20f, 11.5f, 20f)
            curveTo(13f, 20f, 13.5f, 19f, 13.5f, 18f)
            curveTo(13.5f, 16.5f, 15f, 16f, 16.5f, 16f)
            lineTo(18f, 16f)
            curveTo(20f, 16f, 20.5f, 14.5f, 20.5f, 13f)
            curveTo(20.5f, 8f, 17f, 3.8f, 12f, 3.8f); close()
            moveTo(7.5f, 11f); lineTo(7.6f, 11f)
            moveTo(10.5f, 8f); lineTo(10.6f, 8f)
            moveTo(14f, 8.5f); lineTo(14.1f, 8.5f)
            moveTo(16.5f, 11.5f); lineTo(16.6f, 11.5f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("pf_trash") {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(9.5f, 7f); lineTo(9.5f, 4.8f); lineTo(14.5f, 4.8f); lineTo(14.5f, 7f)
            moveTo(6.6f, 7f); lineTo(7.6f, 20f); lineTo(16.4f, 20f); lineTo(17.4f, 7f)
            moveTo(10f, 10.5f); lineTo(10f, 16.5f)
            moveTo(14f, 10.5f); lineTo(14f, 16.5f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("pf_info") {
            moveTo(12f, 3.5f)
            curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
            curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
            curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
            curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f); close()
            moveTo(12f, 11f); lineTo(12f, 16.3f)
            moveTo(12f, 7.8f); lineTo(12.1f, 7.8f)
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("pf_edit") {
            moveTo(4f, 20f); lineTo(5.2f, 15f); lineTo(15.5f, 4.7f); lineTo(19.3f, 8.5f)
            lineTo(9f, 18.8f); close()
            moveTo(13.5f, 6.7f); lineTo(17.3f, 10.5f)
        }
    }

    val Receipt: ImageVector by lazy {
        strokeIcon("pf_receipt") {
            moveTo(5f, 3.5f); lineTo(19f, 3.5f); lineTo(19f, 20.5f); lineTo(16f, 18.5f)
            lineTo(13f, 20.5f); lineTo(10f, 18.5f); lineTo(7f, 20.5f); lineTo(5f, 18.5f); close()
            moveTo(8.5f, 8f); lineTo(15.5f, 8f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
        }
    }

    val Card: ImageVector by lazy {
        strokeIcon("pf_card") {
            moveTo(3.5f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f); lineTo(3.5f, 18.5f); close()
            moveTo(3.5f, 9.5f); lineTo(20.5f, 9.5f)
            moveTo(7f, 14f); lineTo(11f, 14f)
        }
    }
}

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
                .background(McmColors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Me,
                contentDescription = null,
                tint = McmColors.brand,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text(
            text = text,
            fontSize = McmFont.f14,
            color = McmColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s4))
        Button(
            onClick = onLogin,
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brand,
                contentColor = McmColors.bg,
            ),
            shape = RoundedCornerShape(McmRadius.full),
            modifier = Modifier.height(40.dp),
        ) {
            Text("去登录", fontSize = McmFont.f14, fontWeight = FontWeight.Medium)
        }
    }
}

/** 白底圆角 12 卡片（带 inner padding，轻描边，无阴影）。 */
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

/** 白底圆角 12 列表卡（不带 inner padding，行自带 16dp 左右边距）。 */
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

/** 分组标题：小号灰字。 */
@Composable
internal fun ProfileSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = McmSpace.s1),
        fontSize = McmFont.f13,
        fontWeight = FontWeight.SemiBold,
        color = McmColors.text2,
    )
}

/** 卡片内浅分割线，左侧与行文字对齐留出图标宽度。 */
@Composable
internal fun ProfileDivider(insetStart: Dp = McmSpace.s4) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = insetStart)
            .height(0.5.dp)
            .background(McmColors.line),
    )
}

/**
 * 列表行：左图标（可选）+ 标题（+说明）+ 右侧值 + 箭头 / 自定义 trailing。
 * 最小高度 52dp；[onClick] 为空时整行不可点。
 */
@Composable
internal fun ProfileRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String = "",
    subtitle: String = "",
    icon: ImageVector? = null,
    accent: Color = McmColors.brand,
    showArrow: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = McmFont.f15,
                fontWeight = FontWeight.Medium,
                color = if (enabled) McmColors.text else McmColors.text4,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = McmFont.f12,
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
                fontSize = McmFont.f13,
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
            Spacer(Modifier.width(McmSpace.s1))
            Icon(
                imageVector = McmIcons.Back,
                contentDescription = null,
                tint = McmColors.text4,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(180f),
            )
        }
    }
}

/** 主按钮：品牌红实心胶囊，禁用为浅灰底灰字。 */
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
            containerColor = McmColors.brand,
            contentColor = McmColors.bg,
            disabledContainerColor = McmColors.bg3,
            disabledContentColor = McmColors.text4,
        ),
        shape = RoundedCornerShape(McmRadius.full),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Text(text, fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold)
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
        shape = RoundedCornerShape(McmRadius.full),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = McmSpace.s4),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Text(text, fontSize = McmFont.f15, fontWeight = FontWeight.Medium)
    }
}

/** 通知 / 隐私页开关统一配色：开启品牌红轨道，关闭浅灰轨道。 */
@Composable
internal fun profileSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = McmColors.bg,
    checkedTrackColor = McmColors.brand,
    checkedBorderColor = McmColors.brand,
    uncheckedThumbColor = McmColors.bg,
    uncheckedTrackColor = McmColors.line2,
    uncheckedBorderColor = McmColors.line2,
    disabledCheckedThumbColor = McmColors.bg,
    disabledCheckedTrackColor = McmColors.brandSoft,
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
        fontSize = McmFont.f12,
        color = McmColors.badgeV,
        modifier = modifier.padding(top = McmSpace.s2),
    )
}
