package com.maizll.leafcommunity.update

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * 在线更新专用 ContentProvider：把 App 私有外部下载目录里的 APK 以 content:// 交给系统安装器。
 *
 * Android 7.0（API 24）起安装器不再接受 file:// Uri，因此这里自己实现一个最小的只读 Provider，
 * 不依赖 AndroidX FileProvider，也不需要新增依赖。只允许读取
 * `getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)` 下的 APK 文件。
 */
class ApkProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.maizll.leafcommunity.apkprovider"
        private const val APK_MIME = "application/vnd.android.package-archive"
    }

    override fun onCreate(): Boolean = true

    private fun resolve(uri: Uri): File {
        if (uri.authority != AUTHORITY) throw FileNotFoundException("bad authority")
        val name = uri.lastPathSegment
        if (name.isNullOrBlank() || name.contains("..") || name.contains('/') || name.contains('\\')) {
            throw FileNotFoundException("bad path")
        }
        val ctx = context ?: throw FileNotFoundException("no context")
        val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw FileNotFoundException("download dir unavailable")
        val canonicalDir = dir.canonicalFile
        val file = File(canonicalDir, name).canonicalFile
        if (file.parentFile != canonicalDir) throw FileNotFoundException("bad path")
        if (!file.isFile) throw FileNotFoundException("not found: $name")
        return file
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        // 无论调用方请求何种模式，都只以只读方式打开
        ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY)

    override fun getType(uri: Uri): String =
        if (uri.lastPathSegment?.endsWith(".png", ignoreCase = true) == true) "image/png" else APK_MIME

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
