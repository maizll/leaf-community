package com.maizll.leafcommunity.ui.nav

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSize

/**
 * 通用顶栏：内部改用 Material 3 [TopAppBar]（交互 / 无障碍 / 状态由官方组件提供）。
 *
 * 对外签名保持不变，调用方无需改动：
 *  - 高度仍为 [McmSize.header]（52dp，通过 `expandedHeight` 指定）。
 *  - 返回按钮用 M3 [IconButton]（48dp 热区），图标 22dp；`contentDescription` 仍为「返回」。
 *  - 标题沿用 20sp Bold / 行高 28、单行省略；右侧动作区原样透传。
 *  - 背景由 `colors.containerColor` 承接 `background` 参数（默认 surface），不叠加状态栏 inset。
 *
 * @param title  标题，单行省略
 * @param onBack 非空时左侧显示返回按钮
 * @param right  可选右侧按钮区（如「发布」「更多」），调用方自己摆 Icon/Text
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McmTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    right: (@Composable () -> Unit)? = null,
    background: Color = McmColors.bg2,
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                fontSize = McmFont.display,
                lineHeight = McmFont.displayLine,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier.fillMaxWidth(),
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = McmIcons.Back,
                        contentDescription = "返回",
                        tint = McmColors.text,
                        modifier = Modifier.size(McmSize.topBarBack),
                    )
                }
            }
        },
        actions = {
            if (right != null) right()
        },
        expandedHeight = McmSize.header,
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = background,
            scrolledContainerColor = background,
            titleContentColor = McmColors.text,
            navigationIconContentColor = McmColors.text,
            actionIconContentColor = McmColors.text,
        ),
    )
}
