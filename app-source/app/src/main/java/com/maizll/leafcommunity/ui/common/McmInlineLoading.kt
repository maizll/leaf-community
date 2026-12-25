package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont

/**
 * 行内 loading（共享交互层）：14dp 不转圈进度 + 可选文案。
 *
 * 用于「列表行 / 对话框文字按钮」这类没有整颗按钮可换的地方（例如设置页「检查更新」行、
 * 站点地址弹窗「保存并切换」），与 [McmLoadingButton] 的 loading 视觉（14dp、2dp 描边）保持一致。
 * 进度指示器带 progressBarRangeInfo 语义，读屏可感知「正在加载」；[text] 为空时只显示图标。
 */
@Composable
fun McmInlineLoading(
    text: String? = null,
    modifier: Modifier = Modifier,
    color: Color = McmColors.text3,
    textStyle: TextStyle? = null,
    gap: Dp = 6.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            color = color,
            strokeWidth = 2.dp,
            modifier = Modifier
                .size(14.dp)
                .testTag("mcm-inline-spinner"),
        )
        if (!text.isNullOrEmpty()) {
            Spacer(Modifier.width(gap))
            Text(
                text = text,
                style = textStyle ?: TextStyle(fontSize = McmFont.caption),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
