package com.maizll.leafcommunity.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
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
 * 编辑资料（overlay）：
 *  - 头像：上传图片（mobile_community_upload_image）→ mobile_community_set_avatar → 刷新 Session
 *  - 昵称 / 签名：mobile_community_update_profile（name / desc）→ 刷新 Session → 返回上一页
 * 签名在插件端写入 WP user description（子比主题 get_user_desc() 读同一处）。
 */
@Composable
fun EditProfileScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by Session.state.collectAsState()
    val user = session.user

    if (user == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(McmColors.bg2)
                .padding(McmSpace.gutter),
        ) {
            ProfileLoginHint(
                text = "登录后编辑资料",
                onLogin = { nav.push("登录") { LoginScreen() } },
            )
        }
        return
    }

    // 旧会话可能没有 desc 字段：补一次资料刷新，拿到签名预填值
    LaunchedEffect(user.id, user.raw.has("desc")) {
        if (!user.raw.has("desc")) Session.refreshMe()
    }

    var initialized by remember(user.id) { mutableStateOf(false) }
    var name by remember(user.id) { mutableStateOf("") }
    var desc by remember(user.id) { mutableStateOf("") }
    var avatarUrl by remember(user.id) { mutableStateOf(user.avatar) }

    LaunchedEffect(user.id, user.raw.optString("desc", "")) {
        if (!initialized) {
            name = user.name
            desc = user.raw.optString("desc", "")
            initialized = true
        }
    }
    LaunchedEffect(user.avatar) {
        if (user.avatar.isNotBlank()) avatarUrl = user.avatar
    }

    var uploading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val busy = uploading || saving

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy) {
            uploading = true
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
                        fileName = "avatar_${System.currentTimeMillis()}.$ext",
                        mime = mime,
                    )
                    if (up.url.isBlank()) throw IllegalStateException("上传响应缺少图片地址")
                    val saved = ProfileApi.setAvatar(up.url)
                    avatarUrl = saved.ifBlank { up.url }
                    Session.refreshMe()
                    toast.show("头像已更新")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "头像上传失败" } ?: "头像上传失败")
                } finally {
                    uploading = false
                }
            }
        }
    }

    fun save() {
        if (busy) return
        val trimmedName = name.trim()
        val trimmedDesc = desc.trim()
        val nameLen = trimmedName.codePointCount(0, trimmedName.length)
        if (nameLen < 2 || nameLen > 30) {
            toast.show("昵称需为 2-30 个字符")
            return
        }
        if (trimmedDesc.length > 100) {
            toast.show("签名最多 100 字")
            return
        }
        saving = true
        scope.launch {
            try {
                ProfileApi.updateProfile(trimmedName, trimmedDesc)
                try {
                    Session.refreshMe()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 会话刷新失败不影响保存结果，下次进入页面会再刷新
                }
                toast.show("已保存")
                nav.back()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
            } finally {
                saving = false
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
        Spacer(Modifier.height(McmSpace.s3))
        ProfileSectionCard {
            // 头像行整行可点：点击头像或「点击更换头像」都打开相册选择
            McmPressable(
                onClick = { picker.launch("image/*") },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(McmRadius.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McmImage(
                        model = avatarUrl,
                        contentDescription = "当前头像",
                        modifier = Modifier.size(72.dp),
                        contentScale = ContentScale.Crop,
                        shape = CircleShape,
                        background = McmColors.brandSoft,
                    )
                    Spacer(Modifier.size(McmSpace.s3))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uploading) "头像上传中…" else "点击更换头像",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = "从相册选择图片，上传后立即生效",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                        )
                    }
                }
            }

            Spacer(Modifier.height(McmSpace.s4))
            Text("昵称", fontSize = McmFont.f12, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = true,
                placeholder = {
                    Text("2-30 个字符", fontSize = McmFont.noteTitle, color = McmColors.text4)
                },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
            )
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = "${name.trim().length}/30",
                fontSize = McmFont.f11,
                color = McmColors.text4,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(McmSpace.s3))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("签名", fontSize = McmFont.f12, color = McmColors.text3, modifier = Modifier.weight(1f))
                Text("${desc.length}/100", fontSize = McmFont.f11, color = McmColors.text4)
            }
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = desc,
                onValueChange = { if (it.length <= 100) desc = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                enabled = !busy,
                singleLine = false,
                placeholder = {
                    Text("请简短地介绍自己", fontSize = McmFont.noteTitle, color = McmColors.text4)
                },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
            )
        }

        Spacer(Modifier.height(McmSpace.s6))
      }
      // 模板 C：底部固定 48dp 主按钮（提交中转圈、随键盘上移）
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
                loadingText = if (uploading) "头像上传中…" else "保存中…",
                onClick = { save() },
                enabled = !busy,
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
                shape = RoundedCornerShape(McmRadius.full),
                textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            )
        }
      }
    }
}
