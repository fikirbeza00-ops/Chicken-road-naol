package com.naol.chickenbot

import android.graphics.Color
import java.nio.ByteBuffer

object Detector {

    class Result(val any: Int, val red: Int)

    /**
     * Lane tokko gubbaa (konkolaataan irraa gad bu'u) scan godha.
     * laneX = bakka lane sanaa (0..1 bal'ina screen irraa)
     */
    fun scan(
        buf: ByteBuffer, rowStride: Int, pixStride: Int,
        w: Int, h: Int, laneX: Float
    ): Result {
        var any = 0
        var red = 0
        val hsv = FloatArray(3)

        val x0 = ((laneX - 0.07f) * w).toInt().coerceIn(0, w - 1)
        val x1 = ((laneX + 0.07f) * w).toInt().coerceIn(0, w - 1)
        val y0 = (0.365f * h).toInt()
        val y1 = (0.60f * h).toInt().coerceAtMost(h - 1)

        var y = y0
        while (y < y1) {
            var x = x0
            while (x < x1) {
                val o = y * rowStride + x * pixStride
                val r = buf.get(o).toInt() and 0xff
                val g = buf.get(o + 1).toInt() and 0xff
                val b = buf.get(o + 2).toInt() and 0xff
                Color.RGBToHSV(r, g, b, hsv)

                // Daandiin saturation gadi aanaa, konkolaataan ol aanaa
                if (hsv[1] > 0.6f && hsv[2] > 0.5f) {
                    any++
                    if (hsv[0] < 12f || hsv[0] > 345f) red++
                }
                x += 6
            }
            y += 6
        }
        return Result(any, red)
    }
}
