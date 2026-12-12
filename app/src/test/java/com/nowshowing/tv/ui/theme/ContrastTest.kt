package com.nowshowing.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ContrastTest {
    private fun lin(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun ratio(fg: Color, bg: Color): Double {
        val a = lum(fg.compositeOver(bg)) + 0.05
        val b = lum(bg) + 0.05
        return maxOf(a, b) / minOf(a, b)
    }

    @Test
    fun textTokensMeetAaOnAllSurfaces() {
        val surfaces = listOf(NsBackground, NsSurface1, NsSurface2)
        for (s in surfaces) {
            assertTrue("primary", ratio(NsTextPrimary, s) >= 4.5)
            assertTrue("secondary", ratio(NsTextSecondary, s) >= 4.5)
            assertTrue("tertiary on $s = ${ratio(NsTextTertiary, s)}", ratio(NsTextTertiary, s) >= 4.5)
        }
    }
}
