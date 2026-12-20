package com.maizll.leafcommunity.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

/**
 * 根层的更新弹窗宿主：自动检查与设置页手动检查都通过 [UpdateManager.pendingUpdate] 触发同一个弹窗。
 * 放在 MainActivity 的 Compose 根 Box 里，避免各页面重复实现。
 */
@Composable
fun UpdatePromptHost() {
    val info by UpdateManager.pendingUpdate.collectAsState()
    val context = LocalContext.current
    val update = info ?: return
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
                    .heightIn(max = 260.dp)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    // 点击「立即更新」先校验未知来源权限；无权限时跳设置且保留弹窗供用户返回后重试。
                    if (UpdateManager.startDownload(context, update)) {
                        UpdateManager.dismissPrompt(update.versionCode)
                    }
                },
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.brand,
                    contentColor = McmColors.bg,
                ),
                contentPadding = PaddingValues(horizontal = McmSpace.s5, vertical = McmSpace.s2),
            ) {
                Text(
                    text = "立即更新",
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { UpdateManager.dismissPrompt(update.versionCode) },
            ) {
                Text(
                    text = "稍后",
                    fontSize = McmFont.f14,
                    color = McmColors.text3,
                )
            }
        },
    )
}
