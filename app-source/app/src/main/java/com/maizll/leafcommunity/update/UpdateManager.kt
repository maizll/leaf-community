package com.maizll.leafcommunity.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import com.maizll.leafcommunity.data.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * 原生版在线更新：检查 → DownloadManager 下载 → 调起系统安装器。
 *
 * - 检查接口：`mobile_community_check_update`（游客可访问），字段取 `data.update.apk`。
 * - 下载目录：`getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)`，无需存储权限。
 * - 安装器：自写 [ApkProvider] 共享 APK，不新增 AndroidX 依赖。
 * - 提示去重：SharedPreferences 的 `last_prompted_code` 记录已经提示过的 versionCode；
 *   自动检查只对"比当前版本新且未提示过"的版本弹窗，手动检查不受该记录限制。
 */
object UpdateManager {

    const val CHECK_ACTION = "mobile_community_check_update"
    const val APK_MIME = "application/vnd.android.package-archive"

    private const val PREFS_NAME = "mcm_update"
    private const val KEY_LAST_PROMPTED_CODE = "last_prompted_code"
    private const val APK_FILE_PREFIX = "leaf-community-update-"

    private val _pendingUpdate = MutableStateFlow<UpdateInfo?>(null)
    val pendingUpdate: StateFlow<UpdateInfo?> = _pendingUpdate.asStateFlow()

    @Volatile
    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    private var activeDownloadId: Long = -1L
    private var activeVersionCode: Long = 0L
    private var activeVersionName: String = ""
    private var activeUrls: List<String> = emptyList()
    private var activeUrlIndex: Int = 0
    private var activeFileName: String = ""
    private var pendingInstallFile: File? = null

    /** Activity 启动时调用一次；幂等。动态注册下载完成广播。 */
    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id < 0L || id != activeDownloadId) return
                handleDownloadComplete(app, id)
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                app.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {
            // 注册失败时 onResume 的 resumePending 仍会查询下载状态兜底
        }
    }

    /** 当前安装包的 versionCode；API 28+ 用 longVersionCode，低版本走兼容分支。 */
    @Suppress("DEPRECATION")
    fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    fun currentVersionName(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")

    /**
     * 检查更新。
     *
     * @param auto true 为启动自动检查：已提示过的版本会返回 [UpdateCheckResult.AlreadyPrompted]
     *             且不弹窗；false 为设置页手动检查，不受历史提示记录影响。
     */
    suspend fun check(auto: Boolean): UpdateCheckResult {
        val context = appContext ?: return UpdateCheckResult.Failed
        val info = try {
            fetchLatest()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return UpdateCheckResult.Failed
        }

        if (info.versionCode <= currentVersionCode(context)) return UpdateCheckResult.UpToDate
        if (info.downloadUrls.isEmpty()) return UpdateCheckResult.Failed

        if (auto) {
            if (hasPrompted(info.versionCode)) return UpdateCheckResult.AlreadyPrompted
            markPrompted(info.versionCode)
        }

        _pendingUpdate.value = info
        return UpdateCheckResult.Available(info)
    }

    /** 用户稍后 / 关闭弹窗 / 开始更新后调用：记录该版本已提示，并清掉待展示更新。 */
    fun dismissPrompt(versionCode: Long? = null) {
        val code = versionCode ?: _pendingUpdate.value?.versionCode ?: return
        markPrompted(code)
        _pendingUpdate.value = null
    }

    /**
     * 点击「立即更新」。先检查安装未知应用权限；无权限时跳到系统设置并返回 false（弹窗保留）。
     * 下载采用 DownloadManager，失败时按 [UpdateInfo.downloadUrls] 顺序自动换源。
     */
    fun startDownload(context: Context, info: UpdateInfo): Boolean {
        init(context)
        val app = context.applicationContext
        if (info.downloadUrls.isEmpty()) {
            Toast.makeText(app, "下载失败，请重试", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!ensureInstallPermission(context)) return false

        if (isDownloadRunning(app) && activeVersionCode == info.versionCode) {
            Toast.makeText(app, "正在下载新版本，请稍候", Toast.LENGTH_SHORT).show()
            return true
        }

        return try {
            beginDownload(app, info, 0)
            Toast.makeText(app, "开始下载新版本，完成后自动安装", Toast.LENGTH_SHORT).show()
            true
        } catch (_: Exception) {
            Toast.makeText(app, "下载失败，请重试", Toast.LENGTH_SHORT).show()
            false
        }
    }

    /**
     * Activity.onResume 调用：
     * 1) 若已下载完成但当时缺少安装权限，授权返回后自动继续调起安装器；
     * 2) 查询当前下载任务，广播丢失时兜底处理成功/失败。
     */
    fun resumePending(context: Context) {
        init(context)
        val app = context.applicationContext
        retryPendingInstall(context)

        val id = activeDownloadId
        if (id < 0L) return
        val status = queryStatus(app, id) ?: return
        if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
            handleDownloadComplete(app, id)
        }
    }

    private suspend fun fetchLatest(): UpdateInfo {
        val envelope = ApiClient.post(CHECK_ACTION)
        val payload = envelope.data.firstOrNull() ?: error("更新接口 data 为空")
        val apk = payload.optJSONObject("update")?.optJSONObject("apk") ?: error("缺少 data.update.apk")
        val versionCode = apk.optLong("versionCode", 0L)
        if (versionCode <= 0L) error("缺少有效的 versionCode")

        val versionName = apk.optString("versionName").trim()
            .ifBlank { payload.optString("apkVer").trim() }
            .ifBlank { versionCode.toString() }

        val urls = LinkedHashSet<String>()
        val primary = apk.optString("url").trim()
        if (isHttpUrl(primary)) urls.add(primary)
        apk.optJSONArray("urls")?.let { array ->
            for (i in 0 until array.length()) {
                val url = array.optString(i).trim()
                if (isHttpUrl(url)) urls.add(url)
            }
        }

        return UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            changelog = apk.optString("changelog").trim(),
            downloadUrls = urls.toList(),
        )
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    private fun hasPrompted(versionCode: Long): Boolean =
        (prefs?.getLong(KEY_LAST_PROMPTED_CODE, 0L) ?: 0L) >= versionCode

    private fun markPrompted(versionCode: Long) {
        val sp = prefs ?: return
        if (sp.getLong(KEY_LAST_PROMPTED_CODE, 0L) >= versionCode) return
        sp.edit().putLong(KEY_LAST_PROMPTED_CODE, versionCode).apply()
    }

    /** API 26+ 检查「安装未知应用」权限；没有则跳转当前 App 的授权页。 */
    private fun ensureInstallPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        if (context.packageManager.canRequestPackageInstalls()) return true
        openInstallPermissionSettings(context)
        return false
    }

    private fun openInstallPermissionSettings(context: Context) {
        val app = context.applicationContext
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (_: Exception) {
            try {
                app.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
                // 打不开设置页时仍给出提示，由用户稍后重试
            }
        }
        Toast.makeText(app, "请允许安装未知应用后重试", Toast.LENGTH_LONG).show()
    }

    @Synchronized
    private fun beginDownload(context: Context, info: UpdateInfo, index: Int) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: error("DownloadManager unavailable")
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: error("download dir unavailable")
        if (!dir.exists() && !dir.mkdirs()) error("create download dir failed")

        val fileName = "$APK_FILE_PREFIX${info.versionCode}.apk"
        // 换源或重试时先清掉同名旧文件，否则 DownloadManager 可能报文件已存在。
        dir.listFiles()
            ?.filter { it.name.startsWith(APK_FILE_PREFIX) }
            ?.forEach { runCatching { it.delete() } }

        val target = File(dir, fileName)
        if (target.exists() && !target.delete()) error("remove stale apk failed")

        val request = DownloadManager.Request(Uri.parse(info.downloadUrls[index])).apply {
            setTitle("麦麦 ${info.versionName}")
            setDescription("正在下载新版本")
            setMimeType(APK_MIME)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(false)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        }
        val id = dm.enqueue(request)
        activeDownloadId = id
        activeVersionCode = info.versionCode
        activeVersionName = info.versionName
        activeUrls = info.downloadUrls
        activeUrlIndex = index
        activeFileName = fileName
        pendingInstallFile = null
    }

    private fun isDownloadRunning(context: Context): Boolean {
        val id = activeDownloadId
        if (id < 0L) return false
        val status = queryStatus(context, id) ?: return false
        return status == DownloadManager.STATUS_PENDING ||
            status == DownloadManager.STATUS_RUNNING ||
            status == DownloadManager.STATUS_PAUSED
    }

    private fun queryStatus(context: Context, id: Long): Int? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val cursor: Cursor = dm.query(DownloadManager.Query().setFilterById(id)) ?: return null
        return cursor.use {
            if (!it.moveToFirst()) return@use null
            val index = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (index < 0) null else it.getInt(index)
        }
    }

    @Synchronized
    private fun handleDownloadComplete(context: Context, downloadId: Long) {
        if (downloadId != activeDownloadId) return
        when (queryStatus(context, downloadId)) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                val file = currentApkFile(context)
                if (file == null || !looksLikeApk(file)) {
                    tryNextUrlOrFail(context)
                    return
                }
                // 权限缺失时内部会保留文件给 onResume 授权后重试；成功或失败都结束本次任务记录。
                launchInstaller(context, file)
                clearActiveDownload()
            }
            DownloadManager.STATUS_FAILED -> tryNextUrlOrFail(context)
            else -> Unit
        }
    }

    private fun currentApkFile(context: Context): File? {
        val name = activeFileName
        if (name.isBlank()) return null
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(dir, name)
    }

    /** 有些下载源失败时仍返回 200 HTML，这里做最小 APK/ZIP 头校验，避免把错误页交给安装器。 */
    private fun looksLikeApk(file: File): Boolean {
        if (!file.isFile || file.length() < 1024L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                input.read(header) == 4 &&
                    header[0] == 'P'.code.toByte() &&
                    header[1] == 'K'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun tryNextUrlOrFail(context: Context) {
        val nextIndex = activeUrlIndex + 1
        if (nextIndex < activeUrls.size) {
            val info = UpdateInfo(
                versionCode = activeVersionCode,
                versionName = activeVersionName,
                changelog = "",
                downloadUrls = activeUrls,
            )
            try {
                beginDownload(context, info, nextIndex)
                Toast.makeText(context, "下载源切换，继续下载", Toast.LENGTH_SHORT).show()
                return
            } catch (_: Exception) {
                // 继续走失败提示
            }
        }
        Toast.makeText(context, "下载失败，请重试", Toast.LENGTH_SHORT).show()
        clearActiveDownload()
    }

    /**
     * 调起系统安装器。未知来源权限缺失时跳授权页并记住已下载文件，
     * 用户返回 App 后由 [resumePending] 自动继续安装。
     */
    private fun launchInstaller(context: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            pendingInstallFile = file
            openInstallPermissionSettings(context)
            return false
        }

        pendingInstallFile = null
        val uri = Uri.parse("content://${ApkProvider.AUTHORITY}/${Uri.encode(file.name)}")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Toast.makeText(context, "下载完成，请确认安装", Toast.LENGTH_LONG).show()
            true
        } catch (_: Exception) {
            Toast.makeText(context, "自动安装失败，请重试", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun retryPendingInstall(context: Context) {
        val file = pendingInstallFile ?: return
        if (!file.isFile) {
            pendingInstallFile = null
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return
        }
        pendingInstallFile = null
        launchInstaller(context, file)
    }

    private fun clearActiveDownload() {
        activeDownloadId = -1L
        activeVersionCode = 0L
        activeVersionName = ""
        activeUrls = emptyList()
        activeUrlIndex = 0
        activeFileName = ""
    }
}
