package com.simohypers.limusic.expect.ui

import platform.UIKit.UIView

interface RoomCodeHost {
    fun preview(events: RoomCodeEvents): UIView
    fun modules(text: String): String?
}

interface RoomCodeEvents {
    fun found(text: String)
    fun failed()
}

internal var roomCodeHost: RoomCodeHost? = null

fun installRoomCodeHost(host: RoomCodeHost) {
    roomCodeHost = host
}
