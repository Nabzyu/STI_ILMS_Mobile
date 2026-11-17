package com.example.stismartlib.network

import com.example.stismartlib.BuildConfig

/** Retrofit requires the base URL to end with a slash. */
internal fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
}

/**
 * Only https URLs and site-relative paths are loaded: the value comes from the server and is handed to an image
 * loader, so the host of a relative path always comes from [baseUrl].
 */
internal fun coverImageUrl(path: String?, baseUrl: String): String? {
    val value = path?.trim().orEmpty()
    return when {
        value.startsWith("https://", ignoreCase = true) -> value
        value.startsWith("/") && !value.startsWith("//") -> baseUrl.trimEnd('/') + value
        else -> null
    }
}

object ApiConfig {
    val baseUrl: String = normalizeBaseUrl(BuildConfig.API_BASE_URL)
}
