package com.maizll.leafcommunity.ui.common.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius

/**
 * 播放器统一的缓冲 / 错误提示覆盖层（共享交互层：三处播放页共用）。
 *
 * - 缓冲中（[McmPlayerState.isBuffering]）：只显示居中 28dp 进度指示，不铺满整块区域、不拦截触摸，
 *   不影响底部控制条、点按暂停与页面操作。
 * - 播放失败（[McmPlayerState.error] != null）：显示「播放失败」+ 错误原因 +「重试」按钮，
 *   点击回调 [onRetry]（调用方传 `controller.retry()`）。
 * - 无状态时什么都不渲染（零高度节点，不改变页面布局）。
 * - [preview] = true 时不渲染任何内容（JVM 截图 / 预览占位模式不依赖 ExoPlayer 状态）。
 */
@Composable
fun McmPlayerStatusOverlay(
    state: McmPlayerState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    if (preview) return
    val error = state.error
    if (error != null) {
        Column(
            modifier = modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(McmRadius.md))
                .background(Color(0xB3000000))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "播放失败",
                color = Color.White,
                fontSize = McmFont.body,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = error,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = McmFont.caption,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                Text(
                    text = "重试",
                    fontSize = McmFont.body,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    } else if (state.isBuffering) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("mcm-player-buffering"),
            )
        }
    }
}
