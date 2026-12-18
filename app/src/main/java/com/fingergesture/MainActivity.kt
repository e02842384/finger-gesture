package com.fingergesture

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.view.ViewOutlineProvider
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val W = Color.WHITE
    private val BLACK = Color.BLACK
    private val CARD = Color.parseColor("#111111")
    private val LINE = Color.parseColor("#2A2A2A")
    private val GRAY = Color.parseColor("#9A9A9A")

    private lateinit var dotsRow: LinearLayout
    private lateinit var mainBtn: TextView
    private lateinit var setupBox: LinearLayout
    private val ui = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: Int, radius: Int, stroke: Int = 0, strokeColor: Int = LINE) =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(radius).toFloat()
            if (stroke > 0) setStroke(dp(stroke), strokeColor)
        }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(CARD, 24, 1)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    }

    private fun outlineBtn(t: String, f: () -> Unit) = TextView(this).apply {
        text = t; textSize = 15f; setTextColor(W); gravity = Gravity.CENTER
        background = shape(BLACK, 16, 1, W)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        setOnClickListener { f() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // Header
        val logo = View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(5), W); setColor(BLACK) }
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        }
        root.addView(logo)
        root.addView(text("Finger Gesture", 30f, W, true).apply { setPadding(0, dp(16), 0, 0) })
        root.addView(text("تحكم في هاتفك بحركات أصابعك", 15f, GRAY).apply { setPadding(0, dp(4), 0, dp(8)) })

        // Status card
        val status = card()
        status.addView(text("الحالة", 13f, GRAY))
        dotsRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        status.addView(dotsRow)
        root.addView(status)
        root.addView(videoCard())

        // Setup (shown only when something is missing)
        setupBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupBox.addView(outlineBtn("تفعيل خدمة الإتاحة") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        setupBox.addView(outlineBtn("السماح بالكاميرا والإشعارات") {
            requestPermissions(arrayOf(Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        root.addView(setupBox)

        // Main button
        mainBtn = TextView(this).apply {
            textSize = 18f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(18), dp(16), dp(18))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) }
            setOnClickListener { toggle() }
        }
        root.addView(mainBtn)

        // Gestures
        val g = card()
        g.addView(text("الحركات", 13f, GRAY))
        listOf(
            "1" to "صباع واحد (الإبهام مقفول): سكرول لتحت",
            "2" to "صباعين: سكرول لفوق",
            "3" to "3 صوابع: دبل كليك في نص الشاشة",
            "4" to "4 صوابع: إيقاف / تشغيل الفيديو",
            "L" to "إبهام + سبابة: ابعدهم يعلي الصوت وقربهم يوطيه"
        ).forEach { (n, d) -> g.addView(gestureRow(n, d)) }
        root.addView(g)

        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
    }

    private var video: VideoView? = null
    private var playIcon: TextView? = null

    private fun videoCard(): LinearLayout {
        val c = card()
        c.addView(text("شرح طريقة التشغيل", 13f, GRAY))
        val frame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(229), dp(440)).apply {
                topMargin = dp(12); gravity = Gravity.CENTER_HORIZONTAL
            }
            background = shape(BLACK, 20, 1)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(20).toFloat()) }
            }
        }
        val vv = VideoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(-1, -1)
            setVideoURI(Uri.parse("android.resource://" + packageName + "/" + R.raw.tutorial))
            setOnPreparedListener { seekTo(100) }
        }
        val icon = TextView(this).apply {
            text = "▶"; textSize = 22f; setTextColor(BLACK); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(W) }
            layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
        }
        vv.setOnCompletionListener { icon.visibility = View.VISIBLE }
        val toggleVideo = View.OnClickListener {
            if (vv.isPlaying) { vv.pause(); icon.visibility = View.VISIBLE }
            else { vv.start(); icon.visibility = View.GONE }
        }
        frame.setOnClickListener(toggleVideo); vv.setOnClickListener(toggleVideo); icon.setOnClickListener(toggleVideo)
        frame.addView(vv); frame.addView(icon)
        c.addView(frame)
        video = vv; playIcon = icon
        return c
    }

    override fun onPause() {
        super.onPause()
        video?.let { if (it.isPlaying) { it.pause(); playIcon?.visibility = View.VISIBLE } }
    }

    private fun gestureRow(n: String, d: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(12), 0, 0)
        addView(TextView(context).apply {
            text = n; textSize = 15f; setTextColor(BLACK); gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(W) }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        })
        addView(text(d, 14f, W).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) }
        })
    }

    private fun statusRow(label: String, ok: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(6), 0, dp(6))
        addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (ok) setColor(W) else { setColor(BLACK); setStroke(dp(2), GRAY) }
            }
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
        })
        addView(text(label, 15f, if (ok) W else GRAY).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) }
        })
        addView(text(if (ok) "جاهز" else "غير مفعّل", 12f, if (ok) W else GRAY))
    }

    private fun camOk() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun accOk() = GestureAccessibilityService.instance != null

    private fun toggle() {
        if (CameraService.running) {
            stopService(Intent(this, CameraService::class.java))
        } else {
            if (!accOk()) { toast("فعّل خدمة الإتاحة الأول"); return }
            if (!camOk()) { toast("اسمح بالكاميرا الأول"); return }
            ContextCompat.startForegroundService(this, Intent(this, CameraService::class.java))
        }
        ui.postDelayed({ refresh() }, 500)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun refresh() {
        val run = CameraService.running
        dotsRow.removeAllViews()
        dotsRow.addView(statusRow("خدمة الإتاحة", accOk()))
        dotsRow.addView(statusRow("الكاميرا", camOk()))
        dotsRow.addView(statusRow("التحكم بالأصابع", run))
        setupBox.visibility = if (accOk() && camOk()) View.GONE else View.VISIBLE
        mainBtn.text = if (run) "إيقاف" else "تشغيل"
        mainBtn.setTextColor(if (run) W else BLACK)
        mainBtn.background = if (run) shape(BLACK, 20, 2, W) else shape(W, 20)
    }

    override fun onResume() { super.onResume(); refresh() }
    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) { refresh() }
}
