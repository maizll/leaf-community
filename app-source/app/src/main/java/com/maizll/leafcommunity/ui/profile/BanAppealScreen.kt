package com.maizll.leafcommunity.ui.profile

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.BanStatusInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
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

/**
 * 账号封禁申诉（原生）。
 * 登录用户由设置页进入；禁止登录（type=2）用户由登录页带 guestUserId 进入。
 * 数据来自 mobile_community_ban_status，提交走 mobile_community_ban_appeal。
 */
@Composable
fun BanAppealScreen(
    guestUserId: Long? = null,
    modifier: Modifier = Modifier,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<BanStatusInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            status = ProfileApi.banStatus(guestUserId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时禁封状态与申诉表单
        McmStateView(
            state = banAppealStateOf(loading = loading, status = status, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { BanAppealSkeleton() },
        ) { s ->
            Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(McmSpace.gutter),
                ) {
                    when {
                        !s.banned -> StatusCard(
                            title = "当前账号未被封禁",
                            desc = "没有需要申诉的禁封记录。",
                            color = McmColors.accentGreen,
                        )

                        s.noAppeal -> {
                            BanInfoCard(s)
                            Spacer(Modifier.height(McmSpace.s3))
                            StatusCard(
                                title = "当前无法申诉",
                                desc = s.noAppealDesc.ifBlank { "本次禁封不支持发起申诉。如仍有疑问请联系站点管理员。" },
                                color = McmColors.accentOrange,
                            )
                        }

                        s.pending -> {
                            BanInfoCard(s)
                            Spacer(Modifier.height(McmSpace.s3))
                            StatusCard(
                                title = "申诉正在处理中",
                                desc = "您的申诉已提交，请耐心等待管理员处理。",
                                color = McmColors.accentOrange,
                            )
                            Spacer(Modifier.height(McmSpace.s2))
                            TextButton(onClick = { reloadKey++ }, enabled = !loading) {
                                Text(if (loading) "刷新中…" else "刷新状态", color = McmColors.brand)
                            }
                        }

                        else -> {
                            BanInfoCard(s)
                            if (s.appealDesc.isNotBlank()) {
                                Spacer(Modifier.height(McmSpace.s3))
                                Text(
                                    text = s.appealDesc,
                                    fontSize = McmFont.f12,
                                    lineHeight = 18.sp,
                                    color = McmColors.text3,
                                )
                            }
                            Spacer(Modifier.height(McmSpace.s3))
                            AppealForm(
                                status = s,
                                submitting = submitting,
                                error = error,
                                onSubmit = { fields ->
                                    if (submitting) return@AppealForm
                                    submitting = true
                                    error = null
                                    scope.launch {
                                        try {
                                            val msg = ProfileApi.banAppeal(guestUserId, fields)
                                            toast.show(msg)
                                            reloadKey++
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            error = e.message?.ifBlank { "提交失败" } ?: "提交失败"
                                        } finally {
                                            submitting = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }
}

@Composable
private fun BanInfoCard(s: BanStatusInfo) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .padding(McmSpace.s4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.badgeV),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (s.type == 2) "禁封中（禁止登录）" else "小黑屋禁封中",
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
        }
        Spacer(Modifier.height(10.dp))
        InfoRow("原因", s.reason.ifBlank { "未填写" })
        if (s.desc.isNotBlank()) InfoRow("说明", s.desc)
        if (s.time.isNotBlank()) InfoRow("开始时间", s.time)
        InfoRow("结束时间", s.expire.ifBlank { "永久" })
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            text = label,
            fontSize = McmFont.caption,
            color = McmColors.text3,
            modifier = Modifier.width(72.dp),
        )
        Text(
            text = value,
            fontSize = McmFont.caption,
            lineHeight = 19.sp,
            color = McmColors.text2,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatusCard(title: String, desc: String, color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .padding(McmSpace.s4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(color),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(desc, fontSize = McmFont.caption, lineHeight = 20.sp, color = McmColors.text3)
    }
}

@Composable
private fun AppealForm(
    status: BanStatusInfo,
    submitting: Boolean,
    error: String?,
    onSubmit: (Map<String, String>) -> Unit,
) {
    val keys = remember(status) {
        (status.appealKeys + "申诉说明").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val values = remember(status) {
        mutableStateMapOf<String, String>().apply { keys.forEach { put(it, "") } }
    }
    var localError by remember(status) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .padding(McmSpace.s4),
    ) {
        Text(
            text = "填写申诉信息",
            fontSize = McmFont.noteTitle,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(10.dp))
        keys.forEachIndexed { index, key ->
            OutlinedTextField(
                value = values[key].orEmpty(),
                onValueChange = {
                    values[key] = it
                    localError = null
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !submitting,
                singleLine = index != keys.lastIndex,
                minLines = if (index == keys.lastIndex) 3 else 1,
                label = { Text(key, fontSize = McmFont.f12) },
                shape = RoundedCornerShape(12.dp),
                colors = profileInputColors(),
            )
            Spacer(Modifier.height(McmSpace.s2))
        }
        (localError ?: error)?.let {
            Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
            Spacer(Modifier.height(McmSpace.s2))
        }
        McmLoadingButton(
            text = "提交申诉",
            loading = submitting,
            loadingText = "提交中…",
            onClick = {
                val empty = keys.firstOrNull { values[it].orEmpty().trim().isEmpty() }
                if (empty != null) {
                    localError = "请填写$empty"
                } else {
                    onSubmit(keys.associateWith { values[it].orEmpty().trim() })
                }
            },
            enabled = !submitting,
            containerColor = McmColors.brandOnWhite,
            contentColor = Color.White,
            shape = RoundedCornerShape(McmRadius.full),
            textStyle = TextStyle(fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        )
    }
}

/**
 * 禁封申诉四态映射（供 [BanAppealScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无状态 → Loading；无状态 → Error(error ?: "加载失败")；有状态 → Content(status)。
 */
internal fun banAppealStateOf(
    loading: Boolean,
    status: BanStatusInfo?,
    error: String?,
): McmState<BanStatusInfo> = when {
    loading && status == null -> McmState.Loading
    status == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(status)
}

/** 禁封申诉首屏骨架：2 张状态信息卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun BanAppealSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        repeat(2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                McmSkeleton(
                    Modifier.width(120.dp).height(16.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                repeat(3) {
                    McmSkeleton(
                        Modifier.fillMaxWidth().height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
