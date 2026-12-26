package com.maizll.leafcommunity.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.AuthStatusInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 身份认证（原生）：读取 mobile_community_auth_status；
 * 未认证/被驳回 → 表单提交 mobile_community_auth_apply；
 * 证明材料先走 upload_image，拿到 URL 作为 img[] 提交。
 */
@Composable
fun AuthApplyScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val nav = LocalMcmNavigator.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<AuthStatusInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var images by remember { mutableStateOf(listOf<String>()) }
    var uploading by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            status = ProfileApi.authStatus()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !uploading && images.size < 3) {
            uploading = true
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException("读取图片失败")
                    if (bytes.size > 8 * 1024 * 1024) throw IllegalStateException("图片不能超过 8MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = when {
                        mime.contains("png", ignoreCase = true) -> "png"
                        mime.contains("webp", ignoreCase = true) -> "webp"
                        mime.contains("gif", ignoreCase = true) -> "gif"
                        else -> "jpg"
                    }
                    val up = ProfileApi.uploadImage(
                        bytes = bytes,
                        fileName = "auth_${System.currentTimeMillis()}.$ext",
                        mime = mime,
                    )
                    if (up.url.isNotBlank()) images = images + up.url
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "上传失败" } ?: "上传失败")
                } finally {
                    uploading = false
                }
            }
        }
    }

    fun submit() {
        if (submitting) return
        val nm = name.trim()
        if (nm.length < 4 || nm.length > 16) {
            error = "身份名称需为 4–16 个字符"
            return
        }
        submitting = true
        error = null
        scope.launch {
            try {
                val m = ProfileApi.authApply(nm, desc, msg, images)
                toast.show(m)
                name = ""
                desc = ""
                msg = ""
                images = emptyList()
                reloadKey++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "提交失败" } ?: "提交失败"
            } finally {
                submitting = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty→未登录引导 / content 时认证内容
        McmStateView(
            state = authApplyStateOf(loading = loading, status = status, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { AuthApplySkeleton() },
            empty = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(McmSpace.gutter),
                ) {
                    ProfileLoginHint(
                        text = "登录后申请身份认证",
                        onLogin = { nav.push("登录") { LoginScreen() } },
                    )
                }
            },
        ) { s ->
            Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(McmSpace.gutter),
                ) {
                    ProfileSectionCard {
                        Text(
                            text = "身份认证",
                            fontSize = McmFont.f20,
                            fontWeight = FontWeight.Bold,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = "完成认证后，你的主页和内容会展示认证标识",
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(McmColors.bg).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("填写资料", "上传证明", "等待审核").forEachIndexed { i, label ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(if (i == 0) McmColors.brandOnWhite else McmColors.bg3),
                                    contentAlignment = Alignment.Center,
                                ) { Text("${i + 1}", fontSize = 11.sp, color = if (i == 0) Color.White else McmColors.text3, fontWeight = FontWeight.Bold) }
                                Spacer(Modifier.width(5.dp))
                                Text(label, fontSize = 11.sp, color = if (i == 0) McmColors.text else McmColors.text4, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s4))
                    when {
                        s.authed -> AuthStatusCard(
                            title = "已认证",
                            desc = buildString {
                                append("认证身份：")
                                append(s.name.ifBlank { "已认证用户" })
                                if (s.desc.isNotBlank()) append("\n").append(s.desc)
                            },
                            color = McmColors.accentGreen,
                        )

                        s.pending -> {
                            AuthStatusCard(
                                title = "审核中",
                                desc = "您的认证申请已提交，请耐心等待管理员审核。",
                                color = McmColors.accentOrange,
                            )
                            Spacer(Modifier.height(McmSpace.s3))
                            TextButton(onClick = { reloadKey++ }, enabled = !loading) {
                                Text(if (loading) "刷新中…" else "刷新状态", color = McmColors.brand)
                            }
                        }

                        else -> {
                            Text(
                                text = "填写认证信息，管理员审核通过后将显示认证标识。",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                            Spacer(Modifier.height(McmSpace.s3))
                            ProfileSectionCard {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; error = null },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !submitting,
                                    singleLine = true,
                                    label = { Text("身份名称（4–16 字）", fontSize = McmFont.f12) },
                                    supportingText = { Text("${name.trim().length}/16", fontSize = McmFont.f11) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = profileInputColors(),
                                )
                                Spacer(Modifier.height(McmSpace.s2))
                                OutlinedTextField(
                                    value = desc,
                                    onValueChange = { desc = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !submitting,
                                    minLines = 2,
                                    label = { Text("身份简介（选填）", fontSize = McmFont.f12) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = profileInputColors(),
                                )
                                Spacer(Modifier.height(McmSpace.s2))
                                OutlinedTextField(
                                    value = msg,
                                    onValueChange = { msg = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !submitting,
                                    minLines = 3,
                                    label = { Text("申请说明（选填）", fontSize = McmFont.f12) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = profileInputColors(),
                                )
                            }

                            Spacer(Modifier.height(McmSpace.s3))
                            Text(
                                text = "证明材料（选填，最多 3 张）",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                            Spacer(Modifier.height(McmSpace.s2))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                images.forEach { url ->
                                    Box(modifier = Modifier.size(76.dp)) {
                                        McmImage(
                                            model = url,
                                            contentDescription = "证明材料",
                                            modifier = Modifier.fillMaxSize(),
                                            shape = RoundedCornerShape(10.dp),
                                            background = McmColors.bg2,
                                        )
                                        McmPressable(
                                            onClick = { images = images - url },
                                            enabled = !submitting,
                                            modifier = Modifier.align(Alignment.TopEnd),
                                            shape = RoundedCornerShape(McmRadius.full),
                                            contentAlignment = Alignment.TopEnd,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(18.dp)
                                                    .clip(RoundedCornerShape(McmRadius.full))
                                                    .background(Color(0x99000000)),
                                                contentAlignment = Alignment.Center,
                                            ) { Text("×", fontSize = McmFont.f14, color = Color.White) }
                                        }
                                    }
                                }
                                if (images.size < 3) {
                                    McmPressable(
                                        onClick = { picker.launch("image/*") },
                                        enabled = !uploading && !submitting,
                                        shape = RoundedCornerShape(10.dp),
                                        minTouchSize = 76.dp,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(McmColors.bg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (uploading) "上传中…" else "+ 上传",
                                                fontSize = McmFont.f12,
                                                color = McmColors.text3,
                                            )
                                        }
                                    }
                                }
                            }

                            error?.let {
                                Spacer(Modifier.height(McmSpace.s3))
                                Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
                            }

                            Spacer(Modifier.height(McmSpace.s4))
                            McmLoadingButton(
                                text = "提交认证申请",
                                loading = submitting,
                                loadingText = "提交中…",
                                onClick = ::submit,
                                enabled = !submitting && !uploading,
                                containerColor = McmColors.brandOnWhite,
                                contentColor = Color.White,
                                shape = RoundedCornerShape(McmRadius.full),
                                textStyle = TextStyle(fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                            )
                        }
                    }

                    if (!s.authed && !s.pending && error != null && loading.not()) {
                        // 错误已在表单上方展示
                    }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }
}

@Composable
private fun AuthStatusCard(title: String, desc: String, color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(16.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(color),
            )
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = McmColors.text)
        }
        Spacer(Modifier.height(8.dp))
        Text(desc, fontSize = McmFont.f13, lineHeight = 20.sp, color = McmColors.text3)
    }
}

/**
 * 身份认证页四态映射（供 [AuthApplyScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无状态 → Loading；无状态 → Error(error ?: "加载失败")；未登录 → Empty；已登录 → Content(status)。
 */
internal fun authApplyStateOf(
    loading: Boolean,
    status: AuthStatusInfo?,
    error: String?,
): McmState<AuthStatusInfo> = when {
    loading && status == null -> McmState.Loading
    status == null -> McmState.Error(error ?: "加载失败")
    !status.logged -> McmState.Empty
    else -> McmState.Content(status)
}

/** 身份认证首屏骨架：Hero 渐变块 + 三步进度 + 表单卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun AuthApplySkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth().height(88.dp),
            shape = RoundedCornerShape(McmRadius.md),
        )
        McmSkeleton(
            Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
        )
        ProfileSectionCard {
            repeat(3) {
                McmSkeleton(
                    Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(McmSpace.s2))
            }
        }
    }
}
