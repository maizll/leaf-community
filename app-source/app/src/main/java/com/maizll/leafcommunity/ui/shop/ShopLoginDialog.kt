package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.launch

/**
 * 商城包内的轻量登录弹窗：未登录点购买/购物车时弹出。
 * 复用 Session.login（mobile_community_app_login，成功后服务端 Set-Cookie、nonce 由 Session 作废）。
 */
@Composable
fun ShopLoginDialog(
    onDismiss: () -> Unit,
    onLoggedIn: () -> Unit,
) {
    var log by remember { mutableStateOf("") }
    var pwd by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    McmBottomSheet(onDismissRequest = { if (!submitting) onDismiss() }) { hide ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text(
                text = "登录后继续",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = "商城下单、购物车需要登录账号",
                fontSize = McmFont.f13,
                color = McmColors.text3,
            )
            Spacer(Modifier.height(McmSpace.s4))
            Text("账号", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = log,
                onValueChange = {
                    log = it
                    error = null
                },
                placeholder = { Text("用户名或邮箱", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                singleLine = true,
                shape = RoundedCornerShape(McmRadius.md),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("密码", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = pwd,
                onValueChange = {
                    pwd = it
                    error = null
                },
                placeholder = { Text("密码", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(McmRadius.md),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let {
                Spacer(Modifier.height(McmSpace.s2))
                ShopErrorText(it)
            }
            Spacer(Modifier.height(McmSpace.s4))
            McmLoadingButton(
                text = "登录",
                loading = submitting,
                loadingText = "登录中…",
                onClick = {
                    if (submitting) return@McmLoadingButton
                    if (log.isBlank()) {
                        error = "请输入账号"
                        return@McmLoadingButton
                    }
                    if (pwd.isBlank()) {
                        error = "请输入密码"
                        return@McmLoadingButton
                    }
                    submitting = true
                    error = null
                    scope.launch {
                        try {
                            Session.login(log = log.trim(), pwd = pwd)
                            onLoggedIn()
                        } catch (e: Exception) {
                            error = shopErrorMessage(e)
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
                shape = RoundedCornerShape(McmRadius.full),
                textStyle = TextStyle(fontSize = McmFont.f15),
            )
            Spacer(Modifier.height(McmSpace.s1))
            TextButton(
                onClick = { if (!submitting) onDismiss() },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("取消", fontSize = McmFont.f13, color = McmColors.text3)
            }
        }
    }
}
