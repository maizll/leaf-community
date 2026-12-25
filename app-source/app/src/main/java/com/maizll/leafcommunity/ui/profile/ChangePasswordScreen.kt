package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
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
            Spacer(Modifier.height(McmSpace.s3))
            Text(
                text = "未设置过密码的第三方登录账号可以不填原密码",
                fontSize = McmFont.caption,
                color = McmColors.text3,
            )
            Spacer(Modifier.height(McmSpace.s3))
            // 模板 C：白卡分组字段（圆角 12 + 1dp line2 描边 + 16 内边距），标签 12 text3 在上，输入 15sp
            ProfileSectionCard {
                Text("原密码", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = old,
                    onValueChange = { old = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !submitting,
                    singleLine = true,
                    placeholder = { Text("原密码", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("新密码", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = new,
                    onValueChange = { new = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !submitting,
                    singleLine = true,
                    placeholder = { Text("至少 6 位", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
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
                    enabled = !submitting,
                    singleLine = true,
                    placeholder = { Text("再输入一次新密码", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                error?.let {
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(it, fontSize = McmFont.caption, color = McmColors.brandText)
                }
            }
            Spacer(Modifier.height(McmSpace.s6))
        }

        // 底部固定 48dp 主按钮（随键盘 insets 上移；禁用态可见）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(McmColors.bg),
        ) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                contentAlignment = Alignment.Center,
            ) {
                McmLoadingButton(
                    text = "确认修改",
                    loading = submitting,
                    loadingText = "提交中…",
                    onClick = {
                        when {
                            submitting -> Unit
                            new.length < 6 -> error = "密码至少 6 位"
                            new != confirm -> error = "两次输入的密码不一致"
                            else -> {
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
                            }
                        }
                    },
                    enabled = !submitting,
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
