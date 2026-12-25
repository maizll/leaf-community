package com.maizll.leafcommunity.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.URLSpan
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 正文 HTML 渲染（最小实现，阶段 1 阅读页可替换内部实现，接口签名保持稳定）。
 *
 * 当前能力：
 *  - 文本 / 标题 / 列表 / 引用 / 加粗等基础标签：TextView + Html.fromHtml(FROM_HTML_MODE_LEGACY)
 *  - 图片：按 <img> 切段，用 McmImage + Coil 渲染（失败灰底占位）
 *  - 链接：URLSpan 改写为 ClickableSpan，可走 [onLinkClick]；为 null 时用系统浏览器打开
 *
 * 暂不处理：视频/iframe、代码高亮、表格横向滚动、相对链接补全（后续阅读页任务处理）。
 * 注意：本实现不使用 WebView，不会执行脚本。
 *
 * @param html       后端返回的正文 HTML（可能含站内相对图片地址）
 * @param onLinkClick 链接点击回调；返回 true/无返回由调用方自行跳转，默认 null = 外部浏览器
 * @param textColor  文本颜色（默认正文 `McmColors.text2`；评论等处可传入各自配色）
 * @param fontSize   文本字号（默认 15sp；评论等处可传入各自字号）
 * @param lineHeightMultiplier 行间距倍数（默认 1.55；评论等处可传入各自行高）
 * @param onImageClick 图片点击回调（参数：全文图片地址列表、当前图片下标）；默认 null = 不可点
 */
@Composable
fun HtmlContent(
    html: String,
    modifier: Modifier = Modifier,
    onLinkClick: ((String) -> Unit)? = null,
    textColor: Color = McmColors.text2,
    fontSize: TextUnit = 15.sp,
    lineHeightMultiplier: Float = 1.55f,
    onImageClick: ((images: List<String>, index: Int) -> Unit)? = null,
) {
    val context = LocalContext.current
    val segments = remember(html) { splitHtmlByImages(html) }
    val textColorArgb = textColor.toArgb()
    val linkColor = McmColors.brand.toArgb()
    val imageUrls = remember(segments) {
        segments.filterIsInstance<HtmlSegment.Image>().map { it.url }.filter { it.isNotBlank() }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        segments.forEach { seg ->
            when (seg) {
                is HtmlSegment.Text -> HtmlParagraph(
                    html = seg.html,
                    textColor = textColorArgb,
                    fontSize = fontSize,
                    lineHeightMultiplier = lineHeightMultiplier,
                    linkColor = linkColor,
                    context = context,
                    onLinkClick = onLinkClick,
                )

                is HtmlSegment.Image -> {
                    if (seg.url.isNotBlank()) {
                        val index = imageUrls.indexOf(seg.url).coerceAtLeast(0)
                        val desc = seg.alt.ifBlank { "图片" }
                        McmImage(
                            model = seg.url,
                            // 无障碍描述由外层统一提供：即使图片仍在加载/加载失败，也能被读屏和测试识别
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = desc
                                    role = Role.Image
                                }
                                .then(
                                    if (onImageClick != null) {
                                        Modifier.clickable(role = Role.Image) {
                                            onImageClick(imageUrls, index)
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentScale = ContentScale.FillWidth,
                            shape = RoundedCornerShape(McmRadius.sm),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HtmlParagraph(
    html: String,
    textColor: Int,
    fontSize: TextUnit,
    lineHeightMultiplier: Float,
    linkColor: Int,
    context: Context,
    onLinkClick: ((String) -> Unit)?,
) {
    val spanned = remember(html, linkColor, onLinkClick) {
        buildSpanned(html, linkColor, context, onLinkClick)
    }
    val sizeSp = fontSize.value
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(textColor)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
                setLineSpacing(0f, 1.55f)
                setIncludeFontPadding(false)
                setLinksClickable(true)
                setHighlightColor(0x00000000)
                setMovementMethod(LinkMovementMethod.getInstance())
            }
        },
        update = { tv ->
            tv.text = spanned
            tv.setTextColor(textColor)
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
            tv.setLineSpacing(0f, lineHeightMultiplier)
        },
    )
}

private sealed interface HtmlSegment {
    data class Text(val html: String) : HtmlSegment
    data class Image(val url: String, val alt: String) : HtmlSegment
}

private val SCRIPT_STYLE = Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>")
private val IMG_TAG = Regex("(?is)<img\\b[^>]*>")
private val SRC_ATTR = Regex("(?is)src\\s*=\\s*[\"']([^\"']*)[\"']")
private val ALT_ATTR = Regex("(?is)alt\\s*=\\s*[\"']([^\"']*)[\"']")

private fun splitHtmlByImages(html: String): List<HtmlSegment> {
    if (html.isBlank()) return emptyList()
    val cleaned = SCRIPT_STYLE.replace(html, "")
    val out = ArrayList<HtmlSegment>()
    var last = 0
    for (m in IMG_TAG.findAll(cleaned)) {
        val before = cleaned.substring(last, m.range.first)
        if (before.isNotBlank()) out.add(HtmlSegment.Text(before))
        val tag = m.value
        val src = SRC_ATTR.find(tag)?.groupValues?.getOrNull(1).orEmpty().trim()
        val alt = ALT_ATTR.find(tag)?.groupValues?.getOrNull(1).orEmpty()
        if (src.isNotBlank()) out.add(HtmlSegment.Image(absoluteUrl(src), alt))
        last = m.range.last + 1
    }
    val rest = cleaned.substring(last)
    if (rest.isNotBlank()) out.add(HtmlSegment.Text(rest))
    return out
}

private fun buildSpanned(
    html: String,
    linkColor: Int,
    context: Context,
    onLinkClick: ((String) -> Unit)?,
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
                        if (onLinkClick != null) onLinkClick(url) else openInBrowser(context, url)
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
    return sb
}

private fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}
