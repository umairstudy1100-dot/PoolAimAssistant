package com.poolaim.assistant.cv

import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min

class BallDetector {

    fun detect(frameRgba: Mat): List<Ball> {
        val gray = Mat()
        Imgproc.cvtColor(frameRgba, gray, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.medianBlur(gray, gray, 5)

        val circles = Mat()
        Imgproc.HoughCircles(
            gray, circles, Imgproc.HOUGH_GRADIENT,
            1.2, 28.0, 90.0, 26.0, 9, 22
        )

        val balls = ArrayList<Ball>()
        val buf = FloatArray(3)
        for (i in 0 until circles.cols()) {
            circles.get(0, i, buf)
            balls.add(Ball(V2(buf[0], buf[1]), buf[2], isCue = false))
        }
        gray.release(); circles.release()
        if (balls.isEmpty()) return balls

        // Cue ball = the ball whose interior is whitest (highest minimum RGB channel).
        var bestIdx = -1
        var bestScore = WHITE_MIN
        for (i in balls.indices) {
            val s = whiteness(frameRgba, balls[i])
            if (s > bestScore) { bestScore = s; bestIdx = i }
        }
        if (bestIdx >= 0) balls[bestIdx] = balls[bestIdx].copy(isCue = true)
        return balls
    }

    private fun whiteness(m: Mat, b: Ball): Double {
        val r = max(2, (b.radius / 2f).toInt())
        val x0 = max(0, (b.center.x - r).toInt())
        val y0 = max(0, (b.center.y - r).toInt())
        val x1 = min(m.cols(), (b.center.x + r).toInt() + 1)
        val y1 = min(m.rows(), (b.center.y + r).toInt() + 1)
        if (x1 <= x0 || y1 <= y0) return 0.0
        val roi = m.submat(y0, y1, x0, x1)
        val mean = Core.mean(roi)
        roi.release()
        return minOf(mean.`val`[0], mean.`val`[1], mean.`val`[2])
    }

    companion object { private const val WHITE_MIN = 130.0 }
}
