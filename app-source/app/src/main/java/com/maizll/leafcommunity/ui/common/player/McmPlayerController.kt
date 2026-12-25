package com.maizll.leafcommunity.ui.common.player

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

/**
 * 共享播放器状态快照（Compose Snapshot State：页面直接读取即可自动重组）。
 *
 * - 播放/暂停：[playWhenReady] 是用户意图（按钮/暂停切换），[isPlaying] 是底层真实播放中；
 * - 进度/缓冲：[positionMs]、[durationMs] 由 [McmPlayerController.syncProgress] 或 seek 更新，
 *   [isBuffering] 跟随底层缓冲状态；
 * - 错误：[error] 非空表示播放失败，可调用 [McmPlayerController.retry] 重试；
 * - 全屏：[isFullscreen]、[fullscreenStartMs] 为全屏切换与进度回传预留（见 [McmPlayerController.enterFullscreen] /
 *   [McmPlayerController.exitFullscreen]），[aspectRatio] 为视频真实宽高比（0 表示未知）。
 */
@Stable
class McmPlayerState {
    var isPlaying by mutableStateOf(false)
        internal set
    var playWhenReady by mutableStateOf(false)
        internal set
    var isBuffering by mutableStateOf(false)
        internal set
    var positionMs by mutableLongStateOf(0L)
        internal set
    var durationMs by mutableLongStateOf(0L)
        internal set
    var isEnded by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
        internal set
    var aspectRatio by mutableFloatStateOf(0f)
        internal set
    var isFullscreen by mutableStateOf(false)
        internal set
    var fullscreenStartMs by mutableLongStateOf(0L)
        internal set
}

/** 底层播放器回调给 [McmPlayerController] 的事件（测试可用假后端直接触发）。 */
interface McmPlayerBackendListener {
    fun onPlayingChanged(isPlaying: Boolean)
    fun onBufferingChanged(buffering: Boolean)
    fun onEnded()
    fun onError(message: String)
    fun onVideoSizeChanged(aspectRatio: Float)
}

/**
 * 播放器底层后端抽象：把 ExoPlayer 的创建/释放、播放控制、进度查询收敛到一个接口，
 * 让 [McmPlayerController] 的状态机与全屏/重试逻辑可以脱离 ExoPlayer 做 JVM 单元测试。
 * 正式实现为 [ExoMcmPlayerBackend]；测试用假后端记录调用并主动触发回调。
 */
interface McmPlayerBackend {
    /** 供 AndroidView(PlayerView) 绑定的底层播放器；测试替身可为 null。 */
    val platformPlayer: Player?
    val currentPositionMs: Long
    val durationMs: Long
    val isPlaying: Boolean
    var listener: McmPlayerBackendListener?

    fun prepare(url: String, startPositionMs: Long = 0L)
    fun setPlayWhenReady(playWhenReady: Boolean)
    fun seekTo(positionMs: Long)
    fun setVolume(volume: Float)
    fun setSpeed(speed: Float)

    /** 出错后重新准备当前媒体（仍留在原位置/同一媒体项）。 */
    fun retry()
    fun release()
}

/** 音频焦点 LOSS_TRANSIENT_CAN_DUCK 时播放器自降音量的系数（Android 惯例约 20%）。 */
private const val DUCK_VOLUME_FACTOR = 0.2f

/**
 * 共享播放器控制器（McmPlayer 合并第一步）。
 *
 * 职责：一次只持有一个后端播放器，对齐创建/释放生命周期，并把播放状态、进度、缓冲、错误、重试、
 * 宽高比与全屏切换状态收敛到 [state]，供三处播放页（阅读剧集 / 短视频 / 短剧详情）共用。
 *
 * 行为约定：
 * - [attach] 会先 [release] 旧后端再创建新后端，按 [url] 重新准备；空 url 只释放不创建。
 * - [release] 释放后端并清空所有状态位（释放后 [platformPlayer] 为 null）。
 * - [retry] 仅在 [McmPlayerState.error] 非空时生效：清错、置缓冲、重新 prepare 并按当前 [playWhenReady] 恢复播放。
 * - 全屏进度回传：[enterFullscreen] 记下当前进度作为全屏起点并返回；[exitFullscreen] 返回全屏播放器最新进度，
 *   调用方可把返回值交给竖屏控制器 `seekTo(...)` 或在重新 [attach] 时作为 `startPositionMs`。
 *   本控制器本身不创建第二个播放器，是否共用同一后端由调用方决定（下一批迁移 ShortVideo/ShortDrama 时接入）。
 */
class McmPlayerController(
    private val audioFocusFactory: (Context, (Int) -> Unit) -> McmAudioFocusManager =
        { context, onFocusChange -> AndroidMcmAudioFocusManager(context, onFocusChange) },
    private val backendFactory: (Context) -> McmPlayerBackend = { ExoMcmPlayerBackend(it) },
) {
    val state = McmPlayerState()

    /** 播放自然结束（STATE_ENDED）回调：用于自动切下一集等页面逻辑。 */
    var onEnded: (() -> Unit)? = null

    private var backend: McmPlayerBackend? = null

    // ── 音频焦点 / 后台暂停门控 ──
    private var audioFocus: McmAudioFocusManager? = null
    private var hasAudioFocus = false
    private var focusPaused = false
    private var ducked = false
    private var backgroundPaused = false
    private var baseVolume = 1f

    /** 供 PlayerView 绑定；未 attach 或已 release 时为 null（Snapshot State，变化会触发重组重新绑定）。 */
    var platformPlayer: Player? by mutableStateOf(null)
        private set

    private val backendListener = object : McmPlayerBackendListener {
        override fun onPlayingChanged(isPlaying: Boolean) {
            state.isPlaying = isPlaying
        }

        override fun onBufferingChanged(buffering: Boolean) {
            state.isBuffering = buffering
            if (buffering) state.error = null
        }

        override fun onEnded() {
            state.isEnded = true
            state.isPlaying = false
            onEnded?.invoke()
        }

        override fun onError(message: String) {
            state.error = message
            state.isBuffering = false
            state.isPlaying = false
        }

        override fun onVideoSizeChanged(aspectRatio: Float) {
            state.aspectRatio = aspectRatio
        }
    }

    /** 创建（或重建）后端并开始准备；[playWhenReady] 初始播放意图，[startPositionMs] 续播起点。 */
    fun attach(
        context: Context,
        url: String,
        playWhenReady: Boolean = true,
        startPositionMs: Long = 0L,
    ) {
        release()
        if (url.isBlank()) return
        val b = backendFactory(context)
        backend = b
        platformPlayer = b.platformPlayer
        b.listener = backendListener
        audioFocus = audioFocusFactory(context) { focusChange -> onAudioFocusChange(focusChange) }
        state.playWhenReady = playWhenReady
        state.isBuffering = true
        state.isEnded = false
        state.error = null
        state.positionMs = startPositionMs.coerceAtLeast(0L)
        b.prepare(url, startPositionMs.coerceAtLeast(0L))
        if (playWhenReady) requestAudioFocusIfNeeded()
        applyBackendPlayWhenReady()
        applyVolume()
    }

    /** 释放底层播放器并清空状态（幂等）。 */
    fun release() {
        backend?.let {
            it.listener = null
            it.release()
        }
        backend = null
        platformPlayer = null
        audioFocus?.abandonFocus()
        audioFocus = null
        hasAudioFocus = false
        focusPaused = false
        ducked = false
        backgroundPaused = false
        baseVolume = 1f
        state.isPlaying = false
        state.playWhenReady = false
        state.isBuffering = false
        state.positionMs = 0L
        state.durationMs = 0L
        state.isEnded = false
        state.error = null
        state.aspectRatio = 0f
        state.isFullscreen = false
        state.fullscreenStartMs = 0L
    }

    fun play() = setPlayWhenReady(true)

    fun pause() = setPlayWhenReady(false)

    fun toggle() = setPlayWhenReady(!state.playWhenReady)

    fun setPlayWhenReady(playWhenReady: Boolean) {
        state.playWhenReady = playWhenReady
        if (playWhenReady) {
            focusPaused = false
            requestAudioFocusIfNeeded()
        }
        applyBackendPlayWhenReady()
    }

    /** 从后端同步一次当前进度/总时长（页面用 400ms 轮询或按需调用）。 */
    fun syncProgress() {
        val b = backend ?: return
        state.positionMs = b.currentPositionMs.coerceAtLeast(0L)
        state.durationMs = b.durationMs.coerceAtLeast(0L)
    }

    fun seekTo(positionMs: Long) {
        val b = backend ?: return
        val target = positionMs.coerceAtLeast(0L)
        b.seekTo(target)
        state.positionMs = target
    }

    fun setVolume(volume: Float) {
        baseVolume = volume.coerceIn(0f, 1f)
        applyVolume()
    }

    fun setSpeed(speed: Float) {
        backend?.setSpeed(speed.coerceIn(0.25f, 4f))
    }

    /** 出错后重试：仅在 error 非空时生效。 */
    fun retry() {
        val b = backend ?: return
        if (state.error == null) return
        state.error = null
        state.isBuffering = true
        state.isEnded = false
        b.retry()
        applyBackendPlayWhenReady()
    }

    // ── 音频焦点 / 后台暂停 ─────────────────────────────────────────────

    /**
     * 音频焦点变化（由 [McmAudioFocusManager] 回调；测试可直接调用）：
     * - AUDIOFOCUS_LOSS：暂停并放弃焦点，清除播放意图（需用户重新点播放才会再次申请焦点）；
     * - AUDIOFOCUS_LOSS_TRANSIENT：暂停，但保留 [McmPlayerState.playWhenReady] 用户意图，GAIN 时恢复；
     * - AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK：不暂停，仅把音量降到 20%（[DUCK_VOLUME_FACTOR]），GAIN 时恢复；
     * - AUDIOFOCUS_GAIN：恢复播放（若用户意图为播放且不在后台）并恢复音量。
     */
    internal fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                audioFocus?.abandonFocus()
                hasAudioFocus = false
                focusPaused = false
                state.playWhenReady = false
                applyBackendPlayWhenReady()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                focusPaused = true
                applyBackendPlayWhenReady()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                ducked = true
                applyVolume()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                focusPaused = false
                ducked = false
                applyBackendPlayWhenReady()
                applyVolume()
            }
        }
    }

    /** 应用退到后台（ON_STOP）：暂停底层播放，保留 [McmPlayerState.playWhenReady] 用户意图。 */
    fun pauseForBackground() {
        if (backgroundPaused) return
        backgroundPaused = true
        applyBackendPlayWhenReady()
    }

    /** 应用回到前台（ON_START）：按用户意图恢复播放（音频焦点仍被临时占用时保持暂停）。 */
    fun resumeFromBackground() {
        if (!backgroundPaused) return
        backgroundPaused = false
        applyBackendPlayWhenReady()
    }

    private fun requestAudioFocusIfNeeded() {
        if (hasAudioFocus) return
        val manager = audioFocus ?: return
        hasAudioFocus = manager.requestFocus()
    }

    /** 底层真正是否播放 = 用户意图 && 不在后台 && 未被音频焦点临时暂停。 */
    private fun applyBackendPlayWhenReady() {
        backend?.setPlayWhenReady(state.playWhenReady && !backgroundPaused && !focusPaused)
    }

    private fun applyVolume() {
        backend?.setVolume(if (ducked) baseVolume * DUCK_VOLUME_FACTOR else baseVolume)
    }

    /**
     * 进入全屏：同步当前进度并记录为全屏起始进度，返回该进度（供全屏播放器 `startPositionMs` 使用）。
     */
    fun enterFullscreen(): Long {
        syncProgress()
        state.fullscreenStartMs = state.positionMs
        state.isFullscreen = true
        return state.fullscreenStartMs
    }

    /**
     * 退出全屏：同步全屏播放器最新进度并清除全屏标记，返回该进度（供竖屏控制器 `seekTo` 回传）。
     */
    fun exitFullscreen(): Long {
        syncProgress()
        state.isFullscreen = false
        state.fullscreenStartMs = state.positionMs
        return state.positionMs
    }
}

/** ExoPlayer 后端：三处播放页共享的创建/监听/释放实现。 */
internal class ExoMcmPlayerBackend(context: Context) : McmPlayerBackend {
    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    override val platformPlayer: Player get() = player
    override var listener: McmPlayerBackendListener? = null

    override val currentPositionMs: Long get() = player.currentPosition
    override val durationMs: Long
        get() = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
    override val isPlaying: Boolean get() = player.isPlaying

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            listener?.onPlayingChanged(isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> listener?.onBufferingChanged(true)
                Player.STATE_READY -> listener?.onBufferingChanged(false)
                Player.STATE_ENDED -> {
                    listener?.onBufferingChanged(false)
                    listener?.onEnded()
                }
                Player.STATE_IDLE -> listener?.onBufferingChanged(false)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            listener?.onError("播放失败（${error.errorCodeName}）")
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val ratio = if (videoSize.height > 0) {
                (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
            } else {
                0f
            }
            listener?.onVideoSizeChanged(if (ratio > 0f) ratio.coerceIn(0.25f, 4f) else 0f)
        }
    }

    init {
        player.addListener(playerListener)
    }

    override fun prepare(url: String, startPositionMs: Long) {
        player.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).build())
        player.prepare()
        if (startPositionMs > 0L) player.seekTo(startPositionMs)
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        player.playWhenReady = playWhenReady
    }

    override fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
    }

    override fun setVolume(volume: Float) {
        player.volume = volume
    }

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
    }

    override fun retry() {
        player.prepare()
    }

    override fun release() {
        player.removeListener(playerListener)
        player.release()
    }
}
