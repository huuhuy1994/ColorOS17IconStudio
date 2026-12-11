package com.example.coloros17icon.core.render

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.PI

/**
 * Pure Kotlin optical geometry and color math (100% JVM unit-testable).
 */
object GlassMath {

    data class Point2D(val x: Float, val y: Float)

    /**
     * Generates continuous superellipse (Squircle) points solving |x|^n + |y|^n = 1.
     * ColorOS 17 flagship curvature uses n ≈ 4.4 (smooth transition with zero corner pinch).
     */
    fun generateSquirclePoints(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        exponent: Float = 4.4f,
        steps: Int = 144
    ): List<Point2D> {
        val n = exponent.coerceIn(2.0f, 12.0f)
        val invExp = 2.0 / n
        val result = ArrayList<Point2D>(steps)
        for (i in 0 until steps) {
            val theta = (2.0 * PI * i) / steps
            val ct = cos(theta)
            val st = sin(theta)
            val signX = if (ct >= 0.0) 1.0 else -1.0
            val signY = if (st >= 0.0) 1.0 else -1.0
            val x = cx + rx * signX * abs(ct).pow(invExp)
            val y = cy + ry * signY * abs(st).pow(invExp)
            result.add(Point2D(x.toFloat(), y.toFloat()))
        }
        return result
    }

    /**
     * Converts UI corner slider (6..18) to smooth Squircle superellipse exponent (2.2..6.8).
     */
    fun cornerDpToSquircleExponent(cornerDp: Int): Float {
        val clamped = cornerDp.coerceIn(6, 18)
        // 14dp -> 4.4 (ColorOS 17 sweet spot); lower dp -> squarer (higher n); higher dp -> rounder (lower n)
        return (6.8f - (clamped - 6) * 0.34f).coerceIn(2.4f, 6.8f)
    }

    /**
     * Computes relative perceptual luminance (0.0 = pure black, 1.0 = pure white).
     */
    fun relativeLuminance(argb: Int): Double {
        val r = ((argb ushr 16) and 0xFF) / 255.0
        val g = ((argb ushr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.299 * r + 0.587 * g + 0.114 * b
    }

    fun isLightColor(argb: Int): Boolean = relativeLuminance(argb) > 0.56

    fun parseHexColorOrNull(raw: String): Int? {
        val clean = raw.trim().removePrefix("#")
        return try {
            when (clean.length) {
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun withAlpha(argb: Int, alpha0To255: Int): Int {
        val a = alpha0To255.coerceIn(0, 255)
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = (((c1 ushr 24) and 0xFF) * inv + ((c2 ushr 24) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val r = (((c1 ushr 16) and 0xFF) * inv + ((c2 ushr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val g = (((c1 ushr 8) and 0xFF) * inv + ((c2 ushr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * t).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
