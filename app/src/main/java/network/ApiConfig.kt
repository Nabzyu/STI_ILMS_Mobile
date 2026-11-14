package com.example.stismartlib.network

import com.example.stismartlib.BuildConfig

/** Retrofit requires the base URL to end with a slash. */
internal fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
}

object ApiConfig {
    val baseUrl: String = normalizeBaseUrl(BuildConfig.API_BASE_URL)
}
