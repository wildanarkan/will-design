package com.willone.willdesign.core.config

import javax.inject.Inject
import javax.inject.Singleton

/** Build-time configuration. Change values in core/config/build.gradle.kts. */
@Singleton
class AppConfig @Inject constructor() {
    /** Base URL that serves `catalog.json` and the GLB files it references (must end with `/`). */
    val contentBaseUrl: String = BuildConfig.CONTENT_BASE_URL

    /** Upper bound for the on-device model cache; least-recently-opened models are evicted beyond it. */
    val modelCacheLimitBytes: Long = BuildConfig.MODEL_CACHE_LIMIT_BYTES

    fun resolve(pathOrUrl: String): String =
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) pathOrUrl else contentBaseUrl + pathOrUrl.trimStart('/')
}
