package com.maizll.leafcommunity.ui.reader

import android.text.Html
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 子比主题短代码 `[hidecontent type="reply|logged|payshow"]` 与插件整篇付费屏蔽
 * 在正文里生成的 `<div class="hidden-box ...">...</div>` 数据模型。
 *
 * 解析与渲染分离：解析在 [parseHiddenBox] 中做，渲染在 [HiddenBoxCard] 中做，
 * 这样 `PostContent` 只需要负责把 hidden-box 从普通正文里摘出来并接线回调。
 */
internal enum class HiddenKind { COMMENT, LOGIN, PAY, UNLOCKED }

internal data class HiddenBoxData(
    /** 隐藏类型：评论可见 / 登录可见 / 付费可见 / 已解锁。 */
    val kind: HiddenKind,
    /** 未解锁卡片展示的提示文案。 */
    val message: String = "",
    /** 付费卡片展示的价格（从文案里的 ￥x / x 积分抽出，可能为空，页面可用 post.price 兜底）。 */
    val price: String? = null,
    /** 已解锁卡片头部的小灰字（默认「本文隐藏内容」）。 */
    val header: String = "",
    /** 已解锁块里除标题外的正文 HTML。 */
    val innerHtml: String = "",
)

/** 隐藏块卡片的按钮动作，由 ReaderScreen 接线。 */
sealed interface HiddenAction {
    /** 评论可见 → 滚到评论区并聚焦输入框。 */
    data object Comment : HiddenAction

    /** 登录可见 → 走页面现有登录拦截。 */
    data object Login : HiddenAction

    /** 付费可见 → 打开 post.url 购买。 */
    data object Purchase : HiddenAction
}

private val CLASS_ATTR = Regex("(?is)\\bclass\\s*=\\s*[\"']([^\"']*)[\"']")
private val HIDDEN_TEXT_BLOCK = Regex(
    "(?is)<div\\b[^>]*\\bclass\\s*=\\s*[\"'][^\"']*\\bhidden-text\\b[^\"']*[\"'][^>]*>(.*?)</div>",
)
private val PRICE_MONEY = Regex("(?:￥|¥)\\s*[0-9]+(?:\\.[0-9]+)?")
private val PRICE_POINTS = Regex("[0-9]+(?:\\.[0-9]+)?\\s*积分")
private val TAG_STRIP = Regex("(?s)<[^>]*>")
private val WHITESPACE = Regex("\\s+")

/** 正文 HTML → 纯文本（去标签 + 解实体 + 折叠空白），用于从隐藏块里抽提示文案与价格。 */
internal fun hiddenPlainText(html: String): String {
    val noTags = TAG_STRIP.replace(html, " ")
    val decoded = try {
        Html.fromHtml(noTags, Html.FROM_HTML_MODE_LEGACY).toString()
    } catch (_: Exception) {
        noTags
    }
    return decoded.replace('\u00A0', ' ').replace(WHITESPACE, " ").trim()
}

internal fun hiddenClassList(openTag: String): List<String> =
    CLASS_ATTR.find(openTag)?.groupValues?.getOrNull(1)
        ?.split(WHITESPACE)
        ?.filter { it.isNotBlank() }
        ?: emptyList()

/**
 * 解析一个 hidden-box。
 *
 * @param openTag   `<div class="hidden-box ...">` 原始开标签
 * @param innerHtml 已配对到最外层 `</div>` 的内部 HTML（含嵌套 div）
 */
internal fun parseHiddenBox(openTag: String, innerHtml: String): HiddenBoxData {
    val unlocked = hiddenClassList(openTag).any { it.equals("show", ignoreCase = true) }
    val text = hiddenPlainText(innerHtml)
    val hiddenTextMatch = HIDDEN_TEXT_BLOCK.find(innerHtml)
    val hiddenText = hiddenTextMatch?.groupValues?.getOrNull(1)
        ?.let(::hiddenPlainText)
        ?.trim()
        .orEmpty()

    if (unlocked) {
        // 已解锁：摘掉 hidden-text 标题块，其余正文按原样交给 PostContent 递归渲染。
        val content = if (hiddenTextMatch != null) {
            innerHtml.removeRange(hiddenTextMatch.range)
        } else {
            innerHtml
        }
        return HiddenBoxData(
            kind = HiddenKind.UNLOCKED,
            header = hiddenText.ifBlank { "本文隐藏内容" },
            innerHtml = content.trim(),
        )
    }

    val hasReplyAttr = openTag.contains("reply-show", ignoreCase = true) ||
        innerHtml.contains("reply-show", ignoreCase = true)
    val kind = when {
        hasReplyAttr ||
            text.contains("评论后") ||
            text.contains("回复后") ||
            text.contains("回复可见") -> HiddenKind.COMMENT

        innerHtml.contains("signin-loader", ignoreCase = true) ||
            text.contains("登录") -> HiddenKind.LOGIN

        // 插件整篇付费屏蔽：付费内容 · ￥12.00 / 购买后即可查看全文
        text.contains("付费") ||
            text.contains("购买") ||
            PRICE_MONEY.containsMatchIn(text) ||
            PRICE_POINTS.containsMatchIn(text) -> HiddenKind.PAY

        else -> HiddenKind.LOGIN
    }

    val price = PRICE_MONEY.find(text)?.value?.trim()
        ?: PRICE_POINTS.find(text)?.value?.trim()

    // 未解锁提示优先取 hidden-text 文案；子比评论/登录的提示是 <a class="hidden-text">，
    // 没有外层 div，所以退回到整块纯文本。
    val message = hiddenText.ifBlank { text }.ifBlank {
        when (kind) {
            HiddenKind.COMMENT -> "评论后即可查看隐藏内容"
            HiddenKind.LOGIN -> "登录后即可查看隐藏内容"
            HiddenKind.PAY -> "付费后即可查看隐藏内容"
            HiddenKind.UNLOCKED -> ""
        }
    }

    return HiddenBoxData(kind = kind, message = message, price = price)
}

/**
 * 隐藏内容卡片：
 *  - 未解锁：浅灰圆角卡片 + 锁图标 + 提示文案 + 右侧品牌红按钮
 *  - 已解锁：浅灰底卡片 + 小灰字标题 + 内部正文（由调用方以 [unlockedContent] 传入）
 */
@Composable
internal fun HiddenBoxCard(
    box: HiddenBoxData,
    fallbackPrice: String?,
    onAction: (HiddenAction) -> Unit,
    unlockedContent: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)

    if (box.kind == HiddenKind.UNLOCKED) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg2)
                .border(1.dp, McmColors.line, shape)
                .padding(McmSpace.s3),
        ) {
            if (box.header.isNotBlank()) {
                Text(
                    text = box.header,
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                )
                Spacer(Modifier.height(McmSpace.s2))
            }
            unlockedContent()
        }
        return
    }

    val action = when (box.kind) {
        HiddenKind.COMMENT -> HiddenAction.Comment
        HiddenKind.LOGIN -> HiddenAction.Login
        HiddenKind.PAY -> HiddenAction.Purchase
        HiddenKind.UNLOCKED -> return
    }
    val buttonLabel = when (box.kind) {
        HiddenKind.COMMENT -> "去评论"
        HiddenKind.LOGIN -> "登录"
        HiddenKind.PAY -> "去购买"
        HiddenKind.UNLOCKED -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg2)
            .border(1.dp, McmColors.line, shape)
            .padding(McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = HiddenIcons.Lock,
            contentDescription = "隐藏内容",
            tint = McmColors.text2,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(McmSpace.s2))
        Column(modifier = Modifier.weight(1f)) {
            when (box.kind) {
                HiddenKind.PAY -> {
                    // 价格优先取正文里的 ￥x / 积分，缺失时用 post.price / post.price_unit 兜底
                    Text(
                        text = box.price ?: fallbackPrice ?: "付费内容",
                        fontSize = McmFont.f15,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "购买后刷新即可查看全文",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                }

                else -> Text(
                    text = box.message,
                    fontSize = McmFont.f13,
                    lineHeight = McmFont.f13 * 1.5f,
                    color = McmColors.text2,
                )
            }
        }
        Spacer(Modifier.width(McmSpace.s2))
        Text(
            text = buttonLabel,
            fontSize = McmFont.f13,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.onBrand,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.brandOnWhite)
                .clickable(role = Role.Button) { onAction(action) }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** 阅读页隐藏块专用锁图标（不引入额外图标依赖）。 */
private object HiddenIcons {
    val Lock: ImageVector by lazy {
        ImageVector.Builder(
            name = "mcm_hidden_lock",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(5f, 10.5f)
                horizontalLineTo(19f)
                verticalLineTo(20f)
                horizontalLineTo(5f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8f, 10.5f)
                verticalLineTo(7.5f)
                curveTo(8f, 5.6f, 9.8f, 4f, 12f, 4f)
                curveTo(14.2f, 4f, 16f, 5.6f, 16f, 7.5f)
                verticalLineTo(10.5f)
            }
        }.build()
    }
}
