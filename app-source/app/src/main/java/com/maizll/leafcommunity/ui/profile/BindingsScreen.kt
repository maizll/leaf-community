package com.maizll.leafcommunity.ui.profile

import android.util.Patterns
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maizll.leafcommunity.data.api.profile.BindItem
import com.maizll.leafcommunity.data.api.profile.BindingsInfo
import com.maizll.leafcommunity.data.api.profile.OAuthBindItem
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmLoadingButton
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 账户与安全（overlay）。对应 H5 openBindingsPage / mobile_community_get_bindings：
 * 展示手机号 / 邮箱 / 微信 / QQ 的绑定状态（脱敏）。
 * 邮箱、手机号支持 App 内绑定/修改：
 *  - 未绑定：直接验证新目标验证码后绑定
 *  - 已绑定：先验证原邮箱/原手机号，再验证新目标（与主题流程一致）
 */
@Composable
fun BindingsScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后查看账户信息",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> BindingsContent()
        }
    }
}

@Composable
private fun BindingsContent() {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by com.maizll.leafcommunity.data.AppConfig.state.collectAsState()
    val account = cfg.account
    val lifecycleOwner = LocalLifecycleOwner.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<BindingsInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var bindingType by remember { mutableStateOf<String?>(null) }
    var unbindTarget by remember { mutableStateOf<OAuthBindItem?>(null) }
    var unbinding by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reloadKey++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            info = ProfileApi.getBindings()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时账号与第三方绑定内容
    McmStateView(
        state = bindingsStateOf(loading = loading, info = info, error = error),
        modifier = Modifier.fillMaxSize(),
        onRetry = {
            loading = true
            reloadKey++
        },
        loading = { BindingsSkeleton() },
    ) { d ->
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                SettingsGroup(
                    title = "账号信息",
                    rows = buildList {
                        if (account.bindPhone) {
                            add(
                                ProfileRowSpec(
                                    title = "手机号",
                                    value = bindValue(d.phone, preferName = false) + " · " +
                                        if (d.phone.bound) "更换" else "绑定",
                                    icon = ProfileIcons.Card,
                                    onClick = { bindingType = "phone" },
                                ),
                            )
                        }
                        add(
                            ProfileRowSpec(
                                title = "邮箱",
                                value = bindValue(d.email, preferName = false) + " · " +
                                    if (d.email.bound) "更换" else "绑定",
                                icon = ProfileIcons.Note,
                                onClick = { bindingType = "email" },
                            ),
                        )
                        add(
                            ProfileRowSpec(
                                title = "登录密码",
                                value = "修改密码",
                                icon = ProfileIcons.Lock,
                                onClick = { nav.push("修改密码") { ChangePasswordScreen() } },
                            ),
                        )
                    },
                )

                if (d.providers.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s4))
                    SettingsGroup(
                        title = "第三方账号",
                        rows = d.providers.map { p ->
                            ProfileRowSpec(
                                title = p.title.ifBlank { p.type },
                                value = if (p.bound) "已绑定${p.name.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""} · 点击解绑" else "未绑定 · 点击绑定",
                                icon = McmIcons.Message,
                                onClick = {
                                    if (p.bound) {
                                        unbindTarget = p
                                    } else {
                                        nav.push("${p.title}绑定") {
                                            OAuthLoginScreen(provider = p.type, label = p.title, bind = true)
                                        }
                                    }
                                },
                            )
                        },
                    )
                }

                Spacer(Modifier.height(McmSpace.s4))
                ProfileCard {
                    Text(
                        text = "说明",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = "绑定信息与网站账号完全一致，由子比主题统一管理。" +
                            "手机号、邮箱和第三方账号都可在 App 内绑定或更换；更换已绑定的邮箱/手机号需先验证原邮箱/原手机号。" +
                            "第三方账号解绑后，将无法再用该账号登录。",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                }

                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = "刷新失败：${error.orEmpty()}",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                }
                Spacer(Modifier.height(McmSpace.s6))
            }

            bindingType?.let { type ->
                val item = if (type == "email") d.email else d.phone
                val requireOld = item.bound && if (type == "email") account.emailCaptch else true
                BindContactDialog(
                    type = type,
                    bound = item.bound,
                    requireOld = requireOld,
                    masked = item.masked,
                    onDismiss = { bindingType = null },
                    onSuccess = {
                        bindingType = null
                        loading = true
                        reloadKey++
                    },
                )
            }

            unbindTarget?.let { p ->
                AlertDialog(
                    onDismissRequest = { if (!unbinding) unbindTarget = null },
                    title = { Text("解绑${p.title}") },
                    text = { Text("解绑后该第三方账号将无法用于登录，确定解绑？", fontSize = McmFont.f13, color = McmColors.text3) },
                    confirmButton = {
                        TextButton(
                            enabled = !unbinding,
                            onClick = {
                                if (unbinding) return@TextButton
                                unbinding = true
                                scope.launch {
                                    try {
                                        val msg = ProfileApi.oauthUnbind(p.type)
                                        toast.show(msg)
                                        unbindTarget = null
                                        loading = true
                                        reloadKey++
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        toast.show(e.message?.ifBlank { "解绑失败" } ?: "解绑失败")
                                    } finally {
                                        unbinding = false
                                    }
                                }
                            },
                        ) { Text(if (unbinding) "解绑中…" else "解绑", color = McmColors.badgeV) }
                    },
                    dismissButton = {
                        TextButton(onClick = { if (!unbinding) unbindTarget = null }) {
                            Text("取消", color = McmColors.text3)
                        }
                    },
                )
            }
        }
    }
}

/** 绑定值文案（模板 A 行 value）：未绑定 / 已绑定（掩码或昵称）。 */
private fun bindValue(item: BindItem, preferName: Boolean): String = when {
    !item.bound -> "未绑定"
    preferName -> item.name.ifBlank { "已绑定" }
    else -> item.masked.ifBlank { "已绑定" }
}

/**
 * 绑定/更换邮箱或手机号弹窗。
 * bound=true 时先走「验证原目标」步骤，再进入新目标验证码；bound=false 直接绑定。
 */
@Composable
private fun BindContactDialog(
    type: String,
    bound: Boolean,
    requireOld: Boolean,
    masked: String,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val isEmail = type == "email"
    val label = if (isEmail) "邮箱" else "手机号"
    var step by remember { mutableStateOf(if (requireOld) 1 else 2) }
    var oldCode by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var oldSending by remember { mutableStateOf(false) }
    var oldVerifying by remember { mutableStateOf(false) }
    var newSending by remember { mutableStateOf(false) }
    var committing by remember { mutableStateOf(false) }
    var oldSent by remember { mutableStateOf(false) }
    var newSent by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = oldSending || oldVerifying || newSending || committing

    fun sendOld() {
        if (busy) return
        error = null
        oldSending = true
        scope.launch {
            try {
                val msg = ProfileApi.bindSend(type, "old")
                oldSent = true
                hint = msg
                toast.show(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "验证码发送失败" } ?: "验证码发送失败"
            } finally {
                oldSending = false
            }
        }
    }

    fun verifyOld() {
        if (busy) return
        if (oldCode.trim().isEmpty()) {
            error = "请输入验证码"
            return
        }
        error = null
        oldVerifying = true
        scope.launch {
            try {
                val msg = ProfileApi.bindVerifyOld(type, oldCode)
                hint = msg
                oldCode = ""
                step = 2
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "验证失败" } ?: "验证失败"
            } finally {
                oldVerifying = false
            }
        }
    }

    fun sendNew() {
        if (busy) return
        val t = target.trim()
        if (t.isEmpty()) {
            error = "请输入新$label"
            return
        }
        if (isEmail && !Patterns.EMAIL_ADDRESS.matcher(t).matches()) {
            error = "邮箱格式错误"
            return
        }
        if (!isEmail && !Regex("^1[3-9]\\d{9}$").matches(t)) {
            error = "手机号码格式有误"
            return
        }
        error = null
        newSending = true
        scope.launch {
            try {
                val msg = ProfileApi.bindSend(type, "new", t)
                newSent = true
                hint = msg
                toast.show(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "验证码发送失败" } ?: "验证码发送失败"
            } finally {
                newSending = false
            }
        }
    }

    fun commit() {
        if (busy) return
        val t = target.trim()
        if (t.isEmpty()) {
            error = "请输入新$label"
            return
        }
        if (code.trim().isEmpty()) {
            error = "请输入验证码"
            return
        }
        error = null
        committing = true
        scope.launch {
            try {
                val msg = ProfileApi.bindCommit(type, t, code)
                toast.show(msg)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "绑定失败" } ?: "绑定失败"
            } finally {
                committing = false
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(McmColors.bg)
                    .border(0.5.dp, McmColors.line, RoundedCornerShape(20.dp))
                    .padding(20.dp),
            ) {
                Text(
                    text = if (bound) "更换$label" else "绑定$label",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        step == 1 -> "验证码将发送至原$label：$masked"
                        bound && requireOld -> "原$label 已验证，请填写新的$label"
                        isEmail -> "绑定后可用于登录和找回密码"
                        else -> "绑定后可用于登录和找回密码"
                    },
                    fontSize = McmFont.f12,
                    lineHeight = 18.sp,
                    color = McmColors.text3,
                )
                Spacer(Modifier.height(16.dp))

                if (step == 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = oldCode,
                            onValueChange = {
                                oldCode = it.filter { c -> c.isDigit() }.take(6)
                                error = null
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                            singleLine = true,
                            placeholder = { Text("原$label 验证码", fontSize = McmFont.f14) },
                            shape = RoundedCornerShape(12.dp),
                            colors = profileInputColors(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = ::sendOld, enabled = !busy) {
                            Text(if (oldSending) "发送中…" else if (oldSent) "重新发送" else "发送验证码", fontSize = McmFont.f12, color = McmColors.brand)
                        }
                    }
                    if (hint.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(hint, fontSize = McmFont.f12, color = McmColors.text3)
                    }
                    error?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
                    }
                    Spacer(Modifier.height(16.dp))
                    McmLoadingButton(
                        text = "下一步",
                        loading = oldVerifying,
                        loadingText = "验证中…",
                        onClick = ::verifyOld,
                        enabled = oldCode.isNotBlank() && !busy,
                        containerColor = McmColors.brandOnWhite,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = TextStyle(fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    )
                } else {
                    OutlinedTextField(
                        value = target,
                        onValueChange = {
                            target = it.trim()
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        placeholder = { Text("新$label", fontSize = McmFont.f14) },
                        shape = RoundedCornerShape(12.dp),
                        colors = profileInputColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isEmail) KeyboardType.Email else KeyboardType.Phone,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = {
                                code = it.filter { c -> c.isDigit() }.take(6)
                                error = null
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                            singleLine = true,
                            placeholder = { Text("验证码", fontSize = McmFont.f14) },
                            shape = RoundedCornerShape(12.dp),
                            colors = profileInputColors(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = ::sendNew, enabled = !busy) {
                            Text(if (newSending) "发送中…" else if (newSent) "重新发送" else "发送验证码", fontSize = McmFont.f12, color = McmColors.brand)
                        }
                    }
                    if (hint.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(hint, fontSize = McmFont.f12, color = McmColors.text3)
                    }
                    error?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
                    }
                    Spacer(Modifier.height(16.dp))
                    McmLoadingButton(
                        text = "确认绑定",
                        loading = committing,
                        loadingText = "绑定中…",
                        onClick = ::commit,
                        enabled = target.isNotBlank() && code.isNotBlank() && !busy,
                        containerColor = McmColors.brandOnWhite,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = TextStyle(fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    )
                }

                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { if (!busy) onDismiss() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("取消", fontSize = McmFont.f13, color = McmColors.text3) }
            }
        }
    }
}

/**
 * 账户与安全四态映射（供 [BindingsContent] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无信息 → Loading；无信息 → Error(error ?: "加载失败")；有信息 → Content(info)。
 */
internal fun bindingsStateOf(
    loading: Boolean,
    info: BindingsInfo?,
    error: String?,
): McmState<BindingsInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(info)
}

/** 账户与安全首屏骨架：账号信息卡（3 行）+ 第三方账号卡（2 行）占位，使用共享 [McmSkeleton]。 */
@Composable
private fun BindingsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s5),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            McmSkeleton(
                Modifier.width(96.dp).height(12.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            ProfileListCard {
                repeat(3) { index ->
                    if (index > 0) ProfileDivider()
                    BindingsSkeletonRow()
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            McmSkeleton(
                Modifier.width(96.dp).height(12.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            ProfileListCard {
                repeat(2) { index ->
                    if (index > 0) ProfileDivider()
                    BindingsSkeletonRow()
                }
            }
        }
    }
}

@Composable
private fun BindingsSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmProfile.gutter, vertical = McmProfile.rowPadV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        McmSkeleton(
            Modifier.size(McmProfile.rowIconBox),
            shape = RoundedCornerShape(McmRadius.full),
        )
        Spacer(Modifier.width(McmProfile.rowIconGap))
        McmSkeleton(
            Modifier.width(96.dp).height(14.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.weight(1f))
        McmSkeleton(
            Modifier.width(72.dp).height(12.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
    }
}
