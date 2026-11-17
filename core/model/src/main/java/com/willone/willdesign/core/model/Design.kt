package com.willone.willdesign.core.model

/** A browsable interior design in the catalog. */
data class Design(
    val id: String,
    val title: String,
    val category: DesignCategory,
    val style: String,
    val summary: String,
    val description: String,
    /** Absolute URL or `file:///android_asset/...` path of the hero photo. */
    val heroImage: String,
    val specs: List<Spec>,
    val model: ModelInfo,
    /** Catalog-defined hotspots (e.g. purchasable furniture) matched to user pins by label. */
    val furniture: List<FurnitureItem>,
)

enum class DesignCategory(val label: String) {
    LIVING_ROOM("Living Room"),
    BED_ROOM("Bed Room"),
    WORKSPACE("Workspace"),
    ;

    companion object {
        fun fromKey(key: String): DesignCategory? = entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
    }
}

data class Spec(val icon: SpecIcon, val label: String, val value: String)

enum class SpecIcon { DIMENSIONS, STYLE, MATERIALS, LIGHTING }

/** Where and how the 3D model is obtained. */
data class ModelInfo(
    /** Absolute download URL of the GLB file. */
    val url: String,
    val sizeBytes: Long,
    /** Lower-case hex SHA-256 of the complete file. */
    val sha256: String,
    /** Monotonic content version; a bump invalidates the cached copy. */
    val version: Int,
    val delivery: ModelDelivery = ModelDelivery.DOWNLOAD,
)

enum class ModelDelivery {
    /** Download once, cache locally, render on device. */
    DOWNLOAD,

    /** Reserved for server-side rendering streamed to the device. Not supported in this build. */
    STREAM,
}

data class FurnitureItem(
    val name: String,
    val description: String,
    val priceUsd: Int?,
    val productUrl: String?,
    val thumbnail: String?,
    /** Optional anchor in model-local coordinates; when set the item is shown as a built-in pin. */
    val position: Vec3?,
)

data class Vec3(val x: Float, val y: Float, val z: Float)
