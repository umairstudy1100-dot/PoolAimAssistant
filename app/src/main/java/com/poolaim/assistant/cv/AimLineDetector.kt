package com.poolaim.assistant.cv

import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Detects the game's original (near-white, dashed) aiming guideline.
 *  1. Erase every detected ball (paint local cloth color) so LSD can't lock onto rims.
 *  2. LSD line segments -> keep thin, short, bright, low-saturation (whitish) segments.
 *  3. Keep only segments with an endpoint near the cue ball.
 *  4. Circular histogram vote on angle; circular mean of the winning bin.
 *  5. Confidence = winning-bin weight / total weight. Returns null if too few votes.
 */
class AimLineDetector(
    private val searchDist: Double = 170.0,
    private val minVotes: Int = 3,
    private val brightnessMargin: Double = 18.0,
    private val maxChroma: Double = 70.0     // whitish only (rejects our own colored overlay)
) {
    fun detect(frameRgba: Mat, cue: Ball, balls: List<Ball>): AimLine? {
        val work = frameRgba.clone()
        for (b in balls) {
            Imgproc.circle(
                work, Point(b.center.x.toDouble(), b.center.y.toDouble()),
                (b.radius + 4f).toInt(), localCloth(frameRgba, b), -1
            )
        }
        val gray = Mat()
        Imgproc.cvtColor(work, gray, Imgproc.COLOR_RGBA2GRAY)
        val clothLum = medianGray(gray)

        val lsd = Imgproc.createLineSegmentDetector(Imgproc.LSD_REFINE_STD)
        val lines = Mat()
        val widths = Mat()
        lsd.detect(gray, lines, widths)

        val votes = ArrayList<Pair<Double, Double>>() // angle, weight

        for (i in 0 until lines.rows()) {
            val seg = lines.get(i, 0) ?: continue
            val w = widths.get(i, 0)?.get(0) ?: continue
            val len = hypot(seg[2] - seg[0], seg[3] - seg[1])
            if (len < 5.0 || w > 5.0) continue

            val d1 = hypot(seg[0] - cue.center.x, seg[1] - cue.center.y)
            val d2 = hypot(seg[2] - cue.center.x, seg[3] - cue.center.y)
            if (min(d1, d2) > searchDist) continue

            // Brightest pixel along the segment must beat the cloth and be whitish.
            var maxLum = -1.0
            var bx = 0; var by = 0
            val n = max(2, len.toInt())
            for (k in 0 until n) {
                val px = (seg[0] + (seg[2] - seg[0]) * k / n).toInt()
                val py = (seg[1] + (seg[3] - seg[1]) * k / n).toInt()
                if (px in 0 until gray.cols() && py in 0 until gray.rows()) {
                    val v = gray.get(py, px)[0]
                    if (v > maxLum) { maxLum = v; bx = px; by = py }
                }
            }
            if (maxLum < clothLum + brightnessMargin) continue
            val c = work.get(by, bx)
            val chroma = max(c[0], max(c[1], c[2])) - min(c[0], min(c[1], c[2]))
            if (chroma > maxChroma) continue

            // Orient the segment so it points AWAY from the cue ball.
            val sx: Double; val sy: Double; val ex: Double; val ey: Double
            if (d1 <= d2) { sx = seg[0]; sy = seg[1]; ex = seg[2]; ey = seg[3] }
            else { sx = seg[2]; sy = seg[3]; ex = seg[0]; ey = seg[1] }
            votes.add(atan2(ey - sy, ex - sx) to len)
        }

        gray.release(); work.release(); lines.release(); widths.release()

        if (votes.size < minVotes) return null

        // Circular histogram (72 bins) + circular mean of the winning bin.
        val binW = DoubleArray(BINS)
        var total = 0.0
        for ((a, wt) in votes) { binW[binOf(a)] += wt; total += wt }
        var bestK = 0
        for (k in binW.indices) if (binW[k] > binW[bestK]) bestK = k

        var sSum = 0.0; var cSum = 0.0
        for ((a, wt) in votes) if (binOf(a) == bestK) { cSum += wt * cos(a); sSum += wt * sin(a) }
        val angle = atan2(sSum, cSum).toFloat()
        val conf = (binW[bestK] / total).toFloat().coerceIn(0f, 1f)
        return AimLine(cue.center, angle, conf)
    }

    private fun binOf(a: Double): Int {
        var k = (((a + PI) / (2 * PI)) * BINS).toInt() % BINS
        if (k < 0) k += BINS
        return k
    }

    /** Average color of 4 points just outside the ball -> local cloth color. */
    private fun localCloth(m: Mat, b: Ball): Scalar {
        val off = b.radius + 8f
        val pts = listOf(
            b.center.x + off to b.center.y, b.center.x - off to b.center.y,
            b.center.x to b.center.y + off, b.center.x to b.center.y - off
        )
        var r = 0.0; var g = 0.0; var bl = 0.0; var cnt = 0
        for ((px, py) in pts) {
            val x = px.toInt(); val y = py.toInt()
            if (x in 0 until m.cols() && y in 0 until m.rows()) {
                val p = m.get(y, x)
                r += p[0]; g += p[1]; bl += p[2]; cnt++
            }
        }
        return if (cnt == 0) Scalar(0.0, 0.0, 0.0, 255.0) else Scalar(r / cnt, g / cnt, bl / cnt, 255.0)
    }

    private fun medianGray(gray: Mat): Double {
        val total = gray.rows() * gray.cols()
        val buf = ByteArray(total)
        gray.get(0, 0, buf)
        val hist = IntArray(256)
        for (v in buf) hist[v.toInt() and 0xFF]++
        var acc = 0
        for (i in 0..255) { acc += hist[i]; if (acc >= total / 2) return i.toDouble() }
        return 0.0
    }

    companion object { private const val BINS = 72 }
}
