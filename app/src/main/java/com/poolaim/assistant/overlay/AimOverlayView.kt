package com.poolaim.assistant.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import com.poolaim.assistant.StateBus
import com.poolaim.assistant.cv.DetStatus
import com.poolaim.assistant.cv.PathType

/**
 * Colors are deliberately saturated (not white) so the detector can ignore
 * our own overlay when it shows up in the screen capture.
 */
class AimOverlayView(ctx: Context) : View(ctx) {

    private val aimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF29B6F6.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f
        pathEffect = DashPathEffect(floatArrayOf(28f, 18f), 0f)
    }
    private val objPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF66BB6A.toInt(); style = Paint.Style.STROKE; strokeWidth = 6f
    }
    private val deflPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFAB47BC.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(14f, 12f), 0f)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFA726.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val warnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFCA28.toInt(); textSize = 44f; typeface = Typeface.DEFAULT_BOLD
    }
    private val confPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFCA28.toInt(); textSize = 34f; typeface = Typeface.DEFAULT_BOLD
    }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val f = StateBus.latestFrame ?: return
        if (f.frameW <= 0 || f.frameH <= 0) return
        val sx = width.toFloat() / f.frameW
        val sy = height.toFloat() / f.frameH

        when (f.status) {
            DetStatus.NO_CUE_BALL ->
                canvas.drawText("Cue ball not detected", 60f, 120f, warnPaint)

            DetStatus.NO_AIM_LINE, DetStatus.LOW_CONFIDENCE -> {
                canvas.drawText("Aim guideline not detected", 60f, 120f, warnPaint)
                canvas.drawText("Confidence: ${(f.confidence * 100).toInt()}% - retrying...", 60f, 180f, warnPaint)
            }

            DetStatus.OK -> {
                f.cueBall?.let {
                    canvas.drawCircle(it.center.x * sx, it.center.y * sy, it.radius * sx, ringPaint)
                }
                for (p in f.paths) {
                    val paint = when (p.type) {
                        PathType.EXTENDED_AIM -> aimPaint
                        PathType.OBJECT_BALL -> objPaint
                        PathType.CUE_DEFLECT -> deflPaint
                    }
                    path.rewind()
                    p.points.forEachIndexed { i, pt ->
                        if (i == 0) path.moveTo(pt.x * sx, pt.y * sy) else path.lineTo(pt.x * sx, pt.y * sy)
                    }
                    canvas.drawPath(path, paint)
                }
                canvas.drawText("Conf ${(f.confidence * 100).toInt()}%", 60f, 100f, confPaint)
            }
        }
    }
}
