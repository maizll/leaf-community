package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 找回密码（邮箱/手机验证码 → 重置密码并自动登录）。 */
@Composable
fun PasswordResetScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by AppConfig.state.collectAsState()
    val isPhone = cfg.account.resetCaptchaType == "phone"
    val label = if (isPhone) "手机号" else "邮箱"

    var target by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = sending || submitting

    fun submit() {
        if (busy) return
        val t = target.trim()
        if (t.isEmpty() || code.trim().isEmpty()) { error = "请输入$label 和验证码"; return }
        if (newPassword.length < 6) { error = "密码至少 6 位"; return }
        if (newPassword != confirm) { error = "两次输入的密码不一致"; return }
        submitting = true
        error = null
        scope.launch {
            try {
                val msg = ProfileApi.resetPassword(t, code, newPassword, confirm)
                toast.show(msg)
                Session.refreshMe()
                nav.back()
                nav.back()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "重置失败" } ?: "重置失败"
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
            // 顶栏已显示「找回密码」；页面内只留说明（模板 C）
            Text(
                text = "通过${label}验证码重置密码",
                fontSize = McmFont.caption,
                color = McmColors.text3,
            )
            Spacer(Modifier.height(McmSpace.s3))
            ProfileSectionCard {
                Text(label, fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    placeholder = { Text(label, fontSize = McmFont.f15, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = if (isPhone) KeyboardType.Phone else KeyboardType.Email),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("验证码", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.filter { c -> c.isDigit() }.take(6); error = null },
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        singleLine = true,
                        placeholder = { Text("验证码", fontSize = McmFont.f15, color = McmColors.text4) },
                        textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                        shape = RoundedCornerShape(McmRadius.md),
                        colors = profileInputColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            if (busy) return@TextButton
                            val t = target.trim()
                            if (t.isEmpty()) { error = "请输入$label"; return@TextButton }
                            error = null
                            sending = true
                            scope.launch {
                                try {
                                    val msg = ProfileApi.resetSend(t)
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
                        enabled = !busy,
                    ) { Text(if (sending) "发送中…" else if (sent) "重新发送" else "获取验证码", fontSize = McmFont.caption, color = McmColors.brandText) }
                }
                Spacer(Modifier.height(McmSpace.s3))
                Text("新密码", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    placeholder = { Text("新密码（至少 6 位）", fontSize = McmFont.f15, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("确认新密码", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    placeholder = { Text("确认新密码", fontSize = McmFont.f15, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
            if (hint.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s2))
                Text(hint, fontSize = McmFont.caption, color = McmColors.text3)
            }
            error?.let {
                Spacer(Modifier.height(McmSpace.s2))
                Text(it, fontSize = McmFont.caption, color = McmColors.brandText)
            }
            Spacer(Modifier.height(McmSpace.s6))
        }

        // 底部固定 48dp 唯一主按钮
        Column(modifier = Modifier.fillMaxWidth().background(McmColors.bg)) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                contentAlignment = Alignment.Center,
            ) {
                McmLoadingButton(
                    text = "重置密码",
                    loading = submitting,
                    loadingText = "提交中…",
                    onClick = ::submit,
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
