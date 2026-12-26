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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.ModeratorPlate
import com.maizll.leafcommunity.data.api.forum.ModeratorStatus
import com.maizll.leafcommunity.data.api.forum.applyModerator
import com.maizll.leafcommunity.data.api.forum.moderatorStatus
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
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
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时版主中心
        val moderatorState = moderatorStateOf(
            loading = loading,
            info = info,
            error = error,
        )
        McmStateView(
            state = moderatorState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { ModeratorSkeleton() },
            empty = { EmptyState("登录后申请版主") },
            content = { d ->
                val cardShape = RoundedCornerShape(McmRadius.md)
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
                ) {
                    if (d.pending) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, cardShape)
                                .padding(McmSpace.s4),
                        ) {
                            Text(
                                text = "版主申请审核中",
                                fontSize = McmFont.noteTitle,
                                lineHeight = McmFont.noteTitleLine,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (d.pendingPlate.isNotBlank()) "申请版块：${d.pendingPlate}，请耐心等待" else "请耐心等待审核结果",
                                fontSize = McmFont.caption, color = McmColors.text3,
                            )
                        }
                        Spacer(Modifier.height(McmSpace.s3))
                    }
                    // 入口卡：版块管理 / 内容审核台（模板 A 白卡两行，行距 1px line 左缩进 52）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(McmColors.bg)
                            .border(0.5.dp, McmColors.line, cardShape),
                    ) {
                        ModEntryRow(
                            title = "版块管理",
                            subtitle = "编辑我创建或管理的版块",
                            onClick = { nav.push("版块管理") { PlateAdminScreen() } },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 52.dp)
                                .height(1.dp)
                                .background(McmColors.line),
                        )
                        ModEntryRow(
                            title = "内容审核台",
                            subtitle = "审核待发布的论坛帖与版块",
                            onClick = { nav.push("内容审核") { AuditScreen() } },
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s4))
                    Text(
                        text = "可申请版块",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text3,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    if (d.plates.isEmpty()) {
                        Text("暂无可申请版块", fontSize = McmFont.caption, color = McmColors.text3)
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, cardShape),
                        ) {
                            d.plates.forEachIndexed { index, p ->
                                if (index > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 52.dp)
                                            .height(1.dp)
                                            .background(McmColors.line),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = p.name.ifBlank { "版块" },
                                            fontSize = McmFont.noteTitle,
                                            lineHeight = McmFont.noteTitleLine,
                                            fontWeight = FontWeight.SemiBold,
                                            color = McmColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text("现有版主 ${p.count} 人", fontSize = McmFont.caption, color = McmColors.text3)
                                    }
                                    TextButton(
                                        onClick = { applyPlate = p; desc = "" },
                                        enabled = !d.pending,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text(
                                            text = if (d.pending) "审核中" else "申请",
                                            fontSize = McmFont.f13,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (d.pending) McmColors.text3 else McmColors.brandText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (error != null) {
                        Spacer(Modifier.height(McmSpace.s2))
                        Text("刷新失败：${error.orEmpty()}", fontSize = McmFont.caption, color = McmColors.text3)
                    }
                    Spacer(Modifier.height(McmSpace.s6))
                }
            },
        )
    }

    applyPlate?.let { p ->
        McmBottomSheet(
            onDismissRequest = { if (!applying) applyPlate = null },
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = McmSpace.gutter)
                    .padding(bottom = McmSpace.s4),
            ) {
                Text(
                    text = "申请版主：${p.name}",
                    fontSize = McmFont.f16,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("请说明申请理由", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it.take(300) },
                    enabled = !applying,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    placeholder = { Text("擅长内容 / 管理经验", fontSize = McmFont.f15, color = McmColors.text3) },
                )
                Spacer(Modifier.height(McmSpace.s4))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                ) {
                    TextButton(onClick = { if (!applying) applyPlate = null }, modifier = Modifier.height(48.dp)) {
                        Text("取消", fontSize = McmFont.f15, color = McmColors.text3)
                    }
                    McmLoadingButton(
                        text = "提交",
                        loading = applying,
                        loadingText = "提交中…",
                        onClick = {
                            if (!applying) {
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
                            }
                        },
                        enabled = !applying && desc.isNotBlank(),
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


/** 版主中心入口行（模板 A）：标题 15/600 + 副标题 12 text3 + trailing「进入 ›」。 */
@Composable
private fun ModEntryRow(title: String, subtitle: String, onClick: () -> Unit) {
    McmPressable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = McmFont.noteTitle,
                    lineHeight = McmFont.noteTitleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = McmFont.caption, color = McmColors.text3)
            }
            Spacer(Modifier.width(McmSpace.s2))
            Text("进入 ›", fontSize = McmFont.caption, color = McmColors.text3)
        }
    }
}

/**
 * 版主中心四态映射（供 [ModeratorScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 无信息且加载中 → Loading；无信息 → Error；有信息但未登录 → Empty；其余 → Content。
 */
internal fun moderatorStateOf(
    loading: Boolean,
    info: ModeratorStatus?,
    error: String?,
): McmState<ModeratorStatus> = when {
    info == null && loading -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    !info.logged -> McmState.Empty
    else -> McmState.Content(info)
}

/** 版主中心首屏骨架：3 张入口/版块卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ModeratorSkeleton() {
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
                    Modifier.width(96.dp).height(15.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.7f).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
