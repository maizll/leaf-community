package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 滑动方向：StartToEnd = 右滑；EndToStart = 左滑（列表中最常用）。 */
enum class McmSwipeDirection { StartToEnd, EndToStart }

/**
 * 列表行滑动操作封装（共享交互层第二批，基于 Material3 [SwipeToDismissBox]）。
 *
 * 行为约定（见 INTERACTION-REDESIGN.md 第三节「卡片 / 列表行」）：
 * - 滑过阈值松手：默认直接调用 [onAction]；[requireConfirm] = true 时改调 [onConfirm]（由调用方弹二次确认）。
 * - 无论哪种模式，松手后行都回弹原位（不保留"已滑开"状态）：需要删除的行请由列表数据源移除，
 *   需要保留的行（如标为已读）动作照常生效。这样不会出现"滑开了又卡住"的死状态。
 * - [enabled] = false 时禁用该方向手势。
 * - 背景露出时显示 24dp 图标 + 12sp 文字，颜色/底色的默认值走项目令牌；仅用于列表行，不用于卡片流。
 * - 滑动手势不触发触觉（INTERACTION.md 3.6 只允许四类触觉事件）。
 *
 * 用法：
 * ```
 * McmSwipeRow(
 *     onAction = { markRead(m) },
 *     label = "标为已读",
 *     icon = McmIcons.Check,
 * ) { MessageRow(m) }
 * ```
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McmSwipeRow(
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    direction: McmSwipeDirection = McmSwipeDirection.EndToStart,
    requireConfirm: Boolean = false,
    onConfirm: (() -> Unit)? = null,
    label: String = "",
    icon: ImageVector? = null,
    background: Color = McmColors.bg3,
    contentColor: Color = McmColors.text,
    content: @Composable () -> Unit,
) {
    val dismissValue = when (direction) {
        McmSwipeDirection.StartToEnd -> SwipeToDismissBoxValue.StartToEnd
        McmSwipeDirection.EndToStart -> SwipeToDismissBoxValue.EndToStart
    }
    val currentOnAction by rememberUpdatedState(onAction)
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentRequireConfirm by rememberUpdatedState(requireConfirm)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentDismissValue by rememberUpdatedState(dismissValue)

    // 保持 confirmValueChange 实例稳定：rememberSwipeToDismissBoxState 把它当 rememberSaveable 的输入，
    // 每次重组换新 lambda 会把滑动状态重置。回调通过 rememberUpdatedState 读取最新值。
    val confirmValueChange = remember {
        { value: SwipeToDismissBoxValue ->
            if (value != currentDismissValue) {
                true
            } else if (!currentEnabled) {
                false
            } else {
                if (currentRequireConfirm) currentOnConfirm?.invoke() else currentOnAction()
                false
            }
        }
    }
    val state = rememberSwipeToDismissBoxState(confirmValueChange = confirmValueChange)

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = direction == McmSwipeDirection.StartToEnd,
        enableDismissFromEndToStart = direction == McmSwipeDirection.EndToStart,
        gesturesEnabled = enabled,
        backgroundContent = {
            // 只在滑动过程中绘制底色 / 图标 / 文字（dismissDirection 按当前偏移量判定，回弹归零即隐藏）：
            // 静止时背景透明且不合成任何子节点，行内容透明也不会透出「标为已读」。
            val active = state.dismissDirection == dismissValue
            if (active) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(background)
                        .padding(horizontal = McmSpace.s5),
                    contentAlignment = if (direction == McmSwipeDirection.EndToStart) {
                        Alignment.CenterEnd
                    } else {
                        Alignment.CenterStart
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (label.isNotBlank()) {
                            Text(
                                text = label,
                                color = contentColor,
                                fontSize = McmFont.caption,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        },
    ) {
        content()
    }
}
