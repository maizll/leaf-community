package com.maizll.leafcommunity.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 阅读偏好本地存储：字号（0.9 / 1.0 / 1.1 / 1.2）与行距只影响阅读页正文；night 是全 App 深色模式开关。 */
object ReaderPrefs {
    private val _scale = MutableStateFlow(1f)
    val scale: StateFlow<Float> = _scale
    private val _lineScale = MutableStateFlow(1f)
    val lineScale: StateFlow<Float> = _lineScale
    private val _night = MutableStateFlow(false)
    val night: StateFlow<Boolean> = _night
    private var initialized = false

    fun init(ctx: Context) {
        if (initialized) return
        initialized = true
        val v = ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .getFloat("font_scale", 1f)
        _scale.value = v.coerceIn(0.9f, 1.2f)
        _lineScale.value = ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .getFloat("line_scale", 1f).coerceIn(1f, 1.35f)
        _night.value = ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .getBoolean("night", false)
    }

    fun setNight(ctx: Context, on: Boolean) {
        _night.value = on
        ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .edit().putBoolean("night", on).apply()
    }

    fun setScale(ctx: Context, v: Float) {
        val s = v.coerceIn(0.9f, 1.2f)
        _scale.value = s
        ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .edit().putFloat("font_scale", s).apply()
    }

    fun setLineScale(ctx: Context, v: Float) {
        val s = v.coerceIn(1f, 1.35f)
        _lineScale.value = s
        ctx.applicationContext.getSharedPreferences("mcm_reader", Context.MODE_PRIVATE)
            .edit().putFloat("line_scale", s).apply()
    }

    fun lineLabel(v: Float): String = when {
        v < 1.08f -> "标准"
        v < 1.22f -> "宽松"
        else -> "很宽松"
    }

    fun label(v: Float): String = when {
        v < 0.96f -> "小"
        v < 1.06f -> "标准"
        v < 1.16f -> "大"
        else -> "特大"
    }
}
