package com.maizll.leafcommunity.ui.common.player

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 共享播放器控制器音频焦点与后台暂停测试（JVM 端，假后端 + 假焦点管理器，不创建 ExoPlayer/AudioManager）。
 *
 * 覆盖：
 * - 音频焦点：LOSS_TRANSIENT 暂停保留意图、GAIN 恢复；CAN_DUCK 降到 20% 音量、GAIN 恢复；
 *   LOSS 暂停并放弃焦点、清除播放意图，用户重新播放时重新申请焦点；
 * - 后台暂停：pauseForBackground/resumeFromBackground 按原 playWhenReady 意图恢复；
 *   用户原本暂停时回前台仍保持暂停；release 放弃音频焦点；
 * - 非活跃页 attach(playWhenReady=false) 不申请焦点，切为活跃时才申请。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class McmPlayerAudioFocusTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeBackend : McmPlayerBackend {
        override val platformPlayer: Player? = null
        override var currentPositionMs: Long = 0L
        override var durationMs: Long = 0L
        override var isPlaying: Boolean = false
        override var listener: McmPlayerBackendListener? = null
        var lastPlayWhenReady: Boolean? = null
        var lastVolume: Float = 1f
        var released = 0

        override fun prepare(url: String, startPositionMs: Long) {}
        override fun setPlayWhenReady(playWhenReady: Boolean) {
            lastPlayWhenReady = playWhenReady
        }
        override fun seekTo(positionMs: Long) {}
        override fun setVolume(volume: Float) {
            lastVolume = volume
        }
        override fun setSpeed(speed: Float) {}
        override fun retry() {}
        override fun release() {
            released++
        }
    }

    private class FakeFocusManager : McmAudioFocusManager {
        var requestCount = 0
        var abandonCount = 0
        var callback: ((Int) -> Unit)? = null

        override fun requestFocus(): Boolean {
            requestCount++
            return true
        }

        override fun abandonFocus() {
            abandonCount++
        }

        fun emit(change: Int) {
            callback?.invoke(change)
        }
    }

    private fun setup(): Triple<McmPlayerController, FakeBackend, FakeFocusManager> {
        val backend = FakeBackend()
        val focus = FakeFocusManager()
        val controller = McmPlayerController(
            audioFocusFactory = { _, onFocusChange ->
                focus.also { it.callback = onFocusChange }
            },
            backendFactory = { backend },
        )
        return Triple(controller, backend, focus)
    }

    @Test
    fun audioFocus_transientLoss_pausesAndGainResumesIntent() {
        val (controller, backend, focus) = setup()

        // 非活跃页（如短视频 Pager 相邻页）attach 不申请焦点，切为活跃才申请
        controller.attach(context, "https://example.com/a.mp4", playWhenReady = false)
        assertEquals(0, focus.requestCount)
        assertEquals(false, backend.lastPlayWhenReady)
        controller.setPlayWhenReady(true)
        assertEquals(1, focus.requestCount)
        assertEquals(true, backend.lastPlayWhenReady)

        // 临时失焦（来电等）：暂停，但保留用户播放意图
        focus.emit(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(false, backend.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)

        // 焦点恢复：按用户意图恢复播放
        focus.emit(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(true, backend.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)
    }

    @Test
    fun audioFocus_duckLowersVolume_andPermanentLossPausesAndAbandons() {
        val (controller, backend, focus) = setup()
        controller.attach(context, "https://example.com/a.mp4", playWhenReady = true)
        controller.setVolume(1f)
        assertEquals(1f, backend.lastVolume, 0.0001f)

        // CAN_DUCK：不暂停，仅降到 20% 音量；GAIN 恢复音量
        focus.emit(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals(0.2f, backend.lastVolume, 0.0001f)
        assertEquals(true, backend.lastPlayWhenReady)
        focus.emit(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(1f, backend.lastVolume, 0.0001f)
        assertEquals(true, backend.lastPlayWhenReady)

        // 永久失焦：暂停 + 放弃焦点 + 清除播放意图
        focus.emit(AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(false, backend.lastPlayWhenReady)
        assertFalse(controller.state.playWhenReady)
        assertEquals(1, focus.abandonCount)

        // 用户重新点播放：重新申请焦点并恢复播放
        controller.setPlayWhenReady(true)
        assertEquals(2, focus.requestCount)
        assertEquals(true, backend.lastPlayWhenReady)
    }

    @Test
    fun backgroundPause_resumesWithIntent_andReleaseAbandonsFocus() {
        val (controller, backend, focus) = setup()
        controller.attach(context, "https://example.com/a.mp4", playWhenReady = true)

        // 退后台：暂停底层播放，保留用户意图；回前台按意图恢复
        controller.pauseForBackground()
        assertEquals(false, backend.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)
        controller.resumeFromBackground()
        assertEquals(true, backend.lastPlayWhenReady)

        // 用户原本暂停：退后台/回前台仍保持暂停
        controller.pause()
        controller.pauseForBackground()
        controller.resumeFromBackground()
        assertEquals(false, backend.lastPlayWhenReady)
        assertFalse(controller.state.playWhenReady)

        // 释放：放弃音频焦点并释放后端
        controller.release()
        assertEquals(1, focus.abandonCount)
        assertEquals(1, backend.released)
    }
}
