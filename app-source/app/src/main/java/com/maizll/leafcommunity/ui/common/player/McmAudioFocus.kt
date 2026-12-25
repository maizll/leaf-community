package com.maizll.leafcommunity.ui.common.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * 音频焦点管理抽象（供 [McmPlayerController] 请求/放弃焦点；测试可注入假实现驱动焦点变化回调）。
 */
interface McmAudioFocusManager {
    /** 申请音频焦点；返回是否成功。 */
    fun requestFocus(): Boolean

    /** 放弃音频焦点。 */
    fun abandonFocus()
}

/**
 * Android 音频焦点实现：
 * - AudioAttributes = USAGE_MEDIA + CONTENT_TYPE_MOVIE（视频播放场景）；
 * - 请求 AUDIOFOCUS_GAIN；
 * - API 26+ 使用 [AudioFocusRequest]（`setWillPauseWhenDucked(false)`，降音量由播放器自己按 CAN_DUCK 处理），
 *   API 24–25 退回已废弃的 `requestAudioFocus(listener, STREAM_MUSIC, AUDIOFOCUS_GAIN)`；
 * - 焦点变化统一转给 [onFocusChange]，在应用主线程回调，方便安全写入 Compose 状态。
 */
internal class AndroidMcmAudioFocusManager(
    context: Context,
    private val onFocusChange: (Int) -> Unit,
) : McmAudioFocusManager {
    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
        .build()
    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        onFocusChange(focusChange)
    }
    private var request: AudioFocusRequest? = null

    override fun requestFocus(): Boolean {
        val am = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = request ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusListener, mainHandler)
                .build()
                .also { request = it }
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    override fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            request?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusListener)
        }
    }
}
