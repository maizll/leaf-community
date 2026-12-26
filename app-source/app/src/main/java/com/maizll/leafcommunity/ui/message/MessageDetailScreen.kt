package com.maizll.leafcommunity.ui.message

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmIcons
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.maizll.leafcommunity.data.api.message.MsgDetail
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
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
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时消息正文
        McmStateView(
            state = messageDetailStateOf(
                loading = state.loading,
                error = state.error,
                detail = state.detail,
            ),
            modifier = Modifier.fillMaxSize(),
            onRetry = { vm.load(id) },
            loading = { MessageDetailSkeleton() },
            empty = { EmptyState("消息不存在") },
        ) { detail ->
            val linkUrl = absoluteUrl(
                detail.link.ifBlank {
                    if (detail.postId > 0L) "${ApiClient.SITE_ROOT}/?p=${detail.postId}" else ""
                },
            )
            val openLink: () -> Unit = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                } catch (_: Exception) {
                    toast.show("没有可打开的应用")
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(McmColors.bg2),
            ) {
                // 0.6：消息正文放白卡（12 圆角 + 1px line2 描边）承载
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = McmSpace.gutter)
                        .padding(top = McmSpace.s3, bottom = McmSpace.s4)
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg)
                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                        .verticalScroll(rememberScrollState())
                        .padding(McmSpace.s4),
                ) {
                    // 标题 15sp/600 + 时间 12sp text3（模板 B：详情页顶栏已给标题，这里用紧凑标题层级）
                    Text(
                        text = detail.title.ifBlank { "消息" },
                        fontSize = McmFont.noteTitle,
                        lineHeight = McmFont.noteTitleLine,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail.time.isNotBlank()) {
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = detail.time,
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            style = McmText.tnum,
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s3))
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
                            fontSize = McmFont.noteTitle,
                            color = McmColors.text3,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                            lines.forEach { line ->
                                // 正文 15sp 行高 1.6（24sp）
                                Text(
                                    text = line,
                                    fontSize = McmFont.noteTitle,
                                    lineHeight = (McmFont.noteTitle.value * 1.6f).sp,
                                    color = McmColors.text2,
                                )
                            }
                        }
                    }

                    // 关联内容卡：圆角 12 + 1dp line2 描边（模板 B）
                    if (linkUrl.isNotBlank()) {
                        Spacer(Modifier.height(McmSpace.s5))
                        val shape = RoundedCornerShape(McmRadius.md)
                        McmPressable(
                            onClick = openLink,
                            modifier = Modifier.fillMaxWidth(),
                            shape = shape,
                            onClickLabel = "查看相关帖子",
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(McmColors.bg)
                                    .border(0.5.dp, McmColors.line, shape)
                                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3)
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "相关帖子",
                                    fontSize = McmFont.noteTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = McmIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = McmColors.text2,
                                    modifier = Modifier.size(McmProfile.arrow),
                                )
                            }
                        }
                    }
                }

                // 底部固定 48dp 操作条：唯一主按钮「查看相关帖子」（沿用原有打开链接行为）
                if (linkUrl.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(McmColors.bg),
                    ) {
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = McmSpace.gutter, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            McmLoadingButton(
                                text = "查看相关帖子",
                                loading = false,
                                onClick = openLink,
                                modifier = Modifier.fillMaxWidth().height(40.dp),
                                containerColor = McmColors.brandFill,
                                contentColor = McmColors.onBrand,
                                shape = RoundedCornerShape(McmRadius.full),
                                textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 消息详情四态映射（供 [MessageDetailScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中 → Loading；有错误 → Error(error ?: "消息加载失败")；无详情 → Empty；否则 → Content(detail)。
 */
internal fun messageDetailStateOf(
    loading: Boolean,
    error: String?,
    detail: MsgDetail?,
): McmState<MsgDetail> = when {
    loading -> McmState.Loading
    error != null -> McmState.Error(error.ifBlank { "消息加载失败" })
    detail == null -> McmState.Empty
    else -> McmState.Content(detail)
}

/** 消息详情首屏骨架：标题 + 时间 + 分割线 + 3 段正文占位，使用共享 [McmSkeleton]。 */
@Composable
private fun MessageDetailSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = McmSpace.s5)
            .padding(top = McmSpace.s5, bottom = McmSpace.s7),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth(0.7f).height(20.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.width(96.dp).height(12.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth().height(1.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        repeat(3) {
            McmSkeleton(
                Modifier.fillMaxWidth().height(15.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
        }
    }
}
