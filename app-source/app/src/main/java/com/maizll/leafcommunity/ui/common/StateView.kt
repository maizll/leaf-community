package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 页面三态：加载中 / 空 / 错误+重试。
 * 对应 H5 的 I("loading")、I("empty", msg)、I("error", msg) 视觉语义。
 */
sealed interface StateUi {
    data object Loading : StateUi
    data class Empty(val message: String = "暂无内容") : StateUi
    data class Error(val message: String = "加载失败") : StateUi
}

@Composable
fun StateView(
    state: StateUi,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    when (state) {
        is StateUi.Loading -> LoadingState(modifier)
        is StateUi.Empty -> EmptyState(state.message, modifier)
        is StateUi.Error -> ErrorState(state.message, onRetry, modifier)
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = McmColors.brand,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("加载中…", fontSize = McmFont.f13, color = McmColors.text3)
        }
    }
}

@Composable
fun EmptyState(message: String = "暂无内容", modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(McmSpace.s6),
        ) {
            Text(
                text = message.ifBlank { "暂无内容" },
                fontSize = McmFont.f14,
                color = McmColors.text3,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ErrorState(
    message: String = "加载失败",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(McmSpace.s6),
        ) {
            Text(
                text = message.ifBlank { "加载失败" },
                fontSize = McmFont.f14,
                color = McmColors.text2,
                textAlign = TextAlign.Center,
            )
            if (onRetry != null) {
                Spacer(Modifier.height(McmSpace.s4))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brand,
                        contentColor = McmColors.bg,
                    ),
                    shape = RoundedCornerShape(McmRadius.full),
                    contentPadding = PaddingValues(horizontal = McmSpace.s4, vertical = McmSpace.s1),
                ) {
                    Text("重试", fontSize = McmFont.f13)
                }
            }
        }
    }
}
