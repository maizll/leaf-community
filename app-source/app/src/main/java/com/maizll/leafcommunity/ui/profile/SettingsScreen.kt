package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.common.McmPressable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.ReaderPrefs
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmInlineLoading
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.topic.TopicScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.update.UpdateCheckResult
import com.maizll.leafcommunity.update.UpdateDownloadState
import com.maizll.leafcommunity.update.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 设置页 v2（overlay）。对应 H5 openSettings，全部功能入口保持不变，仅重排视觉：
 *  - 页面 bg2 底、左右 16dp；分组标题 12sp 灰字；分组卡片圆角 16dp，组间距 24dp；
 *  - 行高 56dp、左 24dp 图标盒（20dp 线性图标）+ 标题 14sp + 右侧值 12sp + 16dp 箭头；
 *  - 所有图标统一 ProfileIcons 同一套 1.8 描边线性图标、统一中性色，不再有任何彩色图标底；
 *  - 退出登录为中性卡片按钮（48dp），仅未登录时的「去登录」使用品牌主按钮。
 *
 * 分组：账号与安全 / 通知与隐私 / 阅读偏好 / 通用。
 * 已接入：隐私设置（set_privacy）、消息通知（get/set_notify_prefs）、
 * 账户与安全（get_bindings）、我的等级（get_level）、我的勋章（get_medals / wear_medal）。
 * 退出登录统一走 Session.logout()（接口成败都会本地清态），完成后回到「我的」一级页。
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
    var logoutDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val updateState by UpdateManager.downloadState.collectAsState()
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

    // ── 设置分组：功能与旧版逐项一致，只重排分组与视觉 ──────────────────
    val accountRows = buildList {
        add(
            ProfileRowSpec(
                title = "账号资料",
                icon = ProfileIcons.Edit,
                value = user?.name.orEmpty(),
                onClick = { nav.push("编辑资料") { EditProfileScreen() } },
            ),
        )
        add(
            ProfileRowSpec(
                title = "账户与安全",
                icon = ProfileIcons.Shield,
                onClick = { nav.push("账户与安全") { BindingsScreen() } },
            ),
        )
        if (user != null) {
            add(
                ProfileRowSpec(
                    title = "身份认证",
                    icon = ProfileIcons.IdCard,
                    onClick = { nav.push("身份认证") { AuthApplyScreen() } },
                ),
            )
            add(
                ProfileRowSpec(
                    title = "封禁申诉",
                    icon = ProfileIcons.Flag,
                    onClick = { nav.push("封禁申诉") { BanAppealScreen() } },
                ),
            )
        }
        add(
            ProfileRowSpec(
                title = "我的等级",
                icon = ProfileIcons.Crown,
                onClick = { nav.push("我的等级") { LevelScreen() } },
            ),
        )
        if (cfg.medalsEnabled) {
            add(
                ProfileRowSpec(
                    title = "我的勋章",
                    icon = ProfileIcons.Medal,
                    onClick = { nav.push("我的勋章") { MedalsScreen() } },
                ),
            )
        }
        if (cfg.mods.blacklist) {
            add(
                ProfileRowSpec(
                    title = "黑名单",
                    icon = ProfileIcons.Block,
                    onClick = { nav.push("黑名单") { BlacklistScreen() } },
                ),
            )
        }
        if (user != null) {
            add(
                ProfileRowSpec(
                    title = "注销账号",
                    icon = ProfileIcons.Trash,
                    danger = true,
                    onClick = {
                        deletePassword = ""
                        deleteConfirm = ""
                        deleteError = null
                        deleteDialog = true
                    },
                ),
            )
        }
    }

    val notifyRows = listOf(
        ProfileRowSpec(
            title = "消息通知",
            icon = ProfileIcons.Bell,
            onClick = { nav.push("消息通知") { NotifyScreen() } },
        ),
        ProfileRowSpec(
            title = "隐私设置",
            icon = ProfileIcons.Lock,
            onClick = { nav.push("隐私设置") { PrivacyScreen() } },
        ),
    )

    val readingRows = listOf(
        ProfileRowSpec(
            title = "阅读字号",
            icon = ProfileIcons.TextSize,
            value = ReaderPrefs.label(readerScale),
            onClick = {
                val order = listOf(0.9f, 1.0f, 1.1f, 1.2f)
                val idx = order.indexOfFirst { kotlin.math.abs(it - readerScale) < 0.03f }.coerceAtLeast(0)
                val next = order[(idx + 1) % order.size]
                ReaderPrefs.setScale(context, next)
                toast.show("阅读字号：${ReaderPrefs.label(next)}")
            },
        ),
        ProfileRowSpec(
            title = "深色模式",
            icon = ProfileIcons.Moon,
            switch = readerNight,
            onClick = {
                ReaderPrefs.setNight(context, !readerNight)
                toast.show(if (readerNight) "已关闭深色模式" else "深色模式已开启")
            },
        ),
        ProfileRowSpec(
            title = "阅读行距",
            icon = ProfileIcons.LineSpacing,
            value = ReaderPrefs.lineLabel(readerLineScale),
            onClick = {
                val order = listOf(1.0f, 1.12f, 1.25f, 1.35f)
                val idx = order.indexOfFirst { kotlin.math.abs(it - readerLineScale) < 0.03f }.coerceAtLeast(0)
                val next = order[(idx + 1) % order.size]
                ReaderPrefs.setLineScale(context, next)
                toast.show("阅读行距：${ReaderPrefs.lineLabel(next)}")
            },
        ),
    )

    val generalRows = listOf(
        ProfileRowSpec(
            title = "我的下载",
            icon = ProfileIcons.Download,
            enabled = user != null,
            onClick = {
                if (user == null) toast.show("请先登录")
                else nav.push("我的下载") { DownloadsScreen() }
            },
        ),
        ProfileRowSpec(
            title = "站点地址",
            icon = ProfileIcons.Globe,
            value = ApiClient.currentSiteRoot.removePrefix("https://").removePrefix("http://"),
            onClick = {
                siteInput = ApiClient.currentSiteRoot
                siteDialog = true
            },
        ),
        ProfileRowSpec(
            title = "专题",
            icon = ProfileIcons.Folder,
            onClick = { nav.push("专题") { TopicScreen() } },
        ),
        ProfileRowSpec(
            title = "关于",
            icon = ProfileIcons.Info,
            onClick = { nav.push("关于") { AboutScreen() } },
        ),
        ProfileRowSpec(
            title = "检查更新",
            icon = ProfileIcons.Refresh,
            value = when {
                checkingUpdate -> "检查中…"
                else -> when (val s = updateState) {
                    is UpdateDownloadState.Downloading -> if (s.percent >= 0) "下载中 ${s.percent}%" else "下载中…"
                    is UpdateDownloadState.Failed -> "下载失败：${s.reason}"
                    UpdateDownloadState.Installing -> "等待安装确认"
                    UpdateDownloadState.Done -> "更新完成"
                    else -> currentVersionName.takeIf { it.isNotBlank() }?.let { "当前 $it" }.orEmpty()
                }
            },
            enabled = !checkingUpdate,
            loading = checkingUpdate,
            onClick = { doCheckUpdate() },
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = McmProfile.gutter),
    ) {
        Spacer(Modifier.height(McmProfile.settingsTop))
        SettingsGroup(title = "账号与安全", rows = accountRows)
        Spacer(Modifier.height(McmSpace.s4))
        SettingsGroup(title = "通知与隐私", rows = notifyRows)
        Spacer(Modifier.height(McmSpace.s4))
        SettingsGroup(title = "阅读偏好", rows = readingRows)
        Spacer(Modifier.height(McmSpace.s4))
        SettingsGroup(title = "通用", rows = generalRows)
        Spacer(Modifier.height(McmSpace.s4))

        if (user != null) {
            McmLoadingButton(
                text = "退出登录",
                loading = loggingOut,
                loadingText = "退出中…",
                onClick = { logoutDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(McmProfile.logoutHeight),
                containerColor = McmColors.bg,
                contentColor = McmColors.brandText,
                shape = RoundedCornerShape(McmProfile.cardRadius),
                textStyle = TextStyle(fontSize = McmFont.body, fontWeight = FontWeight.Medium),
            )
        } else {
            ProfilePrimaryButton(
                text = "去登录",
                onClick = { nav.push("登录") { LoginScreen() } },
            )
        }
        Spacer(Modifier.height(McmProfile.bottomPadding))
    }

    if (siteDialog) {
        AlertDialog(
            onDismissRequest = { if (!siteSaving) siteDialog = false },
            containerColor = McmColors.bg,
            titleContentColor = McmColors.text,
            textContentColor = McmColors.text2,
            shape = RoundedCornerShape(McmProfile.cardRadius),
            title = {
                Text(
                    text = "站点地址",
                    fontSize = McmFont.title,
                    lineHeight = McmFont.titleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
            },
            text = {
                Column {
                    Text(
                        text = "填写你的 WordPress 站点地址，App 会从该站点的插件接口读取数据；切换站点会自动退出当前登录。",
                        fontSize = McmFont.body,
                        lineHeight = McmFont.bodyLine,
                        color = McmColors.text2,
                    )
                    Spacer(Modifier.height(McmProfile.groupTitleGap))
                    OutlinedTextField(
                        value = siteInput,
                        onValueChange = { siteInput = it },
                        singleLine = true,
                        enabled = !siteSaving,
                        textStyle = TextStyle(fontSize = McmFont.body, color = McmColors.text),
                        placeholder = { Text("https://your-site.com", fontSize = McmFont.body) },
                        colors = profileInputColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(McmProfile.groupTitleGap))
                    Text(
                        text = "默认：${ApiClient.defaultSiteRoot}",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { saveSite() }, enabled = !siteSaving) {
                    if (siteSaving) {
                        McmInlineLoading(
                            text = "保存中…",
                            color = McmColors.brandText,
                            textStyle = TextStyle(fontSize = McmFont.body),
                        )
                    } else {
                        Text(
                            text = "保存并切换",
                            fontSize = McmFont.body,
                            color = McmColors.brandText,
                        )
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { resetSite() }, enabled = !siteSaving) {
                        Text("恢复默认", fontSize = McmFont.body, color = McmColors.text3)
                    }
                    TextButton(onClick = { if (!siteSaving) siteDialog = false }) {
                        Text("取消", fontSize = McmFont.body, color = McmColors.text3)
                    }
                }
            },
        )
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { if (!loggingOut) logoutDialog = false },
            containerColor = McmColors.bg,
            titleContentColor = McmColors.text,
            textContentColor = McmColors.text2,
            shape = RoundedCornerShape(McmRadius.md),
            title = {
                Text(
                    text = "退出登录",
                    fontSize = McmFont.title,
                    lineHeight = McmFont.titleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
            },
            text = {
                Text(
                    text = "退出后需要重新登录才能查看消息、订单与个人资料。",
                    fontSize = McmFont.body,
                    lineHeight = McmFont.bodyLine,
                    color = McmColors.text2,
                )
            },
            confirmButton = {
                TextButton(onClick = { logoutDialog = false; doLogout() }, enabled = !loggingOut) {
                    Text(
                        text = "退出登录",
                        fontSize = McmFont.body,
                        color = McmColors.brandText,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!loggingOut) logoutDialog = false }) {
                    Text("取消", fontSize = McmFont.body, color = McmColors.text3)
                }
            },
        )
    }

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) deleteDialog = false },
            containerColor = McmColors.bg,
            titleContentColor = McmColors.text,
            textContentColor = McmColors.text2,
            shape = RoundedCornerShape(McmProfile.cardRadius),
            title = {
                Text(
                    text = "注销账号",
                    fontSize = McmFont.title,
                    lineHeight = McmFont.titleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
            },
            text = {
                Column {
                    Text(
                        text = "注销后将永久删除你的账号以及名下发布的内容（文章、论坛帖、商品、评论、订单等），且不可恢复。管理员账号请在 WordPress 后台处理。",
                        fontSize = McmFont.body,
                        lineHeight = McmFont.bodyLine,
                        color = McmColors.text2,
                    )
                    Spacer(Modifier.height(McmProfile.groupTitleGap))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it; deleteError = null },
                        singleLine = true,
                        enabled = !deleting,
                        textStyle = TextStyle(fontSize = McmFont.body, color = McmColors.text),
                        placeholder = { Text("登录密码", fontSize = McmFont.body) },
                        colors = profileInputColors(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(McmProfile.groupTitleGap))
                    OutlinedTextField(
                        value = deleteConfirm,
                        onValueChange = { deleteConfirm = it; deleteError = null },
                        singleLine = true,
                        enabled = !deleting,
                        textStyle = TextStyle(fontSize = McmFont.body, color = McmColors.text),
                        placeholder = { Text("输入「注销」确认", fontSize = McmFont.body) },
                        colors = profileInputColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    deleteError?.let { err ->
                        Spacer(Modifier.height(McmProfile.groupTitleGap))
                        Text(err, fontSize = McmFont.caption, color = McmColors.badgeV)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { doDeleteAccount() }, enabled = !deleting) {
                    if (deleting) {
                        McmInlineLoading(
                            text = "注销中…",
                            color = McmColors.badgeV,
                            textStyle = TextStyle(fontSize = McmFont.body),
                        )
                    } else {
                        Text(
                            text = "永久注销",
                            fontSize = McmFont.body,
                            color = McmColors.badgeV,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!deleting) deleteDialog = false }) {
                    Text("取消", fontSize = McmFont.body, color = McmColors.text3)
                }
            },
        )
    }
}
