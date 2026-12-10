package com.sakume.personalfinance.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

fun Color.contrastAgainst(other: Color): Float {
    val a = this.luminance()
    val b = other.luminance()
    val hi = maxOf(a, b)
    val lo = minOf(a, b)
    return (hi + 0.05f) / (lo + 0.05f)
}

fun Color.ensureContrast(background: Color, minRatio: Float = 4.5f): Color {
    val target = if (background.luminance() > 0.5f) Color.Black else Color.White
    var result = this
    var steps = 0
    while (result.contrastAgainst(background) < minRatio && steps < 20) {
        result = lerp(result, target, 0.1f)
        steps++
    }
    return result
}
