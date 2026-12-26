package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.common.McmInlineLoading
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 模板 A · 列表型（全站共用）：
 *   组标题 13sp/600 text3 → 白卡圆角 12（1dp line2 描边）+ 左右 16 内边距的 52–60dp 行
 *   + 1px line 行间分割（左缩进 52 与标题对齐）。
 *
 * 用法：`SettingsGroup(title = "分组", rows = listOf(ProfileRowSpec(...)))`。
 * 需要 Switch 行传 `switch`；危险行传 `danger = true`（标题 brandText）；只读信息行传 `showArrow = false`。
 * 第一组（设置/钱包/订单列表）与第二组（通知/隐私/绑定/黑名单/关于/下载/草稿/地址）共用本文件。
 */

/** 分组标题：模板 A 的 13sp/600 text3，左缩进 4dp。 */
@Composable
internal fun SettingsGroupTitle(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f13,
        fontWeight = FontWeight.SemiBold,
        color = McmColors.text3,
        maxLines = 1,
        modifier = Modifier.padding(start = 4.dp, bottom = McmSpace.s2),
    )
}

/**
 * 白卡分组：圆角 12 + 1dp line2 描边，行间 1px line。
 * [title] 为 null 或空串时不画分组标题（用于只有一张卡、无标题的页面）。
 */
@Composable
internal fun SettingsGroup(
    title: String?,
    rows: List<ProfileRowSpec>,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    val shape = RoundedCornerShape(McmRadius.md)
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) SettingsGroupTitle(title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, shape),
        ) {
            rows.forEachIndexed { index, row ->
                SettingsRow(row)
                if (index < rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 52.dp)
                            .height(1.dp)
                            .background(McmColors.line),
                    )
                }
            }
        }
    }
}

/**
 * 模板 A 行：leading 24dp 图标盒（20dp 线性图标，可为空）+ 标题 15sp/600 + 可选副标题 12sp text3
 * + trailing（值 12sp text3 / Switch / 16dp 箭头），行高 ≥ 56dp。
 *
 * - `danger = true`：标题 brandText（删除 / 注销 / 退出登录等危险操作）。
 * - `switch != null`：右侧渲染 Switch，整行可点切换（Switch 自身点击同样走 [ProfileRowSpec.onClick]）。
 * - `showArrow = false`：只读信息行，不画箭头（也不显示可点态）。
 */
@Composable
internal fun SettingsRow(row: ProfileRowSpec) {
    val enabled = row.enabled
    val titleColor = when {
        !enabled -> McmColors.text4
        row.danger -> McmColors.brandText
        else -> McmColors.text
    }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = McmProfile.rowHeight)
                .padding(horizontal = McmProfile.gutter, vertical = McmProfile.rowPadV),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = row.icon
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
                    text = row.title,
                    fontSize = McmFont.noteTitle,
                    lineHeight = McmFont.noteTitleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = row.subtitle,
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val sw = row.switch
            if (sw != null) {
                Spacer(Modifier.width(McmSpace.s2))
                Switch(
                    checked = sw,
                    onCheckedChange = { row.onClick?.invoke() },
                    enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = McmColors.onBrand,
                        checkedTrackColor = McmColors.brandOnWhite,
                        uncheckedThumbColor = McmColors.bg,
                        uncheckedTrackColor = McmColors.bg3,
                        uncheckedBorderColor = McmColors.line2,
                    ),
                )
            } else {
                if (row.value.isNotBlank() || row.loading) {
                    Spacer(Modifier.width(McmSpace.s2))
                    if (row.loading) {
                        McmInlineLoading(
                            text = row.value.takeIf { it.isNotBlank() },
                            color = if (enabled) McmColors.text3 else McmColors.text4,
                            textStyle = TextStyle(fontSize = McmFont.caption),
                        )
                    } else {
                        Text(
                            text = row.value,
                            modifier = Modifier.widthIn(max = 170.dp),
                            fontSize = McmFont.caption,
                            color = if (enabled) McmColors.text3 else McmColors.text4,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                if (row.showArrow) {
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
    }
    if (row.onClick != null) {
        McmPressable(
            onClick = row.onClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            shape = RectangleShape,
            disabledAlpha = 1f,
        ) {
            content()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/**
 * 模板 A 白卡（圆角 12 + 1dp line2 描边 + 16 内边距）：用于摘要 / 表单 / 说明等非行列表块，
 * 与 [SettingsGroup] 的白卡视觉一致，保证页面内所有卡片同款。
 */
@Composable
internal fun ProfileSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape)
            .padding(McmSpace.s4),
        content = content,
    )
}
