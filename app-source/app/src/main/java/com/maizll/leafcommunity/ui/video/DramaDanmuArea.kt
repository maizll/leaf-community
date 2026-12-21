package com.maizll.leafcommunity.ui.video

import android.text.Html
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 视频上方的弹幕区。
 *
 * 只展示 [ReaderComment] 转换出来的真实评论文本；没有评论时不渲染任何假弹幕。
 * 每条弹幕在自己的轨道内从右向左循环滚动，最多 6 轨，因此同时最多 6 条。
 */
@Composable
internal fun DramaDanmuArea(
    comments: List<ReaderComment>,
    enabled: Boolean,
    onOpenEpisodes: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val messages = remember(comments) {
        comments.mapNotNull { it.toDanmuText() }
    }
    val laneCount = messages.size.coerceAtMost(DramaDetailTokens.DanmuLaneCount)

    Box(
        modifier = modifier
            .clipToBounds()
            .background(DramaDetailTokens.Background),
    ) {
        if (enabled && messages.isNotEmpty()) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(DramaDetailTokens.DanmuHeight)) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val density = LocalDensity.current
                val baseSpeedPx = with(density) { 62.dp.toPx() }
                repeat(laneCount) { lane ->
                    val top = DramaDetailTokens.DanmuTopPadding +
                        (DramaDetailTokens.DanmuLaneHeight + DramaDetailTokens.DanmuLaneGap) * lane
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DramaDetailTokens.DanmuLaneHeight)
                            .offset(y = top),
                    ) {
                        DanmuLane(
                            messages = messages,
                            lane = lane,
                            widthPx = widthPx,
                            speedPxPerSecond = baseSpeedPx + with(density) { (lane * 4).dp.toPx() },
                        )
                    }
                }
            }
        }

        // 设计稿中的「查看更多短剧」入口；点击后打开剧集面板。
        if (onOpenEpisodes != null) {
            Text(
                text = "查看更多短剧",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 52.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xE61E1E22))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
                    .clickable(onClick = onOpenEpisodes)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun DanmuLane(
    messages: List<String>,
    lane: Int,
    widthPx: Float,
    speedPxPerSecond: Float,
) {
    val textMeasurer = rememberTextMeasurer()
    val style = remember {
        TextStyle(
            color = DramaDetailTokens.DanmuText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            shadow = Shadow(
                color = Color(0x99000000),
                offset = Offset(0f, 1.5f),
                blurRadius = 4f,
            ),
        )
    }
    var current by remember(messages, lane) {
        mutableStateOf(messages.getOrElse(lane % messages.size) { "" })
    }
    val x = remember { Animatable(widthPx) }

    LaunchedEffect(messages, lane, widthPx, speedPxPerSecond) {
        if (messages.isEmpty()) return@LaunchedEffect
        var index = lane % messages.size
        var first = true
        while (true) {
            val next = messages[index % messages.size]
            current = next
            val measured = textMeasurer.measure(
                text = AnnotatedString(next),
                style = style,
                softWrap = false,
                maxLines = 1,
            )
            val textWidthPx = measured.size.width.toFloat().coerceAtLeast(1f)
            x.snapTo(widthPx)
            if (first) {
                // 各轨道错峰进入，避免 6 条同时贴在一起出现。
                delay(180L + lane * 420L)
                first = false
            }
            val durationMs = (((widthPx + textWidthPx) / speedPxPerSecond) * 1000f)
                .roundToInt()
                .coerceAtLeast(1800)
            x.animateTo(
                targetValue = -textWidthPx,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            index = (index + 1) % messages.size
            delay(260L)
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth().height(DramaDetailTokens.DanmuLaneHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = current,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier
                .offset { IntOffset(x.value.roundToInt(), 0) }
                .wrapContentWidth(align = Alignment.Start, unbounded = true),
        )
    }
}

/** 评论纯文本：只做 HTML 实体/标签转文本，不改写评论内容。 */
internal fun ReaderComment.commentPlainText(): String = runCatching {
    Html.fromHtml(content, Html.FROM_HTML_MODE_LEGACY).toString()
}.getOrElse { content }.trim()

/** 把真实评论转成单行弹幕文本：去 HTML、折叠空白、超长截断（只影响展示，不伪造内容）。 */
private fun ReaderComment.toDanmuText(): String? {
    val clean = commentPlainText()
        .replace('\n', ' ')
        .replace('\r', ' ')
        .replace('\t', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
    if (clean.isEmpty()) return null
    return if (clean.length > DramaDetailTokens.DanmuMaxChars) {
        clean.take(DramaDetailTokens.DanmuMaxChars - 1) + "…"
    } else {
        clean
    }
}
