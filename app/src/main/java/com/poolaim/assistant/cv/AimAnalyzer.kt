package com.poolaim.assistant.cv

import android.graphics.Bitmap
import android.graphics.Rect
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max

class AimAnalyzer {
    private val ballDet = BallDetector()
    private val lineDet = AimLineDetector()
    private val traj = TrajectoryEngine()

    /** Runs the full pipeline on one captured frame. Never invents a line. */
    fun analyze(bmp: Bitmap): AimFrame {
        val rgba = Mat()
        Utils.bitmapToMat(bmp, rgba)
        val small = Mat()
        val scale = 960.0 / max(rgba.cols(), rgba.rows())
        if (scale < 1.0) {
            Imgproc.resize(rgba, small, Size(rgba.cols() * scale, rgba.rows() * scale))
        } else {
            rgba.copyTo(small)
        }
        rgba.release()
        val w = small.cols()
        val h = small.rows()

        try {
            val balls = ballDet.detect(small)
            val cue = balls.firstOrNull { it.isCue }
                ?: return AimFrame(DetStatus.NO_CUE_BALL, null, null, balls, emptyList(), null, 0f, w, h)

            val aim = lineDet.detect(small, cue, balls)
                ?: return AimFrame(DetStatus.NO_AIM_LINE, cue, null, balls, emptyList(), null, 0f, w, h)

            val table = detectTable(small)
            val status = if (aim.confidence < 0.35f) DetStatus.LOW_CONFIDENCE else DetStatus.OK
            val paths = traj.build(aim, cue, balls, table)
            return AimFrame(status, cue, aim, balls, paths, table, aim.confidence, w, h)
        } finally {
            small.release()
        }
    }

    /** Largest 4-sided contour = table bed. Conservative: null if not found. */
    private fun detectTable(m: Mat): Rect? {
        val gray = Mat()
        val edges = Mat()
        val cnts = ArrayList<MatOfPoint>()
        Imgproc.cvtColor(m, gray, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.Canny(gray, edges, 60.0, 160.0)
        Imgproc.findContours(edges, cnts, Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

        var best: MatOfPoint? = null
        var bestArea = 0.0
        for (c in cnts) {
            val a = Imgproc.contourArea(c)
            if (a < m.cols() * m.rows() * 0.25) continue
            val c2f = MatOfPoint2f(*c.toArray())
            val approx = MatOfPoint2f()
            Imgproc.approxPolyDP(c2f, approx, Imgproc.arcLength(c2f, true) * 0.02, true)
            if (approx.total() == 4L && a > bestArea) {
                bestArea = a
                best = MatOfPoint(*approx.toArray())
            }
        }
        val r = best?.let {
            val box = Imgproc.boundingRect(it)
            Rect(box.x, box.y, box.x + box.width, box.y + box.height)
        }
        gray.release(); edges.release()
        return r
    }
}
