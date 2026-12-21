package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import kotlinx.coroutines.launch

/**
 * 通用底部面板封装：内部就是 Material 3 [ModalBottomSheet]。
 *
 * 由官方组件提供：拖拽关闭、遮罩点击关闭、返回键关闭、拖拽把手、入场/退场动效、
 * 无障碍对话框语义；调用方只负责内容与关闭后的状态清理。
 *
 * @param onDismissRequest 面板被拖走 / 点遮罩 / 返回键触发（调用方在其中把显示状态置 false）
 * @param content 面板内容；参数 `hide` 会先播放 M3 收起动画，再回调 [onDismissRequest]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McmBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = McmColors.bg,
    contentColor: Color = McmColors.text,
    dragHandleColor: Color = McmColors.text3,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val hide: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) latestDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        // 与设计现状一致的顶部 20dp 圆角；M3 默认的 28dp 会显得更「气泡」
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = dragHandleColor) },
    ) {
        content(hide)
    }
}

/** 深色视频面板里的 M3 OutlinedTextField 配色（只用于黑底面板 / 播放器上的输入框）。 */
@Composable
fun McmDarkFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = Color.White.copy(alpha = 0.5f),
    cursorColor = McmColors.brand,
    focusedBorderColor = McmColors.brand,
    unfocusedBorderColor = Color(0xFF3A3D45),
    disabledBorderColor = Color(0xFF2B2D31),
    focusedContainerColor = Color(0xFF25272E),
    unfocusedContainerColor = Color(0xFF25272E),
    disabledContainerColor = Color(0xFF25272E),
    focusedPlaceholderColor = Color(0xFF737780),
    unfocusedPlaceholderColor = Color(0xFF737780),
    disabledPlaceholderColor = Color(0xFF555962),
)
