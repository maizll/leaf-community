package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.AuditItem
import com.maizll.leafcommunity.data.api.forum.auditList
import com.maizll.leafcommunity.data.api.forum.auditPost
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 内容审核台：待审核论坛帖/版块，通过或带原因驳回。 */
@Composable
fun AuditScreen(modifier: Modifier = Modifier) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<AuditItem>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var rejecting by remember { mutableStateOf<AuditItem?>(null) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            val page = auditList(1)
            items = page.items
            total = page.total
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun act(item: AuditItem, method: String, msg: String = "") {
        if (busy) return
        busy = true
        scope.launch {
            try {
                auditPost(item.id, method, msg)
                toast.show(if (method == "reject") "已驳回并通知作者" else "已通过审核")
                rejecting = null
                reloadKey++
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
            } finally {
                busy = false
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时审核列表
        val auditState = auditStateOf(
            loading = loading,
            itemsEmpty = items.isEmpty(),
            error = error,
        )
        McmStateView(
            state = auditState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { AuditSkeleton() },
            empty = { EmptyState("暂无待审核内容") },
            content = {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
                ) {
                Text(
                    text = "待审核 $total 条",
                    fontSize = McmFont.f13,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text3,
                )
                Spacer(Modifier.height(McmSpace.s2))
                items.forEach { item ->
                    val shape = RoundedCornerShape(McmRadius.md)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = McmSpace.s3)
                            .clip(shape)
                            .background(McmColors.bg)
                            .border(0.5.dp, McmColors.line, shape)
                            .padding(McmSpace.s4),
                    ) {
                        Text(
                            text = item.title.ifBlank { "无标题" },
                            fontSize = McmFont.noteTitle,
                            lineHeight = McmFont.noteTitleLine,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = listOf(item.type, item.plate, item.user, item.time).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = McmFont.caption, color = McmColors.text3,
                        )
                        if (item.excerpt.isNotBlank()) {
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(item.excerpt, fontSize = McmFont.f13, lineHeight = McmFont.f13 * 1.5f, color = McmColors.text2, maxLines = 3)
                        }
                        Spacer(Modifier.height(McmSpace.s2))
                        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                            TextButton(enabled = !busy, onClick = { act(item, "approve") }) {
                                Text("通过", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.brandText)
                            }
                            TextButton(enabled = !busy, onClick = { rejecting = item; reason = "" }) {
                                Text("驳回", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text2)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
            },
        )
    }

    rejecting?.let { item ->
        McmBottomSheet(
            onDismissRequest = { if (!busy) rejecting = null },
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = McmSpace.gutter)
                    .padding(bottom = McmSpace.s4),
            ) {
                Text(
                    text = "驳回：${item.title}",
                    fontSize = McmFont.f16,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("驳回原因", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    placeholder = { Text("请填写驳回原因或修改建议", fontSize = McmFont.f15, color = McmColors.text3) },
                )
                Spacer(Modifier.height(McmSpace.s4))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                ) {
                    TextButton(onClick = { if (!busy) rejecting = null }, modifier = Modifier.height(48.dp)) {
                        Text("取消", fontSize = McmFont.f15, color = McmColors.text3)
                    }
                    McmLoadingButton(
                        text = "驳回并通知作者",
                        loading = busy,
                        loadingText = "提交中…",
                        onClick = { act(item, "reject", reason) },
                        enabled = !busy && reason.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(McmRadius.full),
                        textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

/**
 * 内容审核台四态映射（供 [AuditScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无条目 → Loading；无条目且出错 → Error；无条目 → Empty；其余 → Content。
 */
internal fun auditStateOf(
    loading: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    loading && itemsEmpty -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 内容审核台首屏骨架：3 张待审核卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun AuditSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
            ) {
                McmSkeleton(
                    Modifier.fillMaxWidth(0.7f).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.5f).height(11.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                Spacer(Modifier.height(McmSpace.s1))
                McmSkeleton(
                    Modifier.fillMaxWidth().height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
