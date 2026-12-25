package com.maizll.leafcommunity.ui.reader

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import com.maizll.leafcommunity.data.api.reader.PosterInfo
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * 分享长图（get_poster）：用站点下发的标题/封面/摘要/站点/作者/二维码离线合成一张 1080 宽的长图，
 * 支持保存到相册（API 29+ 走 MediaStore；24~28 写 App 专属图片目录）与系统分享（content:// 只读 Provider）。
 */
@Composable
fun PosterScreen(postId: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<PosterInfo?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(postId, reload) {
        loading = true
        error = null
        try {
            val p = ReaderApi.getPoster(postId)
            val b = withContext(Dispatchers.IO) { buildPosterBitmap(context, p) }
            info = p
            bitmap = b
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "生成长图失败" } ?: "生成长图失败"
        } finally {
            loading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val b = bitmap
            when {
                loading -> StateView(StateUi.Loading)
                error != null && b == null -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reload++ })
                b != null -> Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = "分享长图",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(McmSpace.gutter),
                    contentScale = ContentScale.Fit,
                )
                else -> StateView(StateUi.Empty("暂无可分享内容"))
            }
        }
        val b = bitmap
        val i = info
        if (b != null && i != null) {
            // 底部固定 48dp 操作条：次操作文字按钮（保存）+ 唯一主按钮（分享长图）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                TextButton(
                    onClick = {
                        val ok = withContextSync { savePoster(context, b, postId) }
                        toast.show(if (ok) "已保存到相册" else "保存失败")
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("保存图片", fontSize = McmFont.f15, fontWeight = FontWeight.Medium, color = McmColors.brandText)
                }
                Button(
                    onClick = { sharePoster(context, b, postId, i.url) },
                    shape = RoundedCornerShape(McmRadius.full),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brandFill,
                        contentColor = McmColors.onBrand,
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) { Text("分享长图", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** 同步执行（保存/分享都是短任务；Compose 事件回调里不便挂起，直接用当前线程）。 */
private fun <T> withContextSync(block: () -> T): T = block()

/* ───────────────────────────── 长图合成 ───────────────────────────── */

private suspend fun buildPosterBitmap(context: Context, p: PosterInfo): Bitmap {
    val w = 1080
    val pad = 64f
    // 封面：Coil 拿 drawable → Bitmap（失败则用品牌色块兜底）
    var cover: Bitmap? = null
    if (p.cover.isNotBlank()) {
        cover = runCatching {
            val req = ImageRequest.Builder(context)
                .data(p.cover)
                .size(w, w)
                .allowHardware(false)
                .build()
            context.imageLoader.execute(req).drawable?.toBitmap()
        }.getOrNull()
    }

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16181C.toInt()
        textSize = 56f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6E747C.toInt()
        textSize = 34f
    }
    val titleLines = wrapText(p.title.ifBlank { "分享" }, titlePaint, w - pad * 2, 3)
    val descLines = wrapText(p.desc, descPaint, w - pad * 2, 4)

    val coverH = 760f
    val titleTop = coverH + 76f
    val titleLineH = 78f
    val descTop = titleTop + titleLines.size * titleLineH + 20f
    val descLineH = 52f
    val dividerY = descTop + descLines.size * descLineH + 40f
    val bottomH = 330f
    val h = (dividerY + bottomH + pad / 2).roundToInt().coerceAtLeast(1400)

    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(android.graphics.Color.WHITE)

    // 封面（居中裁剪铺满 1080×760）
    if (cover != null) {
        val dst = RectF(0f, 0f, w.toFloat(), coverH)
        val sw = cover.width.toFloat()
        val sh = cover.height.toFloat()
        val target = dst.width() / dst.height()
        val src = if (sw / sh > target) {
            val cw = sh * target
            Rect(((sw - cw) / 2f).toInt(), 0, ((sw + cw) / 2f).toInt(), sh.toInt())
        } else {
            val ch = sw / target
            Rect(0, ((sh - ch) / 2f).toInt(), sw.toInt(), ((sh + ch) / 2f).toInt())
        }
        c.drawBitmap(cover, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    } else {
        c.drawRect(0f, 0f, w.toFloat(), coverH, Paint().apply { color = 0xFFFF2442.toInt() })
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(p.site.ifBlank { "分享" }, pad, coverH / 2f + 20f, tp)
    }

    var y = titleTop
    titleLines.forEach { line -> c.drawText(line, pad, y, titlePaint); y += titleLineH }
    y = descTop
    descLines.forEach { line -> c.drawText(line, pad, y, descPaint); y += descLineH }

    c.drawLine(pad, dividerY, w - pad, dividerY, Paint().apply { color = 0xFFEBEDF0.toInt(); strokeWidth = 2f })

    // 右下二维码（主题 zib_get_qrcode_base64，可能带 data: 前缀）
    val qrSize = 240f
    val qrLeft = w - pad - qrSize
    val qrTop = dividerY + (bottomH - qrSize) / 2f - 8f
    val qr = decodeQr(p.qrcode)
    if (qr != null) {
        c.drawBitmap(qr, null as android.graphics.Rect?, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    val sitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16181C.toInt()
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8D939B.toInt()
        textSize = 30f
    }
    val leftMax = qrLeft - pad - 24f
    var ly = dividerY + 96f
    c.drawText(ellipsize(p.site.ifBlank { "分享" }, sitePaint, leftMax), pad, ly, sitePaint)
    ly += 64f
    if (p.author.isNotBlank()) {
        c.drawText(ellipsize("@" + p.author, smallPaint, leftMax), pad, ly, smallPaint)
        ly += 50f
    }
    c.drawText("长按识别二维码 查看全文", pad, ly, smallPaint)
    return bmp
}

private fun decodeQr(b64: String): Bitmap? {
    val raw = b64.trim()
    if (raw.isEmpty()) return null
    return runCatching {
        val data = raw.substringAfter("base64,", raw)
        val bytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

/** 简单按宽度折行（中文按字折；最多 maxLines 行，超出以省略号结尾）。 */
private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
    if (text.isBlank()) return emptyList()
    val out = ArrayList<String>()
    val sb = StringBuilder()
    for (ch in text) {
        if (ch == '\n') {
            if (sb.isNotEmpty()) { out.add(sb.toString()); sb.setLength(0) }
            if (out.size >= maxLines) break
            continue
        }
        if (paint.measureText(sb.toString() + ch) > maxWidth && sb.isNotEmpty()) {
            out.add(sb.toString())
            sb.setLength(0)
            if (out.size >= maxLines) break
        }
        sb.append(ch)
    }
    if (out.size < maxLines && sb.isNotEmpty()) out.add(sb.toString())
    if (out.size > maxLines) out.subList(0, maxLines).toMutableList().also { out.clear(); out.addAll(it) }
    if (out.size == maxLines) {
        val last = out[maxLines - 1]
        if (ellipsize(last, paint, maxWidth).length < last.length) {
            out[maxLines - 1] = ellipsize(last + "…", paint, maxWidth)
        }
    }
    return out
}

private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var s = text
    while (s.length > 1 && paint.measureText(s + "…") > maxWidth) {
        s = s.dropLast(1)
    }
    return s + "…"
}

/* ───────────────────────────── 保存 / 分享 ───────────────────────────── */

private fun savePoster(context: Context, bmp: Bitmap, postId: Long): Boolean = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "maimai_poster_$postId.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Maimai")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            false
        }
    } else {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        FileOutputStream(File(dir, "poster_$postId.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        true
    }
} catch (_: Exception) {
    false
}

private fun sharePoster(context: Context, bmp: Bitmap, postId: Long, url: String) {
    runCatching {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        FileOutputStream(File(dir, "poster_$postId.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = Uri.parse("content://com.maizll.leafcommunity.apkprovider/poster_$postId.png")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, url)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享长图"))
    }
}
