package com.maizll.leafcommunity.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 打赏收款设置（overlay）。对应 H5 openRewardsPage：
 *  - 读取：mobile_community_get_rewards，返回 title / wechat / alipay / wechat_url / alipay_url
 *  - 保存：mobile_community_save_rewards，参数 title / wechat（附件 ID，0=移除）/ alipay
 *  - 上传收款码：mobile_community_upload_image（multipart：action / _mcp_nonce / file，返回 id/url）
 *
 * 后端只有「打赏收款码」配置，没有打赏收益/流水接口，因此本页不展示收益统计。
 */
@Composable
fun RewardsScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val session by Session.state.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            session.user == null && !session.ready -> Box(Modifier.fillMaxSize()) { McmStateLoading() }
            session.user == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(McmSpace.gutter),
            ) {
                ProfileLoginHint(
                    text = "登录后设置打赏收款",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> RewardsContent()
        }
    }
}

@Composable
private fun RewardsContent() {
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var title by remember { mutableStateOf("") }
    var wechatId by remember { mutableIntStateOf(0) }
    var alipayId by remember { mutableIntStateOf(0) }
    var wechatUrl by remember { mutableStateOf("") }
    var alipayUrl by remember { mutableStateOf("") }

    var uploading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf("wechat") }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            val r = ProfileApi.getRewards()
            title = r.title
            wechatId = r.wechatId
            alipayId = r.alipayId
            wechatUrl = r.wechatUrl
            alipayUrl = r.alipayUrl
            loaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val busy = uploading || saving

    fun save(onDone: (() -> Unit)? = null) {
        if (busy) return
        saving = true
        scope.launch {
            try {
                ProfileApi.saveRewards(title.trim(), wechatId, alipayId)
                toast.show("已保存")
                onDone?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
            } finally {
                saving = false
            }
        }
    }

    fun removeSlot(slot: String) {
        if (busy) return
        val nextWechatId = if (slot == "wechat") 0 else wechatId
        val nextAlipayId = if (slot == "alipay") 0 else alipayId
        if (slot == "wechat") {
            wechatId = 0
            wechatUrl = ""
        } else {
            alipayId = 0
            alipayUrl = ""
        }
        saving = true
        scope.launch {
            try {
                ProfileApi.saveRewards(title.trim(), nextWechatId, nextAlipayId)
                toast.show("已移除")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
            } finally {
                saving = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy) {
            uploading = true
            val slot = pendingSlot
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
                        fileName = "rewards_${System.currentTimeMillis()}.$ext",
                        mime = mime,
                    )
                    if (slot == "wechat") {
                        wechatId = up.id.toInt()
                        wechatUrl = up.url
                    } else {
                        alipayId = up.id.toInt()
                        alipayUrl = up.url
                    }
                    ProfileApi.saveRewards(title.trim(), wechatId, alipayId)
                    toast.show("已上传")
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

    Box(Modifier.fillMaxSize()) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时打赏收款表单
        McmStateView(
            state = rewardsStateOf(loading = loading, loaded = loaded, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = {
                loading = true
                reloadKey++
            },
            loading = { RewardsSkeleton() },
        ) { _ ->
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = McmSpace.gutter),
            ) {
                Spacer(Modifier.height(McmSpace.s3))
                ProfileSectionCard {
                    Text(
                        text = "打赏收款",
                        fontSize = McmFont.noteTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Text(
                        text = "读者点「打赏」时会看到这两张收款码，扫码即可支持你",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    Text("打赏文案", fontSize = McmFont.caption, color = McmColors.text3)
                    Spacer(Modifier.height(McmSpace.s1))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 30) title = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        placeholder = {
                            Text("文章很赞！支持一下吧", fontSize = McmFont.noteTitle, color = McmColors.text4)
                        },
                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                        shape = RoundedCornerShape(McmRadius.md),
                        colors = profileInputColors(),
                    )
                }

                Spacer(Modifier.height(McmSpace.s3))
                ProfileSectionCard {
                    Text(
                        text = "收款码",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    Row(Modifier.fillMaxWidth()) {
                        QrSlot(
                            label = "微信",
                            url = wechatUrl,
                            busy = busy,
                            modifier = Modifier.weight(1f),
                            onPick = {
                                if (!busy) {
                                    pendingSlot = "wechat"
                                    picker.launch("image/*")
                                }
                            },
                            onRemove = { removeSlot("wechat") },
                        )
                        Spacer(Modifier.width(McmSpace.s3))
                        QrSlot(
                            label = "支付宝",
                            url = alipayUrl,
                            busy = busy,
                            modifier = Modifier.weight(1f),
                            onPick = {
                                if (!busy) {
                                    pendingSlot = "alipay"
                                    picker.launch("image/*")
                                }
                            },
                            onRemove = { removeSlot("alipay") },
                        )
                    }
                }

                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = "刷新失败：${error.orEmpty()}",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                    )
                }
                Spacer(Modifier.height(McmSpace.s6))
            }

            // 模板 C：底部固定 48dp 唯一主按钮
            Column(modifier = Modifier.fillMaxWidth().background(McmColors.bg)) {
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                    contentAlignment = Alignment.Center,
                ) {
                    McmLoadingButton(
                        text = "保存",
                        loading = busy,
                        loadingText = if (uploading) "上传中…" else "保存中…",
                        onClick = { save() },
                        enabled = !busy,
                        containerColor = McmColors.brandFill,
                        contentColor = McmColors.onBrand,
                        shape = RoundedCornerShape(McmRadius.full),
                        textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun QrSlot(
    label: String,
    url: String,
    busy: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = McmFont.f13, color = McmColors.text2, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(McmSpace.s2))
        if (url.isNotBlank()) {
            McmImage(
                model = url,
                contentDescription = "$label 收款码",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                contentScale = ContentScale.Fit,
                shape = RoundedCornerShape(McmRadius.md),
            )
            Spacer(Modifier.height(McmSpace.s2))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                McmPressable(
                    onClick = onPick,
                    enabled = !busy,
                    shape = RoundedCornerShape(McmRadius.xs),
                ) {
                    Text(
                        text = "更换",
                        fontSize = McmFont.f12,
                        color = McmColors.brand,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
                McmPressable(
                    onClick = onRemove,
                    enabled = !busy,
                    shape = RoundedCornerShape(McmRadius.xs),
                ) {
                    Text(
                        text = "移除",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }
        } else {
            McmPressable(
                onClick = onPick,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(McmRadius.md),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg2)
                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (busy) "处理中…" else "上传收款码",
                        fontSize = McmFont.f13,
                        color = McmColors.brand,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * 打赏收款设置四态映射（供 [RewardsContent] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且未加载完成 → Loading；未加载完成且有错误 → Error(error ?: "加载失败")；否则 → Content(Unit)。
 */
internal fun rewardsStateOf(
    loading: Boolean,
    loaded: Boolean,
    error: String?,
): McmState<Unit> = when {
    loading && !loaded -> McmState.Loading
    !loaded && error != null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(Unit)
}

/** 打赏收款设置首屏骨架：文案卡 + 收款码卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun RewardsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(McmSpace.s3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .padding(McmSpace.s4),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(McmSpace.s2),
        ) {
            McmSkeleton(Modifier.width(96.dp).height(16.dp), shape = RoundedCornerShape(McmRadius.xs))
            McmSkeleton(Modifier.fillMaxWidth().height(12.dp), shape = RoundedCornerShape(McmRadius.xs))
            McmSkeleton(Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(McmRadius.md))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .padding(McmSpace.s4),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(McmSpace.s3),
        ) {
            McmSkeleton(Modifier.width(72.dp).height(12.dp), shape = RoundedCornerShape(McmRadius.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(McmSpace.s3),
            ) {
                repeat(2) {
                    McmSkeleton(
                        Modifier.weight(1f).height(130.dp),
                        shape = RoundedCornerShape(McmRadius.md),
                    )
                }
            }
            McmSkeleton(
                Modifier.fillMaxWidth().height(McmProfile.buttonHeight),
                shape = RoundedCornerShape(McmProfile.buttonRadius),
            )
        }
    }
}
