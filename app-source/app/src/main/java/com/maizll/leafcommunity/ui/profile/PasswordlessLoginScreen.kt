package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 免密登录（邮箱/手机验证码）：类型由主题 user_signin_nopas_type 决定。 */
@Composable
fun PasswordlessLoginScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by AppConfig.state.collectAsState()
    val acc = cfg.account
    val isEmail = acc.signinNopassType != "phone"
    val label = if (isEmail) "邮箱" else "手机号"

    var target by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val busy = sending || submitting

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = McmSpace.s6),
    ) {
        Spacer(Modifier.height(McmSpace.s7))
        Text("免密登录", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = McmColors.text)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "使用${label}验证码直接登录，无需输入密码",
            fontSize = McmFont.f13,
            color = McmColors.text3,
        )
        Spacer(Modifier.height(McmSpace.s6))
        OutlinedTextField(
            value = target,
            onValueChange = { target = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            singleLine = true,
            placeholder = { Text(if (isEmail) "邮箱" else "手机号", fontSize = McmFont.f15, color = McmColors.text4) },
            shape = RoundedCornerShape(McmRadius.full),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isEmail) KeyboardType.Email else KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
        )
        Spacer(Modifier.height(McmSpace.s3))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.filter { c -> c.isDigit() }.take(6); error = null },
                modifier = Modifier.weight(1f),
                enabled = !busy,
                singleLine = true,
                placeholder = { Text("验证码", fontSize = McmFont.f15, color = McmColors.text4) },
                shape = RoundedCornerShape(McmRadius.full),
                colors = profileInputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = {
                    if (busy) return@TextButton
                    val t = target.trim()
                    if (t.isEmpty()) { error = "请输入$label"; return@TextButton }
                    if (isEmail && !android.util.Patterns.EMAIL_ADDRESS.matcher(t).matches()) { error = "邮箱格式错误"; return@TextButton }
                    if (!isEmail && !Regex("^1[3-9]\\d{9}$").matches(t)) { error = "手机号码格式有误"; return@TextButton }
                    error = null
                    sending = true
                    scope.launch {
                        try {
                            val msg = ProfileApi.signinSend(t)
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
            ) { Text(if (sending) "发送中…" else if (sent) "重新发送" else "获取验证码", fontSize = McmFont.f13, color = McmColors.brand) }
        }
        if (hint.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(hint, fontSize = McmFont.f12, color = McmColors.text3)
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
        }
        Spacer(Modifier.height(McmSpace.s4))
        Button(
            onClick = {
                if (busy) return@Button
                val t = target.trim()
                if (t.isEmpty() || code.trim().isEmpty()) { error = "请输入$label 和验证码"; return@Button }
                submitting = true
                error = null
                scope.launch {
                    try {
                        val msg = ProfileApi.signinNopass(t, code)
                        toast.show(msg)
                        Session.refreshMe()
                        nav.back()
                        nav.back()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message?.ifBlank { "登录失败" } ?: "登录失败"
                    } finally {
                        submitting = false
                    }
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brand,
                contentColor = Color.White,
                disabledContainerColor = McmColors.bg3,
                disabledContentColor = McmColors.text4,
            ),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text(if (submitting) "登录中…" else "登录", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(McmSpace.s2))
        TextButton(onClick = { if (!busy) nav.back() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("返回密码登录", fontSize = McmFont.f13, color = McmColors.text3)
        }
    }
}
