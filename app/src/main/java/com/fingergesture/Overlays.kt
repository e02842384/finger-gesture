package com.fingergesture

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

/** Full-screen layer used to pick a point on the screen. */
class PickerView(ctx: Context) : View(ctx) {
    var px = 0
    var py = 0
    var dim = 0x66
    var onMove: ((Int, Int) -> Unit)? = null

    private val ringOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(6).toFloat(); color = Color.BLACK }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(3).toFloat(); color = Color.WHITE }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val line = Paint().apply { color = Color.argb(140, 255, 255, 255); strokeWidth = 2f }
    private val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = ctx.dp(14).toFloat(); typeface = Typeface.DEFAULT_BOLD }
    private val lblBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val lblBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.WHITE }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.argb(dim, 0, 0, 0))
        val loc = IntArray(2); getLocationOnScreen(loc)
        val cx = (px - loc[0]).toFloat(); val cy = (py - loc[1]).toFloat()
        c.drawLine(0f, cy, width.toFloat(), cy, line)
        c.drawLine(cx, 0f, cx, height.toFloat(), line)
        val r = context.dp(26).toFloat()
        c.drawCircle(cx, cy, r, ringOuter); c.drawCircle(cx, cy, r, ring)
        c.drawCircle(cx, cy, context.dp(3).toFloat(), dot)
        val t = "X: $px   Y: $py"
        val tw = lbl.measureText(t); val pad = context.dp(10).toFloat(); val th = context.dp(34).toFloat()
        var left = cx - tw / 2 - pad
        left = left.coerceIn(0f, (width - tw - 2 * pad).coerceAtLeast(0f))
        var top = cy - r - th - context.dp(10)
        if (top < 0) top = cy + r + context.dp(10)
        val rect = RectF(left, top, left + tw + 2 * pad, top + th)
        c.drawRoundRect(rect, th / 2, th / 2, lblBg)
        c.drawRoundRect(rect, th / 2, th / 2, lblBorder)
        c.drawText(t, left + pad, top + th / 2 + lbl.textSize / 3, lbl)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) {
            px = e.rawX.toInt(); py = e.rawY.toInt()
            onMove?.invoke(px, py); invalidate()
        }
        return true
    }
}

/** Small ring flashed on screen where the workflow taps. */
class RingView(ctx: Context) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
    private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(6).toFloat(); color = Color.BLACK }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(3).toFloat(); color = Color.WHITE }
    override fun onDraw(c: Canvas) {
        val r = width / 2f - context.dp(5)
        c.drawCircle(width / 2f, height / 2f, r, fill)
        c.drawCircle(width / 2f, height / 2f, r, outer)
        c.drawCircle(width / 2f, height / 2f, r, ring)
    }
}
