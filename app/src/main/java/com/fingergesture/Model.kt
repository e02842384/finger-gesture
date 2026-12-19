package com.fingergesture

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object T {
    const val TAP = "TAP"; const val DTAP = "DTAP"; const val LONG = "LONG"
    const val UP = "UP"; const val DOWN = "DOWN"; const val LEFT = "LEFT"; const val RIGHT = "RIGHT"
    const val APP = "APP"; const val URL = "URL"; const val WAIT = "WAIT"; const val TEXT = "TEXT"
    const val BACK = "BACK"; const val HOME = "HOME"; const val RECENTS = "RECENTS"; const val LOOP = "LOOP"
}

/** a,b = x,y (or from,to for LOOP; a = ms for WAIT) ; c = long-press ms / loop times ; s,s2 = package,label / url / text */
data class Step(
    var type: String, var a: Int = 0, var b: Int = 0, var c: Int = 0,
    var s: String = "", var s2: String = "", var repeat: Int = 1, var delay: Int = 700
) {
    fun toJson(): JSONObject = JSONObject().put("type", type).put("a", a).put("b", b).put("c", c)
        .put("s", s).put("s2", s2).put("repeat", repeat).put("delay", delay)

    companion object {
        fun fromJson(o: JSONObject) = Step(
            o.getString("type"), o.optInt("a"), o.optInt("b"), o.optInt("c"),
            o.optString("s"), o.optString("s2"), o.optInt("repeat", 1), o.optInt("delay", 700)
        )
        fun defaultDelay(type: String) = when (type) { T.APP, T.URL -> 2500; T.WAIT, T.LOOP -> 0; else -> 700 }
    }
}

fun Step.title(): String = when (type) {
    T.TAP -> "ضغطة عند ($a, $b)"
    T.DTAP -> "ضغطتين عند ($a, $b)"
    T.LONG -> "ضغط مطوّل عند ($a, $b)"
    T.DOWN -> "سكرول لتحت"
    T.UP -> "سكرول لفوق"
    T.LEFT -> "سحب لليسار"
    T.RIGHT -> "سحب لليمين"
    T.APP -> "فتح تطبيق: " + s2.ifEmpty { s }
    T.URL -> "فتح رابط"
    T.WAIT -> "انتظار ${a / 1000.0} ثانية"
    T.TEXT -> "كتابة نص"
    T.BACK -> "رجوع"
    T.HOME -> "الشاشة الرئيسية"
    T.RECENTS -> "التطبيقات الأخيرة"
    T.LOOP -> "تكرار الخطوات من $a إلى $b"
    else -> type
}

fun Step.subtitle(): String {
    val p = mutableListOf<String>()
    when (type) {
        T.URL, T.TEXT -> p.add(s)
        T.LOOP -> p.add("$c مرة")
        T.LONG -> p.add("${c} م.ث")
    }
    if (repeat > 1) p.add("× $repeat")
    if (type != T.WAIT && type != T.LOOP) p.add("انتظار بعدها ${delay / 1000.0}ث")
    return p.joinToString(" • ")
}

class Workflow(
    var id: String = UUID.randomUUID().toString(),
    var name: String,
    var repeatAll: Int = 1,
    val steps: MutableList<Step> = mutableListOf()
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("repeat", repeatAll)
        .put("steps", JSONArray(steps.map { it.toJson() }))

    companion object {
        fun fromJson(o: JSONObject): Workflow {
            val w = Workflow(o.getString("id"), o.getString("name"), o.optInt("repeat", 1))
            val a = o.optJSONArray("steps") ?: JSONArray()
            for (i in 0 until a.length()) w.steps.add(Step.fromJson(a.getJSONObject(i)))
            return w
        }
    }
}

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("wf", Context.MODE_PRIVATE)

    fun load(c: Context): MutableList<Workflow> {
        val out = mutableListOf<Workflow>()
        try {
            val a = JSONArray(prefs(c).getString("data", "[]"))
            for (i in 0 until a.length()) out.add(Workflow.fromJson(a.getJSONObject(i)))
        } catch (e: Exception) { }
        return out
    }

    fun save(c: Context, list: List<Workflow>) {
        prefs(c).edit().putString("data", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    fun get(c: Context, id: String) = load(c).firstOrNull { it.id == id }

    fun upsert(c: Context, w: Workflow) {
        val l = load(c)
        val i = l.indexOfFirst { it.id == w.id }
        if (i >= 0) l[i] = w else l.add(w)
        save(c, l)
    }

    fun delete(c: Context, id: String) = save(c, load(c).filter { it.id != id })
}

/** Passing the picked screen point from the overlay back to the editor. */
object Bridge {
    @Volatile var result: IntArray? = null
    @Volatile var done = false
    @Volatile var stepIndex = -1
    @Volatile var newType: String? = null
}
