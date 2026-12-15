package com.poolaim.assistant.cv

import android.graphics.Rect

data class V2(val x: Float, val y: Float) {
    fun dist(o: V2): Float = kotlin.math.hypot(o.x - x, o.y - y)
}

data class Ball(val center: V2, val radius: Float, val isCue: Boolean)

/** Detected original game guideline. angle in radians, screen coords. */
data class AimLine(val start: V2, val angle: Float, val confidence: Float)

enum class PathType { EXTENDED_AIM, OBJECT_BALL, CUE_DEFLECT }

data class PredictedPath(val type: PathType, val points: List<V2>)

enum class DetStatus { OK, NO_CUE_BALL, NO_AIM_LINE, LOW_CONFIDENCE }

data class AimFrame(
    val status: DetStatus,
    val cueBall: Ball?,
    val aimLine: AimLine?,
    val balls: List<Ball>,
    val paths: List<PredictedPath>,
    val tableRect: Rect?,
    val confidence: Float,
    val frameW: Int,
    val frameH: Int
)
