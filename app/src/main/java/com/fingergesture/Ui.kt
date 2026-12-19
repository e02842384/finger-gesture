package com.fingergesture

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.core.widget.doAfterTextChanged

val C_W = Color.WHITE
val C_BLACK = Color.BLACK
val C_CARD = Color.parseColor("#111111")
val C_LINE = Color.parseColor("#2A2A2A")
val C_LINE2 = Color.parseColor("#3A3A3A")
val C_GRAY = Color.parseColor("#9A9A9A")

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.shape(fill: Int, radius: Int, stroke: Int = 0, strokeColor: Int = C_LINE) =
    GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat()
        if (stroke > 0) setStroke(dp(stroke), strokeColor)
    }

fun Context.txt(t: String, size: Float = 15f, color: Int = C_W, bold: Boolean = false) = TextView(this).apply {
    text = t; textSize = size; setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
}

fun Context.lp(w: Int = -1, h: Int = -2, top: Int = 0, weight: Float = 0f) =
    LinearLayout.LayoutParams(w, h, weight).apply { topMargin = dp(top) }

fun Context.card(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = shape(C_CARD, 24, 1)
    setPadding(dp(18), dp(18), dp(18), dp(18))
    layoutParams = lp(top = 14)
}

fun Context.btn(t: String, filled: Boolean = false, onClick: () -> Unit) = TextView(this).apply {
    text = t; textSize = 15f; gravity = Gravity.CENTER
    setTypeface(typeface, Typeface.BOLD)
    setTextColor(if (filled) C_BLACK else C_W)
    background = if (filled) shape(C_W, 16) else shape(C_BLACK, 16, 1, C_W)
    setPadding(dp(16), dp(13), dp(16), dp(13))
    layoutParams = lp(top = 10)
    setOnClickListener { onClick() }
}

fun Context.field(value: String = "", hint: String = "", number: Boolean = false, decimal: Boolean = false) =
    EditText(this).apply {
        setText(value); this.hint = hint
        setTextColor(C_W); setHintTextColor(C_GRAY); textSize = 15f
        background = shape(C_BLACK, 14, 1, C_LINE2)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        inputType = if (number) InputType.TYPE_CLASS_NUMBER or (if (decimal) InputType.TYPE_NUMBER_FLAG_DECIMAL else 0)
        else InputType.TYPE_CLASS_TEXT
        layoutParams = lp(top = 6)
        setSingleLine(true)
    }

fun Context.optRow(name: String, hint: String, onClick: () -> Unit) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = shape(C_BLACK, 16, 1, C_LINE2)
    setPadding(dp(14), dp(12), dp(14), dp(12))
    layoutParams = lp(top = 8)
    addView(txt(name, 15f, C_W, true))
    if (hint.isNotEmpty()) addView(txt(hint, 12f, C_GRAY))
    setOnClickListener { onClick() }
}

fun Activity.sheet(
    title: String, okText: String? = "حفظ", onOk: () -> Boolean = { true },
    build: (LinearLayout, () -> Unit) -> Unit
): Dialog {
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(C_CARD, 24, 1, C_LINE2)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    col.addView(txt(title, 18f, C_W, true))
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
    build(body) { d.dismiss() }
    col.addView(body)
    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 8) }
    row.addView(btn(if (okText == null) "إغلاق" else "إلغاء") { d.dismiss() }.apply { layoutParams = lp(0, -2, 0, 1f) })
    if (okText != null) {
        row.addView(btn(okText, true) { if (onOk()) d.dismiss() }.apply {
            layoutParams = lp(0, -2, 0, 1f).apply { marginStart = dp(10) }
        })
    }
    col.addView(row)
    d.setContentView(ScrollView(this).apply { addView(col) })
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    d.show()
    d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
    return d
}

fun Activity.ensureService(): GestureAccessibilityService? {
    val s = GestureAccessibilityService.instance
    if (s == null) {
        Toast.makeText(this, "فعّل خدمة الإتاحة الأول", Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    return s
}

fun Activity.runWf(wf: Workflow, start: Int, end: Int, rounds: Int) {
    if (wf.steps.isEmpty()) { Toast.makeText(this, "الورك فلو فاضي", Toast.LENGTH_SHORT).show(); return }
    val s = ensureService() ?: return
    if (s.isRunning) { Toast.makeText(this, "في ورك فلو شغال، أوقفه الأول", Toast.LENGTH_SHORT).show(); return }
    s.runWorkflow(wf, start, end, rounds)
    moveTaskToBack(true)
}

private class AppItem(val pkg: String, val label: String)

fun Activity.pickApp(onPick: (String, String) -> Unit) {
    val pm = packageManager
    val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val all = pm.queryIntentActivities(q, 0)
        .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    var shown: List<AppItem> = all
    val icons = HashMap<String, Drawable?>()
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(C_CARD, 24, 1, C_LINE2)
        setPadding(dp(18), dp(18), dp(18), dp(14))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    col.addView(txt("اختر تطبيق", 18f, C_W, true))
    val search = field("", "ابحث عن تطبيق...")
    col.addView(search)
    val list = ListView(this).apply {
        divider = null
        layoutParams = lp(-1, (resources.displayMetrics.heightPixels * 0.5).toInt(), 8)
    }
    val act = this
    val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int): Any = shown[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, v: View?, parent: ViewGroup?): View {
            val a = shown[p]
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(8), dp(4), dp(8)); layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val iv = ImageView(act).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                setImageDrawable(icons.getOrPut(a.pkg) { try { pm.getApplicationIcon(a.pkg) } catch (e: Exception) { null } })
            }
            val tv = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) }
                addView(txt(a.label, 15f, C_W, true))
                addView(txt(a.pkg, 11f, C_GRAY))
            }
            row.addView(iv); row.addView(tv)
            return row
        }
    }
    list.adapter = adapter
    list.setOnItemClickListener { _, _, pos, _ -> d.dismiss(); onPick(shown[pos].pkg, shown[pos].label) }
    search.doAfterTextChanged {
        val k = it.toString().trim().lowercase()
        shown = if (k.isEmpty()) all else all.filter { x -> x.label.lowercase().contains(k) || x.pkg.lowercase().contains(k) }
        adapter.notifyDataSetChanged()
    }
    col.addView(list)
    col.addView(btn("إلغاء") { d.dismiss() })
    d.setContentView(col)
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    d.show()
    d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
}
