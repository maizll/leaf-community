package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius

/**
 * 带 loading 态的按钮（共享交互层第三批，基于 Material3 [Button]）。
 *
 * 行为约定（见 INTERACTION.md 3.5 / INTERACTION-REDESIGN.md 第三节「按钮」）：
 * - loading = true 时：按钮不可点（`enabled = false`，防重复提交），标签替换为 14dp spinner + [loadingText]，
 *   配色保持原样不置灰。
 * - 宽度固定：正常态与 loading 态两层内容始终同时测量、互相叠放，由较大者决定按钮尺寸；
 *   切换 loading 只改变透明度与语义，不改变宽高。非当前态用 `clearAndSetSemantics {}` 剔除出语义树，
 *   读屏只会读到当前态文案。
 * - 未 loading 且 [enabled] = false 时按 M3 默认禁用态显示（38% 透明）。
 * - [textStyle] 可覆盖文案字阶（默认 15sp SemiBold），用于贴合本页既有按钮字号（如设置页中性退出按钮）。
 * - 点击与禁用语义由 M3 Button 提供（ripple、最小 48dp 触控目标）。不发电请求、不管理状态。
 *
 * 用法：
 * ```
 * McmLoadingButton(
 *     text = "保存",
 *     loading = saving,
 *     loadingText = "保存中…",
 *     onClick = { save() },
 * )
 * ```
 */
@Composable
fun McmLoadingButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loadingText: String = text + "中…",
    icon: ImageVector? = null,
    containerColor: Color = McmColors.brandFill,
    contentColor: Color = McmColors.onBrand,
    shape: Shape = RoundedCornerShape(McmRadius.md),
    textStyle: TextStyle? = null,
) {
    val resolvedTextStyle = textStyle ?: TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold)
    val colors = if (loading) {
        // loading 时按钮被禁用（防重复点击），但外观保持主色，不变成灰色禁用态
        ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor,
            disabledContentColor = contentColor,
        )
    } else {
        ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        )
    }

    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled && !loading,
        shape = shape,
        colors = colors,
    ) {
        Box(contentAlignment = Alignment.Center) {
            // 正常态：始终参与测量（保证宽度不随 loading 变化）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .alpha(if (loading) 0f else 1f)
                    .then(if (loading) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = resolvedTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // loading 态：常驻测量，非 loading 时透明并从语义树移除
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .alpha(if (loading) 1f else 0f)
                    .then(if (loading) Modifier else Modifier.clearAndSetSemantics {}),
            ) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(14.dp)
                        .testTag("mcm-loading-spinner"),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = loadingText,
                    style = resolvedTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
