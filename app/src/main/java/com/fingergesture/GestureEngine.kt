package com.fingergesture

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.hypot
import kotlin.math.roundToInt

class GestureEngine(ctx: Context) {
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var candidate = "none"
    private var stable = 0
    private var active = "none"
    private var lastRepeat = 0L
    private var smooth = -1f
    private var lastVol = -1

    fun onResult(lm: List<NormalizedLandmark>?, aspect: Float) {
        if (lm == null) { candidate = "none"; stable = 0; active = "none"; return }
        fun d(a: Int, b: Int) = hypot((lm[a].x() - lm[b].x()) * aspect, lm[a].y() - lm[b].y())
        val hs = d(0, 9)
        if (hs < 0.01f) return
        fun ext(tip: Int, pip: Int) = d(0, tip) > d(0, pip) * 1.2f
        val idx = ext(8, 6); val mid = ext(12, 10); val ring = ext(16, 14); val pinky = ext(20, 18)
        val count = listOf(idx, mid, ring, pinky).count { it }
        val thumbOut = d(4, 9) / hs > 0.6f

        val g = if (idx && !mid && !ring && !pinky && thumbOut) "volume"
        else when (count) { 1 -> "1"; 2 -> "2"; 3 -> "3"; 4 -> "4"; else -> "none" }

        if (g == candidate) stable++ else { candidate = g; stable = 1 }
        if (stable < 4) return
        val justActivated = active != candidate
        active = candidate
        val now = System.currentTimeMillis()
        val svc = GestureAccessibilityService.instance

        when (active) {
            "volume" -> {
                val r = ((d(4, 8) / hs - 0.15f) / 0.95f).coerceIn(0f, 1f)
                smooth = if (smooth < 0) r else smooth * 0.7f + r * 0.3f
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val v = (smooth * max).roundToInt()
                if (v != lastVol) {
                    lastVol = v
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, v, AudioManager.FLAG_SHOW_UI)
                }
            }
            "1" -> if (now - lastRepeat > 900) { lastRepeat = now; svc?.scroll(true) }
            "2" -> if (now - lastRepeat > 900) { lastRepeat = now; svc?.scroll(false) }
            "3" -> if (justActivated) svc?.doubleTap()
            "4" -> if (justActivated) {
                am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            }
        }
        if (active != "volume") { smooth = -1f; lastVol = -1 }
    }
}
