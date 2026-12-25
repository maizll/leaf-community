package com.maizll.leafcommunity.ui.message

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.message.msgErrorText
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.profile.ProfileSectionCard
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.launch

/**
 * 消息页登录引导跳转的登录页（本包内 overlay 页面）。
 * 仅复用 Session.login（action=mobile_community_app_login，参数 log/pwd/remember），
 * 登录成功后 Session.state 自动更新，直接返回消息页。
 *
 * 视觉与消息页统一：白底 + 品牌淡色圆形图标 + 浅灰圆角输入框 + 品牌红胶囊按钮。
 */
@Composable
fun MessageLoginScreen() {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val cfg by AppConfig.state.collectAsState()

    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // 模板 C：滚动区（紧凑品牌块 + 白卡分组表单）+ 底部固定 48dp 唯一主按钮，随键盘 imePadding 上移
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(McmSpace.gutter),
        ) {
            Text(
                text = cfg.theme.brandName.ifBlank { "登录" },
                fontSize = McmFont.f20,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = "登录后查看消息与私聊",
                fontSize = McmFont.caption,
                color = McmColors.text3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s4))
            ProfileSectionCard {
                Text(
                    text = "账号 / 邮箱",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = account,
                    onValueChange = {
                        account = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("账号 / 邮箱", fontSize = McmFont.f15, color = McmColors.text4) },
                    singleLine = true,
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    colors = loginFieldColors(),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text(
                    text = "密码",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("密码", fontSize = McmFont.f15, color = McmColors.text4) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                    colors = loginFieldColors(),
                )
                Spacer(Modifier.height(McmSpace.s2))
                McmPressable(
                    onClick = { rememberMe = !rememberMe },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(McmRadius.sm),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = rememberMe,
                            onCheckedChange = { rememberMe = it },
                            colors = CheckboxDefaults.colors(checkedColor = McmColors.brand),
                        )
                        Text(
                            text = "记住登录状态",
                            fontSize = McmFont.f13,
                            color = McmColors.text2,
                        )
                    }
                }
            }
            if (error != null) {
                Spacer(Modifier.height(McmSpace.s2))
                Text(
                    text = error ?: "",
                    fontSize = McmFont.caption,
                    color = McmColors.brandText,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(McmSpace.s4))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
            contentAlignment = Alignment.Center,
        ) {
            McmLoadingButton(
                text = "登录",
                loading = loading,
                loadingText = "登录中…",
                onClick = {
                    val log = account.trim()
                    val pwd = password
                    if (log.isNotEmpty() && pwd.isNotEmpty() && !loading) {
                        loading = true
                        error = null
                        scope.launch {
                            try {
                                Session.login(log = log, pwd = pwd, remember = rememberMe)
                                toast.show("登录成功")
                                nav.back()
                            } catch (e: Exception) {
                                error = msgErrorText(e)
                            } finally {
                                loading = false
                            }
                        }
                    }
                },
                enabled = account.isNotBlank() && password.isNotBlank() && !loading,
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
                shape = RoundedCornerShape(McmRadius.full),
                textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            )
        }
    }
}

@Composable
private fun loginFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = McmColors.brand,
    unfocusedBorderColor = McmColors.bg2,
    focusedContainerColor = McmColors.bg2,
    unfocusedContainerColor = McmColors.bg2,
    cursorColor = McmColors.brand,
    focusedTextColor = McmColors.text,
    unfocusedTextColor = McmColors.text,
    focusedPlaceholderColor = McmColors.text4,
    unfocusedPlaceholderColor = McmColors.text4,
)
