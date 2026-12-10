package io.github.rdilipkumar.companion.connectors.screen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.View
import android.view.WindowManager

class TouchMarks(context: Context) {
  private val windowManager = context.getSystemService(WindowManager::class.java)
  private val view = MarkView(context)
  private var attached = false

  fun attach() {
    if (attached) return
    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT,
    ).apply {
      layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
      fitInsetsTypes = 0
    }
    windowManager.addView(view, params)
    attached = true
  }

  fun detach() {
    if (!attached) return
    windowManager.removeViewImmediate(view)
    attached = false
  }

  fun show(xPx: Float, yPx: Float) {
    if (attached) view.post { view.add(xPx, yPx) }
  }
}

private class MarkView(context: Context) : View(context) {
  private class Mark(val xPx: Float, val yPx: Float, val startMs: Long)

  private val marks = mutableListOf<Mark>()
  private val density = resources.displayMetrics.density
  private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = RING_WIDTH_DP * density
    color = Color.rgb(255, 64, 129)
  }
  private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 64, 129) }

  fun add(xPx: Float, yPx: Float) {
    marks += Mark(xPx, yPx, SystemClock.uptimeMillis())
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    val now = SystemClock.uptimeMillis()
    marks.removeAll { now - it.startMs > SHOW_MS }
    for (mark in marks) {
      val progress = (now - mark.startMs) / SHOW_MS.toFloat()
      val alpha = ((1 - progress) * 255).toInt()
      ring.alpha = alpha
      dot.alpha = alpha / 2
      canvas.drawCircle(mark.xPx, mark.yPx, (START_RADIUS_DP + GROW_DP * progress) * density, ring)
      canvas.drawCircle(mark.xPx, mark.yPx, DOT_RADIUS_DP * density, dot)
    }
    if (marks.isNotEmpty()) postInvalidateOnAnimation()
  }

  private companion object {
    const val SHOW_MS = 900L
    const val START_RADIUS_DP = 14f
    const val GROW_DP = 26f
    const val DOT_RADIUS_DP = 8f
    const val RING_WIDTH_DP = 4f
  }
}
