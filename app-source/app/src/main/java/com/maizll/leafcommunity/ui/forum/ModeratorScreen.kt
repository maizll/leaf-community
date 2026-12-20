package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.maizll.leafcommunity.data.api.forum.ModeratorPlate
import com.maizll.leafcommunity.data.api.forum.ModeratorStatus
import com.maizll.leafcommunity.data.api.forum.applyModerator
import com.maizll.leafcommunity.data.api.forum.moderatorStatus
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 版主申请 / 状态 / 审核台入口。 */
@Composable
fun ModeratorScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<ModeratorStatus?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var applyPlate by remember { mutableStateOf<ModeratorPlate?>(null) }
    var desc by remember { mutableStateOf("") }
    var applying by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            info = moderatorStatus()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        when {
            loading && info == null -> StateView(StateUi.Loading)
            info == null -> StateView(StateUi.Error(error ?: "加载失败"), onRetry = { reloadKey++ })
            info != null && !info!!.logged -> StateView(StateUi.Empty("登录后申请版主"))
            else -> {
                val d = info!!
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
                ) {
                    if (d.pending) {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(McmColors.bg).padding(McmSpace.s4),
                        ) {
                            Text("版主申请审核中", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (d.pendingPlate.isNotBlank()) "申请版块：${d.pendingPlate}，请耐心等待" else "请耐心等待审核结果",
                                fontSize = McmFont.f12, color = McmColors.text3,
                            )
                        }
                        Spacer(Modifier.height(McmSpace.s3))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(McmColors.bg)
                            .clickable { nav.push("版块管理") { PlateAdminScreen() } }
                            .padding(McmSpace.s4),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("版块管理", fontSize = McmFont.f14, fontWeight = FontWeight.Medium, color = McmColors.text)
                            Text("编辑我创建或管理的版块", fontSize = McmFont.f11, color = McmColors.text3)
                        }
                        Text("进入 ›", fontSize = McmFont.f12, color = McmColors.text3)
                    }
                    Spacer(Modifier.height(McmSpace.s4))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(McmColors.bg)
                            .clickable { nav.push("内容审核") { AuditScreen() } }
                            .padding(McmSpace.s4),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("内容审核台", fontSize = McmFont.f14, fontWeight = FontWeight.Medium, color = McmColors.text)
                            Text("审核待发布的论坛帖与版块", fontSize = McmFont.f11, color = McmColors.text3)
                        }
                        Text("进入 ›", fontSize = McmFont.f12, color = McmColors.text3)
                    }
                    Spacer(Modifier.height(McmSpace.s3))
                    Text("可申请版块", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text2)
                    Spacer(Modifier.height(6.dp))
                    if (d.plates.isEmpty()) {
                        Text("暂无可申请版块", fontSize = McmFont.f12, color = McmColors.text4)
                    } else {
                        d.plates.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp)).background(McmColors.bg)
                                    .padding(McmSpace.s4),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name.ifBlank { "版块" }, fontSize = McmFont.f14, color = McmColors.text)
                                    Text("现有版主 ${p.count} 人", fontSize = McmFont.f11, color = McmColors.text3)
                                }
                                TextButton(onClick = { applyPlate = p; desc = "" }, enabled = !d.pending) {
                                    Text(if (d.pending) "审核中" else "申请", color = McmColors.brand)
                                }
                            }
                        }
                    }
                    if (error != null) {
                        Spacer(Modifier.height(McmSpace.s2))
                        Text("刷新失败：${error.orEmpty()}", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                    Spacer(Modifier.height(McmSpace.s6))
                }
            }
        }
    }

    applyPlate?.let { p ->
        AlertDialog(
            onDismissRequest = { if (!applying) applyPlate = null },
            title = { Text("申请版主：${p.name}") },
            text = {
                Column {
                    Text("请说明申请理由", fontSize = McmFont.f12, color = McmColors.text3)
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(300) },
                        enabled = !applying,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        placeholder = { Text("擅长内容 / 管理经验", fontSize = McmFont.f12) },
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !applying && desc.isNotBlank(), onClick = {
                    if (applying) return@TextButton
                    applying = true
                    scope.launch {
                        try {
                            applyModerator(p.id, desc)
                            toast.show("申请已提交，请等待审核")
                            applyPlate = null
                            reloadKey++
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "提交失败" } ?: "提交失败")
                        } finally {
                            applying = false
                        }
                    }
                }) { Text(if (applying) "提交中…" else "提交", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!applying) applyPlate = null }) { Text("取消") } },
        )
    }
}
