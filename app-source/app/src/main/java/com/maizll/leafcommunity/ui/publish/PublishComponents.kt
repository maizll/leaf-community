package com.maizll.leafcommunity.ui.publish

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 发布页包内共用的小控件，统一走小红书笔记编辑器的视觉语言：
 * 无边框大字号输入、胶囊 chip、圆角卡片 + 52dp 设置行、虚线添加框、角标删除按钮。
 */

/** 胶囊 chip：选中为品牌红底白字（小红书主色块），未选中为浅灰底；高度 32dp。 */
@Composable
internal fun PublishChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.full)
    // 视觉仍是 32dp 高胶囊，热区由共享 McmPressable 统一到 ≥48dp（按下有规范 ripple；禁用不降透明保持旧外观）。
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        disabledAlpha = 1f,
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(
                    when {
                        !enabled -> McmColors.bg3
                        selected -> McmColors.brandSoft
                        else -> McmColors.bg3
                    },
                )
                .then(if (selected && enabled) Modifier.border(1.dp, McmColors.brand, shape) else Modifier)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = McmFont.f13,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> McmColors.text4
                    selected -> McmColors.brandTextOnSoft
                    else -> McmColors.text2
                },
                maxLines = 1,
            )
        }
    }
}

/** 设置分组标题：小号灰字，贴在卡片上方。 */
@Composable
internal fun PublishSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 4.dp, bottom = McmSpace.s2),
        fontSize = McmFont.f13,
        fontWeight = FontWeight.SemiBold,
        color = McmColors.text3,
    )
}

/** 小红书式无边框输入：标题/正文/摘要共用，透明底、浅灰 placeholder、舒适行距。 */
@Composable
internal fun PublishPlainInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    fontSize: TextUnit = McmFont.f15,
    lineHeight: TextUnit = 24.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
    minLines: Int = 1,
    singleLine: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        textStyle = TextStyle(
            color = if (enabled) McmColors.text else McmColors.text4,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            textAlign = textAlign,
        ),
        cursorBrush = SolidColor(McmColors.brand),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.TopStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontWeight = FontWeight.Normal,
                        color = McmColors.text4,
                        textAlign = textAlign,
                    )
                }
                innerTextField()
            }
        },
    )
}

/** 设置展开区里的白底小输入框：圆角 10、浅描边、白底，与 bg2 展开面板形成层次。 */
@Composable
internal fun PublishFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .padding(horizontal = McmSpace.s3, vertical = 11.dp),
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        textStyle = TextStyle(
            fontSize = McmFont.f14,
            lineHeight = 20.sp,
            color = if (enabled) McmColors.text else McmColors.text4,
        ),
        cursorBrush = SolidColor(McmColors.brand),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        decorationBox = { innerTextField ->
            Box {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = McmFont.f14,
                        lineHeight = 20.sp,
                        color = McmColors.text4,
                    )
                }
                innerTextField()
            }
        },
    )
}

/** 白底圆角 12 的设置卡片（轻描边，无阴影）。 */
@Composable
internal fun PublishSettingCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape),
        content = content,
    )
}

/** 卡片内 0.5dp 浅分割线，左侧与文字对齐留 16dp。 */
@Composable
internal fun PublishSettingDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = McmSpace.s4)
            .height(0.5.dp)
            .background(McmColors.line),
    )
}

/** 设置行：标题 + 右侧当前值 + 箭头，最小高度 52dp；点击由调用方展开编辑区。 */
@Composable
internal fun PublishSettingRow(
    title: String,
    value: String,
    expanded: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val arrowAngle by animateFloatAsState(
        targetValue = if (expanded) 270f else 180f,
        label = "publish_setting_arrow",
    )
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.sm),
        disabledAlpha = 1f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = McmFont.noteTitle,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) McmColors.text else McmColors.text4,
                maxLines = 1,
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    modifier = Modifier.widthIn(max = 150.dp),
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = McmIcons.Back,
                contentDescription = if (expanded) "收起" else "展开",
                tint = McmColors.text3,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(arrowAngle),
            )
        }
    }
}

/** 设置行展开后的编辑面板：浅灰底，内缩进，与行之间用浅线分隔。 */
@Composable
internal fun PublishSettingPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(McmColors.bg2)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        content = content,
    )
}

/** 展开面板里的小标题。 */
@Composable
internal fun PublishEditorLabel(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f12,
        color = McmColors.text3,
        fontWeight = FontWeight.Medium,
    )
}

/** 圆形浅色虚线添加框（图集里的「+」格子）。 */
@Composable
internal fun PublishDashedAddTile(
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    loading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size),
        shape = shape,
        disabledAlpha = 1f,
    ) {
        Column(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(McmColors.bg2)
                .dashedBorder(McmColors.line2, 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = McmColors.brand,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = McmIcons.Plus,
                    contentDescription = null,
                    tint = McmColors.text2,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                fontSize = McmFont.f11,
                color = if (enabled) McmColors.text3 else McmColors.text4,
                maxLines = 1,
            )
        }
    }
}

/** 图片/封面右上角的圆形删除角标。 */
@Composable
internal fun PublishDeleteBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "删除",
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(McmColors.text.copy(alpha = 0.55f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = McmIcons.Close,
            contentDescription = contentDescription,
            tint = McmColors.bg,
            modifier = Modifier.size(15.dp),
        )
    }
}

/** 圆角虚线描边（不走新增依赖，直接 drawStroke）。 */
internal fun Modifier.dashedBorder(
    color: Color,
    radius: Dp,
    width: Dp = 1.dp,
    dash: FloatArray = floatArrayOf(10f, 8f),
): Modifier = drawBehind {
    val stroke = width.toPx()
    val r = radius.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(dash, 0f)),
    )
}
