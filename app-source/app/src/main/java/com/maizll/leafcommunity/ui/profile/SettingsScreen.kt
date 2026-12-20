package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ReaderPrefs
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.topic.TopicScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.update.UpdateCheckResult
import com.maizll.leafcommunity.update.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 设置页「检查更新」行用的下载箭头图标（与 ProfileIcons 同一套 24dp 线性描边）。 */
private val UpdateIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "settings_update",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 3.5f)
            lineTo(12f, 14.5f)
            moveTo(7.5f, 10f)
            lineTo(12f, 14.5f)
            lineTo(16.5f, 10f)
            moveTo(4.5f, 16.5f)
            lineTo(4.5f, 19f)
            curveTo(4.5f, 20f, 5.2f, 20.5f, 6.2f, 20.5f)
            lineTo(17.8f, 20.5f)
            curveTo(18.8f, 20.5f, 19.5f, 20f, 19.5f, 19f)
            lineTo(19.5f, 16.5f)
        }
    }.build()
}

/**
 * 设置页（overlay）。对应 H5 openSettings：
 * 账号信息 + 设置入口 + 退出登录。
 * 视觉走小红书设置页：白底 12dp 圆角分组卡片 + 52dp 列表行（左图标 + 标题 + 右侧值/箭头）+ 小号灰分组标题。
 * 已接入：隐私设置（set_privacy）、消息通知（get/set_notify_prefs）、
 * 账户与安全（get_bindings）、我的等级（get_level）、我的勋章（get_medals / wear_medal）。
 * 退出登录统一走 Session.logout()（接口成败都会本地清态），完成后回到「我的」一级页。
 * 账号资料卡片可点击进入编辑资料。
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val session by Session.state.collectAsState()
    val user = session.user
    val cfg by AppConfig.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ReaderPrefs.init(context)
    val readerScale by ReaderPrefs.scale.collectAsState()
    val readerLineScale by ReaderPrefs.lineScale.collectAsState()
    val readerNight by ReaderPrefs.night.collectAsState()
    var loggingOut by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var siteDialog by remember { mutableStateOf(false) }
    var siteInput by remember { mutableStateOf("") }
    var siteSaving by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteConfirm by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val currentVersionName = remember(context) { UpdateManager.currentVersionName(context) }

    fun doCheckUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            try {
                UpdateManager.init(context)
                when (UpdateManager.check(auto = false)) {
                    is UpdateCheckResult.Available -> Unit // 根层 UpdatePromptHost 统一弹更新弹窗
                    UpdateCheckResult.UpToDate -> toast.show("已是最新版本")
                    UpdateCheckResult.AlreadyPrompted -> Unit
                    UpdateCheckResult.Failed -> toast.show("检查更新失败，请稍后重试")
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                checkingUpdate = false
            }
        }
    }

    fun saveSite() {
        if (siteSaving) return
        val ep = ApiClient.normalizeEndpoint(siteInput)
        if (ep.isEmpty() || !ep.startsWith("http")) {
            toast.show("请输入正确的站点地址，例如 https://your-site.com")
            return
        }
        siteSaving = true
        scope.launch {
            try {
                ApiClient.setSiteEndpoint(siteInput)
                Session.onSiteChanged()
                AppConfig.clearCache()
                AppConfig.load(force = true)
                Session.refreshMe()
                toast.show("站点已切换：${ApiClient.currentSiteRoot}")
                siteDialog = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.takeIf { it.isNotBlank() } ?: "保存失败")
            } finally {
                siteSaving = false
            }
        }
    }

    fun resetSite() {
        if (siteSaving) return
        siteSaving = true
        scope.launch {
            try {
                ApiClient.resetSiteEndpoint()
                Session.onSiteChanged()
                AppConfig.clearCache()
                AppConfig.load(force = true)
                Session.refreshMe()
                siteInput = ApiClient.currentSiteRoot
                toast.show("已恢复默认站点：${ApiClient.defaultSiteRoot}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.takeIf { it.isNotBlank() } ?: "操作失败")
            } finally {
                siteSaving = false
            }
        }
    }

    fun doDeleteAccount() {
        if (deleting) return
        deleteError = null
        val pwd = deletePassword
        val confirm = deleteConfirm.trim()
        if (pwd.isBlank()) {
            deleteError = "请输入登录密码"
            return
        }
        if (confirm != "注销" && !confirm.equals("DELETE", ignoreCase = true)) {
            deleteError = "请输入「注销」确认"
            return
        }
        deleting = true
        scope.launch {
            try {
                ProfileApi.deleteAccount(pwd, confirm)
                deleteDialog = false
                Session.onSiteChanged()
                toast.show("账号已注销")
                nav.popToTab()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteError = e.message?.takeIf { it.isNotBlank() } ?: "注销失败，请稍后重试"
            } finally {
                deleting = false
            }
        }
    }

    fun doLogout() {
        if (loggingOut) return
        loggingOut = true
        toast.show("退出中…")
        scope.launch {
            try {
                Session.logout()
                toast.show("已退出登录")
                nav.popToTab()
            } catch (e: CancellationException) {
                throw e
            } finally {
                loggingOut = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
    ) {
        if (user != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(McmColors.brandSoft, McmColors.bg),
                        ),
                    )
                    .clickable { nav.push("编辑资料") { EditProfileScreen() } }
                    .padding(McmSpace.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    McmAvatar(
                        url = user.avatar,
                        name = user.name.ifBlank { "用户" },
                        size = 56.dp,
                    )
                    Spacer(Modifier.width(McmSpace.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = user.name.ifBlank { user.login.ifBlank { "用户" } },
                            fontSize = McmFont.f16,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "麦麦号 ${user.login.ifBlank { "-" }}",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = McmIcons.Back,
                        contentDescription = null,
                        tint = McmColors.text4,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(180f),
                    )
                }
                Spacer(Modifier.height(McmSpace.s2))
                Text(
                    text = "管理账号、安全、通知与站点设置",
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                )
            }
            Spacer(Modifier.height(McmSpace.s4))
        }

        ProfileSectionTitle("账号与安全")
        Spacer(Modifier.height(McmSpace.s2))
        ProfileListCard {
            ProfileRow(
                title = "账号资料",
                value = user?.name.orEmpty(),
                icon = ProfileIcons.Edit,
                accent = McmColors.brand,
                onClick = { nav.push("编辑资料") { EditProfileScreen() } },
            )
            ProfileDivider()
            ProfileRow(
                title = "账户与安全",
                value = "手机 / 邮箱 / 第三方",
                icon = ProfileIcons.Shield,
                accent = McmColors.brand,
                onClick = { nav.push("账户与安全") { BindingsScreen() } },
            )
            if (user != null) {
                ProfileDivider()
                ProfileRow(
                    title = "身份认证",
                    value = "申请 / 查看认证状态",
                    icon = ProfileIcons.Shield,
                accent = Color(0xFF4C7DFF),
                    onClick = { nav.push("身份认证") { AuthApplyScreen() } },
                )
                ProfileDivider()
                ProfileRow(
                    title = "封禁申诉",
                    value = "账号被封可提交申诉",
                    icon = ProfileIcons.Info,
                    onClick = { nav.push("封禁申诉") { BanAppealScreen() } },
                )
            }
            ProfileDivider()
            ProfileRow(
                title = "我的等级",
                value = "经验与进度",
                icon = ProfileIcons.Crown,
                accent = Color(0xFFD88A16),
                onClick = { nav.push("我的等级") { LevelScreen() } },
            )
            if (cfg.medalsEnabled) {
                ProfileDivider()
                ProfileRow(
                    title = "我的勋章",
                    value = "佩戴成就勋章",
                    icon = ProfileIcons.Medal,
                    onClick = { nav.push("我的勋章") { MedalsScreen() } },
                )
            }
            if (cfg.mods.blacklist) {
                ProfileDivider()
                ProfileRow(
                    title = "黑名单",
                    value = "管理已拉黑的用户",
                    icon = ProfileIcons.Shield,
                accent = Color(0xFF8B5CF6),
                    onClick = { nav.push("黑名单") { BlacklistScreen() } },
                )
            }
            if (user != null) {
                ProfileDivider()
                ProfileRow(
                    title = "注销账号",
                    value = "永久删除账号及名下内容",
                    icon = ProfileIcons.Trash,
                    onClick = {
                        deletePassword = ""
                        deleteConfirm = ""
                        deleteError = null
                        deleteDialog = true
                    },
                )
            }
        }

        Spacer(Modifier.height(McmSpace.s5))
        ProfileSectionTitle("通知与隐私")
        Spacer(Modifier.height(McmSpace.s2))
        ProfileListCard {
            ProfileRow(
                title = "消息通知",
                value = "评论 / 点赞 / 系统",
                icon = ProfileIcons.Bell,
                accent = Color(0xFF2BA471),
                onClick = { nav.push("消息通知") { NotifyScreen() } },
            )
            ProfileDivider()
            ProfileRow(
                title = "隐私设置",
                value = "作品 / 关注 / 可见性",
                icon = ProfileIcons.Lock,
                accent = Color(0xFF8B5CF6),
                onClick = { nav.push("隐私设置") { PrivacyScreen() } },
            )
        }

        Spacer(Modifier.height(McmSpace.s5))
        ProfileSectionTitle("通用")
        Spacer(Modifier.height(McmSpace.s2))
        ProfileListCard {
            ProfileRow(
                title = "我的下载",
                value = "最近下载的资源",
                icon = ProfileIcons.Receipt,
                accent = Color(0xFF12B8A6),
                enabled = user != null,
                onClick = {
                    if (user == null) toast.show("请先登录")
                    else nav.push("我的下载") { DownloadsScreen() }
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "站点地址",
                value = ApiClient.currentSiteRoot.removePrefix("https://").removePrefix("http://"),
                icon = ProfileIcons.Info,
                accent = Color(0xFFD88A16),
                onClick = {
                    siteInput = ApiClient.currentSiteRoot
                    siteDialog = true
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "阅读字号",
                value = ReaderPrefs.label(readerScale),
                icon = ProfileIcons.Edit,
                accent = Color(0xFF4C7DFF),
                onClick = {
                    val order = listOf(0.9f, 1.0f, 1.1f, 1.2f)
                    val idx = order.indexOfFirst { kotlin.math.abs(it - readerScale) < 0.03f }.coerceAtLeast(0)
                    val next = order[(idx + 1) % order.size]
                    ReaderPrefs.setScale(context, next)
                    toast.show("阅读字号：${ReaderPrefs.label(next)}")
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "深色模式",
                value = if (readerNight) "已开启" else "关闭",
                icon = ProfileIcons.Lock,
                accent = Color(0xFF5C6B7A),
                onClick = {
                    ReaderPrefs.setNight(context, !readerNight)
                    toast.show(if (readerNight) "已关闭深色模式" else "深色模式已开启")
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "阅读行距",
                value = ReaderPrefs.lineLabel(readerLineScale),
                icon = ProfileIcons.Edit,
                accent = Color(0xFF4C7DFF),
                onClick = {
                    val order = listOf(1.0f, 1.12f, 1.25f, 1.35f)
                    val idx = order.indexOfFirst { kotlin.math.abs(it - readerLineScale) < 0.03f }.coerceAtLeast(0)
                    val next = order[(idx + 1) % order.size]
                    ReaderPrefs.setLineScale(context, next)
                    toast.show("阅读行距：${ReaderPrefs.lineLabel(next)}")
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "专题",
                value = "浏览站点专题",
                icon = ProfileIcons.Info,
                accent = Color(0xFF8B5CF6),
                onClick = { nav.push("专题") { TopicScreen() } },
            )
            ProfileDivider()
            ProfileRow(
                title = "清理缓存",
                value = "图片缓存",
                icon = ProfileIcons.Trash,
                accent = Color(0xFF5C6B7A),
                onClick = { toast.show("图片缓存由 Coil 自动管理") },
            )
            ProfileDivider()
            ProfileRow(
                title = "界面主题",
                value = "跟随系统",
                icon = ProfileIcons.Palette,
                accent = McmColors.brand,
                onClick = { toast.show("主题跟随系统，无需设置") },
            )
            ProfileDivider()
            ProfileRow(
                title = "关于",
                value = "应用与站点信息",
                icon = ProfileIcons.Info,
                accent = Color(0xFF5C6B7A),
                onClick = { nav.push("关于") { AboutScreen() } },
            )
            ProfileDivider()
            ProfileRow(
                title = "检查更新",
                value = if (checkingUpdate) {
                    "检查中…"
                } else {
                    currentVersionName.takeIf { it.isNotBlank() }?.let { "当前 $it" }.orEmpty()
                },
                icon = UpdateIcon,
                enabled = !checkingUpdate,
                onClick = { doCheckUpdate() },
            )
        }

        Spacer(Modifier.height(McmSpace.s6))
        if (user != null) {
            Button(
                onClick = { doLogout() },
                enabled = !loggingOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.bg,
                    contentColor = McmColors.brand,
                    disabledContainerColor = McmColors.bg,
                    disabledContentColor = McmColors.text4,
                ),
                shape = RoundedCornerShape(McmRadius.full),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(
                    text = if (loggingOut) "退出中…" else "退出登录",
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            ProfilePrimaryButton(
                text = "去登录",
                onClick = { nav.push("登录") { LoginScreen() } },
            )
        }
        Spacer(Modifier.height(McmSpace.s6))
    }

    if (siteDialog) {
        AlertDialog(
            onDismissRequest = { if (!siteSaving) siteDialog = false },
            title = { Text("站点地址", fontSize = McmFont.f16, fontWeight = FontWeight.SemiBold, color = McmColors.text) },
            text = {
                Column {
                    Text(
                        text = "填写你的 WordPress 站点地址，App 会从该站点的插件接口读取数据；切换站点会自动退出当前登录。",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    OutlinedTextField(
                        value = siteInput,
                        onValueChange = { siteInput = it },
                        singleLine = true,
                        enabled = !siteSaving,
                        placeholder = { Text("https://your-site.com", fontSize = McmFont.f13) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = "默认：${ApiClient.defaultSiteRoot}",
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { saveSite() }, enabled = !siteSaving) {
                    Text(if (siteSaving) "保存中…" else "保存并切换", color = McmColors.brand)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { resetSite() }, enabled = !siteSaving) {
                        Text("恢复默认", color = McmColors.text3)
                    }
                    TextButton(onClick = { if (!siteSaving) siteDialog = false }) {
                        Text("取消", color = McmColors.text3)
                    }
                }
            },
        )
    }

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) deleteDialog = false },
            title = { Text("注销账号", fontSize = McmFont.f16, fontWeight = FontWeight.SemiBold, color = McmColors.text) },
            text = {
                Column {
                    Text(
                        text = "注销后将永久删除你的账号以及名下发布的内容（文章、论坛帖、商品、评论、订单等），且不可恢复。管理员账号请在 WordPress 后台处理。",
                        fontSize = McmFont.f12,
                        lineHeight = McmFont.f12 * 1.6f,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it; deleteError = null },
                        singleLine = true,
                        enabled = !deleting,
                        placeholder = { Text("登录密码", fontSize = McmFont.f13) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedTextField(
                        value = deleteConfirm,
                        onValueChange = { deleteConfirm = it; deleteError = null },
                        singleLine = true,
                        enabled = !deleting,
                        placeholder = { Text("输入「注销」确认", fontSize = McmFont.f13) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    deleteError?.let { err ->
                        Spacer(Modifier.height(McmSpace.s2))
                        Text(err, fontSize = McmFont.f12, color = McmColors.badgeV)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { doDeleteAccount() }, enabled = !deleting) {
                    Text(if (deleting) "注销中…" else "永久注销", color = McmColors.badgeV)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!deleting) deleteDialog = false }) {
                    Text("取消", color = McmColors.text3)
                }
            },
        )
    }
}
