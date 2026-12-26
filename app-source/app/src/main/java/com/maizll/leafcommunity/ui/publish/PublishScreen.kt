package com.maizll.leafcommunity.ui.publish

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.publish.PublishMeta
import com.maizll.leafcommunity.data.api.publish.PublishType
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LoadingState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.profile.LoginScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 发布页（由底栏「+」push 进来的 overlay 页面）。
 *
 * 视觉对齐小红书笔记编辑器：
 *  - 返回与页面标题由 McmApp 的 overlay 顶栏提供，页面内不再画第二条返回栏
 *  - 顶部紧凑操作条：类型横滑胶囊 chip + 存草稿 + 品牌红「发布」小按钮
 *  - 无边框大标题 → 无边框正文（文本块 + 圆角图片块 + 虚线「添加图片」）
 *  - 封面横滑缩略图 + 添加框
 *  - 设置卡片：列表行（标题 + 右侧当前值 + 箭头），点击在行下方展开编辑区
 *  - 底部固定品牌红大按钮（圆角 22，未就绪 / 提交中为灰态）
 *
 * 主链路对齐 H5 `openPublish` + `buildEditor` + `mcmPubGo`：
 *  - 类型（post/forum/shop）来自 mobile_community_get_publish_meta 的 types（受后台开放开关过滤）
 *  - 标题（上限 limits.title_max）+ 正文（纯文本块 + 图片块，图片走 multipart 上传）
 *  - 封面（upload_image 返回 id/url，id 作为 attach_id 提交）
 *  - 分类/版块（types[].terms 单选）、话题/标签（forum 多选，topics/tags）
 *  - 更多设置：摘要、帖子类型（含投票选项）、隐藏内容、付费阅读、商品价格/库存/配送
 *  - 提交 create_post；成功 toast 后返回上一页；失败直接显示后端 msg
 *  - 另提供「存草稿」走 mobile_community_save_draft（对齐 H5 的存草稿按钮）
 *
 * 顶栏/底栏由 McmApp 的 overlay 外壳提供，本页不重复套 Scaffold。
 */
@Composable
fun PublishScreen(
    modifier: Modifier = Modifier,
    draftId: Long = 0L,
    draftTitle: String = "",
    draftContent: String = "",
    draftType: String = "",
    /** 传入已发布内容 ID 进入编辑模式（读取原始 HTML，提交走 update_post）。 */
    editId: Long = 0L,
) {
    val vm: PublishViewModel = viewModel(
        key = when {
            editId > 0L -> "publish-edit-$editId"
            draftId > 0L -> "publish-draft-$draftId"
            else -> "publish-new"
        },
    )
    val state by vm.state.collectAsState()
    val session by Session.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val loggedIn = session.user != null
    // 草稿箱「继续编辑」：进入页面时回填草稿标题 / 正文 / 类型
    LaunchedEffect(draftId) {
        if (draftId > 0L) vm.prefillDraft(draftId, draftTitle, draftContent, draftType)
    }
    // 编辑已发布内容：拉取原始标题/HTML 正文/分类/封面并回填
    LaunchedEffect(editId) {
        if (editId > 0L) vm.prefillEdit(editId)
    }
    // 登录后拉发布配置；登录态恢复（Session.refreshMe）完成后也会触发
    LaunchedEffect(loggedIn) {
        if (loggedIn) vm.loadMeta()
    }
    // 一次性提示统一交给 McmApp 根层的 toast
    LaunchedEffect(Unit) {
        vm.events.collect { toast.show(it) }
    }
    // 发布成功：稍等片刻让 toast 可见，然后返回上一页（H5：setTimeout(history.back, 700)）
    LaunchedEffect(state.submitted) {
        if (state.submitted) {
            delay(700)
            vm.resetAfterSubmit()
            nav.back()
        }
    }

    when {
        !loggedIn && !session.ready -> Box(modifier.fillMaxSize()) { LoadingState() }
        !loggedIn -> PublishLoginGuide(modifier = modifier) {
            nav.push("登录") { LoginScreen() }
        }
        else -> {
            // 发布配置 / 待编辑内容 / 无发布类型 / 表单 四态交给共享 McmStateView。
            val formState = publishStateOf(
                metaLoaded = state.metaLoaded,
                metaError = state.metaError,
                editLoading = state.editLoading,
                editError = state.editError,
                typesEmpty = state.meta.types.isEmpty(),
            )
            McmStateView(
                state = formState,
                modifier = modifier.fillMaxSize(),
                onRetry = {
                    when {
                        state.metaError != null && !state.metaLoaded -> vm.loadMeta(true)
                        state.editError != null -> vm.prefillEdit(editId)
                    }
                },
                loading = { PublishSkeleton() },
                empty = { EmptyState("站点未开放任何发布类型") },
                content = { PublishForm(state = state, vm = vm) },
            )
        }
    }
}

/**
 * 发布页表单四态映射（供 [PublishScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 配置加载失败 → Error；待编辑内容加载中 → Loading；待编辑内容失败 → Error；
 * 配置已加载但没有任何发布类型 → Empty；配置已加载 → Content；其余 → Loading。
 */
internal fun publishStateOf(
    metaLoaded: Boolean,
    metaError: String?,
    editLoading: Boolean,
    editError: String?,
    typesEmpty: Boolean,
): McmState<Unit> = when {
    metaError != null && !metaLoaded -> McmState.Error(metaError)
    editLoading -> McmState.Loading
    editError != null -> McmState.Error(editError)
    metaLoaded && typesEmpty -> McmState.Empty
    metaLoaded -> McmState.Content(Unit)
    else -> McmState.Loading
}

@Composable
private fun PublishLoginGuide(modifier: Modifier = Modifier, onLogin: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .padding(McmSpace.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(McmColors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Plus,
                contentDescription = null,
                tint = McmColors.brand,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s4))
        Text(
            text = "登录后即可发布笔记",
            fontSize = McmFont.f18,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = "记录生活、分享经验，支持图片、话题投票与付费阅读。",
            fontSize = McmFont.f13,
            lineHeight = 20.sp,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s5))
        Button(
            onClick = onLogin,
            shape = RoundedCornerShape(23.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandOnWhite,
                contentColor = McmColors.onBrand,
            ),
            contentPadding = PaddingValues(horizontal = McmSpace.s7),
            modifier = Modifier.height(46.dp),
        ) {
            Text(text = "去登录", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishForm(
    state: PublishUiState,
    vm: PublishViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = LocalMcmToast.current
    val meta = state.meta
    val type = meta.typeOf(state.typeKey)
    val enabled = !state.submitting
    val cfg by AppConfig.state.collectAsState()
    val showTopics = "topics" in cfg.publishFields
    val showTags = "tags" in cfg.publishFields
    val showBbs = "bbs" in cfg.publishFields
    val showVote = "vote" in cfg.publishFields
    val showDesc = "desc" in cfg.publishFields
    val showHide = "hide" in cfg.publishFields
    val showPay = "pay" in cfg.publishFields
    val showShop = "shop" in cfg.publishFields
    val charCount = state.blocks.sumOf { b ->
        when (b) {
            is PublishTextBlock -> b.text.count { !it.isWhitespace() }
            is PublishRawHtmlBlock -> b.html.replace(Regex("<[^>]+>"), "").count { !it.isWhitespace() }
            else -> 0
        }
    }
    val hasContent = state.blocks.any { b ->
        (b is PublishTextBlock && b.text.isNotBlank()) ||
            (b is PublishImageBlock && b.url.isNotBlank()) ||
            (b is PublishRawHtmlBlock && b.html.isNotBlank())
    }
    val ready = state.title.isNotBlank() && hasContent && !state.submitting

    // 同一时间只展开一个设置行
    var openKey by remember { mutableStateOf("") }
    fun toggle(key: String) {
        openKey = if (openKey == key) "" else key
    }

    // 封面选择：上传走 multipart（与 H5 pickAndUploadImage / 封面 file input 一致）
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val picked = readPickedImage(context, uri)
                when {
                    picked == null -> toast.show("图片读取失败")
                    picked.bytes.size > MAX_IMAGE_BYTES -> toast.show("图片不能超过 8MB")
                    else -> vm.uploadCover(picked.fileName, picked.mimeType, picked.bytes)
                }
            }
        }
    }
    // 正文插图选择
    val bodyImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val picked = readPickedImage(context, uri)
                when {
                    picked == null -> toast.show("图片读取失败")
                    picked.bytes.size > MAX_IMAGE_BYTES -> toast.show("图片不能超过 8MB")
                    else -> vm.uploadBodyImage(picked.fileName, picked.mimeType, picked.bytes)
                }
            }
        }
    }

    val selectedCatName = type?.terms?.firstOrNull { it.id == state.selectedCatId }?.name.orEmpty()
    val selectedBbsLabel = meta.bbsTypes
        .firstOrNull { it.key == state.bbsType }
        ?.let { it.label.ifBlank { it.key } }
        .orEmpty()
    val selectedHideLabel = meta.hideTypes
        .firstOrNull { it.key == state.hideType }
        ?.label
        .orEmpty()
    val titleMax = meta.titleMax

    Column(modifier = modifier.fillMaxSize().background(McmColors.bg2).imePadding()) {
        // 顶栏（返回 + 页面标题）由 McmApp 的 overlay 外壳提供，这里只放
        // 「类型 chips + 存草稿 + 发布」的紧凑操作条，避免出现两条返回栏。
        PublishActionBar(
            types = meta.types,
            selectedType = state.typeKey,
            enabled = enabled,
            ready = ready,
            publishing = state.submitting,
            draftSaving = state.draftSaving,
            onSelectType = { vm.selectType(it) },
            onDraft = { vm.saveDraft() },
            onSubmit = { vm.submit() },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = McmSpace.s4),
        ) {
            if (meta.limits.rate.isNotBlank()) {
                Text(
                    text = "发布频率：${meta.limits.rate}",
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                    modifier = Modifier.padding(start = McmSpace.s1, top = McmSpace.s2),
                )
            }

            // ── 标题：无边框大字号 ────────────────────────────────
            Spacer(Modifier.height(if (meta.limits.rate.isNotBlank()) McmSpace.s2 else McmSpace.s3))
            PublishPlainInput(
                value = state.title,
                onValueChange = { vm.setTitle(it) },
                placeholder = "填写标题会有更多赞哦～",
                fontSize = 18.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                singleLine = true,
                enabled = enabled,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                if (state.title.isNotEmpty()) {
                    Text(
                        text = "${state.title.length}/$titleMax",
                        fontSize = McmFont.f11,
                        color = if (state.title.length >= titleMax) McmColors.brand else McmColors.text4,
                    )
                }
            }
            if (state.typeKey != "shop") {
                PublishPlainInput(
                    value = state.videoUrl,
                    onValueChange = { vm.setVideoUrl(it) },
                    placeholder = "视频链接（可选，https://…）",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    singleLine = true,
                    enabled = enabled,
                )
            }
            Spacer(Modifier.height(McmSpace.s2))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(McmColors.line),
            )
            Spacer(Modifier.height(McmSpace.s2))

            // ── 正文：无边框文本块 + 圆角图片块 ─────────────────────
            state.blocks.forEachIndexed { index, block ->
                key(block.id) {
                    when (block) {
                        is PublishTextBlock -> {
                            val focusRequester = remember(block.id) { FocusRequester() }
                            // 插入图片后聚焦新补的文本块
                            LaunchedEffect(state.focusRequestId, block.id) {
                                if (state.focusRequestId == block.id) {
                                    try {
                                        focusRequester.requestFocus()
                                    } catch (_: Exception) {
                                    }
                                    vm.onFocusRequestHandled(block.id)
                                }
                            }
                            PublishPlainInput(
                                value = block.text,
                                onValueChange = { vm.updateText(block.id, it) },
                                modifier = Modifier
                                    .focusRequester(focusRequester)
                                    .onFocusChanged { if (it.isFocused) vm.onTextFocused(block.id) },
                                placeholder = if (index == 0) "分享你的想法…" else "继续输入…",
                                fontSize = 15.sp,
                                lineHeight = 24.sp,
                                minLines = if (index == 0) 5 else 2,
                                enabled = enabled,
                            )
                        }
                        is PublishImageBlock -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = McmSpace.s2),
                            ) {
                                McmImage(
                                    model = block.url,
                                    contentDescription = "正文图片",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                    contentScale = ContentScale.Crop,
                                    shape = RoundedCornerShape(McmRadius.md),
                                )
                                PublishDeleteBadge(
                                    onClick = { vm.removeBlock(block.id) },
                                    enabled = enabled,
                                    contentDescription = "删除图片",
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(McmSpace.s2),
                                )
                            }
                        }
                        is PublishRawHtmlBlock -> {
                            // 富文本 HTML 原样保留（不在这里改写标签/属性），提交时原样拼回
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = McmSpace.s2)
                                    .clip(RoundedCornerShape(McmRadius.sm))
                                    .background(McmColors.bg2)
                                    .padding(McmSpace.s3),
                            ) {
                                Text(
                                    text = "已保留原始 HTML 内容（富文本 / 短代码），保存时原样提交",
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                )
                            }
                        }
                    }
                }
            }

            // 添加图片（浅灰虚线方框）+ 字数
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = McmSpace.s1, bottom = McmSpace.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PublishDashedAddTile(
                    label = if (state.bodyImageUploading) "上传中…" else "添加图片",
                    size = 88.dp,
                    loading = state.bodyImageUploading,
                    enabled = enabled && !state.bodyImageUploading,
                    onClick = { bodyImagePicker.launch("image/*") },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "$charCount 字",
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                )
            }

            // ── 封面：横滑缩略图 + 添加框 ─────────────────────────
            Spacer(Modifier.height(McmSpace.s3))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "封面",
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
                Spacer(Modifier.width(6.dp))
                Text("选填", fontSize = McmFont.f11, color = McmColors.text4)
                Spacer(Modifier.weight(1f))
                if (state.coverUrl.isNotBlank()) {
                    Text("封面会展示在笔记列表", fontSize = McmFont.f11, color = McmColors.text4)
                }
            }
            Spacer(Modifier.height(McmSpace.s2))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                if (state.coverUrl.isNotBlank()) {
                    Box(modifier = Modifier.size(84.dp)) {
                        McmImage(
                            model = state.coverUrl,
                            contentDescription = "封面预览",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            shape = RoundedCornerShape(10.dp),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(McmSpace.s1)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.text.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("封面", fontSize = 10.sp, color = McmColors.bg)
                        }
                        PublishDeleteBadge(
                            onClick = { vm.removeCover() },
                            enabled = enabled,
                            contentDescription = "移除封面",
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(McmSpace.s1),
                        )
                    }
                }
                if (state.coverUploading) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(McmColors.bg2),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = McmColors.brand,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                PublishDashedAddTile(
                    label = if (state.coverUrl.isBlank()) "添加封面" else "更换封面",
                    size = 84.dp,
                    enabled = enabled && !state.coverUploading,
                    onClick = { coverPicker.launch("image/*") },
                )
            }

            // ── 笔记设置：列表行 + 展开编辑 ────────────────────────
            Spacer(Modifier.height(McmSpace.s5))
            PublishSectionHeader("笔记设置")
            PublishSettingCard {
                SettingBlock(
                    key = "cat",
                    title = if (type?.taxonomy == "plate") "版块" else "分类",
                    value = selectedCatName.ifBlank { if (type?.terms.isNullOrEmpty()) "暂无" else "未选择" },
                    openKey = openKey,
                    enabled = enabled,
                    first = true,
                    onToggle = { toggle("cat") },
                ) {
                    val terms = type?.terms.orEmpty()
                    if (terms.isEmpty()) {
                        Text("暂无可选项，可直接发布", fontSize = McmFont.f13, color = McmColors.text4)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            terms.forEach { t ->
                                PublishChip(
                                    label = t.name,
                                    selected = state.selectedCatId == t.id,
                                    enabled = enabled,
                                    onClick = { vm.selectCat(t.id) },
                                )
                            }
                        }
                    }
                }

                SettingBlock(
                    key = "resource",
                    show = state.typeKey != "shop",
                    title = "资源信息",
                    value = when {
                        state.resourceVersion.isNotBlank() -> "v${state.resourceVersion.trim().removePrefix("v")}"
                        state.resourceLinks.any { it.url.isNotBlank() } -> "已填下载方式"
                        else -> "未设置（普通帖可不填）"
                    },
                    openKey = openKey,
                    enabled = enabled,
                    onToggle = { toggle("resource") },
                ) {
                    ResourceFields(state = state, vm = vm, enabled = enabled)
                }

                if (state.typeKey == "forum") {
                    SettingBlock(
                        key = "topics",
                        show = showTopics,
                        title = "话题",
                        value = if (state.selectedTopicIds.isEmpty()) "未选择" else "${state.selectedTopicIds.size} 个",
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("topics") },
                    ) {
                        if (meta.topics.isEmpty()) {
                            Text("暂无可选话题", fontSize = McmFont.f13, color = McmColors.text4)
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                meta.topics.forEach { t ->
                                    PublishChip(
                                        label = "# ${t.name}",
                                        selected = t.id in state.selectedTopicIds,
                                        enabled = enabled,
                                        onClick = { vm.toggleTopic(t.id) },
                                    )
                                }
                            }
                        }
                    }
                    SettingBlock(
                        key = "tags",
                        show = showTags,
                        title = "标签",
                        value = if (state.selectedTagIds.isEmpty()) "未选择" else "${state.selectedTagIds.size} 个",
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("tags") },
                    ) {
                        if (meta.tags.isEmpty()) {
                            Text("暂无可选标签", fontSize = McmFont.f13, color = McmColors.text4)
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                meta.tags.forEach { t ->
                                    PublishChip(
                                        label = t.name,
                                        selected = t.id in state.selectedTagIds,
                                        enabled = enabled,
                                        onClick = { vm.toggleTag(t.id) },
                                    )
                                }
                            }
                        }
                    }
                    if (meta.bbsTypes.isNotEmpty()) {
                        SettingBlock(
                            key = "bbs",
                            show = showBbs,
                            title = "帖子类型",
                            value = selectedBbsLabel.ifBlank { "未选择" },
                            openKey = openKey,
                            enabled = enabled,
                            onToggle = { toggle("bbs") },
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                meta.bbsTypes.forEach { b ->
                                    PublishChip(
                                        label = b.label.ifBlank { b.key.ifBlank { "普通帖" } },
                                        selected = state.bbsType == b.key,
                                        enabled = enabled,
                                        onClick = { vm.setBbsType(b.key) },
                                    )
                                }
                            }
                        }
                    }
                    if (state.bbsType == "vote") {
                        SettingBlock(
                            key = "vote",
                            show = showVote,
                            title = "投票",
                            value = if (state.voteOptions.any { it.isNotBlank() }) "已设置" else "未设置",
                            openKey = openKey,
                            enabled = enabled,
                            onToggle = { toggle("vote") },
                        ) {
                            VoteFields(state = state, vm = vm, enabled = enabled)
                        }
                    }
                }

                SettingBlock(
                    key = "desc",
                    show = showDesc,
                    title = "摘要",
                    value = state.desc.ifBlank { "未填写" },
                    openKey = openKey,
                    enabled = enabled,
                    onToggle = { toggle("desc") },
                ) {
                    PublishFieldInput(
                        value = state.desc,
                        onValueChange = { vm.setDesc(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "一句话介绍这篇笔记",
                        singleLine = false,
                        minLines = 2,
                        enabled = enabled,
                    )
                }

                SettingBlock(
                    key = "hide",
                    show = showHide,
                    title = "隐藏内容",
                    value = when {
                        selectedHideLabel.isNotBlank() -> selectedHideLabel
                        state.hideType.isNotBlank() || state.hideContent.isNotBlank() -> "已设置"
                        else -> "未设置"
                    },
                    openKey = openKey,
                    enabled = enabled,
                    onToggle = { toggle("hide") },
                ) {
                    if (meta.hideTypes.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            meta.hideTypes.forEach { h ->
                                PublishChip(
                                    label = h.label,
                                    selected = state.hideType == h.key,
                                    enabled = enabled,
                                    onClick = { vm.setHideType(h.key) },
                                )
                            }
                        }
                    }
                    PublishFieldInput(
                        value = state.hideContent,
                        onValueChange = { vm.setHideContent(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "需要满足条件才显示的内容，留空不生效",
                        singleLine = false,
                        minLines = 2,
                        enabled = enabled,
                    )
                }

                if (state.typeKey != "shop") {
                    SettingBlock(
                        key = "pay",
                        show = showPay,
                        title = "付费阅读",
                        value = when {
                            state.payAmount.isBlank() -> "未开启"
                            state.payMode == "points" -> "${state.payAmount} 积分"
                            else -> "¥${state.payAmount}"
                        },
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("pay") },
                    ) {
                        PayFields(state = state, meta = meta, vm = vm, enabled = enabled)
                    }
                }
            }

            // ── 商品设置（shop 类型专属）───────────────────────────
            if (state.typeKey == "shop" && showShop) {
                Spacer(Modifier.height(McmSpace.s5))
                PublishSectionHeader("商品设置")
                PublishSettingCard {
                    SettingBlock(
                        key = "price",
                        title = "价格",
                        value = if (state.price.isBlank()) "未填写" else "¥${state.price}",
                        openKey = openKey,
                        enabled = enabled,
                        first = true,
                        onToggle = { toggle("price") },
                    ) {
                        PublishFieldInput(
                            value = state.price,
                            onValueChange = { vm.setPrice(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "0.00（元，必填）",
                            keyboardType = KeyboardType.Decimal,
                            enabled = enabled,
                        )
                    }
                    SettingBlock(
                        key = "shop_pay",
                        title = "支付方式",
                        value = if (state.shopPayMode == "points") "积分" else "现金",
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("shop_pay") },
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                            PublishChip(
                                label = "现金",
                                selected = state.shopPayMode == "money",
                                enabled = enabled,
                                onClick = { vm.setShopPayMode("money") },
                            )
                            PublishChip(
                                label = "积分",
                                selected = state.shopPayMode == "points",
                                enabled = enabled,
                                onClick = { vm.setShopPayMode("points") },
                            )
                        }
                    }
                    SettingBlock(
                        key = "stock",
                        title = "库存",
                        value = state.stockAll.ifBlank { "0" },
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("stock") },
                    ) {
                        PublishFieldInput(
                            value = state.stockAll,
                            onValueChange = { vm.setStockAll(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "999（统一库存）",
                            keyboardType = KeyboardType.Number,
                            enabled = enabled,
                        )
                    }
                    SettingBlock(
                        key = "shipping",
                        title = "配送方式",
                        value = when (state.shippingType) {
                            "express" -> "快递配送"
                            "self" -> "到店自提"
                            else -> "虚拟发货"
                        },
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("shipping") },
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PublishChip(
                                label = "虚拟发货",
                                selected = state.shippingType == "virtual",
                                enabled = enabled,
                                onClick = { vm.setShippingType("virtual") },
                            )
                            PublishChip(
                                label = "快递配送",
                                selected = state.shippingType == "express",
                                enabled = enabled,
                                onClick = { vm.setShippingType("express") },
                            )
                            PublishChip(
                                label = "到店自提",
                                selected = state.shippingType == "self",
                                enabled = enabled,
                                onClick = { vm.setShippingType("self") },
                            )
                        }
                    }
                    SettingBlock(
                        key = "ship_desc",
                        title = "配送说明",
                        value = state.shippingDesc.ifBlank { "未填写" },
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("ship_desc") },
                    ) {
                        PublishFieldInput(
                            value = state.shippingDesc,
                            onValueChange = { vm.setShippingDesc(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "如：付款后 24 小时内发货",
                            singleLine = false,
                            minLines = 2,
                            enabled = enabled,
                        )
                    }
                    SettingBlock(
                        key = "auto_delivery",
                        title = "自动发货",
                        value = if (state.autoDelivery) "已开启" else "未开启",
                        openKey = openKey,
                        enabled = enabled,
                        onToggle = { toggle("auto_delivery") },
                    ) {
                        CheckRow(
                            title = "付款后立即发放卡密 / 内容",
                            checked = state.autoDelivery,
                            enabled = enabled,
                            onChange = { vm.setAutoDelivery(it) },
                        )
                        if (state.autoDelivery) {
                            PublishFieldInput(
                                value = state.fixedContent,
                                onValueChange = { vm.setFixedContent(it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "自动发货内容：一行一个卡密，或网盘链接与提取码",
                                singleLine = false,
                                minLines = 3,
                                enabled = enabled,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(McmSpace.s6))
        }

        PublishFooter(
            state = state,
            canPublish = ready,
            onSubmit = { vm.submit() },
        )
    }
}

/** 发布页首屏骨架：操作条 + 标题/正文线 + 正文图片块 + 封面格 + 设置卡片 + 底部发布按钮。 */
@Composable
private fun PublishSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .padding(horizontal = McmSpace.s4),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            McmSkeleton(
                Modifier.width(56.dp).height(24.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
            McmSkeleton(
                Modifier.width(56.dp).height(24.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
            Spacer(Modifier.weight(1f))
            McmSkeleton(
                Modifier.width(52.dp).height(24.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
            McmSkeleton(
                Modifier.width(52.dp).height(24.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        McmSkeleton(
            Modifier.fillMaxWidth(0.7f).height(22.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.height(McmSpace.s3))
        repeat(3) { index ->
            McmSkeleton(
                Modifier
                    .fillMaxWidth(if (index == 2) 0.55f else 0.92f)
                    .height(14.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.height(McmSpace.s2))
        }
        Spacer(Modifier.height(McmSpace.s2))
        McmSkeleton(
            Modifier
                .fillMaxWidth()
                .height(200.dp),
            shape = RoundedCornerShape(McmRadius.md),
        )
        Spacer(Modifier.height(McmSpace.s3))
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            repeat(2) {
                McmSkeleton(
                    Modifier.size(84.dp),
                    shape = RoundedCornerShape(10.dp),
                )
            }
        }
        Spacer(Modifier.height(McmSpace.s4))
        McmSkeleton(
            Modifier.width(72.dp).height(12.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.height(McmSpace.s2))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg),
        ) {
            repeat(3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = McmSpace.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McmSkeleton(
                        Modifier.width(88.dp).height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.weight(1f))
                    McmSkeleton(
                        Modifier.width(48.dp).height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        McmSkeleton(
            Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(22.dp),
        )
        Spacer(Modifier.height(McmSpace.s3))
    }
}

// ── 顶部工具栏 / 底部发布栏 ─────────────────────────────────────

@Composable
private fun PublishActionBar(
    types: List<PublishType>,
    selectedType: String,
    enabled: Boolean,
    ready: Boolean,
    publishing: Boolean,
    draftSaving: Boolean,
    onSelectType: (String) -> Unit,
    onDraft: () -> Unit,
    onSubmit: () -> Unit,
) {
    val active = ready || publishing
    Column(modifier = Modifier.fillMaxWidth().background(McmColors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = McmSpace.s4, end = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                types.forEach { t ->
                    PublishChip(
                        label = t.label.ifBlank { t.key },
                        selected = selectedType == t.key,
                        enabled = enabled,
                        onClick = { onSelectType(t.key) },
                    )
                }
            }
            Spacer(Modifier.width(McmSpace.s1))
            // 「存草稿 / 发布」改走共享 McmLoadingButton（M3 Button）：忙碌自动禁用并显示 14dp 进度 + loadingText。
            McmLoadingButton(
                text = "存草稿",
                loading = draftSaving,
                loadingText = "保存中…",
                onClick = onDraft,
                enabled = !publishing && !draftSaving,
                modifier = Modifier.height(36.dp),
                containerColor = McmColors.bg2,
                contentColor = McmColors.text3,
                shape = RoundedCornerShape(McmRadius.full),
                textStyle = TextStyle(fontSize = McmFont.f13, fontWeight = FontWeight.Medium),
            )

        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(McmColors.line),
        )
    }
}

@Composable
private fun PublishFooter(
    state: PublishUiState,
    canPublish: Boolean,
    onSubmit: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(McmColors.bg)) {
        HorizontalDivider(thickness = 0.5.dp, color = McmColors.line)
        if (state.error.isNotBlank()) {
            Text(
                text = state.error,
                color = McmColors.badgeV,
                fontSize = McmFont.f12,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = McmSpace.s4, end = McmSpace.s4, top = McmSpace.s2),
            )
        }
        // 主提交按钮改走共享 McmLoadingButton（M3 Button）：提交中禁用并显示进度 +「发布中…」。
        McmLoadingButton(
            text = "发布",
            loading = state.submitting,
            loadingText = "发布中…",
            onClick = onSubmit,
            enabled = canPublish && !state.submitting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3)
                .height(48.dp),
            containerColor = McmColors.brandFill,
            contentColor = McmColors.onBrand,
            shape = RoundedCornerShape(McmRadius.full),
            textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
        )
    }
}

// ── 设置行块（行 + 可展开编辑区）────────────────────────────────

@Composable
private fun SettingBlock(
    key: String,
    title: String,
    value: String,
    openKey: String,
    enabled: Boolean,
    first: Boolean = false,
    show: Boolean = true,
    onToggle: () -> Unit,
    editor: @Composable ColumnScope.() -> Unit,
) {
    if (!show) return
    if (!first) PublishSettingDivider()
    PublishSettingRow(
        title = title,
        value = value,
        expanded = openKey == key,
        enabled = enabled,
        onClick = onToggle,
    )
    if (openKey == key) {
        PublishSettingPanel(content = editor)
    }
}

@Composable
private fun CheckRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    McmPressable(
        onClick = { onChange(!checked) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        disabledAlpha = 1f,
        role = null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onChange(it) },
                enabled = enabled,
                colors = CheckboxDefaults.colors(
                    checkedColor = McmColors.brand,
                    uncheckedColor = McmColors.text4,
                    checkmarkColor = McmColors.bg,
                ),
            )
            Text(title, fontSize = McmFont.f13, color = McmColors.text2)
        }
    }
}

// ── 设置编辑区 ──────────────────────────────────────────────────

@Composable
private fun ResourceFields(state: PublishUiState, vm: PublishViewModel, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
        Text(
            text = "填写后帖子详情页会显示「资源信息」卡片与下载按钮；不填即普通帖子。",
            fontSize = McmFont.f11,
            color = McmColors.text4,
        )
        PublishFieldInput(
            value = state.resourceVersion,
            onValueChange = { vm.setResourceVersion(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "版本号（如 v1.0.0）",
            singleLine = true,
            enabled = enabled,
        )
        PublishFieldInput(
            value = state.resourcePlatform,
            onValueChange = { vm.setResourcePlatform(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "适用平台（如 Windows / Android / Web）",
            singleLine = true,
            enabled = enabled,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            PublishFieldInput(
                value = state.resourceSize,
                onValueChange = { vm.setResourceSize(it) },
                modifier = Modifier.weight(1f),
                placeholder = "文件大小（如 120 MB）",
                singleLine = true,
                enabled = enabled,
            )
            PublishFieldInput(
                value = state.resourceType,
                onValueChange = { vm.setResourceType(it) },
                modifier = Modifier.weight(1f),
                placeholder = "类型（源码/软件/教程）",
                singleLine = true,
                enabled = enabled,
            )
        }
        PublishEditorLabel("更新日志（可选）")
        PublishFieldInput(
            value = state.resourceChangelog,
            onValueChange = { vm.setResourceChangelog(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "每个版本更新了什么",
            singleLine = false,
            minLines = 2,
            enabled = enabled,
        )
        PublishEditorLabel("下载方式（最多 8 个）")
        state.resourceLinks.forEachIndexed { i, link ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .background(McmColors.bg2)
                    .padding(McmSpace.s2),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载方式 ${i + 1}", fontSize = McmFont.f12, color = McmColors.text3, modifier = Modifier.weight(1f))
                    if (state.resourceLinks.size > 1) {
                        McmPressable(
                            onClick = { vm.removeResourceLink(i) },
                            enabled = enabled,
                            shape = RoundedCornerShape(McmRadius.xs),
                            disabledAlpha = 1f,
                        ) {
                            Text(
                                text = "删除",
                                fontSize = McmFont.f12,
                                color = McmColors.brand,
                                modifier = Modifier.padding(McmSpace.s1),
                            )
                        }
                    }
                }
                PublishFieldInput(
                    value = link.name,
                    onValueChange = { vm.updateResourceLink(i, name = it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "名称（如 百度网盘）",
                    singleLine = true,
                    enabled = enabled,
                )
                PublishFieldInput(
                    value = link.url,
                    onValueChange = { vm.updateResourceLink(i, url = it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "下载链接 https://…",
                    singleLine = true,
                    keyboardType = KeyboardType.Uri,
                    enabled = enabled,
                )
                PublishFieldInput(
                    value = link.code,
                    onValueChange = { vm.updateResourceLink(i, code = it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "提取码（可选）",
                    singleLine = true,
                    enabled = enabled,
                )
            }
        }
        McmPressable(
            onClick = { vm.addResourceLink() },
            enabled = enabled && state.resourceLinks.size < 8,
            shape = RoundedCornerShape(McmRadius.sm),
            disabledAlpha = 1f,
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = McmIcons.Plus,
                    contentDescription = null,
                    tint = McmColors.brand,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("添加下载方式", fontSize = McmFont.f13, color = McmColors.brand)
            }
        }
    }
}

@Composable
private fun VoteFields(state: PublishUiState, vm: PublishViewModel, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
        state.voteOptions.forEachIndexed { i, option ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PublishFieldInput(
                    value = option,
                    onValueChange = { vm.updateVoteOption(i, it) },
                    modifier = Modifier.weight(1f),
                    placeholder = "选项 ${i + 1}",
                    singleLine = true,
                    enabled = enabled,
                )
                if (state.voteOptions.size > 1) {
                    IconButton(
                        onClick = { vm.removeVoteOption(i) },
                        enabled = enabled,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = McmIcons.Close,
                            contentDescription = "删除选项",
                            tint = McmColors.text3,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            McmPressable(
                onClick = { vm.addVoteOption() },
                enabled = enabled && state.voteOptions.size < 20,
                shape = RoundedCornerShape(McmRadius.sm),
                disabledAlpha = 1f,
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = McmIcons.Plus,
                        contentDescription = null,
                        tint = McmColors.brand,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("添加选项", fontSize = McmFont.f13, color = McmColors.brand)
                }
            }
            Spacer(Modifier.weight(1f))
            CheckRow(
                title = "允许多选",
                checked = state.voteMultiple,
                enabled = enabled,
                onChange = { vm.setVoteMultiple(it) },
            )
        }
        Text(
            text = "至少 2 项，最多 20 项",
            fontSize = McmFont.f11,
            color = McmColors.text4,
        )
    }
}

@Composable
private fun PayFields(
    state: PublishUiState,
    meta: PublishMeta,
    vm: PublishViewModel,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
        PublishEditorLabel("付费方式")
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            if (meta.pay.money) {
                PublishChip(
                    label = "金额（元）",
                    selected = state.payMode == "money",
                    enabled = enabled,
                    onClick = { vm.setPayMode("money") },
                )
            }
            if (meta.pay.points) {
                PublishChip(
                    label = "积分",
                    selected = state.payMode == "points",
                    enabled = enabled,
                    onClick = { vm.setPayMode("points") },
                )
            }
            if (!meta.pay.money && !meta.pay.points) {
                PublishChip(
                    label = "金额（元）",
                    selected = state.payMode == "money",
                    enabled = enabled,
                    onClick = { vm.setPayMode("money") },
                )
            }
        }
        PublishFieldInput(
            value = state.payAmount,
            onValueChange = { vm.setPayAmount(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = if (state.payMode == "points") "积分数" else "金额（元），留空免费",
            keyboardType = KeyboardType.Decimal,
            enabled = enabled,
        )
        PublishEditorLabel("免费试读")
        PublishFieldInput(
            value = state.payFree,
            onValueChange = { vm.setPayFree(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "留空则全文付费",
            singleLine = false,
            minLines = 2,
            enabled = enabled,
        )
    }
}

// ── 选图工具 ────────────────────────────────────────────────────

private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024

private data class PickedImage(val fileName: String, val mimeType: String, val bytes: ByteArray)

/** 读相册/文件选择器返回的 Uri：文件名 + MIME + 字节（上传走 multipart，不转 base64）。 */
private suspend fun readPickedImage(context: Context, uri: Uri): PickedImage? =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = try {
            resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "image/jpeg"
        } catch (e: Exception) {
            "image/jpeg"
        }
        var name = "image.jpg"
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                }
            }
        } catch (_: Exception) {
        }
        val bytes = try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
        if (bytes == null) null else PickedImage(name, mime, bytes)
    }
