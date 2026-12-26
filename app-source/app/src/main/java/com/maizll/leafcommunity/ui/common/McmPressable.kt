package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.rememberAnimationsEnabled

/**
 * 统一的可点区域封装（共享交互层第一批）。
 *
 * - 使用 Material3 默认 ripple（不自绘控件外壳、不关 indication），先按 [shape] 裁切，避免水波纹溢出卡片圆角。
 * - 保证最小 48dp 触控热区（满足无障碍与「热区 ≥48dp」底线）。
 * - 禁用时：不响应点击、不触发 ripple、不缩放，整体 38% 透明度（M3 禁用态约定）。
 * - 列表行只开 ripple（默认不缩放）；卡片 / 图片类目标传 `scaleOnPress = true` 得到 0.98 按压缩放，
 *   按压 120ms、松手 160ms（[McmMotion.Press] / [McmMotion.State]）。
 *
 * 第一阶段接线变更：**默认改为按压有缩放**（原默认 false，144 处调用里只有 26 处显式开启，
 * 导致「按下去没反应」的体感）。这是「灵动」感知最直接的一环。
 *
 * 关于版式安全：缩放走 [Modifier.graphicsLayer] 的 scaleX/scaleY，**不参与测量与布局**，
 * 因此不会改变父容器的 840dp 限宽、顶栏 44–48dp 高度或任何元素的实际占位 ——
 * 只是绘制层面的视觉缩放，抬手即恢复原状。
 *
 * 需要「整行不缩放」的场合（行内已有其他可点子元素、或该行是纯文本列表行），
 * 显式传 `scaleOnPress = false` 即可。
 *
 * 用法：
 * ```
 * McmPressable(onClick = { ... }, shape = RoundedCornerShape(McmRadius.md)) { ... }
 * McmPressable(onClick = { ... }, scaleOnPress = false) { RowOfText() }
 * ```
 */
@Composable
fun McmPressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(McmRadius.md),
    minTouchSize: Dp = 48.dp,
    scaleOnPress: Boolean = true,
    pressedScale: Float = 0.98f,
    disabledAlpha: Float = 0.38f,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animations = rememberAnimationsEnabled()
    val active = enabled && pressed && scaleOnPress
    val scale by animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = if (active) McmMotion.Press else McmMotion.State,
            easing = McmMotion.Standard,
        ),
        label = "mcmPressScale",
    )
    Box(
        modifier = modifier
            .sizeIn(minWidth = minTouchSize, minHeight = minTouchSize)
            .clip(shape)
            .graphicsLayer {
                val target = if (animations) scale else 1f
                scaleX = target
                scaleY = target
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = role,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else disabledAlpha),
        contentAlignment = contentAlignment,
        content = content,
    )
}
