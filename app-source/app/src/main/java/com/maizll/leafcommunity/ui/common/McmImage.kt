package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSize

/**
 * Coil 图片封装：加载中/失败都显示灰底占位，不出现裂图。
 *
 * 对齐 H5 mcm.js lazyLoad()：内容图失败 → 灰底 (#f5f6f8) + 描边图片图标 (#b6bac2)，
 * 占位由 CSS .mcm-cover-fail 负责；这里用 Compose 画同一套视觉。
 * 头像走 [McmAvatar] 的首字母色块兜底（对应 H5 letterAvatar）。
 *
 * @param model      String（自动补全 // 协议相对地址）或任意 Coil 支持的数据
 * @param modifier   尺寸/定位；内部会 clip(shape) 并铺背景
 * @param shape      裁剪形状，默认直角
 * @param background 占位底色（卡片封面 bg2；头像用 brandSoft）
 * @param errorPlaceholder 失败/空地址时的占位内容，默认是灰底图片图标
 */
@Composable
fun McmImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = RectangleShape,
    background: Color = McmColors.bg2,
    errorPlaceholder: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val resolved: Any? = when (model) {
        null -> null
        is String -> absoluteUrl(model).ifBlank { null }
        else -> model
    }
    val failContent: @Composable () -> Unit = {
        if (errorPlaceholder != null) errorPlaceholder() else DefaultImageFail()
    }

    Box(modifier = modifier.clip(shape).background(background)) {
        if (resolved == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { failContent() }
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
                error = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { failContent() }
                },
                success = { SubcomposeAsyncImageContent() },
            )
        }
    }
}

@Composable
private fun DefaultImageFail() {
    Icon(
        imageVector = McmIcons.Image,
        contentDescription = null,
        tint = Color(0xFFB6BAC2),
        modifier = Modifier.size(48.dp),
    )
}

/**
 * 头像：圆形图片；空地址或加载失败时退回首字母色块（H5 letterAvatar 的移动端简化版）。
 */
@Composable
fun McmAvatar(
    url: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = McmSize.avatar,
) {
    val letter = name.trim().firstOrNull()?.toString() ?: "?"
    // 首字母要跟着头像尺寸缩：瀑布流卡片作者头像是 16dp，沿用 14sp 会被裁掉
    val letterSize = when {
        size <= 18.dp -> McmFont.f11
        size <= 26.dp -> McmFont.f12
        else -> McmFont.f14
    }
    McmImage(
        model = url,
        contentDescription = name,
        modifier = modifier.size(size),
        contentScale = ContentScale.Crop,
        shape = CircleShape,
        background = McmColors.brandSoft,
        errorPlaceholder = {
            Text(
                text = letter,
                fontSize = letterSize,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.brandTextOnSoft,
            )
        },
    )
}
