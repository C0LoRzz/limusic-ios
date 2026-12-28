package com.simohypers.limusic.expect.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIScreen

actual fun encodeQr(text: String): QrMatrix? {
    val grid = roomCodeHost?.modules(text) ?: return null
    val size = kotlin.math.sqrt(grid.length.toDouble()).toInt()
    if (size !in 21..177 || size * size != grid.length) return null
    return QrMatrix(size, BooleanArray(grid.length) { grid[it] == '1' })
}

@Composable
actual fun KeepScreenBright() {
    DisposableEffect(Unit) {
        val screen = UIScreen.mainScreen
        val before = screen.brightness
        screen.brightness = 1.0
        onDispose { screen.brightness = before }
    }
}
