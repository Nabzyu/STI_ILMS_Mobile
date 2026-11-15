package com.example.stismartlib.data

import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.ApiException
import okhttp3.ResponseBody
import retrofit2.Response

internal suspend fun downloadPdf(call: suspend () -> Response<ResponseBody>): ByteArray {
    val response = call()
    if (!response.isSuccessful) {
        val code = ApiClient.endSessionIfNeeded(response)
        throw ApiException(
            message = when (response.code()) {
                404 -> "This feature is not available right now."
                401 -> "Sign-in is required."
                403 -> "You do not have access to this action."
                else -> "Unable to download the receipt."
            },
            code = code,
            httpStatus = response.code(),
        )
    }
    return response.body()?.bytes()
        ?: throw ApiException("The receipt PDF was empty.")
}

internal fun formatDate(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return value.take(10)
}
