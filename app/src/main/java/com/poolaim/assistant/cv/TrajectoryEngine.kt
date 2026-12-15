package com.poolaim.assistant.cv

import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class TrajectoryEngine(private val maxAimLen: Float = 2500f) {

    fun build(aim: AimLine, cue: Ball, balls: List<Ball>, table: Rect?): List<PredictedPath> {
        val paths = ArrayList<PredictedPath>()
        val dx = cos(aim.angle)
        val dy = sin(aim.angle)
        val contactDist = cue.radius * 2f
        val lim = contactDist * contactDist

        // First object ball the cue ball will actually touch (ghost-ball contact distance).
        var tContact = Float.MAX_VALUE
        var hit: Ball? = null
        for (b in balls) {
            if (b.isCue) continue
            val ox = b.center.x - cue.center.x
            val oy = b.center.y - cue.center.y
            val t = ox * dx + oy * dy
            if (t <= 0f) continue
            val d2 = ox * ox + oy * oy - t * t
            if (d2 >= lim) continue
            val tc = t - sqrt(lim - d2)
            if (tc > 0f && tc < tContact) { tContact = tc; hit = b }
        }

        val tCush = cushionT(cue.center.x, cue.center.y, dx, dy, table)
        val tEnd = min(min(tContact, tCush), maxAimLen)
        paths += PredictedPath(
            PathType.EXTENDED_AIM, listOf(
                V2(cue.center.x + dx * cue.radius, cue.center.y + dy * cue.radius),
                V2(cue.center.x + dx * tEnd, cue.center.y + dy * tEnd)
            )
        )

        val b = hit
        if (b != null) {
            val ghost = V2(cue.center.x + dx * tContact, cue.center.y + dy * tContact)
            val oAng = atan2(b.center.y - ghost.y, b.center.x - ghost.x)
            val ox = cos(oAng); val oy = sin(oAng)

            // Object ball direction
            val oLen = min(cushionT(b.center.x, b.center.y, ox, oy, table), 400f)
            paths += PredictedPath(
                PathType.OBJECT_BALL,
                listOf(b.center, V2(b.center.x + ox * oLen, b.center.y + oy * oLen))
            )

            // Cue ball deflection (perpendicular component, stun shot)
            val dot = dx * ox + dy * oy
            val fx = dx - dot * ox
            val fy = dy - dot * oy
            val fl = hypot(fx, fy)
            if (fl > 1e-3f) {
                paths += PredictedPath(
                    PathType.CUE_DEFLECT,
                    listOf(ghost, V2(ghost.x + fx / fl * 160f, ghost.y + fy / fl * 160f))
                )
            }
        }
        return paths
    }

    private fun cushionT(px: Float, py: Float, dx: Float, dy: Float, r: Rect?): Float {
        if (r == null) return maxAimLen
        var best = Float.MAX_VALUE
        if (abs(dx) > 1e-6f) for (x in intArrayOf(r.left, r.right)) {
            val t = (x - px) / dx
            val y = py + dy * t
            if (t > 0f && y >= r.top - 1 && y <= r.bottom + 1) best = min(best, t)
        }
        if (abs(dy) > 1e-6f) for (y in intArrayOf(r.top, r.bottom)) {
            val t = (y - py) / dy
            val x = px + dx * t
            if (t > 0f && x >= r.left - 1 && x <= r.right + 1) best = min(best, t)
        }
        return if (best == Float.MAX_VALUE) maxAimLen else best
    }
}
