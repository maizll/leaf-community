package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 页面三态：加载中 / 空 / 错误+重试。
 * 空 / 错统一为：56dp sunken 圆 + 24dp 线性图形 + T15/600 主文案 + T12/400 副文案 + 可选文字动作（44dp 热区）。
 */
sealed interface StateUi {
    data object Loading : StateUi
    data class Empty(val message: String = "暂无内容", val subtitle: String? = null) : StateUi
    data class Error(val message: String = "加载失败", val subtitle: String? = null) : StateUi
}

@Composable
fun StateView(
    state: StateUi,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    /** 空态可选图标；默认保持通用信封图标，调用方可按场景（如视频频道）替换。 */
    icon: ImageVector? = null,
) {
    when (state) {
        is StateUi.Loading -> LoadingState(modifier)
        is StateUi.Empty -> EmptyState(state.message, state.subtitle, modifier, icon = icon ?: McmIcons.Mail)
        is StateUi.Error -> ErrorState(state.message, state.subtitle, onRetry, modifier)
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = McmColors.text3,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("加载中…", fontSize = McmFont.caption, color = McmColors.text3)
        }
    }
}

@Composable
private fun StateMessage(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = McmSpace.s6, vertical = McmSpace.s6),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(McmColors.bg3),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = McmColors.text3,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(McmSpace.s4))
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = subtitle,
                    fontSize = McmFont.caption,
                    lineHeight = McmFont.captionLine,
                    color = McmColors.text3,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(McmSpace.s2))
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .clickable(onClick = onAction)
                        .padding(horizontal = McmSpace.s3),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = McmFont.body,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    message: String = "暂无内容",
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector = McmIcons.Mail,
) {
    StateMessage(
        icon = icon,
        title = message.ifBlank { "暂无内容" },
        subtitle = subtitle,
        modifier = modifier,
    )
}

@Composable
fun ErrorState(
    message: String = "加载失败",
    subtitle: String? = null,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    StateMessage(
        icon = McmIcons.Refresh,
        title = "网络开小差了",
        subtitle = subtitle ?: message.takeIf { it.isNotBlank() && it != "加载失败" },
        modifier = modifier,
        actionLabel = if (onRetry != null) "重新加载" else null,
        onAction = onRetry,
    )
}
