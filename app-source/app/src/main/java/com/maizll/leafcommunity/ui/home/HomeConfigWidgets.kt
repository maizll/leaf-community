package com.maizll.leafcommunity.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.AppNotice
import com.maizll.leafcommunity.data.AppSlide
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.delay

/** 首页顶栏：品牌名（theme.brandName）+ 搜索入口。频道条关闭时也保留这一行。 */
@Composable
fun HomeTopBar(
    brandName: String,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(McmSize.homeTabs)
            .background(McmColors.bg2)
            .padding(start = McmSpace.gutter, end = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = brandName,
            modifier = Modifier.weight(1f),
            fontSize = McmFont.f18,
            lineHeight = McmFont.f18 * 1.3f,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(McmSize.iconBtn)
                .clip(CircleShape)
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Search,
                contentDescription = "搜索",
                tint = McmColors.text,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** 首页公告条：品牌浅底，有 url 时整条可点，右侧可关闭。 */
@Composable
fun HomeNoticeBar(
    notice: AppNotice,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val clickable = notice.url.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s1)
            .clip(RoundedCornerShape(McmRadius.sm))
            .background(McmColors.brandSoft)
            .clickable(enabled = clickable) { openConfigUrl(context, notice.url, toast::show) }
            .padding(start = McmSpace.s3, end = McmSpace.s1, top = McmSpace.s2, bottom = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "公告",
            fontSize = McmFont.f11,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.brandTextOnSoft,
            maxLines = 1,
        )
        Spacer(Modifier.width(McmSpace.s2))
        Text(
            text = notice.text,
            modifier = Modifier.weight(1f),
            fontSize = McmFont.f13,
            lineHeight = McmFont.f13 * 1.35f,
            color = McmColors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Close,
                contentDescription = "关闭公告",
                tint = McmColors.text3,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * 配置驱动的轮播（首页 banner / 商城 shopSlides 共用）。
 * HorizontalPager + 4 秒自动轮播 + 圆点；空列表不渲染（不占位）。
 * 点击整页按 slide.url 打开外部浏览器。
 */
@Composable
fun McmBannerCarousel(
    slides: List<AppSlide>,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 2.2f,
) {
    if (slides.isEmpty()) return
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val cfg by AppConfig.state.collectAsState()
    // 轮播高度比例（后台「轮播设置 → 轮播高度比例」；未配置时沿用调用方给的默认 2.2:1）
    val ratio = when (cfg.bannerRatio) {
        "16:9" -> 16f / 9f
        "4:3" -> 4f / 3f
        "3:1" -> 3f
        else -> aspectRatio
    }
    val pagerState = rememberPagerState(pageCount = { slides.size })

    LaunchedEffect(slides.size, cfg.bannerAutoplay) {
        if (slides.size <= 1 || !cfg.bannerAutoplay) return@LaunchedEffect
        while (true) {
            delay(4000)
            val next = (pagerState.currentPage + 1) % slides.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val slide = slides[page]
            McmPressable(
                onClick = { openConfigUrl(context, slide.url, toast::show) },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio),
                shape = RoundedCornerShape(McmRadius.md),
                scaleOnPress = true,
            ) {
                McmImage(
                    model = slide.img,
                    contentDescription = slide.text.ifBlank { "轮播图" },
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(McmRadius.md),
                    background = McmColors.bg2,
                )
                if (slide.text.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x99000000)),
                                ),
                            )
                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                    ) {
                        Text(
                            text = slide.text,
                            fontSize = McmFont.f13,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (slides.size > 1 && cfg.bannerDots) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = McmSpace.s3, bottom = McmSpace.s2),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(slides.size) { index ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (active) 6.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (active) McmColors.brand else Color.White.copy(alpha = 0.7f)),
                    )
                }
            }
        }
    }
}

/** 打开配置里的外链（仅 http/https），失败给轻提示；空链接直接忽略。 */
fun openConfigUrl(context: Context, url: String, toast: (String) -> Unit) {
    val target = url.trim()
    if (target.isBlank()) return
    if (!target.startsWith("http://", ignoreCase = true) && !target.startsWith("https://", ignoreCase = true)) {
        toast("链接格式不正确")
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
    } catch (_: Exception) {
        toast("打开链接失败")
    }
}
