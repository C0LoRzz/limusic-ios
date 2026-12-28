@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.simohypers.limusic.expect.ui

import androidx.compose.runtime.mutableStateOf
import platform.AVFoundation.AVPlayerLayer

interface VideoWindowHost {
    fun attach(layer: AVPlayerLayer, events: VideoWindowEvents)
    fun detach(layer: AVPlayerLayer)
    fun start()
}

interface VideoWindowEvents {
    fun changed(possible: Boolean, active: Boolean)
}

internal var videoWindow: VideoWindowHost? = null
internal val pictureActive = mutableStateOf(false)

internal object VideoWindowState : VideoWindowEvents {
    override fun changed(possible: Boolean, active: Boolean) {
        pictureActive.value = active
        startVideoWindow.value = if (possible && !active) videoWindow?.let { it::start } else null
    }
}

fun installVideoWindow(host: VideoWindowHost) {
    videoWindow = host
}
