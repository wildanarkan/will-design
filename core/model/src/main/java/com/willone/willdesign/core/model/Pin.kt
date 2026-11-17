package com.willone.willdesign.core.model

/** A user-placed 3D annotation, stored in model-local coordinates. */
data class Pin(
    val id: Long,
    val designId: String,
    val title: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val createdAt: Long,
)
