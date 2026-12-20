package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 修改密码：原密码 + 新密码 + 确认密码；OAuth 新用户可不填原密码（由后端 oauth_new 判断）。 */
@Composable
fun ChangePasswordScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = McmSpace.s6),
    ) {
        Spacer(Modifier.height(McmSpace.s6))
        Text("修改密码", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = McmColors.text)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "未设置过密码的第三方登录账号可以不填原密码",
            fontSize = McmFont.f12,
            color = McmColors.text3,
        )
        Spacer(Modifier.height(McmSpace.s6))
        OutlinedTextField(
            value = old,
            onValueChange = { old = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("原密码", fontSize = McmFont.f15, color = McmColors.text4) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(McmRadius.full),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(McmSpace.s3))
        OutlinedTextField(
            value = new,
            onValueChange = { new = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("新密码（至少 6 位）", fontSize = McmFont.f15, color = McmColors.text4) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(McmRadius.full),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(McmSpace.s3))
        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            enabled = !submitting,
            singleLine = true,
            placeholder = { Text("确认新密码", fontSize = McmFont.f15, color = McmColors.text4) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(McmRadius.full),
            colors = profileInputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, fontSize = McmFont.f12, color = McmColors.badgeV)
        }
        Spacer(Modifier.height(McmSpace.s4))
        Button(
            onClick = {
                if (submitting) return@Button
                if (new.length < 6) { error = "密码至少 6 位"; return@Button }
                if (new != confirm) { error = "两次输入的密码不一致"; return@Button }
                submitting = true
                error = null
                scope.launch {
                    try {
                        val msg = ProfileApi.changePassword(old, new, confirm)
                        toast.show(msg)
                        nav.back()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message?.ifBlank { "修改失败" } ?: "修改失败"
                    } finally {
                        submitting = false
                    }
                }
            },
            enabled = !submitting,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brand,
                contentColor = Color.White,
                disabledContainerColor = McmColors.bg3,
                disabledContentColor = McmColors.text4,
            ),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text(if (submitting) "提交中…" else "确认修改", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold) }
    }
}
