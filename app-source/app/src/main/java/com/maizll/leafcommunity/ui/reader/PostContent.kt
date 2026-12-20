package com.maizll.leafcommunity.ui.reader

import android.graphics.Typeface
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.decodeHtmlEntities
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 阅读页正文渲染（比 ui/common/HtmlContent 更完整的块级渲染；不改共享 HtmlContent）。
 *
 * 能力：
 *  - 文本段落：TextView + Html.fromHtml（保留加粗/斜体/列表等基础标签），链接改写为 ClickableSpan
 *  - h1..h6：按级别放大加粗
 *  - blockquote：左侧色条 + 次级文字颜色
 *  - pre：等宽字体 + 灰底圆角块
 *  - img：切出来交给 [McmImage]（相对地址补全 SITE_ROOT、// 补 https、失败灰底占位）
 *  - hr：细分隔线
 *  - hidden-box：子比短代码 `[hidecontent]` / 插件整篇付费屏蔽生成的 `div.hidden-box`，
 *    按评论可见 / 登录可见 / 付费可见 / 已解锁渲染成卡片，按钮通过 [onHiddenAction] 回调
 *  - 先移除 <script>/<style>，不执行任何脚本；与后端清洗后的 HTML 语义一致
 *
 * 不处理：<video>/<iframe> 播放（工程未引入播放器依赖）、表格横向滚动。
 *
 * @param fallbackPrice 正文里抽不到价格时用于付费隐藏卡片兜底的价格文案（如 `￥12.00` / `12 积分`）
 */
@Composable
fun PostContent(
    html: String,
    modifier: Modifier = Modifier,
    onLinkClick: ((String) -> Unit)? = null,
    onHiddenAction: ((HiddenAction) -> Unit)? = null,
    fallbackPrice: String? = null,
    lineScale: Float = 1f,
    hideVideo: Boolean = false,
) {
    val blocks = remember(html) { parseBlocks(html) }
    val latestOnLink = rememberUpdatedState(onLinkClick)
    // 稳定的转发 lambda：内部始终调用最新回调，避免 remember 捕获过期引用
    val linkHandler: (String) -> Unit = remember {
        { url -> latestOnLink.value?.invoke(url) }
    }
    val latestOnHidden = rememberUpdatedState(onHiddenAction)
    val hiddenHandler: (HiddenAction) -> Unit = remember {
        { action -> latestOnHidden.value?.invoke(action) }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        blocks.forEach { block ->
            when (block) {
                is Block.Rich -> when (block.kind) {
                    RichKind.TEXT -> RichHtmlText(
                        html = block.html,
                        fontSize = 15.sp,
                        lineHeightMult = 1.65f * lineScale,
                        color = McmColors.text,
                        bold = false,
                        monospace = false,
                        onLinkClick = linkHandler,
                    )

                    RichKind.H1 -> RichHtmlText(
                        html = block.html,
                        fontSize = 20.sp,
                        lineHeightMult = 1.35f * lineScale,
                        color = McmColors.text,
                        bold = true,
                        monospace = false,
                        onLinkClick = linkHandler,
                    )

                    RichKind.H2 -> RichHtmlText(
                        html = block.html,
                        fontSize = 18.sp,
                        lineHeightMult = 1.35f * lineScale,
                        color = McmColors.text,
                        bold = true,
                        monospace = false,
                        onLinkClick = linkHandler,
                    )

                    RichKind.H3 -> RichHtmlText(
                        html = block.html,
                        fontSize = 16.sp,
                        lineHeightMult = 1.4f * lineScale,
                        color = McmColors.text,
                        bold = true,
                        monospace = false,
                        onLinkClick = linkHandler,
                    )

                    RichKind.QUOTE -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.line2),
                        )
                        RichHtmlText(
                            html = block.html,
                            fontSize = 14.sp,
                            lineHeightMult = 1.55f * lineScale,
                            color = McmColors.text3,
                            bold = false,
                            monospace = false,
                            onLinkClick = linkHandler,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = McmSpace.s3),
                        )
                    }

                    RichKind.CODE -> RichHtmlText(
                        html = block.html,
                        fontSize = 13.sp,
                        lineHeightMult = 1.45f * lineScale,
                        color = McmColors.text2,
                        bold = false,
                        monospace = true,
                        onLinkClick = linkHandler,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .background(McmColors.bg2)
                            .padding(McmSpace.s3),
                    )
                }

                is Block.Video -> if (!hideVideo) InlineVideoPlayer(block.url, Modifier.fillMaxWidth())

                is Block.Image -> McmImage(
                    model = block.url,
                    contentDescription = block.alt,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth,
                    shape = RoundedCornerShape(McmRadius.sm),
                )

                Block.Rule -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(McmColors.line),
                )

                is Block.Hidden -> HiddenBoxCard(
                    box = block.box,
                    fallbackPrice = fallbackPrice,
                    onAction = hiddenHandler,
                ) {
                    // 已解锁块的内部正文递归走同一套块级渲染（标题/图片/代码/链接都保留）
                    PostContent(
                        html = block.box.innerHtml,
                        modifier = Modifier.fillMaxWidth(),
                        onLinkClick = linkHandler,
                        onHiddenAction = hiddenHandler,
                        fallbackPrice = fallbackPrice,
                        lineScale = lineScale,
                    )
                }
            }
        }
    }
}

/** 正文是否有可展示内容（纯文本、图片、视频任一）；用于「正文为空」提示。 */
internal fun hasReadableContent(html: String): Boolean {
    if (html.isBlank()) return false
    val cleaned = SCRIPT_STYLE.replace(html, "")
    if (Regex("(?i)<img\\b").containsMatchIn(cleaned)) return true
    if (Regex("(?i)<video\\b").containsMatchIn(cleaned)) return true
    val text = cleaned
        .replace(Regex("(?s)<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace("&#160;", " ")
        .replace(Regex("\\s+"), "")
    return text.isNotEmpty()
}

/**
 * 正文里的相对地址补全：`//` → https，`/path` 与裸相对路径 → ApiClient.SITE_ROOT。
 * 只拼接基址，不新增任何域名字面量。
 */
internal fun resolveReaderUrl(raw: String): String {
    val u = decodeHtmlEntities(raw)
    return when {
        u.isEmpty() -> ""
        u.startsWith("http://") || u.startsWith("https://") -> u
        u.startsWith("//") -> absoluteUrl(u)
        u.startsWith("/") -> ApiClient.SITE_ROOT + u
        u.startsWith("#") -> ""
        u.startsWith("javascript:", ignoreCase = true) -> ""
        u.startsWith("mailto:") || u.startsWith("tel:") -> u
        u.startsWith("data:") || u.startsWith("file:") -> u
        else -> ApiClient.SITE_ROOT + "/" + u
    }
}

@Composable
private fun RichHtmlText(
    html: String,
    fontSize: TextUnit,
    lineHeightMult: Float,
    color: Color,
    bold: Boolean,
    monospace: Boolean,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorInt = color.toArgb()
    val linkColor = McmColors.brand.toArgb()
    val spanned = remember(html, colorInt, linkColor, bold, monospace, fontSize) {
        buildSpanned(
            html = html,
            linkColor = linkColor,
            bold = bold,
            monospace = monospace,
            onLinkClick = onLinkClick,
        )
    }
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(colorInt)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize.value)
                setLineSpacing(0f, lineHeightMult)
                setIncludeFontPadding(false)
                setLinksClickable(true)
                highlightColor = 0x00000000
                movementMethod = LinkMovementMethod.getInstance()
            }
        },
        update = { tv ->
            tv.text = spanned
            tv.setTextColor(colorInt)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize.value)
            tv.setLineSpacing(0f, lineHeightMult)
            if (monospace && tv.typeface != Typeface.MONOSPACE) {
                tv.typeface = Typeface.MONOSPACE
            } else if (!monospace && tv.typeface == Typeface.MONOSPACE) {
                tv.typeface = Typeface.DEFAULT
            }
        },
    )
}

private fun buildSpanned(
    html: String,
    linkColor: Int,
    bold: Boolean,
    monospace: Boolean,
    onLinkClick: (String) -> Unit,
): CharSequence {
    val raw: CharSequence = try {
        Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
    } catch (_: Exception) {
        html
    }
    val sb = SpannableStringBuilder(raw)
    val spans = sb.getSpans(0, sb.length, URLSpan::class.java)
    spans.forEach { span ->
        val url = span.url
        val start = sb.getSpanStart(span)
        val end = sb.getSpanEnd(span)
        val flags = sb.getSpanFlags(span)
        if (start >= 0 && end > start && end <= sb.length) {
            sb.removeSpan(span)
            sb.setSpan(
                object : ClickableSpan() {
                    override fun onClick(widget: View) {
                        onLinkClick(url)
                    }

                    override fun updateDrawState(ds: TextPaint) {
                        ds.color = linkColor
                        ds.isUnderlineText = false
                    }
                },
                start,
                end,
                flags,
            )
        }
    }
    if (bold && sb.isNotEmpty()) {
        sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (monospace && sb.isNotEmpty()) {
        sb.setSpan(TypefaceSpan("monospace"), 0, sb.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return sb
}

private sealed interface Block {
    data class Rich(val html: String, val kind: RichKind) : Block
    data class Image(val url: String, val alt: String) : Block
    data class Hidden(val box: HiddenBoxData) : Block
    data class Video(val url: String) : Block
    data object Rule : Block
}

private enum class RichKind { TEXT, H1, H2, H3, QUOTE, CODE }

private val SCRIPT_STYLE = Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>")

/**
 * 一次扫描块级标签：
 * 1 = h1..h6 标签名，2 = 标题内容，3 = blockquote 内容，4 = pre 内容；img / hr 取整段匹配。
 */
private val BLOCK_TOKEN = Regex(
    "(?is)<(h[1-6])\\b[^>]*>(.*?)</\\1\\s*>" +
        "|<blockquote\\b[^>]*>(.*?)</blockquote\\s*>" +
        "|<pre\\b[^>]*>(.*?)</pre\\s*>" +
        "|<img\\b[^>]*>" +
        "|<video\\b[^>]*>.*?</video\\s*>|<video\\b[^>]*/?>" +
        "|<hr\\b[^>]*/?>",
)

private val SRC_ATTR = Regex("(?is)(?<![-\\w])src\\s*=\\s*[\"']([^\"']*)[\"']")
private val DATA_SRC_ATTR = Regex("(?is)data-src\\s*=\\s*[\"']([^\"']*)[\"']")
private val ALT_ATTR = Regex("(?is)alt\\s*=\\s*[\"']([^\"']*)[\"']")
private val TAG_STRIP = Regex("(?s)<[^>]*>")

/** 任意 `<div ...>` / `</div>` 标签，用于给 hidden-box 配对到最外层闭合标签。 */
private val DIV_TAG = Regex("(?is)<div\\b[^>]*>|</div\\s*>")

private data class HiddenSpan(
    val start: Int,
    val end: Int,
    val openTag: String,
    val innerHtml: String,
)

private fun isHiddenBoxOpen(tag: String): Boolean =
    hiddenClassList(tag).any { it.equals("hidden-box", ignoreCase = true) }

/**
 * 找出正文里所有 hidden-box 的区间。
 *
 * 每个 hidden-box 用深度计数找到与之配对的最外层 `</div>`（内部可能还有嵌套 div），
 * 找到后跳过整块，避免把嵌套的 div 当成新的隐藏块。未闭合的 hidden-box 视为普通文本。
 */
private fun scanHiddenBoxes(html: String): List<HiddenSpan> {
    val out = ArrayList<HiddenSpan>()
    var from = 0
    while (from < html.length) {
        val open = DIV_TAG.find(html, from) ?: break
        from = open.range.last + 1
        if (open.value.startsWith("</")) continue
        if (!isHiddenBoxOpen(open.value)) continue

        var depth = 0
        var closeStart = -1
        var end = -1
        for (m in DIV_TAG.findAll(html, open.range.first)) {
            val token = m.value
            if (token.startsWith("</")) {
                depth--
                if (depth == 0) {
                    closeStart = m.range.first
                    end = m.range.last + 1
                    break
                }
            } else if (!token.trimEnd().endsWith("/>")) {
                depth++
            }
        }
        if (end < 0 || closeStart < 0) continue

        out.add(
            HiddenSpan(
                start = open.range.first,
                end = end,
                openTag = open.value,
                innerHtml = html.substring(open.range.last + 1, closeStart),
            ),
        )
        from = end
    }
    return out
}

private fun parseBlocks(source: String): List<Block> {
    if (source.isBlank()) return emptyList()
    val cleaned = SCRIPT_STYLE.replace(source, "")
    val out = ArrayList<Block>()
    val hiddenSpans = scanHiddenBoxes(cleaned)
    if (hiddenSpans.isEmpty()) {
        parseRegularBlocks(cleaned, out)
        return out
    }

    var last = 0
    for (span in hiddenSpans) {
        if (span.start > last) {
            parseRegularBlocks(cleaned.substring(last, span.start), out)
        }
        out.add(Block.Hidden(parseHiddenBox(span.openTag, span.innerHtml)))
        last = span.end
    }
    if (last < cleaned.length) {
        parseRegularBlocks(cleaned.substring(last), out)
    }
    return out
}

/** 原有块级解析：标题 / 引用 / 代码 / 图片 / 分隔线 / 普通文本。 */
private fun parseRegularBlocks(source: String, out: ArrayList<Block>) {
    if (source.isBlank()) return
    var last = 0
    for (m in BLOCK_TOKEN.findAll(source)) {
        if (m.range.first > last) {
            addTextChunk(out, source.substring(last, m.range.first))
        }
        val g = m.groupValues
        val raw = m.value.trim()
        when {
            g[1].isNotEmpty() -> {
                val kind = when (g[1].lowercase()) {
                    "h1" -> RichKind.H1
                    "h2" -> RichKind.H2
                    "h3" -> RichKind.H3
                    else -> RichKind.TEXT // h4..h6 用正文样式，Html 里的相对大小仍在
                }
                val inner = g[2].trim()
                if (hasReadableContent(inner)) out.add(Block.Rich(inner, kind))
            }

            g[3].isNotEmpty() -> {
                val inner = g[3].trim()
                if (hasReadableContent(inner)) out.add(Block.Rich(inner, RichKind.QUOTE))
            }

            g[4].isNotEmpty() -> {
                if (g[4].isNotBlank()) out.add(Block.Rich(g[4], RichKind.CODE))
            }

            raw.startsWith("<video", ignoreCase = true) -> {
                val tag = m.value
                val vurl = (Regex("(?is)<video\\b[^>]*?\\ssrc\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.getOrNull(1)
                    ?: Regex("(?is)<source\\b[^>]*?\\ssrc\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.getOrNull(1)
                    ?: "").trim()
                if (vurl.isNotBlank()) out.add(Block.Video(resolveReaderUrl(vurl)))
            }

            raw.startsWith("<img", ignoreCase = true) -> {
                val tag = m.value
                val src = (SRC_ATTR.find(tag)?.groupValues?.getOrNull(1)
                    ?: DATA_SRC_ATTR.find(tag)?.groupValues?.getOrNull(1)
                    ?: "").trim()
                val alt = ALT_ATTR.find(tag)?.groupValues?.getOrNull(1).orEmpty()
                if (src.isNotBlank()) {
                    out.add(Block.Image(resolveReaderUrl(src), alt))
                }
            }

            raw.startsWith("<hr", ignoreCase = true) -> out.add(Block.Rule)
        }
        last = m.range.last + 1
    }
    if (last < source.length) addTextChunk(out, source.substring(last))
}

/**
 * 正文里是否还有未解锁的付费隐藏块（含子比 payshow 短代码与插件整篇付费屏蔽）。
 * ReaderScreen 用它在页面重新可见时静默重拉 get_post。
 */
internal fun hasLockedPayContent(html: String): Boolean {
    if (html.isBlank()) return false
    return parseBlocks(html).any { block ->
        block is Block.Hidden && block.box.kind == HiddenKind.PAY
    }
}

private fun addTextChunk(out: ArrayList<Block>, chunk: String) {
    val html = chunk.trim()
    if (html.isEmpty()) return
    val text = TAG_STRIP.replace(html, " ")
        .replace("&nbsp;", " ")
        .replace("&#160;", " ")
        .replace(Regex("\\s+"), "")
    // 只剩 <p></p>、<figure></figure> 这类空壳时跳过
    if (text.isNotEmpty()) out.add(Block.Rich(html, RichKind.TEXT))
}


/** Gutenberg/子比正文内联视频：原生 VideoView + 系统媒体控制器，不跳网页。 */
@Composable
private fun InlineVideoPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resolved = remember(url) { resolveReaderUrl(url) }
    Box(
        modifier = modifier
            .height(210.dp)
            .clip(RoundedCornerShape(McmRadius.md))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val mc = MediaController(ctx)
                    mc.setAnchorView(this)
                    setMediaController(mc)
                    setVideoURI(android.net.Uri.parse(resolved))
                    setOnPreparedListener { it.isLooping = false }
                }
            },
            modifier = Modifier.fillMaxWidth().height(210.dp),
        )
    }
}
