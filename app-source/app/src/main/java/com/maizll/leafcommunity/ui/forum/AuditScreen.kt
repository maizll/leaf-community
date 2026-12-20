package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.AuditItem
import com.maizll.leafcommunity.data.api.forum.auditList
import com.maizll.leafcommunity.data.api.forum.auditPost
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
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
        when {
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reloadKey++ })
            items.isEmpty() -> StateView(StateUi.Empty("暂无待审核内容"))
            else -> Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
            ) {
                Text("待审核 $total 条", fontSize = McmFont.f12, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s2))
                items.forEach { item ->
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(bottom = McmSpace.s3)
                            .clip(RoundedCornerShape(14.dp)).background(McmColors.bg).padding(McmSpace.s3),
                    ) {
                        Text(item.title.ifBlank { "无标题" }, fontSize = McmFont.f14, fontWeight = FontWeight.Medium, color = McmColors.text)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = listOf(item.type, item.plate, item.user, item.time).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = McmFont.f11, color = McmColors.text4,
                        )
                        if (item.excerpt.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(item.excerpt, fontSize = McmFont.f12, color = McmColors.text3, maxLines = 3)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !busy, onClick = { act(item, "approve") }) {
                                Text("通过", color = McmColors.brand)
                            }
                            TextButton(enabled = !busy, onClick = { rejecting = item; reason = "" }) {
                                Text("驳回", color = McmColors.badgeV)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }

    rejecting?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!busy) rejecting = null },
            title = { Text("驳回：${item.title}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("请填写驳回原因或修改建议", fontSize = McmFont.f12) },
                )
            },
            confirmButton = {
                TextButton(enabled = !busy && reason.isNotBlank(), onClick = { act(item, "reject", reason) }) {
                    Text("驳回并通知作者", color = McmColors.badgeV)
                }
            },
            dismissButton = { TextButton(onClick = { if (!busy) rejecting = null }) { Text("取消") } },
        )
    }
}
