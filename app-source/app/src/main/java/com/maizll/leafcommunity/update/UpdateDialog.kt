package com.maizll.leafcommunity.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

/**
 * 根层的更新弹窗宿主：自动检查与设置页手动检查都通过 [UpdateManager.pendingUpdate] 触发同一个弹窗。
 * 放在 MainActivity 的 Compose 根 Box 里，避免各页面重复实现。
 *
 * 弹窗打开期间（以及常驻低频率）轮询 [UpdateManager.refresh] 刷新下载进度；
 * 下载中显示进度条与百分比，失败显示原因与「重试」，安装器调起后由 manager 关闭弹窗。
 */
@Composable
fun UpdatePromptHost() {
    val info by UpdateManager.pendingUpdate.collectAsState()
    val downloadState by UpdateManager.downloadState.collectAsState()
    val context = LocalContext.current

    // 常驻低频兜底（广播丢失/后台恢复）；弹窗可见时提高到 500ms 刷新进度
    LaunchedEffect(info?.versionCode) {
        while (isActive) {
            UpdateManager.refresh(context)
            delay(if (info != null) 500L else 1_500L)
        }
    }

    val update = info ?: return
    val state = downloadState
    val currentVersion = remember(update.versionCode) {
        UpdateManager.currentVersionName(context)
    }

    AlertDialog(
        onDismissRequest = { UpdateManager.dismissPrompt(update.versionCode) },
        shape = RoundedCornerShape(McmRadius.lg),
        containerColor = McmColors.bg,
        title = {
            Text(
                text = "发现新版本 ${update.versionName}",
                fontSize = McmFont.f18,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (currentVersion.isNotBlank()) {
                    Text(
                        text = "当前版本 $currentVersion",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                }
                Text(
                    text = update.changelog.ifBlank { "修复问题并提升使用体验" },
                    fontSize = McmFont.f14,
                    lineHeight = 22.sp,
                    color = McmColors.text2,
                )

                when (state) {
                    is UpdateDownloadState.Downloading -> {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = "正在下载更新…",
                            fontSize = McmFont.f13,
                            color = McmColors.text2,
                        )
                        Spacer(Modifier.height(McmSpace.s2))
                        if (state.total > 0L) {
                            LinearProgressIndicator(
                                progress = { state.percent.coerceAtLeast(0) / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = McmColors.brand,
                                trackColor = McmColors.bg3,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = McmColors.brand,
                                trackColor = McmColors.bg3,
                            )
                        }
                        Spacer(Modifier.height(McmSpace.s2))
                        Text(
                            text = downloadProgressText(state),
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                        )
                        if (state.note.isNotBlank()) {
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(
                                text = state.note,
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                        }
                    }

                    is UpdateDownloadState.Failed -> {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = "下载失败：${state.reason}",
                            fontSize = McmFont.f13,
                            lineHeight = 20.sp,
                            color = McmColors.badgeV,
                        )
                        if (state.triedSources > 0) {
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(
                                text = "已尝试 ${state.triedSources} 个下载源，可点击「重试」继续",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                        }
                    }

                    UpdateDownloadState.Installing -> {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = "下载完成并通过校验，正在调起系统安装器，请在系统弹窗里点「安装」。",
                            fontSize = McmFont.f13,
                            lineHeight = 20.sp,
                            color = McmColors.text2,
                        )
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateDownloadState.Downloading -> {
                    TextButton(
                        onClick = { UpdateManager.dismissPrompt(update.versionCode) },
                    ) {
                        Text(
                            text = "后台下载",
                            fontSize = McmFont.f14,
                            color = McmColors.brandText,
                        )
                    }
                }

                is UpdateDownloadState.Failed -> {
                    Button(
                        onClick = { UpdateManager.retryDownload(context) },
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brandOnWhite,
                            contentColor = McmColors.onBrand,
                        ),
                        contentPadding = PaddingValues(horizontal = McmSpace.s5, vertical = McmSpace.s2),
                    ) {
                        Text(
                            text = "重试",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            // 点击「立即更新」先校验未知来源权限；无权限时跳设置且保留弹窗供用户返回后重试。
                            // 下载启动后弹窗继续显示进度，由 manager 在安装器调起后关闭。
                            UpdateManager.startDownload(context, update)
                        },
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brandOnWhite,
                            contentColor = McmColors.onBrand,
                        ),
                        contentPadding = PaddingValues(horizontal = McmSpace.s5, vertical = McmSpace.s2),
                    ) {
                        Text(
                            text = if (state is UpdateDownloadState.Installing) "重新安装" else "立即更新",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        dismissButton = if (state is UpdateDownloadState.Downloading) {
            null
        } else {
            {
                TextButton(
                    onClick = { UpdateManager.dismissPrompt(update.versionCode) },
                ) {
                    Text(
                        text = "稍后",
                        fontSize = McmFont.f14,
                        color = McmColors.text3,
                    )
                }
            }
        },
    )
}

private fun downloadProgressText(state: UpdateDownloadState.Downloading): String {
    val percent = state.percent
    val bytesPart = if (state.total > 0L) {
        "${formatBytes(state.bytes)} / ${formatBytes(state.total)}"
    } else {
        formatBytes(state.bytes)
    }
    val percentPart = if (percent >= 0) "$percent%" else ""
    val sourcePart = if (state.sourceCount > 1) {
        " · 下载源 ${state.sourceIndex + 1}/${state.sourceCount}"
    } else {
        ""
    }
    val attemptPart = if (state.attempt > 0) " · 第 ${state.attempt + 1} 次尝试" else ""
    return listOf(percentPart, bytesPart)
        .filter { it.isNotBlank() }
        .joinToString(" ") + sourcePart + attemptPart
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb < 1024.0) {
        "${kb.toInt().coerceAtLeast(1)} KB"
    } else {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    }
}
