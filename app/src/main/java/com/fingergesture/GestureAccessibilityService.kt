package com.fingergesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class GestureAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: GestureAccessibilityService? = null }

    private val main = Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    @Volatile var stopRequested = false
    @Volatile var isRunning = false
    private var pill: View? = null
    private var pillText: TextView? = null
    private var pickerLayer: PickerView? = null
    private var pickerBar: View? = null

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; stopRequested = true; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    // ---------- helpers ----------
    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds; b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    private fun overlayParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT).apply {
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    // ---------- finger-gesture helpers (used by the camera engine) ----------
    fun scroll(scrollDown: Boolean) {
        val (w, h) = screenSize()
        val x = w / 2f; val a = h * 0.7f; val b = h * 0.3f
        val p = Path()
        if (scrollDown) { p.moveTo(x, a); p.lineTo(x, b) } else { p.moveTo(x, b); p.lineTo(x, a) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, 250)).build(), null, null)
    }

    fun doubleTap() {
        val (w, h) = screenSize()
        dispatchGesture(tapDesc(w / 2f, h / 2f, 50, 2), null, null)
    }

    // ---------- gesture builders ----------
    private fun tapDesc(x: Float, y: Float, dur: Long, taps: Int): GestureDescription {
        val p = Path().apply { moveTo(x, y) }
        val b = GestureDescription.Builder()
        for (i in 0 until taps) b.addStroke(GestureDescription.StrokeDescription(p, i * 150L, dur))
        return b.build()
    }

    private fun swipeDesc(x1: Float, y1: Float, x2: Float, y2: Float): GestureDescription {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, 350)).build()
    }

    private fun dispatchSync(g: GestureDescription): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        val sent = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { ok = true; latch.countDown() }
            override fun onCancelled(d: GestureDescription?) { latch.countDown() }
        }, main)
        if (!sent) return false
        latch.await(5, TimeUnit.SECONDS)
        return ok
    }

    // ---------- overlays ----------
    private fun showIndicator(x: Int, y: Int) {
        main.post {
            try {
                val size = dp(64)
                val v = RingView(this)
                val p = overlayParams(size, size, false).apply {
                    gravity = Gravity.TOP or Gravity.START; this.x = x - size / 2; this.y = y - size / 2
                }
                wm.addView(v, p)
                main.postDelayed({ try { wm.removeView(v) } catch (e: Exception) { } }, 700)
            } catch (e: Exception) { Log.e("WF", "indicator", e) }
        }
    }

    private fun showPill(name: String) {
        hidePill()
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = shape(C_BLACK, 30, 1, C_W)
            setPadding(dp(16), dp(8), dp(8), dp(8)); layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val t = txt(name, 13f, C_W, true)
        pillText = t
        val stop = txt("إيقاف", 13f, C_BLACK, true).apply {
            background = shape(C_W, 20); setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12) }
            setOnClickListener { stopRequested = true }
        }
        ll.addView(t); ll.addView(stop)
        val p = overlayParams(-2, -2, true).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(36) }
        try { wm.addView(ll, p); pill = ll } catch (e: Exception) { Log.e("WF", "pill", e) }
    }

    private fun hidePill() {
        pill?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        pill = null; pillText = null
    }

    private fun status(s: String) { main.post { pillText?.text = s } }

    // ---------- point picker ----------
    fun startPicker(wfId: String, init: IntArray?, onDone: (IntArray?) -> Unit) {
        main.post {
            closePicker()
            val (sw, sh) = screenSize()
            val layer = PickerView(this)
            layer.px = init?.get(0) ?: (sw / 2); layer.py = init?.get(1) ?: (sh / 2)
            val layerParams = overlayParams(-1, -1, true)
            wm.addView(layer, layerParams); pickerLayer = layer

            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = shape(C_BLACK, 24, 1, C_W)
                setPadding(dp(14), dp(12), dp(14), dp(14)); layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val hint = txt("اضغط على الشاشة أو اسحب لتحديد النقطة", 13f, C_GRAY)
            val coords = txt("X: ${layer.px}   Y: ${layer.py}", 16f, C_W, true)
            layer.onMove = { x, y -> coords.text = "X: $x   Y: $y" }
            var nav = false
            fun finish(res: IntArray?) {
                closePicker()
                onDone(res)
                startActivity(Intent(this, WorkflowEditorActivity::class.java).putExtra("id", wfId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            }
            val toggle = btn("تنقّل بين الشاشات") {}
            toggle.setOnClickListener {
                nav = !nav
                val p = layer.layoutParams as WindowManager.LayoutParams
                p.flags = if (nav) p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                else p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                try { wm.updateViewLayout(layer, p) } catch (e: Exception) { }
                layer.dim = if (nav) 0x18 else 0x66; layer.invalidate()
                toggle.text = if (nav) "رجوع للاختيار" else "تنقّل بين الشاشات"
                hint.text = if (nav) "تقدر تتنقل في الهاتف براحتك، وبعدين اضغط رجوع للاختيار" else "اضغط على الشاشة أو اسحب لتحديد النقطة"
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val cancel = btn("إلغاء") { finish(null) }.apply { layoutParams = lp(0, -2, 8, 1f) }
            val ok = btn("تأكيد", true) { finish(intArrayOf(layer.px, layer.py)) }.apply {
                layoutParams = lp(0, -2, 8, 1f).apply { marginStart = dp(8) }
            }
            toggle.layoutParams = lp(-1, -2, 8)
            row.addView(cancel); row.addView(ok)
            bar.addView(hint); bar.addView(coords); bar.addView(toggle); bar.addView(row)
            val bp = overlayParams((sw * 0.92).toInt(), -2, true).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = dp(30)
            }
            wm.addView(bar, bp); pickerBar = bar
        }
    }

    private fun closePicker() {
        pickerLayer?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        pickerBar?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        pickerLayer = null; pickerBar = null
    }

    // ---------- workflow runner ----------
    fun runWorkflow(wf: Workflow, start: Int, end: Int, rounds: Int) {
        if (isRunning) return
        stopRequested = false; isRunning = true
        val steps = wf.steps.map { it.copy() }
        main.post { showPill(wf.name) }
        Thread {
            try {
                sleepMs(1300)
                var round = 0
                while (!stopRequested && (rounds == 0 || round < rounds)) {
                    round++
                    for (i in start..minOf(end, steps.size - 1)) {
                        if (stopRequested) break
                        execStep(steps, i, wf.name, round, rounds)
                    }
                }
            } catch (e: Exception) {
                Log.e("WF", "run", e)
            } finally {
                isRunning = false
                main.post { hidePill() }
            }
        }.start()
    }

    fun stopWorkflow() { stopRequested = true }

    private fun sleepMs(ms: Long) {
        var left = ms
        while (left > 0 && !stopRequested) { val s = minOf(left, 50L); Thread.sleep(s); left -= s }
    }

    private fun execStep(steps: List<Step>, i: Int, name: String, round: Int, rounds: Int) {
        val st = steps[i]
        status("$name • خطوة ${i + 1}/${steps.size}" + if (rounds != 1) " • جولة $round" else "")
        if (st.type == T.LOOP) {
            val from = (st.a - 1).coerceAtLeast(0)
            val to = minOf(st.b - 1, i - 1)
            if (to < from) return
            repeat(st.c.coerceAtLeast(1)) {
                if (stopRequested) return
                for (j in from..to) {
                    if (stopRequested) return
                    execStep(steps, j, name, round, rounds)
                }
            }
            return
        }
        repeat(st.repeat.coerceAtLeast(1)) {
            if (stopRequested) return
            doStep(st)
            sleepMs(st.delay.toLong())
        }
    }

    private fun doStep(st: Step) {
        val (w, h) = screenSize()
        when (st.type) {
            T.TAP -> { showIndicator(st.a, st.b); dispatchSync(tapDesc(st.a.toFloat(), st.b.toFloat(), 50, 1)) }
            T.DTAP -> { showIndicator(st.a, st.b); dispatchSync(tapDesc(st.a.toFloat(), st.b.toFloat(), 50, 2)) }
            T.LONG -> { showIndicator(st.a, st.b); dispatchSync(tapDesc(st.a.toFloat(), st.b.toFloat(), st.c.coerceAtLeast(300).toLong(), 1)) }
            T.DOWN -> dispatchSync(swipeDesc(w * 0.5f, h * 0.72f, w * 0.5f, h * 0.28f))
            T.UP -> dispatchSync(swipeDesc(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.72f))
            T.LEFT -> dispatchSync(swipeDesc(w * 0.8f, h * 0.5f, w * 0.2f, h * 0.5f))
            T.RIGHT -> dispatchSync(swipeDesc(w * 0.2f, h * 0.5f, w * 0.8f, h * 0.5f))
            T.APP -> openApp(st.s)
            T.URL -> openUrl(st.s)
            T.WAIT -> sleepMs(st.a.toLong())
            T.TEXT -> typeText(st.s)
            T.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            T.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            T.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        }
    }

    private fun openApp(pkg: String) {
        val i = packageManager.getLaunchIntentForPackage(pkg) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try { startActivity(i) } catch (e: Exception) { Log.e("WF", "openApp", e) }
    }

    private fun openUrl(url: String) {
        val u = if (url.contains("://")) url else "https://$url"
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { Log.e("WF", "openUrl", e) }
    }

    private fun findEditable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isEditable) return n
        for (i in 0 until n.childCount) { val r = findEditable(n.getChild(i)); if (r != null) return r }
        return null
    }

    private fun typeText(t: String) {
        val node = findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(rootInActiveWindow) ?: return
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t) }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
}
