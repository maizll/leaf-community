package com.maizll.leafcommunity.ui.profile
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Image
import android.util.Base64
import android.graphics.BitmapFactory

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.SignupCaptcha
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 登录页（overlay，自「我的」页或钱包/设置页 push 进来）。
 * 小红书风格：大标题 + 浅灰胶囊输入框 + 品牌红主按钮 + 协议勾选 + 第三方登录占位。
 * 对应 H5 openLoginModal：账号（用户名或邮箱）+ 密码 + 记住我 → Session.login。
 * 成功后关闭本页回到上一页（Session.state 已更新，页面自动刷新）。
 */
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    initialLog: String = "",
) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by AppConfig.state.collectAsState()
    val acc = cfg.account
    val uri = LocalUriHandler.current

    var log by remember { mutableStateOf(initialLog) }
    var pwd by remember { mutableStateOf("") }
    var remember by remember { mutableStateOf(true) }
    var agreed by remember { mutableStateOf(false) }
    var pwdVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var bannedUserId by remember { mutableStateOf<Long?>(null) }
    var captcha by remember { mutableStateOf<SignupCaptcha?>(null) }
    var captchaLoading by remember { mutableStateOf(false) }
    var captchaError by remember { mutableStateOf<String?>(null) }
    var captchaAnswer by remember { mutableStateOf("") }
    var captchaOffset by remember { mutableStateOf(0f) }
    var captchaReload by remember { mutableIntStateOf(0) }

    LaunchedEffect(captchaReload, acc.signinVerify) {
        if (!acc.signinVerify) return@LaunchedEffect
        captchaLoading = true
        captchaError = null
        captchaAnswer = ""
        captchaOffset = 0f
        try {
            captcha = ProfileApi.signinCaptcha()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            captcha = null
            captchaError = e.message?.ifBlank { "人机验证加载失败" } ?: "人机验证加载失败"
        } finally {
            captchaLoading = false
        }
    }

    fun submit() {
        if (loading) return
        if (!acc.passwordLoginOpen) {
            error = "站点已关闭账号密码登录"
            return
        }
        if (!agreed) {
            error = "请先阅读并同意《用户协议》和《隐私政策》"
            return
        }
        val account = log.trim()
        if (account.isEmpty()) {
            error = "请输入用户名或邮箱"
            return
        }
        if (pwd.isEmpty()) {
            error = "请输入密码"
            return
        }
        if (acc.signinVerify) {
            val c = captcha
            if (c == null || c.token.isBlank()) {
                error = "人机验证尚未加载，请刷新"
                captchaReload++
                return
            }
            if (c.type == "image" && captchaAnswer.trim().isEmpty()) {
                error = "请输入图形验证码"
                return
            }
        }
        error = null
        loading = true
        scope.launch {
            try {
                Session.login(
                    account, pwd, remember,
                    captchaToken = if (acc.signinVerify) captcha?.token.orEmpty() else "",
                    captchaAnswer = captchaAnswer,
                    captchaOffset = captchaOffset.roundToInt(),
                )
                toast.show("登录成功")
                loading = false
                nav.back()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message?.takeIf { it.isNotBlank() } ?: "登录失败，请重试"
                val uid = e.data?.optLong("user_id", 0L) ?: 0L
                if (uid > 0L && e.data?.optJSONObject("ban") != null) bannedUserId = uid
                loading = false
                if (acc.signinVerify) captchaReload++
            } catch (e: Exception) {
                error = e.message?.takeIf { it.isNotBlank() } ?: "登录失败，请重试"
                loading = false
                if (acc.signinVerify) captchaReload++
            }
        }
    }

    fun openOAuth(type: String, label: String) {
        if (loading) return
        if (!agreed) {
            error = "请先阅读并同意《用户协议》和《隐私政策》"
            return
        }
        error = null
        nav.push("${label}登录") { OAuthLoginScreen(provider = type, label = label) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .imePadding(),
    ) {
      Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = McmSpace.gutter),
      ) {
        // 顶栏已显示「登录」；页面内只留紧凑品牌块（≤120dp，模板 C 登录/注册要求）
        Spacer(Modifier.height(McmSpace.s4))
        Text(
            text = cfg.theme.brandName.ifBlank { "登录" },
            fontSize = McmFont.f20,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s1))
        Text(
            text = "登录后可发布笔记、评论和私信",
            fontSize = McmFont.caption,
            color = McmColors.text3,
        )
        if (!acc.passwordLoginOpen) {
            Spacer(Modifier.height(McmSpace.s3))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .background(McmColors.brandSoft)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
            ) {
                Text(
                    text = if (acc.closeSign) "站点已关闭注册/登录功能" else "站点已关闭账号密码登录，请使用其他登录方式",
                    fontSize = McmFont.f12,
                    color = McmColors.brandTextOnSoft,
                )
            }
        }

        Spacer(Modifier.height(McmSpace.s4))
        ProfileSectionCard {
        Text("账号", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        OutlinedTextField(
            value = log,
            onValueChange = {
                log = it
                if (error != null) error = null
                bannedUserId = null
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && acc.passwordLoginOpen,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = McmFont.f15, color = McmColors.text),
            placeholder = { Text("用户名 / 邮箱", fontSize = McmFont.f15, color = McmColors.text4) },
            shape = RoundedCornerShape(McmRadius.md),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
        )

        Spacer(Modifier.height(McmSpace.s3))
        Text("密码", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        OutlinedTextField(
            value = pwd,
            onValueChange = {
                pwd = it
                if (error != null) error = null
                bannedUserId = null
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && acc.passwordLoginOpen,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = McmFont.f15, color = McmColors.text),
            placeholder = { Text("请输入密码", fontSize = McmFont.f15, color = McmColors.text4) },
            visualTransformation = if (pwdVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                McmPressable(
                    onClick = { pwdVisible = !pwdVisible },
                    enabled = !loading && acc.passwordLoginOpen,
                    shape = RoundedCornerShape(McmRadius.xs),
                ) {
                    Text(
                        text = if (pwdVisible) "隐藏" else "显示",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                        modifier = Modifier.padding(McmSpace.s2),
                    )
                }
            },
            shape = RoundedCornerShape(McmRadius.md),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )

        }
        Spacer(Modifier.height(McmSpace.s1))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            McmPressable(
                onClick = { remember = !remember },
                enabled = !loading,
                shape = RoundedCornerShape(McmRadius.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = remember,
                        onCheckedChange = { remember = it },
                        enabled = !loading,
                        colors = CheckboxDefaults.colors(
                            checkedColor = McmColors.brand,
                            uncheckedColor = McmColors.text4,
                            checkmarkColor = McmColors.bg,
                        ),
                    )
                    Text("记住我", fontSize = McmFont.f12, color = McmColors.text3)
                }
            }
            Spacer(Modifier.weight(1f))
            McmPressable(
                onClick = { nav.push("找回密码") { PasswordResetScreen() } },
                enabled = !loading,
                shape = RoundedCornerShape(McmRadius.xs),
            ) {
                Text(
                    text = "忘记密码？",
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                    modifier = Modifier.padding(vertical = McmSpace.s2, horizontal = McmSpace.s1),
                )
            }
        }

        if (error != null) {
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = error.orEmpty(),
                fontSize = McmFont.caption,
                color = McmColors.brandText,
            )
        }

        if (bannedUserId != null) {
            Spacer(Modifier.height(McmSpace.s2))
            McmPressable(
                onClick = {
                    bannedUserId?.let { uid ->
                        nav.push("封禁申诉") { BanAppealScreen(guestUserId = uid) }
                    }
                },
                enabled = !loading,
                shape = RoundedCornerShape(McmRadius.xs),
            ) {
                Text(
                    text = "账号被禁封？提交申诉",
                    fontSize = McmFont.f13,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.brand,
                    modifier = Modifier.padding(vertical = McmSpace.s1, horizontal = 2.dp),
                )
            }
        }

        if (acc.signinVerify) {
            Spacer(Modifier.height(McmSpace.s4))
            Text("人机验证", fontSize = McmFont.f13, fontWeight = FontWeight.Medium, color = McmColors.text2)
            Spacer(Modifier.height(8.dp))
            when {
                captchaLoading -> Text("验证加载中…", fontSize = McmFont.f12, color = McmColors.text3)
                captchaError != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(captchaError.orEmpty(), fontSize = McmFont.f12, color = McmColors.badgeV, modifier = Modifier.weight(1f))
                    TextButton(onClick = { captchaReload++ }) { Text("重试", fontSize = McmFont.f12, color = McmColors.brand) }
                }
                captcha != null -> {
                    val c = captcha!!
                    if (c.type == "image") {
                        val bmp = remember(c) { decodeLoginCaptcha(c.img) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "图形验证码",
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(McmColors.bg2),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            OutlinedTextField(
                                value = captchaAnswer,
                                onValueChange = { captchaAnswer = it.take(8); error = null },
                                modifier = Modifier.weight(1f),
                                enabled = !loading,
                                singleLine = true,
                                placeholder = { Text("图中字符", fontSize = McmFont.f13, color = McmColors.text4) },
                                shape = RoundedCornerShape(McmRadius.md),
                                colors = profileInputColors(),
                            )
                        }
                    } else {
                        val bg = remember(c) { decodeLoginCaptcha(c.bg) }
                        val piece = remember(c) { decodeLoginCaptcha(c.piece) }
                        val maxOffset = (c.width - c.pieceSize).coerceAtLeast(1).toFloat()
                        Box(
                            modifier = Modifier
                                .width(c.width.dp)
                                .height(c.height.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(McmColors.bg2),
                        ) {
                            if (bg != null) {
                                Image(bitmap = bg, contentDescription = "滑块背景", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                            if (piece != null) {
                                Image(
                                    bitmap = piece,
                                    contentDescription = "拼图块",
                                    modifier = Modifier
                                        .offset(x = captchaOffset.dp, y = c.y.dp)
                                        .size(c.pieceSize.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = captchaOffset,
                            onValueChange = { captchaOffset = it; error = null },
                            valueRange = 0f..maxOffset,
                            colors = SliderDefaults.colors(thumbColor = McmColors.brand, activeTrackColor = McmColors.brand),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(c.hint.ifBlank { "拖动滑块，将拼图块对齐缺口" }, fontSize = McmFont.f11, color = McmColors.text4)
                    }
                    TextButton(onClick = { captchaReload++ }, enabled = !loading) {
                        Text("换一题", fontSize = McmFont.f12, color = McmColors.text3)
                    }
                }
            }
        }

        Spacer(Modifier.height(McmSpace.s4))
        McmPressable(
            onClick = { agreed = !agreed },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(McmRadius.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = agreed,
                    onCheckedChange = { agreed = it },
                    enabled = !loading,
                    colors = CheckboxDefaults.colors(
                        checkedColor = McmColors.brand,
                        uncheckedColor = McmColors.text4,
                        checkmarkColor = McmColors.bg,
                    ),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "已阅读并同意以下条款",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = McmColors.text3,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        McmPressable(
                            onClick = {
                                val u = cfg.org.agreementUrl.trim()
                                if (u.isBlank()) toast.show("站点未配置用户协议链接")
                                else runCatching { uri.openUri(u) }.onFailure { toast.show("无法打开用户协议") }
                            },
                            shape = RoundedCornerShape(McmRadius.xs),
                        ) {
                            Text(
                                text = "《用户协议》",
                                fontSize = 11.sp,
                                color = McmColors.brand,
                                modifier = Modifier.padding(horizontal = 1.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = "和",
                            fontSize = 11.sp,
                            color = McmColors.text3,
                        )
                        McmPressable(
                            onClick = {
                                val u = cfg.org.privacyUrl.trim()
                                if (u.isBlank()) toast.show("站点未配置隐私政策链接")
                                else runCatching { uri.openUri(u) }.onFailure { toast.show("无法打开隐私政策") }
                            },
                            shape = RoundedCornerShape(McmRadius.xs),
                        ) {
                            Text(
                                text = "《隐私政策》",
                                fontSize = 11.sp,
                                color = McmColors.brand,
                                modifier = Modifier.padding(horizontal = 1.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.size(McmSpace.s2))
            }
        }

        if (acc.nopassLoginOpen) {
            Spacer(Modifier.height(McmSpace.s3))
            McmPressable(
                onClick = { nav.push("免密登录") { PasswordlessLoginScreen() } },
                enabled = !loading,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                shape = RoundedCornerShape(McmRadius.xs),
            ) {
                Text(
                    text = "免密登录",
                    fontSize = McmFont.f13,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.brand,
                    modifier = Modifier.padding(vertical = McmSpace.s1, horizontal = McmSpace.s2),
                )
            }
        }

        val legacyOauth = cfg.account.oauth.isEmpty()
        val oauthProviders = if (!legacyOauth) {
            acc.oauth
        } else {
            buildList {
                if (cfg.oauthWechat) add("weixin")
                if (cfg.oauthQq) add("qq")
                if (cfg.oauthWeibo) add("weibo")
            }
        }
        if (oauthProviders.isNotEmpty()) {
            Spacer(Modifier.height(McmSpace.s6))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(Modifier.weight(1f).height(0.5.dp).background(McmColors.line))
                Text(
                    text = "其他登录方式",
                    fontSize = 11.sp,
                    color = McmColors.text4,
                    modifier = Modifier.padding(horizontal = McmSpace.s3),
                )
                Box(Modifier.weight(1f).height(0.5.dp).background(McmColors.line))
            }
            Spacer(Modifier.height(McmSpace.s4))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
            ) {
                oauthProviders.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Top,
                    ) {
                        row.forEach { type ->
                            val label = oauthLabel(type)
                            ThirdPartyButton(
                                glyph = oauthGlyph(type),
                                label = label,
                                tint = oauthTint(type),
                                enabled = !loading,
                                onClick = { openOAuth(type, label) },
                            )
                        }
                    }
                }
            }
        }

        if (acc.signupOpen) {
            Spacer(Modifier.height(McmSpace.s5))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("还没有账号？", fontSize = McmFont.f13, color = McmColors.text3)
                McmPressable(
                    onClick = { nav.push("注册") { RegisterScreen() } },
                    enabled = !loading,
                    shape = RoundedCornerShape(McmRadius.xs),
                ) {
                    Text(
                        text = if (acc.inviteRequired) "立即注册（需邀请码）" else "立即注册",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.brand,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = McmSpace.s1),
                    )
                }
            }
        }
        Spacer(Modifier.height(McmSpace.s2))
        TextButton(
            onClick = { nav.back() },
            enabled = !loading,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("暂不登录，先逛逛", fontSize = McmFont.f13, color = McmColors.text3)
        }
        Spacer(Modifier.height(McmSpace.s6))
      }
      // 模板 C：底部固定 48dp 唯一主按钮（协议勾选 / 第三方 / 忘记密码 / 免密 / 注册 均为次操作）
      Column(modifier = Modifier.fillMaxWidth().background(McmColors.bg)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
            contentAlignment = Alignment.Center,
        ) {
            McmLoadingButton(
                text = "登录",
                loading = loading,
                loadingText = "登录中…",
                onClick = { submit() },
                enabled = !loading && acc.passwordLoginOpen && !captchaLoading,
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

/** 第三方登录占位：浅灰圆形按钮 + 品牌辅助色字母。 */
private fun oauthLabel(type: String): String = when (type) {
    "qq" -> "QQ"
    "weixin", "weixingzh" -> "微信"
    "weibo" -> "微博"
    "github" -> "GitHub"
    "gitee" -> "码云"
    "douyin" -> "抖音"
    "baidu" -> "百度"
    "alipay" -> "支付宝"
    "dingtalk" -> "钉钉"
    "huawei" -> "华为"
    "xiaomi" -> "小米"
    "google" -> "Google"
    "microsoft" -> "Microsoft"
    "facebook" -> "Facebook"
    "twitter" -> "Twitter"
    "apple" -> "Apple"
    else -> type
}

private fun oauthGlyph(type: String): String = when (type) {
    "qq" -> "Q"
    "weixin", "weixingzh" -> "微"
    "weibo" -> "博"
    "github" -> "G"
    "gitee" -> "码"
    "douyin" -> "抖"
    "baidu" -> "百"
    "alipay" -> "支"
    "dingtalk" -> "钉"
    "huawei" -> "华"
    "xiaomi" -> "米"
    "google" -> "G"
    "microsoft" -> "M"
    "facebook" -> "f"
    "twitter" -> "X"
    "apple" -> ""
    else -> type.take(1).uppercase()
}

private fun oauthTint(type: String): Color = when (type) {
    "weixin", "weixingzh" -> McmColors.accentGreen
    "qq", "alipay", "dingtalk", "huawei", "xiaomi" -> McmColors.accentBlue
    "weibo", "douyin" -> McmColors.accentOrange
    "github" -> Color(0xFF24292F)
    else -> McmColors.text3
}

@Composable
private fun ThirdPartyButton(
    glyph: String,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(McmRadius.sm),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = McmSpace.s1),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(McmColors.bg2)
                    .border(1.dp, McmColors.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) tint else McmColors.text4,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(label, fontSize = 11.sp, color = McmColors.text4)
        }
    }
}


private fun decodeLoginCaptcha(data: String): ImageBitmap? {
    val b64 = if (data.contains(",")) data.substringAfter(",") else data
    if (b64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
