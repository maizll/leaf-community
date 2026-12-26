package com.maizll.leafcommunity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmHapticEvent
import com.maizll.leafcommunity.ui.theme.McmMotion
import com.maizll.leafcommunity.ui.theme.rememberAnimationsEnabled
import com.maizll.leafcommunity.ui.theme.rememberMcmHaptic
import kotlin.math.roundToInt

/**
 * 单击 / 双击区分容器（共享交互层第二批，见 INTERACTION-REDESIGN.md 第四节「视频 / 播放页」与
 * 第三节「点赞微交互」）。
 *
 * - 单击 → [onTap]；双击 → [onDoubleTap]，**返回 true 表示已受理**（如已登录并发出点赞请求）时，
 *   在点击位置播放一次大心形 burst（1.0 → 1.16 → 1.0 + 淡出，总时长 [McmMotion.LikeBurst] 280ms）
 *   并触发一次轻触觉（[McmHapticEvent.Like]）；返回 false（未登录 / 请求在途）则不播放、不震动。
 * - 不传 [onDoubleTap] 时就是普通单击容器：`detectTapGestures` 不会等待双击超时，`onTap` 在抬手后立刻回调。
 * - 需要按压水波纹时传入 [interactionSource] + [indication]（例如 `remember { MutableInteractionSource() }`
 *   与 `LocalIndication.current`）：按下/抬起会向 interactionSource 发送 Press/Release/Cancel，
 *   由系统 ripple 绘制；同时自动补上按钮语义（[role]、[onClickLabel] 与点击动作）。只传其一则按纯手势处理。
 * - 系统「移除动画」开启时不播放大心形，只回调 [onDoubleTap]（点赞状态本身由父级心形与计数表达，
 *   信息不只依赖动画）；触觉仍然保留。
 * - 只负责手势与动效：点赞状态、乐观更新与失败回滚由父级持有（本组件不发电请求）。
 *
 * 用法：
 * ```
 * McmDoubleTapBox(
 *     modifier = Modifier.fillMaxWidth(),
 *     onTap = { openDetail() },
 *     onDoubleTap = { like() },          // (() -> Boolean)
 *     interactionSource = interaction,
 *     indication = LocalIndication.current,
 *     role = Role.Button,
 *     onClickLabel = "查看笔记",
 * ) { CoverImage() }
 * ```
 */
@Composable
fun McmDoubleTapBox(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTap: (() -> Unit)? = null,
    onDoubleTap: (() -> Boolean)? = null,
    /** 长按回调（可选；传入后走 detectTapGestures 的 onLongPress，默认 480ms）。 */
    onLongClick: (() -> Unit)? = null,
    hapticOnDoubleTap: Boolean = true,
    showHeart: Boolean = true,
    heartColor: Color = McmColors.onCover,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = null,
    role: Role? = null,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = rememberMcmHaptic()
    val animations = rememberAnimationsEnabled()
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentHaptic by rememberUpdatedState(hapticOnDoubleTap)
    val currentShowHeart by rememberUpdatedState(showHeart)
    val hasDoubleTap = onDoubleTap != null
    val hasLongClick = onLongClick != null
    val clickRole = role
    val clickLabel = onClickLabel

    var burstOffset by remember { mutableStateOf(Offset.Zero) }
    var burstTick by remember { mutableIntStateOf(0) }
    var burstVisible by remember { mutableStateOf(false) }
    val burstScale = remember { Animatable(1f) }
    val burstAlpha = remember { Animatable(0f) }
    val density = LocalDensity.current
    val heartSize = 88.dp
    val heartSizePx = with(density) { heartSize.toPx() }

    LaunchedEffect(burstTick) {
        if (burstTick == 0) return@LaunchedEffect
        if (!animations || !currentShowHeart) {
            burstVisible = false
            return@LaunchedEffect
        }
        burstVisible = true
        burstScale.snapTo(0.4f)
        burstAlpha.snapTo(1f)
        // 冲起保留弹簧过冲手感；回落与淡出消费 LikeBurst 令牌（一轮 280ms，淡出覆盖整轮渐隐）。
        burstScale.animateTo(1.16f, animationSpec = McmMotion.bounce())
        burstScale.animateTo(
            1f,
            tween(durationMillis = McmMotion.LikeBurst / 2, easing = McmMotion.Standard),
        )
        burstAlpha.animateTo(0f, tween(durationMillis = McmMotion.LikeBurst, easing = McmMotion.Standard))
        burstVisible = false
    }

    Box(
        modifier = modifier
            .then(
                if (interactionSource != null && indication != null) {
                    Modifier
                        .semantics(mergeDescendants = true) {
                            if (clickRole != null) this.role = clickRole
                            onClick(label = clickLabel) {
                                if (enabled) {
                                    currentOnTap?.invoke()
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                        .indication(interactionSource, indication)
                } else {
                    Modifier
                },
            )
            .pointerInput(enabled, hasDoubleTap, hasLongClick) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        val source = interactionSource
                        if (source != null) {
                            val press = PressInteraction.Press(offset)
                            source.emit(press)
                            val released = tryAwaitRelease()
                            source.emit(
                                if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press),
                            )
                        }
                    },
                    onTap = { currentOnTap?.invoke() },
                    onDoubleTap = if (hasDoubleTap) {
                        { offset ->
                            val accepted = currentOnDoubleTap?.invoke() ?: false
                            if (accepted) {
                                burstOffset = offset
                                burstTick += 1
                                if (currentHaptic) haptic(McmHapticEvent.Like)
                            }
                        }
                    } else {
                        null
                    },
                    onLongPress = if (currentOnLongClick != null) {
                        { currentOnLongClick?.invoke() }
                    } else {
                        null
                    },
                )
            },
    ) {
        content()
        if (burstVisible) {
            Icon(
                imageVector = McmIcons.LikeFilled,
                contentDescription = null,
                tint = heartColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            (burstOffset.x - heartSizePx / 2f).roundToInt(),
                            (burstOffset.y - heartSizePx / 2f).roundToInt(),
                        )
                    }
                    .size(heartSize)
                    .testTag("mcm-double-tap-burst")
                    .graphicsLayer {
                        scaleX = burstScale.value
                        scaleY = burstScale.value
                        alpha = burstAlpha.value
                    },
            )
        }
    }
}
