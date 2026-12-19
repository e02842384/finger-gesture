package com.fingergesture

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var dotsRow: LinearLayout
    private lateinit var mainBtn: TextView
    private lateinit var setupBox: LinearLayout
    private lateinit var wfBox: LinearLayout
    private lateinit var gScroll: ScrollView
    private lateinit var wScroll: ScrollView
    private lateinit var tabG: TextView
    private lateinit var tabW: TextView
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(24), dp(16), dp(8))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(4), C_W); setColor(C_BLACK) }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        })
        head.addView(txt("Finger Gesture", 24f, C_W, true).apply {
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12) }
        })
        root.addView(head)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = shape(C_CARD, 22, 1)
            setPadding(dp(4), dp(4), dp(4), dp(4)); layoutParams = lp(top = 16)
        }
        tabG = tab("التحكم بالأصابع") { showTab(0) }
        tabW = tab("Workflows") { showTab(1) }
        tabs.addView(tabG); tabs.addView(tabW)
        root.addView(tabs)

        val frame = FrameLayout(this).apply { layoutParams = lp(-1, 0, 4, 1f) }
        gScroll = ScrollView(this).apply { addView(buildGestureTab()) }
        wfBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(24)) }
        wScroll = ScrollView(this).apply { addView(wfBox) }
        frame.addView(gScroll); frame.addView(wScroll)
        root.addView(frame)
        setContentView(root)
        showTab(0)
    }

    private fun tab(t: String, f: () -> Unit) = TextView(this).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(8), dp(11), dp(8), dp(11))
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        setOnClickListener { f() }
    }

    private fun showTab(i: Int) {
        currentTab = i
        gScroll.visibility = if (i == 0) View.VISIBLE else View.GONE
        wScroll.visibility = if (i == 1) View.VISIBLE else View.GONE
        listOf(tabG, tabW).forEachIndexed { k, t ->
            val on = k == i
            t.setTextColor(if (on) C_BLACK else C_GRAY)
            t.background = if (on) shape(C_W, 18) else null
        }
        refresh()
    }

    // ---------------- Gesture tab ----------------
    private fun buildGestureTab(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(24)) }
        box.addView(txt("تحكم في هاتفك بحركات أصابعك", 15f, C_GRAY).apply { setPadding(dp(2), dp(12), 0, 0) })
        val status = card()
        status.addView(txt("الحالة", 13f, C_GRAY))
        dotsRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        status.addView(dotsRow)
        box.addView(status)

        setupBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setupBox.addView(btn("تفعيل خدمة الإتاحة") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        setupBox.addView(btn("السماح بالكاميرا والإشعارات") {
            requestPermissions(arrayOf(Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        box.addView(setupBox)

        mainBtn = TextView(this).apply {
            textSize = 18f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(18), dp(16), dp(18)); layoutParams = lp(top = 18)
            setOnClickListener { toggle() }
        }
        box.addView(mainBtn)

        val g = card()
        g.addView(txt("الحركات", 13f, C_GRAY))
        listOf(
            "1" to "صباع واحد (الإبهام مقفول): سكرول لتحت",
            "2" to "صباعين: سكرول لفوق",
            "3" to "3 صوابع: دبل كليك في نص الشاشة",
            "4" to "4 صوابع: إيقاف / تشغيل الفيديو",
            "L" to "إبهام + سبابة: ابعدهم يعلي الصوت وقربهم يوطيه"
        ).forEach { (n, d) -> g.addView(gestureRow(n, d)) }
        box.addView(g)
        return box
    }

    private fun gestureRow(n: String, d: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(12), 0, 0)
        addView(TextView(context).apply {
            text = n; textSize = 15f; setTextColor(C_BLACK); gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(C_W) }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        })
        addView(txt(d, 14f, C_W).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) } })
    }

    private fun statusRow(label: String, ok: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(6), 0, dp(6))
        addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (ok) setColor(C_W) else { setColor(C_BLACK); setStroke(dp(2), C_GRAY) }
            }
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
        })
        addView(txt(label, 15f, if (ok) C_W else C_GRAY).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) } })
        addView(txt(if (ok) "جاهز" else "غير مفعّل", 12f, if (ok) C_W else C_GRAY))
    }

    private fun camOk() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun accOk() = GestureAccessibilityService.instance != null

    private fun toggle() {
        if (CameraService.running) {
            stopService(Intent(this, CameraService::class.java))
        } else {
            if (!accOk()) { Toast.makeText(this, "فعّل خدمة الإتاحة الأول", Toast.LENGTH_SHORT).show(); return }
            if (!camOk()) { Toast.makeText(this, "اسمح بالكاميرا الأول", Toast.LENGTH_SHORT).show(); return }
            ContextCompat.startForegroundService(this, Intent(this, CameraService::class.java))
        }
        mainBtn.postDelayed({ refresh() }, 500)
    }

    // ---------------- Workflows tab ----------------
    private fun refreshWf() {
        wfBox.removeAllViews()
        wfBox.addView(txt("خلّي هاتفك يشتغل لوحده: ضغطات، سكرول، فتح تطبيقات ومواقع.", 15f, C_GRAY).apply { setPadding(dp(2), dp(12), 0, 0) })
        if (!accOk()) {
            val c = card()
            c.addView(txt("لازم تفعّل خدمة الإتاحة عشان الورك فلو يقدر يتحكم في الهاتف.", 14f, C_W))
            c.addView(btn("تفعيل خدمة الإتاحة", true) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
            wfBox.addView(c)
        }
        val list = Store.load(this)
        if (list.isEmpty()) {
            val c = card()
            c.addView(txt("لسه معندكش ورك فلو", 16f, C_W, true))
            c.addView(txt("اعمل أول واحد واختار الخطوات من الحاجات الجاهزة.", 13f, C_GRAY))
            wfBox.addView(c)
        }
        list.forEach { wfBox.addView(wfCard(it)) }
        wfBox.addView(btn("＋ ورك فلو جديد", true) { newWorkflow() }.apply { layoutParams = lp(top = 16) })
    }

    private fun wfCard(wf: Workflow): View {
        val c = card()
        c.addView(txt(wf.name, 17f, C_W, true))
        val rep = if (wf.repeatAll == 0) "بلا نهاية" else "× ${wf.repeatAll}"
        c.addView(txt("${wf.steps.size} خطوة • تكرار: $rep", 12f, C_GRAY))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn("▶ تشغيل", true) { runWf(wf, 0, wf.steps.size - 1, wf.repeatAll) }.apply { layoutParams = lp(0, -2, 10, 1f) })
        row.addView(btn("تعديل") { openEditor(wf.id) }.apply { layoutParams = lp(0, -2, 10, 1f).apply { marginStart = dp(8) } })
        row.addView(btn("⋮") { wfMenu(wf) }.apply { layoutParams = lp(dp(52), -2, 10).apply { marginStart = dp(8) } })
        c.addView(row)
        return c
    }

    private fun openEditor(id: String) = startActivity(Intent(this, WorkflowEditorActivity::class.java).putExtra("id", id))

    private fun wfMenu(wf: Workflow) {
        sheet(wf.name, null) { body, close ->
            fun opt(t: String, f: () -> Unit) = body.addView(btn(t) { close(); f() })
            opt("إعادة تسمية") { renameWf(wf) }
            opt("نسخ الورك فلو") {
                val n = Workflow(name = wf.name + " (نسخة)", repeatAll = wf.repeatAll)
                wf.steps.forEach { n.steps.add(it.copy()) }
                Store.upsert(this, n); refresh()
            }
            opt("حذف") {
                sheet("حذف \"${wf.name}\"؟", "حذف", onOk = { Store.delete(this, wf.id); refresh(); true }) { b, _ ->
                    b.addView(txt("الورك فلو هيتمسح نهائيًا.", 14f, C_GRAY))
                }
            }
        }
    }

    private fun renameWf(wf: Workflow) {
        var nf: EditText? = null
        sheet("اسم الورك فلو", "حفظ", onOk = {
            val n = nf?.text.toString().trim()
            if (n.isNotEmpty()) { wf.name = n; Store.upsert(this, wf); refresh() }
            true
        }) { body, _ -> nf = field(wf.name); body.addView(nf) }
    }

    private fun newWorkflow() {
        var nf: EditText? = null
        var tpl = 0
        sheet("ورك فلو جديد", "إنشاء", onOk = {
            val name = nf?.text.toString().trim().ifEmpty { "ورك فلو" }
            val wf = Workflow(name = name)
            if (tpl == 1) { wf.repeatAll = 20; wf.steps.add(Step(T.DOWN, delay = 4000)) }
            Store.upsert(this, wf)
            openEditor(wf.id)
            true
        }) { body, _ ->
            nf = field("ورك فلو ${Store.load(this).size + 1}"); body.addView(nf)
            body.addView(txt("ابدأ من:", 12f, C_GRAY).apply { setPadding(0, dp(12), 0, 0) })
            val a = txt("فاضي", 14f, C_BLACK, true)
            val b = txt("سكرول تلقائي (قالب): سكرول لتحت كل 4 ثواني", 14f, C_W, true)
            fun style() {
                for ((i, t) in listOf(a, b).withIndex()) {
                    val on = tpl == i
                    t.setTextColor(if (on) C_BLACK else C_W)
                    t.background = if (on) shape(C_W, 14) else shape(C_BLACK, 14, 1, C_LINE2)
                    t.setPadding(dp(14), dp(12), dp(14), dp(12))
                    t.layoutParams = lp(top = 8)
                }
            }
            a.setOnClickListener { tpl = 0; style() }
            b.setOnClickListener { tpl = 1; style() }
            style(); body.addView(a); body.addView(b)
        }
    }

    // ---------------- common ----------------
    private fun refresh() {
        dotsRow.removeAllViews()
        dotsRow.addView(statusRow("خدمة الإتاحة", accOk()))
        dotsRow.addView(statusRow("الكاميرا", camOk()))
        dotsRow.addView(statusRow("التحكم بالأصابع", CameraService.running))
        setupBox.visibility = if (accOk() && camOk()) View.GONE else View.VISIBLE
        val run = CameraService.running
        mainBtn.text = if (run) "إيقاف" else "تشغيل"
        mainBtn.setTextColor(if (run) C_W else C_BLACK)
        mainBtn.background = if (run) shape(C_BLACK, 20, 2, C_W) else shape(C_W, 20)
        refreshWf()
    }

    override fun onResume() { super.onResume(); refresh() }
    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) { refresh() }
}
