package com.maizll.leafcommunity.update

import android.app.ActivityManager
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
import android.util.Log
import android.widget.Toast
import com.maizll.leafcommunity.data.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File

/** 在线更新的下载状态，供更新弹窗与设置页展示。 */
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState

    data class Downloading(
        val bytes: Long = 0L,
        val total: Long = 0L,
        val sourceIndex: Int = 0,
        val sourceCount: Int = 0,
        /** 当前下载源已经失败的次数（0 表示首次尝试）。 */
        val attempt: Int = 0,
        val note: String = "",
    ) : UpdateDownloadState {
        /** 0-100；总大小未知（total<=0）时为 -1。 */
        val percent: Int
            get() = if (total > 0L) {
                ((bytes.coerceAtLeast(0L) * 100L) / total).toInt().coerceIn(0, 100)
            } else {
                -1
            }
    }

    data class Failed(val reason: String, val triedSources: Int = 0) : UpdateDownloadState

    data object Installing : UpdateDownloadState

    data object Done : UpdateDownloadState
}

/**
 * 原生版在线更新：检查 → DownloadManager 下载 → 校验 → 调起系统安装器。
 *
 * - 检查接口：`mobile_community_check_update`（游客可访问），字段取 `data.update.apk`。
 * - 下载源：`data.update.apk.urls` 的顺序（站内代理在最前），去重后依次使用。
 * - 下载目录：`getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)`，无需存储权限。
 * - 下载状态持久化：活动下载的 id / 版本 / 源列表 / 当前源 / 重试次数 / 文件名 /
 *   待安装文件都写入 SharedPreferences（[PREFS_NAME]），进程被杀后 [init]/[resumePending]
 *   可恢复并继续查询、校验、拉起安装器。
 * - 失败策略：同一源失败先退避重试（1s / 3s，最多 2 次），再切换下一个源；每个源的失败
 *   原因记录到日志与 SharedPreferences。
 * - 校验：`PackageManager.getPackageArchiveInfo` 校验包名与版本号，不通过就删除并换源。
 * - 安装：普通 App 无法静默安装，安装器由系统弹出、用户点一次确认；安装器调起后关闭弹窗。
 *   已下载且校验通过的同版本 APK 会被复用，避免用户取消安装后重复下载。
 * - 提示去重：SharedPreferences 的 `last_prompted_code` 记录已经提示过的 versionCode；
 *   自动检查只对"比当前版本新且未提示过"的版本弹窗，手动检查不受该记录限制。
 */
object UpdateManager {

    const val CHECK_ACTION = "mobile_community_check_update"
    const val APK_MIME = "application/vnd.android.package-archive"

    private const val TAG = "UpdateManager"
    private const val PREFS_NAME = "mcm_update"
    private const val KEY_LAST_PROMPTED_CODE = "last_prompted_code"
    private const val APK_FILE_PREFIX = "leaf-community-update-"

    private const val KEY_ACTIVE_ID = "active_download_id"
    private const val KEY_ACTIVE_VERSION_CODE = "active_version_code"
    private const val KEY_ACTIVE_VERSION_NAME = "active_version_name"
    private const val KEY_ACTIVE_URLS = "active_urls"
    private const val KEY_ACTIVE_URL_INDEX = "active_url_index"
    private const val KEY_ACTIVE_ATTEMPT = "active_attempt"
    private const val KEY_ACTIVE_FILE_NAME = "active_file_name"
    private const val KEY_PENDING_INSTALL_FILE = "pending_install_file"
    private const val KEY_INSTALL_TARGET_CODE = "install_target_code"
    private const val KEY_LAST_FAILURE = "last_failure_reason"
    private const val KEY_SOURCE_FAILURES = "source_failures"

    /** 同一个下载源最多重试 2 次（第 1 次 1s，第 2 次 3s），之后切换下一个源。 */
    private const val MAX_RETRIES_PER_SOURCE = 2
    private val RETRY_DELAYS_MS = longArrayOf(1_000L, 3_000L)

    private val _pendingUpdate = MutableStateFlow<UpdateInfo?>(null)
    val pendingUpdate: StateFlow<UpdateInfo?> = _pendingUpdate.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var retryJob: Job? = null

    private var activeDownloadId: Long = -1L
    private var activeVersionCode: Long = 0L
    private var activeVersionName: String = ""
    private var activeUrls: List<String> = emptyList()
    private var activeUrlIndex: Int = 0
    private var activeAttempt: Int = 0
    private var activeFileName: String = ""

    /** 已下载完成、等待/已经交给系统安装器的文件名（相对下载目录），可能为空。 */
    private var pendingInstallFileName: String = ""

    /** 交给安装器/等待安装结果的 versionCode；用于检测升级完成与关闭弹窗。 */
    private var installTargetCode: Long = 0L

    private var lastFailureReason: String = ""
    private val sourceFailures = mutableListOf<String>()

    /** 手动重试时允许在最后一个源失败后回到第一个源再试一轮（避免一直卡在末尾的源）。 */
    private var wrapToStartOnSwitch: Boolean = false

    /** Activity 启动时调用一次；幂等。恢复持久化下载状态并注册下载完成广播。 */
    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        restoreActive()
        checkUpgradeCompleted(app)
        if (activeVersionCode > 0L && activeDownloadId < 0L && lastFailureReason.isNotBlank() &&
            currentVersionCode(app) < activeVersionCode
        ) {
            _downloadState.value = UpdateDownloadState.Failed(lastFailureReason, activeUrls.size)
        }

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
            // 注册失败时由前台轮询 refresh() / onResume 的 resumePending() 兜底
        }

        // 进程重建后若还有活动下载，立即查询一次恢复进度（完成/失败也会在这里处理）
        refresh(app)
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

        // 换了新版本就清掉上一个版本的失败/完成状态；同一版本保留失败原因供弹窗展示与重试
        if (activeVersionCode != info.versionCode && _downloadState.value !is UpdateDownloadState.Downloading) {
            _downloadState.value = UpdateDownloadState.Idle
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
     * 已有校验通过的同版本 APK 时跳过下载、直接调起安装器；否则按 [UpdateInfo.downloadUrls]
     * 顺序下载，失败时退避重试并自动换源。
     */
    @Synchronized
    fun startDownload(context: Context, info: UpdateInfo): Boolean {
        init(context)
        val app = context.applicationContext
        if (info.downloadUrls.isEmpty()) {
            markFailed("没有可用的下载源，请稍后重试", 0)
            Toast.makeText(app, "下载失败，请重试", Toast.LENGTH_SHORT).show()
            return false
        }

        if (isDownloadRunning(app) && activeVersionCode == info.versionCode) {
            Toast.makeText(app, "正在下载新版本，请稍候", Toast.LENGTH_SHORT).show()
            return true
        }

        retryJob?.cancel()
        retryJob = null

        // 已有同版本、校验通过的 APK（用户上次取消了安装）：直接再次调起安装器，不重复下载
        val existing = existingApk(app, info.versionCode)
        if (existing != null) {
            val problem = verifyApk(app, existing, info.versionCode)
            if (problem == null) {
                installTargetCode = info.versionCode
                if (!ensureInstallPermission(context)) {
                    pendingInstallFileName = existing.name
                    persistActive()
                    return false
                }
                val launched = launchInstaller(app, existing)
                if (launched) {
                    _downloadState.value = UpdateDownloadState.Installing
                    dismissPrompt(info.versionCode)
                    clearActiveDownload()
                    return true
                }
                markFailed(
                    if (canInstallPackages(app)) "无法调起系统安装器，请重试" else "需要允许安装未知应用后继续安装",
                    0,
                )
                return false
            }
            // 旧文件校验不通过，删掉后重新下载
            runCatching { existing.delete() }
        }

        if (!ensureInstallPermission(context)) return false

        // 旧版本的下载还在跑（下载期间后台又发了新版本）：先停掉旧任务，避免两个下载抢同一个目录
        val staleId = activeDownloadId
        if (staleId >= 0L && activeVersionCode != info.versionCode) {
            runCatching {
                (app.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager)?.remove(staleId)
            }
            activeDownloadId = -1L
            persistActive()
        }

        // 同一版本失败后手动重试：从最后失败的下载源继续，走完末尾后再绕回第一个源试一轮
        val retrying = activeVersionCode == info.versionCode &&
            activeUrls == info.downloadUrls &&
            _downloadState.value is UpdateDownloadState.Failed
        val startIndex = if (retrying) {
            activeUrlIndex.coerceIn(0, info.downloadUrls.lastIndex)
        } else {
            0
        }
        wrapToStartOnSwitch = retrying

        sourceFailures.clear()
        lastFailureReason = ""
        return try {
            beginDownload(app, info, startIndex, 0)
            Toast.makeText(app, "开始下载新版本，完成后自动安装", Toast.LENGTH_SHORT).show()
            true
        } catch (e: Exception) {
            markFailed("无法开始下载：${e.message ?: "未知错误"}", 0)
            Toast.makeText(app, "下载失败，请重试", Toast.LENGTH_SHORT).show()
            false
        }
    }

    /** 失败态弹窗的「重试」：从失败的下载源重试（仍会按退避与换源策略继续）。 */
    @Synchronized
    fun retryDownload(context: Context): Boolean {
        init(context)
        val info = _pendingUpdate.value ?: reconstructActiveInfo()
        if (info == null) {
            _downloadState.value = UpdateDownloadState.Failed("没有可重试的更新，请重新检查更新")
            return false
        }
        return startDownload(context, info)
    }

    /** 前台轮询：更新进度；广播丢失时在成功/失败状态上兜底处理。 */
    @Synchronized
    fun refresh(context: Context) {
        if (appContext == null) init(context)
        val app = context.applicationContext
        val id = activeDownloadId
        if (id < 0L) return
        val q = queryDownload(app, id) ?: return
        when (q.status) {
            DownloadManager.STATUS_SUCCESSFUL, DownloadManager.STATUS_FAILED ->
                handleDownloadComplete(app, id)

            DownloadManager.STATUS_PENDING,
            DownloadManager.STATUS_RUNNING,
            DownloadManager.STATUS_PAUSED,
            -> {
                val current = _downloadState.value
                if (current is UpdateDownloadState.Failed || current is UpdateDownloadState.Installing) return
                val note = when {
                    current is UpdateDownloadState.Downloading && current.note.isNotBlank() -> current.note
                    q.status == DownloadManager.STATUS_PAUSED -> pausedNote(q.reason)
                    else -> ""
                }
                _downloadState.value = UpdateDownloadState.Downloading(
                    bytes = q.bytes,
                    total = q.total,
                    sourceIndex = activeUrlIndex,
                    sourceCount = activeUrls.size,
                    attempt = activeAttempt,
                    note = note,
                )
            }
        }
    }

    /**
     * Activity.onResume 调用：
     * 1) 若已下载完成但当时缺少安装权限（或后台无法拉起安装器），授权/回到前台后自动续装；
     * 2) 查询当前下载任务，广播丢失时兜底处理成功/失败与进度。
     */
    @Synchronized
    fun resumePending(context: Context) {
        init(context)
        val app = context.applicationContext
        checkUpgradeCompleted(app)
        // 从系统安装器返回：若用户取消了安装（没有待安装文件/活动下载），把 Installing 复位
        if (_downloadState.value is UpdateDownloadState.Installing &&
            activeDownloadId < 0L &&
            pendingInstallFileName.isBlank()
        ) {
            _downloadState.value = UpdateDownloadState.Idle
        }
        retryPendingInstall(app)
        refresh(app)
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

        // 优先使用后台下发的 apk.urls 顺序（站内代理 admin-ajax 在最前），最后才补 apk.url
        val urls = LinkedHashSet<String>()
        apk.optJSONArray("urls")?.let { array ->
            for (i in 0 until array.length()) {
                val url = array.optString(i).trim()
                if (isHttpUrl(url)) urls.add(url)
            }
        }
        val primary = apk.optString("url").trim()
        if (isHttpUrl(primary)) urls.add(primary)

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
        if (canInstallPackages(context)) return true
        openInstallPermissionSettings(context)
        return false
    }

    private fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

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
    private fun beginDownload(
        context: Context,
        info: UpdateInfo,
        index: Int,
        attempt: Int,
        note: String = "",
    ) {
        if (index !in info.downloadUrls.indices) error("no download url")
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: error("DownloadManager unavailable")
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: error("download dir unavailable")
        if (!dir.exists() && !dir.mkdirs()) error("create download dir failed")

        val fileName = "$APK_FILE_PREFIX${info.versionCode}.apk"
        // 换源或重试时先清掉同名/旧版本文件，否则 DownloadManager 可能报文件已存在。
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
            addRequestHeader("User-Agent", downloadUserAgent())
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        }
        val id = dm.enqueue(request)
        activeDownloadId = id
        activeVersionCode = info.versionCode
        activeVersionName = info.versionName
        activeUrls = info.downloadUrls
        activeUrlIndex = index
        activeAttempt = attempt
        activeFileName = fileName
        lastFailureReason = ""
        persistActive()
        _downloadState.value = UpdateDownloadState.Downloading(
            bytes = 0L,
            total = 0L,
            sourceIndex = index,
            sourceCount = info.downloadUrls.size,
            attempt = attempt,
            note = note,
        )
    }

    /** 部分站点会按 UA 拦截非浏览器下载（例如防盗链），统一带上一个移动浏览器 UA。 */
    private fun downloadUserAgent(): String =
        "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}; Mobile) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private fun isDownloadRunning(context: Context): Boolean {
        val id = activeDownloadId
        if (id < 0L) return false
        val status = queryDownload(context, id)?.status ?: return false
        return status == DownloadManager.STATUS_PENDING ||
            status == DownloadManager.STATUS_RUNNING ||
            status == DownloadManager.STATUS_PAUSED
    }

    private data class DownloadQueryResult(
        val status: Int,
        val bytes: Long,
        val total: Long,
        val reason: Int?,
        val errorMsg: String?,
    )

    private fun queryDownload(context: Context, id: Long): DownloadQueryResult? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val cursor: Cursor = dm.query(DownloadManager.Query().setFilterById(id)) ?: return null
        return cursor.use {
            if (!it.moveToFirst()) return@use null
            val status = getIntColumn(it, DownloadManager.COLUMN_STATUS) ?: return@use null
            val baseReason = getIntColumn(it, DownloadManager.COLUMN_REASON)
            // COLUMN_FAILED_REASON 在部分 ROM 上是系统隐藏列，只能用列名读取，读不到就回退 COLUMN_REASON
            val failedReason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getIntColumn(it, "failed_reason")
            } else {
                null
            }
            DownloadQueryResult(
                status = status,
                bytes = getLongColumn(it, DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                total = getLongColumn(it, DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                reason = failedReason?.takeIf { it > 0 } ?: baseReason,
                errorMsg = getStringColumn(it, "errorMsg"),
            )
        }
    }

    private fun getIntColumn(cursor: Cursor, column: String): Int? {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return null
        return runCatching { cursor.getInt(index) }.getOrNull()
    }

    private fun getLongColumn(cursor: Cursor, column: String): Long {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return 0L
        return runCatching { cursor.getLong(index) }.getOrDefault(0L)
    }

    private fun getStringColumn(cursor: Cursor, column: String): String? {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return null
        return runCatching { cursor.getString(index) }.getOrNull()
    }

    private fun pausedNote(reason: Int?): String = when (reason) {
        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "等待切换网络后续传"
        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "网络不可用，等待恢复后续传"
        DownloadManager.PAUSED_WAITING_TO_RETRY -> "下载中断，等待系统重试"
        else -> "下载暂停"
    }

    @Synchronized
    private fun handleDownloadComplete(context: Context, downloadId: Long) {
        if (downloadId != activeDownloadId) return
        val q = queryDownload(context, downloadId) ?: return
        when (q.status) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                val file = currentApkFile(context)
                if (file == null) {
                    onSourceFailure(context, "下载文件不存在", null)
                    return
                }
                val problem = verifyApk(context, file, activeVersionCode)
                if (problem != null) {
                    runCatching { file.delete() }
                    onSourceFailure(context, "APK 校验失败：$problem", null)
                    return
                }
                onDownloadVerified(context, file)
            }

            DownloadManager.STATUS_FAILED -> {
                onSourceFailure(context, friendlyFailureReason(q.reason, q.errorMsg), q.reason)
            }

            else -> Unit
        }
    }

    private fun currentApkFile(context: Context): File? = fileForName(context, activeFileName)

    private fun fileForName(context: Context, name: String): File? {
        if (name.isBlank() || name.contains("..") || name.contains('/') || name.contains('\\')) return null
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(dir, name)
    }

    private fun existingApk(context: Context, versionCode: Long): File? {
        val file = fileForName(context, "$APK_FILE_PREFIX$versionCode.apk") ?: return null
        return file.takeIf { it.isFile }
    }

    /** 有些下载源失败时仍返回 200 HTML，这里做最小 APK/ZIP 头校验，避免把错误页交给解析器。 */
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

    /** 用 PackageManager 解析 APK：必须能解析、包名一致、versionCode 不低于目标版本。 */
    private fun verifyApk(context: Context, file: File, expectedVersionCode: Long): String? {
        if (!looksLikeApk(file)) return "文件不是有效的 APK"
        val info = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }.getOrNull() ?: return "安装包无法解析"

        if (info.packageName != context.packageName) return "安装包包名与当前应用不一致"
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        if (expectedVersionCode > 0L && code < expectedVersionCode) {
            return "安装包版本过低（$code < $expectedVersionCode）"
        }
        return null
    }

    private fun friendlyFailureReason(code: Int?, errorMsg: String?): String {
        if (code == DownloadManager.ERROR_UNHANDLED_HTTP_CODE) {
            val status = Regex("\\b(4\\d{2}|5\\d{2})\\b")
                .find(errorMsg.orEmpty())
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            if (status != null) {
                return when (status) {
                    404 -> "下载源返回 HTTP 404（文件不存在）"
                    403 -> "下载源返回 HTTP 403（拒绝访问）"
                    in 500..599 -> "下载源服务器错误（HTTP $status）"
                    else -> "下载源返回 HTTP $status"
                }
            }
            return "下载源返回错误（可能 404/403）"
        }
        return when (code) {
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "存储空间不足"
            DownloadManager.ERROR_DEVICE_NOT_FOUND -> "存储设备不可用"
            DownloadManager.ERROR_FILE_ERROR -> "写入文件失败"
            DownloadManager.ERROR_HTTP_DATA_ERROR -> "网络数据传输中断"
            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "下载源重定向过多"
            DownloadManager.ERROR_CANNOT_RESUME -> "无法续传，请重试"
            DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "文件已存在"
            DownloadManager.ERROR_UNKNOWN -> "网络不可用或下载被中断"
            else -> "网络不可用或下载被中断"
        }
    }

    /**
     * 下载成功且校验通过：前台直接拉起安装器；后台则记住待安装文件，等 onResume 自动续装。
     */
    @Synchronized
    private fun onDownloadVerified(context: Context, file: File) {
        val code = activeVersionCode
        installTargetCode = code
        if (!isAppForeground(context)) {
            pendingInstallFileName = file.name
            persistActive()
            _downloadState.value = UpdateDownloadState.Installing
            clearActiveDownload()
            return
        }

        _downloadState.value = UpdateDownloadState.Installing
        val launched = launchInstaller(context, file)
        if (launched) {
            if (code > 0L) dismissPrompt(code) else _pendingUpdate.value = null
            clearActiveDownload()
        } else {
            val reason = if (!canInstallPackages(context)) {
                "需要允许安装未知应用后继续安装"
            } else {
                "无法调起系统安装器，请重试"
            }
            markFailed(reason, activeUrls.size)
            clearActiveDownload()
        }
    }

    private fun isAppForeground(context: Context): Boolean {
        return try {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        } catch (_: Exception) {
            true
        }
    }

    /** 记录某个下载源的失败原因（持久化 + 日志），供换源与失败提示使用。 */
    private fun recordSourceFailure(reason: String) {
        val label = if (activeUrls.isNotEmpty()) {
            "下载源 ${activeUrlIndex + 1}/${activeUrls.size}"
        } else {
            "下载"
        }
        sourceFailures.add("$label：$reason")
        while (sourceFailures.size > 30) sourceFailures.removeAt(0)
        Log.w(TAG, "$label 失败：$reason")
        persistActive()
    }

    private fun markFailed(reason: String, triedSources: Int) {
        lastFailureReason = reason
        _downloadState.value = UpdateDownloadState.Failed(reason, triedSources)
        persistActive()
    }

    /**
     * 单源失败处理：先退避重试同一 URL（最多 2 次，1s / 3s），仍失败才切换下一个源；
     * 全部源都失败后停在 Failed 状态（保留源列表供手动重试）。
     */
    @Synchronized
    private fun onSourceFailure(context: Context, reason: String, reasonCode: Int?) {
        val suffix = if (reasonCode != null) "（reason=$reasonCode）" else ""
        recordSourceFailure("$reason$suffix")

        if (activeAttempt < MAX_RETRIES_PER_SOURCE) {
            val nextAttempt = activeAttempt + 1
            activeAttempt = nextAttempt
            activeDownloadId = -1L
            val delayMs = RETRY_DELAYS_MS[(nextAttempt - 1).coerceIn(0, RETRY_DELAYS_MS.lastIndex)]
            // 等待重试的 1-3 秒内若进程被杀，重启后按 Failed 恢复并由用户重试
            lastFailureReason = reason
            _downloadState.value = UpdateDownloadState.Downloading(
                sourceIndex = activeUrlIndex,
                sourceCount = activeUrls.size,
                attempt = nextAttempt,
                note = "下载中断（$reason），${delayMs / 1000} 秒后重试",
            )
            persistActive()
            scheduleRetry(context, delayMs)
            return
        }

        var targetIndex = activeUrlIndex + 1
        if (targetIndex >= activeUrls.size) {
            if (wrapToStartOnSwitch && activeUrls.isNotEmpty() && activeUrlIndex != 0) {
                // 手动重试轮次：末尾的源也失败后绕回第一个源（通常是站内代理）再试一轮
                wrapToStartOnSwitch = false
                targetIndex = 0
            } else {
                targetIndex = -1
            }
        }
        if (targetIndex >= 0 && targetIndex < activeUrls.size) {
            Toast.makeText(context.applicationContext, "正在切换下载源", Toast.LENGTH_SHORT).show()
            val info = UpdateInfo(
                versionCode = activeVersionCode,
                versionName = activeVersionName,
                changelog = "",
                downloadUrls = activeUrls,
            )
            try {
                beginDownload(
                    context.applicationContext,
                    info,
                    targetIndex,
                    0,
                    note = "正在切换下载源（${targetIndex + 1}/${activeUrls.size}）",
                )
            } catch (e: Exception) {
                activeUrlIndex = targetIndex
                activeAttempt = MAX_RETRIES_PER_SOURCE
                activeDownloadId = -1L
                persistActive()
                onSourceFailure(
                    context.applicationContext,
                    "无法创建下载任务：${e.message ?: "未知错误"}",
                    null,
                )
            }
            return
        }

        wrapToStartOnSwitch = false
        activeDownloadId = -1L
        markFailed(reason, activeUrls.size)
        Toast.makeText(context.applicationContext, "下载失败：$reason", Toast.LENGTH_SHORT).show()
    }

    private fun scheduleRetry(context: Context, delayMs: Long) {
        val app = context.applicationContext
        val versionCode = activeVersionCode
        val urlIndex = activeUrlIndex
        val attempt = activeAttempt
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMs)
            synchronized(this@UpdateManager) {
                if (activeVersionCode != versionCode ||
                    activeUrlIndex != urlIndex ||
                    activeAttempt != attempt ||
                    activeDownloadId >= 0L
                ) {
                    return@launch
                }
                val info = UpdateInfo(
                    versionCode = versionCode,
                    versionName = activeVersionName,
                    changelog = "",
                    downloadUrls = activeUrls,
                )
                try {
                    beginDownload(app, info, urlIndex, attempt, note = "正在进行第 ${attempt + 1} 次尝试")
                } catch (e: Exception) {
                    onSourceFailure(app, "无法创建下载任务：${e.message ?: "未知错误"}", null)
                }
            }
        }
    }

    /**
     * 调起系统安装器。未知来源权限缺失时跳授权页并记住已下载文件，
     * 用户返回 App 后由 [resumePending] 自动继续安装；后台调起失败时同样保留文件待续装。
     */
    private fun launchInstaller(context: Context, file: File): Boolean {
        if (!canInstallPackages(context)) {
            pendingInstallFileName = file.name
            persistActive()
            openInstallPermissionSettings(context)
            return false
        }

        pendingInstallFileName = ""
        persistActive()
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
            pendingInstallFileName = file.name
            persistActive()
            Toast.makeText(context, "自动安装失败，请重试", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun retryPendingInstall(context: Context) {
        val name = pendingInstallFileName
        if (name.isBlank()) return
        val file = fileForName(context, name)
        if (file == null || !file.isFile) {
            pendingInstallFileName = ""
            persistActive()
            return
        }
        if (!canInstallPackages(context)) return
        val code = installTargetCode
        if (verifyApk(context, file, code) != null) {
            pendingInstallFileName = ""
            persistActive()
            return
        }
        val launched = launchInstaller(context, file)
        if (launched) {
            _downloadState.value = UpdateDownloadState.Installing
            if (code > 0L) dismissPrompt(code) else _pendingUpdate.value = null
            clearActiveDownload()
        }
    }

    private fun reconstructActiveInfo(): UpdateInfo? {
        if (activeVersionCode <= 0L || activeUrls.isEmpty()) return null
        return UpdateInfo(
            versionCode = activeVersionCode,
            versionName = activeVersionName,
            changelog = "",
            downloadUrls = activeUrls,
        )
    }

    /** 新版本已安装（当前 versionCode >= 安装目标）：清理旧 APK 并标记 Done。 */
    private fun checkUpgradeCompleted(context: Context) {
        val target = installTargetCode
        if (target <= 0L) return
        if (currentVersionCode(context) < target) return
        cleanupApkFiles(context)
        pendingInstallFileName = ""
        installTargetCode = 0L
        clearActiveDownload()
        _downloadState.value = UpdateDownloadState.Done
    }

    private fun cleanupApkFiles(context: Context) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        dir.listFiles()
            ?.filter { it.name.startsWith(APK_FILE_PREFIX) }
            ?.forEach { runCatching { it.delete() } }
    }

    private fun restoreActive() {
        val sp = prefs ?: return
        activeDownloadId = sp.getLong(KEY_ACTIVE_ID, -1L)
        activeVersionCode = sp.getLong(KEY_ACTIVE_VERSION_CODE, 0L)
        activeVersionName = sp.getString(KEY_ACTIVE_VERSION_NAME, "").orEmpty()
        activeUrls = parseStringList(sp.getString(KEY_ACTIVE_URLS, null))
        activeUrlIndex = sp.getInt(KEY_ACTIVE_URL_INDEX, 0)
            .coerceIn(0, maxOf(0, activeUrls.lastIndex))
        activeAttempt = sp.getInt(KEY_ACTIVE_ATTEMPT, 0)
        activeFileName = sp.getString(KEY_ACTIVE_FILE_NAME, "").orEmpty()
        pendingInstallFileName = sp.getString(KEY_PENDING_INSTALL_FILE, "").orEmpty()
        installTargetCode = sp.getLong(KEY_INSTALL_TARGET_CODE, 0L)
        lastFailureReason = sp.getString(KEY_LAST_FAILURE, "").orEmpty()
        sourceFailures.clear()
        sourceFailures.addAll(parseStringList(sp.getString(KEY_SOURCE_FAILURES, null)))
    }

    private fun persistActive() {
        val sp = prefs ?: return
        sp.edit()
            .putLong(KEY_ACTIVE_ID, activeDownloadId)
            .putLong(KEY_ACTIVE_VERSION_CODE, activeVersionCode)
            .putString(KEY_ACTIVE_VERSION_NAME, activeVersionName)
            .putString(KEY_ACTIVE_URLS, JSONArray(activeUrls).toString())
            .putInt(KEY_ACTIVE_URL_INDEX, activeUrlIndex)
            .putInt(KEY_ACTIVE_ATTEMPT, activeAttempt)
            .putString(KEY_ACTIVE_FILE_NAME, activeFileName)
            .putString(KEY_PENDING_INSTALL_FILE, pendingInstallFileName)
            .putLong(KEY_INSTALL_TARGET_CODE, installTargetCode)
            .putString(KEY_LAST_FAILURE, lastFailureReason)
            .putString(KEY_SOURCE_FAILURES, JSONArray(sourceFailures.takeLast(30)).toString())
            .apply()
    }

    private fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    /** 结束当前下载记录（保留 pending 安装文件与安装目标版本，供续装/升级完成检测）。 */
    private fun clearActiveDownload() {
        activeDownloadId = -1L
        activeVersionCode = 0L
        activeVersionName = ""
        activeUrls = emptyList()
        activeUrlIndex = 0
        activeAttempt = 0
        activeFileName = ""
        persistActive()
    }
}
