package com.maizll.leafcommunity.ui.profile

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 原生注册：用户名/密码/邮箱/手机验证码 + 邀请码 + 协议勾选 + 动态人机验证
 * （图形验证码或滑块拼图，题目由插件 signup_captcha 下发）。
 */
@Composable
fun RegisterScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by AppConfig.state.collectAsState()
    val acc = cfg.account

    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var signupCode by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var agreed by remember { mutableStateOf(!acc.agreement) }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    var captcha by remember { mutableStateOf<SignupCaptcha?>(null) }
    var captchaLoading by remember { mutableStateOf(false) }
    var captchaError by remember { mutableStateOf<String?>(null) }
    var captchaAnswer by remember { mutableStateOf("") }
    var sliderOffset by remember { mutableStateOf(0f) }
    var captchaReload by remember { mutableIntStateOf(0) }

    val needConfirm = !(acc.signupNoRepass && acc.signupCaptcha)
    val isPhoneTarget = acc.signupCaptchaType == "phone"
    val target = if (isPhoneTarget) phone.trim() else email.trim()

    LaunchedEffect(captchaReload, acc.signupVerify) {
        if (!acc.signupVerify) return@LaunchedEffect
        captchaLoading = true
        captchaError = null
        captchaAnswer = ""
        sliderOffset = 0f
        try {
            captcha = ProfileApi.signupCaptcha()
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
        if (submitting) return
        if (name.trim().isEmpty()) { error = "请输入用户名"; return }
        if (password.length < 6) { error = "密码至少 6 位"; return }
        if (needConfirm && password != confirm) { error = "两次输入的密码不一致"; return }
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) { error = "邮箱格式错误"; return }
        if (acc.signupCaptcha) {
            if (isPhoneTarget && !Regex("^1[3-9]\\d{9}$").matches(phone.trim())) { error = "手机号码格式有误"; return }
            if (signupCode.trim().isEmpty()) { error = "请输入验证码"; return }
        }
        if (acc.inviteRequired && inviteCode.trim().isEmpty()) { error = "请输入邀请码"; return }
        if (acc.agreement && !agreed) { error = "请先阅读并同意用户协议和隐私政策"; return }
        if (acc.signupVerify) {
            val c = captcha
            if (c == null || c.token.isBlank()) { error = "人机验证尚未加载，请刷新"; return }
            if (c.type == "image" && captchaAnswer.trim().isEmpty()) { error = "请输入图形验证码"; return }
        }
        submitting = true
        error = null
        scope.launch {
            try {
                val msg = ProfileApi.register(
                    name = name,
                    password = password,
                    confirmPassword = if (needConfirm) confirm else password,
                    email = email,
                    phone = phone,
                    signupCode = signupCode,
                    inviteCode = inviteCode,
                    agree = agreed,
                    captchaToken = captcha?.token.orEmpty(),
                    captchaAnswer = captchaAnswer,
                    captchaOffset = sliderOffset.roundToInt(),
                )
                toast.show(msg.ifBlank { "注册成功" })
                runCatching { Session.refreshMe() }
                nav.back()
                nav.back()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "注册失败" } ?: "注册失败"
                captchaReload++
            } finally {
                submitting = false
            }
        }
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
        Spacer(Modifier.height(McmSpace.s4))
        // 顶栏已显示「注册」；页面内只留说明（模板 C：不再重复大标题）
        Text("填写信息完成注册", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s3))
        ProfileSectionCard {

        Text("用户名", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("用户名", fontSize = McmFont.f15, color = McmColors.text4) },
            shape = RoundedCornerShape(McmRadius.md),
            colors = profileInputColors(),
        )
        Spacer(Modifier.height(McmSpace.s3))
        Text("密码", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("密码（至少 6 位）", fontSize = McmFont.f15, color = McmColors.text4) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(McmRadius.md),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (needConfirm) {
            Spacer(Modifier.height(McmSpace.s3))
            Text("确认密码", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = !submitting,
                singleLine = true,
                placeholder = { Text("确认密码", fontSize = McmFont.f15, color = McmColors.text4) },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text("邮箱", fontSize = McmFont.caption, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("邮箱", fontSize = McmFont.f15, color = McmColors.text4) },
            shape = RoundedCornerShape(McmRadius.md),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )

        if (acc.signupCaptcha) {
            if (isPhoneTarget) {
                Spacer(Modifier.height(McmSpace.s3))
                Text("手机号", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !submitting,
                    singleLine = true,
                    placeholder = { Text("手机号", fontSize = McmFont.f15, color = McmColors.text4) },
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = signupCode,
                    onValueChange = { signupCode = it.filter { c -> c.isDigit() }.take(6); error = null },
                    modifier = Modifier.weight(1f),
                    enabled = !submitting,
                    singleLine = true,
                    placeholder = { Text(if (isPhoneTarget) "短信验证码" else "邮箱验证码", fontSize = McmFont.f15, color = McmColors.text4) },
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        if (sending || submitting) return@TextButton
                        if (target.isEmpty()) { error = if (isPhoneTarget) "请输入手机号" else "请输入邮箱"; return@TextButton }
                        if (!isPhoneTarget && !Patterns.EMAIL_ADDRESS.matcher(target).matches()) { error = "邮箱格式错误"; return@TextButton }
                        if (isPhoneTarget && !Regex("^1[3-9]\\d{9}$").matches(target)) { error = "手机号码格式有误"; return@TextButton }
                        sending = true
                        error = null
                        scope.launch {
                            try {
                                val msg = ProfileApi.signupSend(target)
                                sent = true
                                hint = msg
                                toast.show(msg)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message?.ifBlank { "验证码发送失败" } ?: "验证码发送失败"
                            } finally {
                                sending = false
                            }
                        }
                    },
                    enabled = !sending && !submitting,
                ) { Text(if (sending) "发送中…" else if (sent) "重新发送" else "获取验证码", fontSize = McmFont.f13, color = McmColors.brand) }
            }
        }

        if (acc.inviteCode != "close") {
            Spacer(Modifier.height(McmSpace.s3))
            OutlinedTextField(
                value = inviteCode,
                onValueChange = { inviteCode = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = !submitting,
                singleLine = true,
                placeholder = { Text(if (acc.inviteRequired) "邀请码（必填）" else "邀请码（选填）", fontSize = McmFont.f15, color = McmColors.text4) },
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
            )
        }

        }
        if (acc.signupVerify) {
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
                        val bmp = remember(c) { decodeCaptchaBitmap(c.img) }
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
                                enabled = !submitting,
                                singleLine = true,
                                placeholder = { Text("图中字符", fontSize = McmFont.f13, color = McmColors.text4) },
                                shape = RoundedCornerShape(McmRadius.full),
                                colors = profileInputColors(),
                            )
                        }
                    } else {
                        val bg = remember(c) { decodeCaptchaBitmap(c.bg) }
                        val piece = remember(c) { decodeCaptchaBitmap(c.piece) }
                        val maxOffset = (c.width - c.pieceSize).coerceAtLeast(1).toFloat()
                        Box(
                            modifier = Modifier
                                .width(c.width.dp)
                                .height(c.height.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(McmColors.bg2),
                        ) {
                            if (bg != null) {
                                Image(
                                    bitmap = bg,
                                    contentDescription = "滑块背景",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            if (piece != null) {
                                Image(
                                    bitmap = piece,
                                    contentDescription = "拼图块",
                                    modifier = Modifier
                                        .offset(x = sliderOffset.dp, y = c.y.dp)
                                        .size(c.pieceSize.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = sliderOffset,
                            onValueChange = { sliderOffset = it; error = null },
                            valueRange = 0f..maxOffset,
                            colors = SliderDefaults.colors(
                                thumbColor = McmColors.brand,
                                activeTrackColor = McmColors.brand,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(c.hint.ifBlank { "拖动滑块，将拼图块对齐缺口" }, fontSize = McmFont.f11, color = McmColors.text4)
                    }
                    TextButton(onClick = { captchaReload++ }, enabled = !submitting) {
                        Text("换一题", fontSize = McmFont.f12, color = McmColors.text3)
                    }
                }
            }
        }

        if (acc.agreement) {
            Spacer(Modifier.height(McmSpace.s3))
            McmPressable(
                onClick = { agreed = !agreed },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(McmRadius.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = { agreed = it },
                        enabled = !submitting,
                        colors = CheckboxDefaults.colors(
                            checkedColor = McmColors.brand,
                            uncheckedColor = McmColors.text4,
                            checkmarkColor = McmColors.bg,
                        ),
                    )
                    Text("我已阅读并同意《用户协议》和《隐私政策》", fontSize = McmFont.f12, color = McmColors.text3)
                }
            }
        }

        if (hint.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(hint, fontSize = McmFont.caption, color = McmColors.text3)
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, fontSize = McmFont.caption, color = McmColors.brandText)
        }
        Spacer(Modifier.height(McmSpace.s2))
        TextButton(onClick = { if (!submitting) nav.back() }) {
            Text("返回登录", fontSize = McmFont.f13, color = McmColors.text3)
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
                text = "注册",
                loading = submitting,
                loadingText = "注册中…",
                onClick = ::submit,
                enabled = !submitting && !captchaLoading,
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

private fun decodeCaptchaBitmap(data: String): ImageBitmap? {
    val b64 = if (data.contains(",")) data.substringAfter(",") else data
    if (b64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
