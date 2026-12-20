package com.maizll.leafcommunity.ui.reader

import androidx.compose.animation.core.animateDpAsState
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.decodeHtmlEntities
import com.maizll.leafcommunity.data.api.reader.ReaderPost
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 首屏图片比例未知时的占位比例（宽/高），加载成功后换成图片真实比例。 */
private const val GALLERY_FALLBACK_RATIO = 4f / 3f
private const val GALLERY_MIN_RATIO = 0.5f
private const val GALLERY_MAX_RATIO = 2.2f
private const val GALLERY_MAX_HEIGHT_FRACTION = 0.7f

/**
 * 帖子顶部沉浸式图片轮播（小红书式）。
 *
 * - 图片全宽；高度跟随 Coil 回调的真实图片比例（[ReaderGalleryImage] 的 onSize），
 *   最高不超过屏高的 70%，超高图片按 Crop 裁切，不再固定 1:1。
 * - 比例未知时先用 4:3 占位，加载完成后高度平滑过渡。
 * - 多图时右上角「1/N」计数胶囊、底部圆点；单图不显示浮层。
 * - 点击任意图片由调用方打开 [ReaderImageViewer] 全屏查看。
 */
@Composable
internal fun ReaderGallery(
    images: List<String>,
    onImageClick: (Int) -> Unit,
) {
    if (images.isEmpty()) return
    val pager = rememberPagerState(initialPage = 0, pageCount = { images.size })
    val ratios = remember(images) { mutableStateMapOf<Int, Float>() }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * GALLERY_MAX_HEIGHT_FRACTION

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        val ratio = (ratios[pager.currentPage] ?: GALLERY_FALLBACK_RATIO)
            .coerceIn(GALLERY_MIN_RATIO, GALLERY_MAX_RATIO)
        val targetHeight = minOf(maxWidth / ratio, maxHeight)
        val galleryHeight by animateDpAsState(
            targetValue = targetHeight,
            label = "readerGalleryHeight",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(galleryHeight),
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { page ->
                ReaderGalleryImage(
                    model = images[page],
                    contentDescription = "图片 ${page + 1}/${images.size}",
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onImageClick(page) },
                    contentScale = ContentScale.Crop,
                    background = McmColors.bg2,
                    onSize = { width, height ->
                        val r = width / height
                        if (r.isFinite() && r > 0f && ratios[page] != r) {
                            ratios[page] = r
                        }
                    },
                )
            }

            if (images.size > 1) {
                // 底部压一层很淡的渐变，白点才看得见
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x40000000)),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = McmSpace.s3),
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(images.size) { i ->
                        val active = i == pager.currentPage
                        Box(
                            modifier = Modifier
                                .size(if (active) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(
                                    Color.White.copy(alpha = if (active) 1f else 0.55f),
                                ),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(McmSpace.s3)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(Color(0x73000000))
                        .padding(horizontal = McmSpace.s2, vertical = 3.dp),
                ) {
                    Text(
                        text = "${pager.currentPage + 1}/${images.size}",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * 全屏看图（黑底）：左右滑切换图片，点击任意处 / 系统返回 / 右上角关闭按钮退出。
 * 用 Dialog 盖在阅读页之上，不影响原页面的图片轮播位置。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun ReaderImageViewer(
    images: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    if (images.isEmpty()) return
    val start = initialIndex.coerceIn(0, images.lastIndex)
    val pager = rememberPagerState(initialPage = start, pageCount = { images.size })
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val saveImage: (String) -> Unit = { raw ->
        val url = absoluteUrl(raw).trim()
        if (url.isBlank()) {
            toast.show("图片地址为空")
        } else {
            runCatching {
                val req = DownloadManager.Request(Uri.parse(url))
                    .setTitle("保存图片")
                    .setDescription("麦麦图片下载")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "maizll_${System.currentTimeMillis()}.jpg")
                context.getSystemService(DownloadManager::class.java)?.enqueue(req)
            }.onSuccess { toast.show("已开始下载图片") }
                .onFailure { toast.show("下载失败") }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                var zoom by remember(page) { mutableStateOf(1f) }
                val zoomState = rememberTransformableState { zoomChange, _, _ ->
                    zoom = (zoom * zoomChange).coerceIn(1f, 4f)
                }
                ReaderGalleryImage(
                    model = images[page],
                    contentDescription = "图片 ${page + 1}/${images.size}",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = zoom; scaleY = zoom }
                        .transformable(zoomState)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                            onLongClick = { saveImage(images[page]) },
                        ),
                    contentScale = ContentScale.Fit,
                    background = Color.Black,
                )
            }

            Text(
                text = "${pager.currentPage + 1} / ${images.size}",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = McmSpace.s3)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(Color(0x66000000))
                    .padding(horizontal = McmSpace.s3, vertical = 5.dp),
                fontSize = McmFont.f13,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = McmSpace.s2, end = McmSpace.s3)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ReaderIcons.Close,
                    contentDescription = "关闭",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * 阅读页图片：Coil 加载，加载/失败都是灰底占位；成功时把真实像素尺寸回调给调用方，
 * 轮播据此计算沉浸式高度。
 */
@Composable
internal fun ReaderGalleryImage(
    model: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    background: Color = McmColors.bg2,
    onSize: ((Float, Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resolved = remember(model) { absoluteUrl(model).trim() }

    Box(
        modifier = modifier.background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (resolved.isBlank()) {
            ReaderImageFail()
        } else {
            val request = remember(resolved) {
                ImageRequest.Builder(context)
                    .data(resolved)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
                loading = { },
                error = { ReaderImageFail() },
                success = { SubcomposeAsyncImageContent() },
                onSuccess = { state ->
                    val size = state.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) {
                        onSize?.invoke(size.width, size.height)
                    }
                },
            )
        }
    }
}

@Composable
private fun ReaderImageFail() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = McmIcons.Image,
            contentDescription = null,
            tint = Color(0xFFB6BAC2),
            modifier = Modifier.size(44.dp),
        )
    }
}

/**
 * 从详情数据里取轮播图，优先级与 H5（r.images || r.img_list || r.pics || r.gallery）一致：
 *   1. raw 里的 images / img_list / pics / gallery 数组（元素可为字符串或 {url}）
 *   2. 正文 content 里的 <img src>（后端 get_post 不保证给 images）
 *   3. 都没有才退回 cover
 * 全是只读解析，不动 data 层的模型与接口。
 */
internal fun readerImages(post: ReaderPost): List<String> {
    val out = ArrayList<String>()
    val raw = post.raw
    val arr = raw.optJSONArray("images")
        ?: raw.optJSONArray("img_list")
        ?: raw.optJSONArray("pics")
        ?: raw.optJSONArray("gallery")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            val s = when (v) {
                is String -> v
                is org.json.JSONObject -> v.optString("url").ifBlank { v.optString("src") }
                else -> ""
            }
            if (s.isNotBlank()) out.add(s)
        }
    }
    if (out.isEmpty()) {
        // 逐张 <img> 取属性：子比正文里的图可能是懒加载（data-src / data-original），
        // 直接正则抓 src= 会抓到空占位。优先 data-src → data-original → src。
        val tagRe = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
        val attrRe = Regex("""(data-src|data-original|src)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        tagRe.findAll(post.content).forEach { tag ->
            val attrs = attrRe.findAll(tag.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
            val rawUrl = attrs["data-src"] ?: attrs["data-original"] ?: attrs["src"] ?: ""
            val s = decodeHtmlEntities(rawUrl)
            if (s.isNotBlank() && !s.startsWith("data:")) out.add(s)
        }
    }
    // cover 作为第一张（若正文/数组里还没有它）
    val cover = post.cover.trim()
    if (cover.isNotEmpty() && out.none { it == cover }) {
        out.add(0, cover)
    }
    return out.distinct()
}
