package com.maizll.leafcommunity.ui.publish

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.publish.PublishApi
import com.maizll.leafcommunity.data.api.publish.PublishMeta
import com.maizll.leafcommunity.data.api.publish.PublishSubmission
import com.maizll.leafcommunity.data.api.publish.ResourceLinkDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 正文由「文本块 + 图片块」顺序组成；图片插入到当前文本块之后，并自动补一个新文本块继续写。 */
sealed interface PublishBlock {
    val id: Long
}

data class PublishTextBlock(override val id: Long, val text: String) : PublishBlock

data class PublishImageBlock(override val id: Long, val url: String) : PublishBlock

/** 无法无损拆成文本/图片块的原始 HTML（富文本标签、短代码等）：原样保留并原样提交。 */
data class PublishRawHtmlBlock(override val id: Long, val html: String) : PublishBlock

data class PublishUiState(
    // 元数据
    val meta: PublishMeta = PublishMeta(),
    val metaLoading: Boolean = false,
    val metaLoaded: Boolean = false,
    val metaError: String? = null,
    // 类型 + 内容
    val typeKey: String = "",
    val title: String = "",
    val videoUrl: String = "",
    val blocks: List<PublishBlock> = listOf(PublishTextBlock(1L, "")),
    val activeTextId: Long = 1L,
    /** 图片插入后请求新文本块聚焦；消费后置空。 */
    val focusRequestId: Long? = null,
    // 封面
    val coverAttachId: Long = 0L,
    val coverUrl: String = "",
    val coverUploading: Boolean = false,
    val bodyImageUploading: Boolean = false,
    // 分类 / 话题 / 标签
    val selectedCatId: Long = 0L,
    val selectedTopicIds: Set<Long> = emptySet(),
    val selectedTagIds: Set<Long> = emptySet(),
    // 高级字段
    val moreExpanded: Boolean = false,
    val desc: String = "",
    val bbsType: String = "",
    val hideType: String = "",
    val hideContent: String = "",
    val payMode: String = "money",
    val payAmount: String = "",
    val payFree: String = "",
    val voteOptions: List<String> = listOf("", ""),
    val voteMultiple: Boolean = false,
    // 商品字段
    val price: String = "",
    val shopPayMode: String = "money",
    val stockType: String = "all",
    val stockAll: String = "999",
    val shippingType: String = "virtual",
    val shippingDesc: String = "",
    val autoDelivery: Boolean = false,
    val fixedContent: String = "",
    // 自有特色：资源模板字段（非商品类型可填）
    val resourceVersion: String = "",
    val resourcePlatform: String = "",
    val resourceSize: String = "",
    val resourceType: String = "",
    val resourceChangelog: String = "",
    val resourceLinks: List<ResourceLinkDraft> = listOf(ResourceLinkDraft()),
    // 提交
    val draftSaving: Boolean = false,
    val submitting: Boolean = false,
    val error: String = "",
    val submitted: Boolean = false,
    val submittedMessage: String = "",
    /** 编辑已发布内容模式（editId 在 VM 内）与加载状态。 */
    val editing: Boolean = false,
    val editLoading: Boolean = false,
    val editError: String? = null,
)

class PublishViewModel : ViewModel() {

    private val _state = MutableStateFlow(PublishUiState())
    val state: StateFlow<PublishUiState> = _state.asStateFlow()

    /** 一次性提示（上传成功/草稿已存/后端错误…），页面收集后交给 LocalMcmToast。 */
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var metaJob: Job? = null
    private var nextBlockId = 2L
    private var draftId = 0L
    private var editId = 0L

    // ── 元数据 ──────────────────────────────────────────────────

    /** 登录后调用；已加载过不重复请求，force=true 用于重试/强制刷新。 */
    fun loadMeta(force: Boolean = false) {
        if (metaJob?.isActive == true) return
        if (!force && _state.value.metaLoaded) return
        _state.update { it.copy(metaLoading = true, metaError = null) }
        metaJob = viewModelScope.launch {
            try {
                val meta = PublishApi.fetchPublishMeta()
                _state.update { s ->
                    val keep = s.typeKey.takeIf { k -> meta.types.any { it.key == k } }
                    val preferred = AppConfig.state.value.publishDefaultType.trim()
                    val typeKey = keep
                        ?: meta.types.firstOrNull { it.key == preferred }?.key
                        ?: meta.types.firstOrNull { it.key == "post" }?.key
                        ?: meta.types.firstOrNull()?.key
                        ?: ""
                    // 发布页默认分类：名称或 ID 匹配默认类型的分类项
                    val defaultCat = AppConfig.state.value.publishDefaultCat.trim()
                    val matchedCat = if (keep == null && defaultCat.isNotBlank()) {
                        meta.types.firstOrNull { it.key == typeKey }?.terms?.firstOrNull {
                            it.name.equals(defaultCat, ignoreCase = true) || it.id.toString() == defaultCat
                        }?.id ?: 0L
                    } else 0L
                    // 付费方式只开放其中一种时，默认选中开放的那一种
                    val payMode = when {
                        s.payMode == "points" && meta.pay.points -> "points"
                        meta.pay.money || !meta.pay.points -> "money"
                        else -> "points"
                    }
                    s.copy(
                        meta = meta,
                        metaLoaded = true,
                        metaLoading = false,
                        metaError = null,
                        typeKey = typeKey,
                        selectedCatId = if (keep == null) matchedCat else s.selectedCatId,
                        payMode = payMode,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        metaLoading = false,
                        metaLoaded = false,
                        metaError = e.message?.takeIf { m -> m.isNotBlank() } ?: "发布配置加载失败",
                    )
                }
            }
        }
    }

    fun selectType(key: String) {
        _state.update { s ->
            if (s.typeKey == key) s
            else s.copy(
                typeKey = key,
                selectedCatId = 0L,
                selectedTopicIds = emptySet(),
                selectedTagIds = emptySet(),
                bbsType = "",
                voteOptions = listOf("", ""),
                voteMultiple = false,
                moreExpanded = s.moreExpanded || key == "shop",
                error = "",
            )
        }
    }

    // ── 文本与正文块 ────────────────────────────────────────────

    fun setTitle(value: String) = edit { s ->
        s.copy(title = value.take(s.meta.titleMax))
    }

    fun setVideoUrl(value: String) = edit { s ->
        s.copy(videoUrl = value.trim())
    }

    fun updateText(blockId: Long, text: String) = edit { s ->
        s.copy(
            blocks = s.blocks.map { b ->
                if (b is PublishTextBlock && b.id == blockId) PublishTextBlock(b.id, text) else b
            },
        )
    }

    fun onTextFocused(blockId: Long) {
        if (_state.value.activeTextId != blockId) {
            _state.update { it.copy(activeTextId = blockId) }
        }
    }

    fun onFocusRequestHandled(blockId: Long) {
        if (_state.value.focusRequestId == blockId) {
            _state.update { it.copy(focusRequestId = null) }
        }
    }

    fun removeBlock(blockId: Long) = edit { s ->
        val rest = s.blocks.filterNot { it.id == blockId }
        if (rest.none { it is PublishTextBlock }) s
        else s.copy(
            blocks = rest,
            focusRequestId = if (s.focusRequestId == blockId) null else s.focusRequestId,
        )
    }

    // ── 图片上传 ────────────────────────────────────────────────

    fun uploadCover(fileName: String, mimeType: String, bytes: ByteArray) {
        val s = _state.value
        if (s.coverUploading || s.submitting) return
        _state.update { it.copy(coverUploading = true, error = "") }
        viewModelScope.launch {
            try {
                val img = PublishApi.uploadImage(fileName, mimeType, bytes)
                _state.update { it.copy(coverUploading = false, coverAttachId = img.id, coverUrl = img.url) }
                _events.emit("封面已添加")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(coverUploading = false) }
                _events.emit(e.message?.takeIf { m -> m.isNotBlank() } ?: "封面上传失败")
            }
        }
    }

    fun removeCover() {
        if (_state.value.coverUploading) return
        _state.update { it.copy(coverAttachId = 0L, coverUrl = "", error = "") }
    }

    fun uploadBodyImage(fileName: String, mimeType: String, bytes: ByteArray) {
        val s = _state.value
        if (s.bodyImageUploading || s.submitting) return
        _state.update { it.copy(bodyImageUploading = true, error = "") }
        viewModelScope.launch {
            try {
                val img = PublishApi.uploadImage(fileName, mimeType, bytes)
                _state.update { insertImage(it, img.url) }
                _events.emit("图片已插入")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(bodyImageUploading = false) }
                _events.emit(e.message?.takeIf { m -> m.isNotBlank() } ?: "上传失败")
            }
        }
    }

    private fun insertImage(s: PublishUiState, url: String): PublishUiState {
        val imageId = nextBlockId++
        val textId = nextBlockId++
        val list = s.blocks.toMutableList()
        var anchor = list.indexOfLast { it is PublishTextBlock && it.id == s.activeTextId }
        if (anchor < 0) anchor = list.indexOfLast { it is PublishTextBlock }
        if (anchor < 0) {
            list.add(PublishImageBlock(imageId, url))
            list.add(PublishTextBlock(textId, ""))
        } else {
            // 紧跟当前文本块（及其后连续的图片），保证连续插图的先后顺序
            var at = anchor + 1
            while (at < list.size && list[at] is PublishImageBlock) at++
            list.add(at, PublishImageBlock(imageId, url))
            list.add(at + 1, PublishTextBlock(textId, ""))
        }
        return s.copy(
            blocks = list,
            activeTextId = textId,
            focusRequestId = textId,
            bodyImageUploading = false,
        )
    }

    // ── 分类 / 话题 / 标签 ──────────────────────────────────────

    fun selectCat(id: Long) = edit { s ->
        s.copy(selectedCatId = if (s.selectedCatId == id) 0L else id)
    }

    fun toggleTopic(id: Long) = edit { s ->
        s.copy(selectedTopicIds = s.selectedTopicIds.toggled(id))
    }

    fun toggleTag(id: Long) = edit { s ->
        s.copy(selectedTagIds = s.selectedTagIds.toggled(id))
    }

    private fun Set<Long>.toggled(id: Long): Set<Long> =
        if (contains(id)) this - id else this + id

    // ── 高级选项 ────────────────────────────────────────────────

    fun toggleMore() {
        _state.update { it.copy(moreExpanded = !it.moreExpanded) }
    }

    fun setDesc(value: String) = edit { s -> s.copy(desc = value.take(120)) }

    fun setBbsType(key: String) = edit { s -> s.copy(bbsType = key) }

    fun setHideType(key: String) = edit { s ->
        // H5：再点一次已选项 = 取消
        s.copy(hideType = if (s.hideType == key) "" else key)
    }

    fun setHideContent(value: String) = edit { s -> s.copy(hideContent = value) }

    fun setPayMode(mode: String) = edit { s -> s.copy(payMode = mode) }

    fun setPayAmount(value: String) = edit { s -> s.copy(payAmount = value) }

    fun setPayFree(value: String) = edit { s -> s.copy(payFree = value) }

    fun updateVoteOption(index: Int, value: String) = edit { s ->
        if (index !in s.voteOptions.indices) s
        else s.copy(voteOptions = s.voteOptions.toMutableList().also { it[index] = value })
    }

    fun addVoteOption() = edit { s ->
        if (s.voteOptions.size >= 20) s else s.copy(voteOptions = s.voteOptions + "")
    }

    fun removeVoteOption(index: Int) = edit { s ->
        if (index !in s.voteOptions.indices || s.voteOptions.size <= 1) s
        else s.copy(voteOptions = s.voteOptions.filterIndexed { i, _ -> i != index })
    }

    fun setVoteMultiple(value: Boolean) = edit { s -> s.copy(voteMultiple = value) }

    // ── 商品字段 ────────────────────────────────────────────────

    fun setPrice(value: String) = edit { s -> s.copy(price = value) }

    fun setShopPayMode(value: String) = edit { s -> s.copy(shopPayMode = value) }

    fun setStockAll(value: String) = edit { s -> s.copy(stockAll = value) }

    fun setShippingType(value: String) = edit { s -> s.copy(shippingType = value) }

    fun setShippingDesc(value: String) = edit { s -> s.copy(shippingDesc = value) }

    fun setAutoDelivery(value: Boolean) = edit { s -> s.copy(autoDelivery = value) }

    fun setFixedContent(value: String) = edit { s -> s.copy(fixedContent = value) }

    // ── 资源信息（自有特色）─────────────────────────────────────

    fun setResourceVersion(value: String) = edit { s -> s.copy(resourceVersion = value) }
    fun setResourcePlatform(value: String) = edit { s -> s.copy(resourcePlatform = value) }
    fun setResourceSize(value: String) = edit { s -> s.copy(resourceSize = value) }
    fun setResourceType(value: String) = edit { s -> s.copy(resourceType = value) }
    fun setResourceChangelog(value: String) = edit { s -> s.copy(resourceChangelog = value) }

    fun addResourceLink() = edit { s ->
        if (s.resourceLinks.size >= 8) s
        else s.copy(resourceLinks = s.resourceLinks + ResourceLinkDraft())
    }

    fun removeResourceLink(index: Int) = edit { s ->
        if (s.resourceLinks.size <= 1) s
        else s.copy(resourceLinks = s.resourceLinks.filterIndexed { i, _ -> i != index })
    }

    fun updateResourceLink(index: Int, name: String? = null, url: String? = null, code: String? = null) =
        edit { s ->
            s.copy(resourceLinks = s.resourceLinks.mapIndexed { i, link ->
                if (i != index) link
                else ResourceLinkDraft(
                    name = name ?: link.name,
                    url = url ?: link.url,
                    code = code ?: link.code,
                )
            })
        }

    // ── 存草稿 / 发布 ───────────────────────────────────────────

    fun saveDraft() {
        val s = _state.value
        if (s.submitting || s.draftSaving) return
        val title = s.title.trim()
        val content = buildContentHtml(s.blocks)
        if (title.isEmpty() && content.isEmpty()) {
            _events.tryEmit("还没有内容可保存")
            return
        }
        _state.update { it.copy(draftSaving = true, error = "") }
        viewModelScope.launch {
            try {
                val id = PublishApi.saveDraft(draftId, title, content, s.typeKey.ifBlank { "post" })
                if (id > 0L) draftId = id
                _state.update { it.copy(draftSaving = false) }
                _events.emit("草稿已保存到云端")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(draftSaving = false) }
                _events.emit(e.message?.takeIf { m -> m.isNotBlank() } ?: "草稿保存失败")
            }
        }
    }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        if (s.metaLoading) {
            setError("发布配置加载中，请稍候")
            return
        }
        if (s.typeKey.isBlank()) {
            setError("站点未开放任何发布类型")
            return
        }
        val title = s.title.trim()
        if (title.isEmpty()) {
            setError("请填写标题")
            return
        }
        val content = buildContentHtml(s.blocks)
        if (content.isEmpty()) {
            setError("请填写正文内容")
            return
        }
        val voteOptions = s.voteOptions.map { it.trim() }.filter { it.isNotEmpty() }
        if (s.typeKey == "forum" && s.bbsType == "vote" && voteOptions.size < 2) {
            setError("投票至少填 2 个选项")
            return
        }
        val submission = PublishSubmission(
            type = s.typeKey,
            title = title,
            contentHtml = content,
            videoUrl = s.videoUrl.trim(),
            catId = s.selectedCatId,
            coverAttachId = s.coverAttachId,
            desc = s.desc.trim(),
            bbsType = if (s.typeKey == "forum") s.bbsType else "",
            hideType = s.hideType,
            hideContent = s.hideContent.trim(),
            payMode = s.payMode,
            payAmount = s.payAmount.trim(),
            payFree = s.payFree.trim(),
            topicIds = if (s.typeKey == "forum") s.selectedTopicIds.sorted() else emptyList(),
            tagIds = if (s.typeKey == "forum") s.selectedTagIds.sorted() else emptyList(),
            voteOptions = if (s.typeKey == "forum" && s.bbsType == "vote") voteOptions else emptyList(),
            voteMultiple = s.voteMultiple,
            price = s.price.trim().ifBlank { "0" },
            shopPayMode = s.shopPayMode,
            stockType = s.stockType,
            stockAll = s.stockAll.trim().ifBlank { "0" },
            shippingType = s.shippingType,
            shippingDesc = s.shippingDesc.trim(),
            autoDelivery = s.autoDelivery,
            fixedContent = s.fixedContent,
            resourceVersion = s.resourceVersion,
            resourcePlatform = s.resourcePlatform,
            resourceSize = s.resourceSize,
            resourceType = s.resourceType,
            resourceChangelog = s.resourceChangelog,
            resourceLinks = s.resourceLinks.filter { it.url.isNotBlank() },
        )
        _state.update { it.copy(submitting = true, error = "") }
        viewModelScope.launch {
            try {
                val msg: String
                if (editId > 0L) {
                    PublishApi.updatePost(editId, submission)
                    msg = "保存成功"
                } else {
                    val res = PublishApi.createPost(submission)
                    // H5：res.data.status === 'publish' ? '发布成功' : '已提交，待审核'
                    msg = if (res.status == "publish") "发布成功" else "已提交，待审核"
                }
                draftId = 0L
                editId = 0L
                _state.update {
                    it.copy(submitting = false, submitted = true, submittedMessage = msg, error = "", editing = false)
                }
                _events.emit(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 后端 msg（ApiException.message）直接展示
                val msg = e.message?.takeIf { m -> m.isNotBlank() } ?: "发布失败"
                _state.update { it.copy(submitting = false, error = msg) }
                _events.emit(msg)
            }
        }
    }

    private fun setError(message: String) {
        _state.update { it.copy(error = message) }
    }

    private fun edit(transform: (PublishUiState) -> PublishUiState) {
        _state.update { s -> transform(s).copy(error = "") }
    }

    // ── 提交内容拼装（对齐 H5 编辑器产出的 HTML）─────────────────

    /** 文本块 → `<p>…<br>…</p>`；图片块 → `<p><img src="…" alt=""></p>`。 */
    private fun buildContentHtml(blocks: List<PublishBlock>): String {
        val sb = StringBuilder()
        for (b in blocks) {
            when (b) {
                is PublishTextBlock -> {
                    val t = b.text.trim()
                    if (t.isNotEmpty()) {
                        val escaped = escapeHtml(t).replace("\r\n", "\n").replace("\r", "\n")
                        sb.append("<p>").append(escaped.replace("\n", "<br>")).append("</p>")
                    }
                }
                is PublishImageBlock -> {
                    if (b.url.isNotBlank()) {
                        sb.append("<p><img src=\"").append(escapeAttr(b.url)).append("\" alt=\"\"></p>")
                    }
                }
                is PublishRawHtmlBlock -> {
                    if (b.html.isNotBlank()) sb.append(b.html)
                }
            }
        }
        return sb.toString()
    }

    private fun escapeHtml(s: String): String = buildString(s.length + 16) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                else -> append(c)
            }
        }
    }

    private fun escapeAttr(s: String): String = escapeHtml(s).replace("\"", "&quot;")

    // ── 草稿箱「继续编辑」────────────────────────────────────────────

    /**
     * 回填草稿：id / 标题 / 正文 HTML / 类型。
     * 正文按 App 保存的结构（<p>文本</p> / <p><img src="..."></p>）还原成文本块与图片块；
     * 站点端复杂 HTML 会退化为纯文本（去标签）。
     */
    fun prefillDraft(id: Long, title: String, contentHtml: String, type: String) {
        draftId = id
        val blocks = parseDraftBlocks(contentHtml)
        nextBlockId = (blocks.maxOfOrNull { it.id } ?: 0L) + 1L
        val active = blocks.filterIsInstance<PublishTextBlock>().lastOrNull()?.id ?: blocks.last().id
        _state.update { s ->
            s.copy(
                typeKey = type.takeIf { it.isNotBlank() } ?: s.typeKey,
                title = title,
                blocks = blocks,
                activeTextId = active,
                submitted = false,
                error = "",
            )
        }
    }

    /** 编辑已发布内容：拉 get_post_edit 的原始 HTML，回填标题/类型/分类/封面并进入编辑模式。 */
    fun prefillEdit(id: Long) {
        if (id <= 0L) return
        editId = id
        _state.update { it.copy(editing = true, editLoading = true, editError = null) }
        viewModelScope.launch {
            try {
                val data = PublishApi.getPostEdit(id)
                val blocks = parseDraftBlocks(data.content)
                nextBlockId = (blocks.maxOfOrNull { it.id } ?: 0L) + 1L
                val active = blocks.filterIsInstance<PublishTextBlock>().lastOrNull()?.id ?: blocks.last().id
                _state.update { s ->
                    s.copy(
                        typeKey = data.type.ifBlank { s.typeKey },
                        title = data.title,
                        blocks = blocks,
                        activeTextId = active,
                        selectedCatId = data.cat,
                        coverAttachId = data.cover,
                        resourceVersion = data.resourceVersion,
                        resourcePlatform = data.resourcePlatform,
                        resourceSize = data.resourceSize,
                        resourceType = data.resourceType,
                        resourceChangelog = data.resourceChangelog,
                        resourceLinks = data.resourceLinks.ifEmpty { listOf(ResourceLinkDraft()) },
                        editing = true,
                        editLoading = false,
                        editError = null,
                        submitted = false,
                        error = "",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        editLoading = false,
                        editError = e.message?.takeIf { m -> m.isNotBlank() } ?: "加载内容失败",
                    )
                }
            }
        }
    }

    /** 发布成功返回后重置编辑状态，避免下次打开发布页仍带着 submitted=true 被立刻关闭。 */
    fun resetAfterSubmit() {
        draftId = 0L
        editId = 0L
        nextBlockId = 2L
        val cur = _state.value
        _state.value = PublishUiState(
            meta = cur.meta,
            metaLoaded = cur.metaLoaded,
            metaLoading = false,
            metaError = null,
        )
    }

    /**
     * 草稿/已发布内容 HTML → 编辑器块（HTML 保真）：
     *  - 简单段落（仅文本 + <br>）→ 可编辑文本块
     *  - 纯 <img src alt> → 可替换图片块
     *  - 其余富文本（内联标签、短代码、带额外属性的 HTML）→ PublishRawHtmlBlock 原样保留
     * 提交时 Raw 块原样拼回，不丢标签/属性；用户改过的文本块按原规则转 <p>…<br>…</p>。
     */
    private fun parseDraftBlocks(html: String): List<PublishBlock> {
        val src = (html ?: "").trim()
        if (src.isEmpty()) return listOf(PublishTextBlock(1L, ""))
        val out = ArrayList<PublishBlock>()
        var id = 1L
        fun addRaw(raw: String) {
            val t = raw.trim()
            if (t.isNotEmpty()) out.add(PublishRawHtmlBlock(id++, t))
        }
        fun addText(raw: String) {
            val t = decodeDraftText(raw).trim()
            if (t.isNotEmpty()) out.add(PublishTextBlock(id++, t))
        }
        val imgRe = Regex("(?is)<img\\b[^>]*>")
        val simpleImg = Regex("(?is)^<img\\s+src\\s*=\\s*[\"'][^\"']+[\"'](\\s+alt\\s*=\\s*[\"'][^\"']*[\"'])?\\s*/?>$")
        val srcRe = Regex("(?is)\\bsrc\\s*=\\s*[\"']([^\"']+)[\"']")
        val pRe = Regex("(?is)^<p(\\s[^>]*)?>(.*)</p>$")
        for (seg in splitTopLevelHtml(src)) {
            val t = seg.trim()
            if (t.isEmpty()) continue
            val pm = pRe.matchEntire(t)
            if (pm != null) {
                val inner = pm.groupValues[2]
                val stripped = inner.replace(Regex("(?i)<br\\s*/?>"), "")
                val imgs = imgRe.findAll(stripped).toList()
                val rest = imgRe.replace(stripped, "").trim()
                val onlySimpleImgs = imgs.isNotEmpty() && imgs.all { simpleImg.matches(it.value) }
                if (rest.isEmpty() && onlySimpleImgs) {
                    imgs.forEach { m ->
                        val u = srcRe.find(m.value)?.groupValues?.get(1).orEmpty().trim()
                        if (u.isNotEmpty() && !u.startsWith("data:", ignoreCase = true)) {
                            out.add(PublishImageBlock(id++, u))
                        } else addRaw(m.value)
                    }
                } else if (!stripped.contains('<') && !stripped.contains('[')) {
                    addText(inner)
                } else if (imgs.isEmpty() && !stripped.contains('<') && !stripped.contains('[')) {
                    addText(inner)
                } else {
                    addRaw(t)
                }
                continue
            }
            if (t.contains('[')) { addRaw(t); continue }
            if (simpleImg.matches(t)) {
                val u = srcRe.find(t)?.groupValues?.get(1).orEmpty().trim()
                if (u.isNotEmpty() && !u.startsWith("data:", ignoreCase = true)) out.add(PublishImageBlock(id++, u))
                else addRaw(t)
            } else if (!t.contains('<')) {
                addText(t)
            } else {
                addRaw(t)
            }
        }
        if (out.isEmpty()) out.add(PublishTextBlock(1L, ""))
        if (out.none { it is PublishTextBlock }) out.add(PublishTextBlock(id, ""))
        return out
    }

    /** 把 HTML 按顶层标签切成段：顶层元素整体成段，元素之间的纯文本单独成段。 */
    private fun splitTopLevelHtml(html: String): List<String> {
        val out = ArrayList<String>()
        val voidTags = setOf(
            "br", "img", "hr", "input", "source", "embed", "wbr", "meta", "link", "area", "base", "col", "track", "param",
        )
        val tagRe = Regex("(?is)<(/)?([a-zA-Z][a-zA-Z0-9:-]*)(\\s[^>]*)?(/)?>")
        var depth = 0
        var segStart = 0
        for (m in tagRe.findAll(html)) {
            val closing = m.groupValues[1] == "/"
            val name = m.groupValues[2].lowercase()
            val selfClose = m.groupValues[4] == "/" || name in voidTags
            if (!closing) {
                if (depth == 0) {
                    if (m.range.first > segStart) {
                        val txt = html.substring(segStart, m.range.first)
                        if (txt.isNotBlank()) out.add(txt)
                    }
                    segStart = m.range.first
                }
                if (!selfClose) depth++
            } else {
                if (depth > 0) depth--
                if (depth == 0) {
                    out.add(html.substring(segStart, m.range.last + 1))
                    segStart = m.range.last + 1
                }
            }
        }
        if (segStart < html.length) {
            val tail = html.substring(segStart)
            if (tail.isNotBlank()) out.add(tail)
        }
        return out
    }

    private fun decodeDraftText(s: String): String {
        if (s.isEmpty()) return ""
        var t = s.replace(Regex("(?is)<[^>]+>"), "")
        t = t.replace("&nbsp;", " ")
            .replace("&#038;", "&").replace("&#38;", "&").replace("&amp;", "&")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        t = Regex("&#(\\d+);").replace(t) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0xFFFF) code.toChar().toString() else m.value
        }
        return t
    }
}
