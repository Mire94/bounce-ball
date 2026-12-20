package com.mire.bounce

internal data class PropAnchor(val left: Int, val top: Int, val right: Int, val bottom: Int, val anchor: Float)
internal val PROP_ANCHORS = listOf(
    listOf(PropAnchor(6, 58, 256, 185, 131.0f), PropAnchor(0, 7, 256, 186, 127.5f), PropAnchor(0, 8, 251, 183, 124.5f)),
    listOf(PropAnchor(50, 3, 244, 187, 105.5f), PropAnchor(8, 77, 235, 187, 120.0f), PropAnchor(5, 55, 247, 185, 128.0f)),
    listOf(PropAnchor(22, 53, 234, 189, 128.0f), PropAnchor(28, 11, 186, 189, 100.0f), PropAnchor(5, 75, 248, 189, 124.0f)),
    listOf(PropAnchor(7, 49, 256, 185, 131.5f), PropAnchor(0, 9, 207, 186, 99.5f), PropAnchor(2, 15, 239, 186, 120.0f)),
    listOf(PropAnchor(9, 92, 252, 188, 130.0f), PropAnchor(69, 4, 188, 187, 111.0f), PropAnchor(28, 31, 224, 187, 91.5f)),
    listOf(PropAnchor(29, 68, 217, 181, 123.0f), PropAnchor(40, 5, 223, 183, 131.0f), PropAnchor(41, 64, 221, 182, 120.5f)),
)
