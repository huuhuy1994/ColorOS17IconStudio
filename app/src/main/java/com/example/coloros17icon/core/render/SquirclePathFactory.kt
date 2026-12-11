package com.example.coloros17icon.core.render

import android.graphics.Path
import android.graphics.RectF

object SquirclePathFactory {

    fun createShapePath(
        bounds: RectF,
        shapeMode: IconShapeMode,
        cornerDp: Int
    ): Path {
        val path = Path()
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val rx = bounds.width() * 0.5f
        val ry = bounds.height() * 0.5f

        when (shapeMode) {
            IconShapeMode.CIRCLE -> {
                path.addOval(bounds, Path.Direction.CW)
            }
            IconShapeMode.SOFT_ROUNDED -> {
                val r = bounds.width() * (0.16f + (cornerDp - 6) * 0.014f)
                path.addRoundRect(bounds, r, r, Path.Direction.CW)
            }
            IconShapeMode.CUSHION_3D -> {
                val exp = (GlassMath.cornerDpToSquircleExponent(cornerDp) * 0.92f).coerceIn(3.4f, 5.2f)
                val pts = GlassMath.generateSquirclePoints(cx, cy, rx, ry, exp, 160)
                if (pts.isNotEmpty()) {
                    path.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
                    path.close()
                }
            }
            IconShapeMode.SQUIRCLE -> {
                val exp = GlassMath.cornerDpToSquircleExponent(cornerDp)
                val pts = GlassMath.generateSquirclePoints(cx, cy, rx, ry, exp, 160)
                if (pts.isNotEmpty()) {
                    path.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
                    path.close()
                }
            }
        }
        return path
    }
}
