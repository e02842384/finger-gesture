package com.fingergesture

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
        root.addView(TextView(this).apply {
            textSize = 16f
            text = "التحكم بالأصابع:\n" +
                "• صباع واحد (الإبهام مقفول) = سكرول لتحت\n" +
                "• صباعين = سكرول لفوق\n" +
                "• 3 صوابع = دبل كليك في نص الشاشة\n" +
                "• 4 صوابع = إيقاف/تشغيل الفيديو\n" +
                "• الإبهام والسبابة مفتوحين (زي حرف L) = التحكم في الصوت: كل ما تبعدهم الصوت يعلى وكل ما تقربهم يوطى\n\n" +
                "الخطوات:"
        })
        root.addView(btn("1) تفعيل خدمة الإتاحة (Finger Gesture)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(btn("2) السماح بالكاميرا والإشعارات") {
            requestPermissions(arrayOf(Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        root.addView(btn("3) تشغيل") {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                Toast.makeText(this, "اسمح بالكاميرا الأول", Toast.LENGTH_SHORT).show()
            else ContextCompat.startForegroundService(this, Intent(this, CameraService::class.java))
        })
        root.addView(btn("إيقاف") { stopService(Intent(this, CameraService::class.java)) })
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
