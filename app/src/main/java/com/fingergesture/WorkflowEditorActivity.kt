package com.fingergesture

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.core.widget.doAfterTextChanged

class WorkflowEditorActivity : Activity() {
    private lateinit var wf: Workflow
    private lateinit var listBox: LinearLayout
    private lateinit var titleView: TextView

    private val types = listOf(
        Triple(T.TAP, "ضغطة على نقطة", "تحدد مكانها من الشاشة وتظهر لك دايرة بالإحداثيات"),
        Triple(T.DTAP, "ضغطتين ورا بعض", "دبل كليك على نقطة"),
        Triple(T.LONG, "ضغط مطوّل", "تمسك على نقطة لمدة"),
        Triple(T.DOWN, "سكرول لتحت", ""),
        Triple(T.UP, "سكرول لفوق", ""),
        Triple(T.LEFT, "سحب لليسار", ""),
        Triple(T.RIGHT, "سحب لليمين", ""),
        Triple(T.APP, "فتح تطبيق", "تختار من التطبيقات اللي عندك"),
        Triple(T.URL, "فتح موقع", "تكتب الرابط"),
        Triple(T.WAIT, "انتظار", "تستنى كام ثانية"),
        Triple(T.TEXT, "كتابة نص", "يكتب في الخانة المفتوحة"),
        Triple(T.BACK, "رجوع", ""),
        Triple(T.HOME, "الشاشة الرئيسية", ""),
        Triple(T.RECENTS, "التطبيقات الأخيرة", ""),
        Triple(T.LOOP, "تكرار جزء من الخطوات", "كرر الخطوات من رقم لرقم عدد مرات")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id")
        val found = if (id != null) Store.get(this, id) else null
        if (found == null) { finish(); return }
        wf = found

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(22), dp(16), dp(12))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(small("→", true) { finish() }.apply { layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)) })
        titleView = txt(wf.name, 20f, C_W, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12); marginEnd = dp(8) }
            setSingleLine(true)
            setOnClickListener { rename() }
        }
        header.addView(titleView)
        header.addView(btn("▶ تشغيل", true) { runWf(wf, 0, wf.steps.size - 1, wf.repeatAll) }
            .apply { layoutParams = LinearLayout.LayoutParams(-2, -2) })
        root.addView(header)

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(12)) }
        val sc = card()
        sc.addView(txt("تكرار الورك فلو كله", 14f, C_W, true))
        sc.addView(txt("عدد المرات (0 = بلا نهاية لحد ما توقفه)", 12f, C_GRAY))
        val rf = field(wf.repeatAll.toString(), "", true)
        rf.doAfterTextChanged { wf.repeatAll = it.toString().toIntOrNull() ?: 1; save() }
        sc.addView(rf)
        content.addView(sc)
        content.addView(txt("الخطوات", 13f, C_GRAY).apply { setPadding(dp(4), dp(18), 0, 0) })
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listBox)
        root.addView(ScrollView(this).apply { addView(content); layoutParams = lp(-1, 0, 0, 1f) })
        root.addView(btn("＋ إضافة خطوة", true) { addSheet() })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (!::wf.isInitialized) return
        if (Bridge.done) {
            Bridge.done = false
            val r = Bridge.result; Bridge.result = null
            if (r != null) {
                val idx = Bridge.stepIndex
                if (idx >= 0 && idx < wf.steps.size) { wf.steps[idx].a = r[0]; wf.steps[idx].b = r[1] }
                else Bridge.newType?.let { wf.steps.add(Step(it, r[0], r[1], if (it == T.LONG) 800 else 0)) }
                save()
            }
        }
        render()
    }

    private fun save() = Store.upsert(this, wf)

    private fun small(t: String, on: Boolean, f: () -> Unit) = TextView(this).apply {
        text = t; textSize = 16f; setTextColor(C_W); gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(C_BLACK); setStroke(dp(1), C_LINE2) }
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(6) }
        alpha = if (on) 1f else 0.3f
        if (on) setOnClickListener { f() }
    }

    private fun rename() {
        var nf: EditText? = null
        sheet("اسم الورك فلو", "حفظ", onOk = {
            val n = nf?.text.toString().trim()
            if (n.isNotEmpty()) { wf.name = n; save(); render() }
            true
        }) { body, _ -> nf = field(wf.name); body.addView(nf) }
    }

    private fun render() {
        titleView.text = wf.name
        listBox.removeAllViews()
        if (wf.steps.isEmpty()) {
            val c = card()
            c.addView(txt("لسه مفيش خطوات", 15f, C_W, true))
            c.addView(txt("اضغط \"إضافة خطوة\" واختار من الحاجات الجاهزة: ضغطة، سكرول، فتح تطبيق، فتح موقع وغيرها.", 13f, C_GRAY))
            listBox.addView(c)
        }
        wf.steps.forEachIndexed { i, st -> listBox.addView(stepRow(i, st)) }
    }

    private fun stepRow(i: Int, st: Step): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = shape(C_CARD, 20, 1)
            setPadding(dp(12), dp(12), dp(10), dp(12))
            layoutParams = lp(top = 10)
            setOnClickListener { editExisting(i) }
        }
        val badge = TextView(this).apply {
            text = "${i + 1}"; textSize = 14f; setTextColor(C_BLACK); gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(C_W) }
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) }
            addView(txt(st.title(), 15f, C_W, true))
            val sub = st.subtitle()
            if (sub.isNotEmpty()) addView(txt(sub, 12f, C_GRAY).apply { maxLines = 1 })
        }
        row.addView(badge); row.addView(col)
        row.addView(small("↑", i > 0) { move(i, -1) })
        row.addView(small("↓", i < wf.steps.size - 1) { move(i, 1) })
        row.addView(small("⋮", true) { menu(i) })
        return row
    }

    private fun move(i: Int, d: Int) {
        val j = i + d
        if (j < 0 || j >= wf.steps.size) return
        val t = wf.steps[i]; wf.steps[i] = wf.steps[j]; wf.steps[j] = t
        save(); render()
    }

    private fun menu(i: Int) {
        sheet("الخطوة ${i + 1}", null) { body, close ->
            fun opt(t: String, f: () -> Unit) = body.addView(btn(t) { close(); f() })
            opt("تعديل") { editExisting(i) }
            opt("تكرار الخطوة (نسخ)") { wf.steps.add(i + 1, wf.steps[i].copy()); save(); render() }
            opt("تشغيل من هنا للآخر") { runWf(wf, i, wf.steps.size - 1, 1) }
            opt("تشغيل هذه الخطوة فقط") { runWf(wf, i, i, 1) }
            opt("حذف") { wf.steps.removeAt(i); save(); render() }
        }
    }

    private fun addSheet() {
        sheet("إضافة خطوة", null) { body, close ->
            types.forEach { (t, name, hint) -> body.addView(optRow(name, hint) { close(); addType(t) }) }
        }
    }

    private fun add(st: Step) { wf.steps.add(st); save(); render() }

    private fun addType(t: String) {
        when (t) {
            T.TAP, T.DTAP, T.LONG -> startPick(-1, t)
            T.APP -> pickApp { pkg, label -> add(Step(T.APP, s = pkg, s2 = label, delay = 2500)) }
            T.URL, T.TEXT, T.WAIT, T.LOOP -> {
                val st = when (t) {
                    T.WAIT -> Step(T.WAIT, a = 2000, delay = 0)
                    T.LOOP -> Step(T.LOOP, a = 1, b = wf.steps.size.coerceAtLeast(1), c = 2, delay = 0)
                    T.URL -> Step(T.URL, s = "https://", delay = 2500)
                    else -> Step(T.TEXT)
                }
                editStep(-1, st, true) { add(it) }
            }
            else -> add(Step(t, delay = Step.defaultDelay(t)))
        }
    }

    private fun startPick(index: Int, newType: String?) {
        val svc = ensureService() ?: return
        Bridge.result = null; Bridge.done = false; Bridge.stepIndex = index; Bridge.newType = newType
        val init = if (index >= 0) intArrayOf(wf.steps[index].a, wf.steps[index].b) else null
        svc.startPicker(wf.id, init) { r -> Bridge.result = r; Bridge.done = true }
        moveTaskToBack(true)
    }

    private fun editExisting(i: Int) { editStep(i, wf.steps[i], false) { wf.steps[i] = it; save(); render() } }

    private fun editStep(idx: Int, st: Step, isNew: Boolean, onSave: (Step) -> Unit) {
        val w = st.copy()
        val setters = mutableListOf<() -> Unit>()
        fun num(body: LinearLayout, label: String, v: Int, set: (Int) -> Unit) {
            body.addView(txt(label, 12f, C_GRAY).apply { setPadding(0, dp(10), 0, 0) })
            val f = field(v.toString(), "", true); body.addView(f)
            setters.add { set(f.text.toString().toIntOrNull() ?: v) }
        }
        fun dec(body: LinearLayout, label: String, ms: Int, set: (Int) -> Unit) {
            body.addView(txt(label, 12f, C_GRAY).apply { setPadding(0, dp(10), 0, 0) })
            val f = field((ms / 1000.0).toString(), "", true, true); body.addView(f)
            setters.add { set(((f.text.toString().toDoubleOrNull() ?: (ms / 1000.0)) * 1000).toInt()) }
        }
        fun str(body: LinearLayout, label: String, v: String, set: (String) -> Unit) {
            body.addView(txt(label, 12f, C_GRAY).apply { setPadding(0, dp(10), 0, 0) })
            val f = field(v); body.addView(f)
            setters.add { set(f.text.toString().trim()) }
        }
        sheet(if (isNew) "إضافة: ${w.title()}" else "تعديل الخطوة", "حفظ", onOk = {
            setters.forEach { it() }
            if (w.type == T.LOOP && !(w.a >= 1 && w.b >= w.a && w.c >= 1)) {
                Toast.makeText(this, "أرقام التكرار مش صحيحة", Toast.LENGTH_SHORT).show(); false
            } else { onSave(w); true }
        }) { body, close ->
            when (w.type) {
                T.TAP, T.DTAP, T.LONG -> {
                    num(body, "X", w.a) { w.a = it }
                    num(body, "Y", w.b) { w.b = it }
                    if (w.type == T.LONG) num(body, "مدة الضغط (مللي ثانية)", w.c) { w.c = it }
                    if (!isNew && idx >= 0) body.addView(btn("اختيار النقطة من الشاشة") { close(); startPick(idx, null) })
                }
                T.APP -> {
                    val lbl = txt("التطبيق: " + w.s2.ifEmpty { w.s }, 15f).apply { setPadding(0, dp(10), 0, 0) }
                    body.addView(lbl)
                    body.addView(btn("تغيير التطبيق") { pickApp { p, l -> w.s = p; w.s2 = l; lbl.text = "التطبيق: $l" } })
                }
                T.URL -> str(body, "الرابط", w.s) { w.s = it }
                T.TEXT -> str(body, "النص اللي هيتكتب في الخانة المفتوحة", w.s) { w.s = it }
                T.WAIT -> dec(body, "مدة الانتظار (ثواني)", w.a) { w.a = it }
                T.LOOP -> {
                    num(body, "من خطوة رقم", w.a) { w.a = it }
                    num(body, "إلى خطوة رقم", w.b) { w.b = it }
                    num(body, "عدد مرات التكرار", w.c) { w.c = it }
                    body.addView(txt("الخطوات المحددة بتتكرر لما الورك فلو يوصل لخطوة التكرار دي.", 12f, C_GRAY).apply { setPadding(0, dp(10), 0, 0) })
                }
            }
            if (w.type != T.WAIT && w.type != T.LOOP) {
                num(body, "تكرار الخطوة (عدد المرات)", w.repeat) { w.repeat = it.coerceAtLeast(1) }
                dec(body, "انتظار بعد الخطوة (ثواني)", w.delay) { w.delay = it.coerceAtLeast(0) }
            }
        }
    }
}
