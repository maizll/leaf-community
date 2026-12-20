package com.maizll.leafcommunity.ui.message

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 消息详情页（本包内 overlay 页面），按 H5 openMsgDetail 的字段渲染：
 * - title：标题，缺省「消息」
 * - time：时间
 * - content：保留换行；按行 trim 后每行一段，空行丢弃；无正文显示「（无正文）」
 * - post_id（或 link）：存在时显示「查看相关帖子」入口
 *
 * 排版走「轻阅读」：白底、无卡片与阴影；20sp 粗标题 + 12sp 浅灰时间 + 1dp 细线，
 * 正文 15sp / 26sp 行高分段，底部用品牌淡色胶囊按钮进入相关帖子。
 */
@Composable
fun MessageDetailScreen(id: Long, onRead: () -> Unit = {}) {
    val vm: MessageDetailViewModel = viewModel(key = "message-detail-$id")
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val toast = LocalMcmToast.current

    var notifiedRead by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) { vm.load(id) }
    LaunchedEffect(state.detail, state.loading, state.error, id) {
        if (!notifiedRead && state.detail != null && !state.loading && state.error == null) {
            notifiedRead = true
            onRead()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        val detail = state.detail
        when {
            state.loading -> StateView(StateUi.Loading)
            state.error != null -> StateView(
                state = StateUi.Error(state.error ?: "消息加载失败"),
                onRetry = { vm.load(id) },
            )
            detail == null -> StateView(StateUi.Empty("消息不存在"))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = McmSpace.s5)
                    .padding(top = McmSpace.s5, bottom = McmSpace.s7),
            ) {
                Text(
                    text = detail.title.ifBlank { "消息" },
                    fontSize = 20.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                )
                if (detail.time.isNotBlank()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = detail.time,
                        fontSize = 12.sp,
                        color = McmColors.text4,
                    )
                }
                Spacer(Modifier.height(McmSpace.s4))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(McmColors.line),
                )
                Spacer(Modifier.height(McmSpace.s4))

                val lines = detail.content
                    .split('\n')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (lines.isEmpty()) {
                    Text(
                        text = "（无正文）",
                        fontSize = 15.sp,
                        color = McmColors.text3,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                        lines.forEach { line ->
                            Text(
                                text = line,
                                fontSize = 15.sp,
                                lineHeight = 26.sp,
                                color = McmColors.text2,
                            )
                        }
                    }
                }

                val linkUrl = absoluteUrl(
                    detail.link.ifBlank {
                        if (detail.postId > 0L) "${ApiClient.SITE_ROOT}/?p=${detail.postId}" else ""
                    },
                )
                if (linkUrl.isNotBlank()) {
                    Spacer(Modifier.height(McmSpace.s6))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.brandSoft)
                            .clickable {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                                } catch (_: Exception) {
                                    toast.show("没有可打开的应用")
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "查看相关帖子",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.brand,
                        )
                    }
                }
            }
        }
    }
}
