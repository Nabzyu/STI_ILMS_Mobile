package com.example.stismartlib.data

const val MAX_GCASH_RECEIPT_BYTES = 3 * 1024 * 1024
val ALLOWED_GCASH_RECEIPT_MIMES = setOf("image/png", "image/jpeg")

private val GCASH_REF_REGEX = Regex("^\\d{13}$")
private val GCASH_SMS_REF_REGEX = Regex(
    "(?:ref(?:erence)?\\.?\\s*(?:no\\.?|#|:)?\\s*)([0-9][0-9\\s-]{11,16}[0-9])",
    RegexOption.IGNORE_CASE,
)
private val THIRTEEN_DIGIT_WORD_REGEX = Regex("\\b(\\d{13})\\b")
private val THIRTEEN_DIGIT_ANY_REGEX = Regex("(\\d{13})")
private val PH_MOBILE_REGEX = Regex("^09\\d{9}$")
private val MOCK_PIN_REGEX = Regex("^\\d{4}$")
private val NON_DIGIT_REGEX = Regex("\\D+")
private val MOBILE_STRIP_REGEX = Regex("[\\s\\-()]")

/** Formats up to 13 GCash reference digits as `0012 345 678901` (matching web `formatGcashReference`). */
fun formatGcashReference(raw: String): String {
    val clean = raw.replace(NON_DIGIT_REGEX, "").take(13)
    return when {
        clean.length <= 4 -> clean
        clean.length <= 7 -> "${clean.substring(0, 4)} ${clean.substring(4)}"
        else -> "${clean.substring(0, 4)} ${clean.substring(4, 7)} ${clean.substring(7)}"
    }
}

/** Extracts a 13-digit GCash reference from raw input, pasted SMS text, or receipt filename. */
fun extractGcashReference(raw: String): String {
    val trimmed = raw.trim()
    val refMatch = GCASH_SMS_REF_REGEX.find(trimmed)
    if (refMatch != null) {
        val candidate = refMatch.groupValues[1].replace(NON_DIGIT_REGEX, "")
        if (candidate.length == 13) return candidate
    }
    THIRTEEN_DIGIT_WORD_REGEX.find(trimmed)?.let { return it.groupValues[1] }
    THIRTEEN_DIGIT_ANY_REGEX.find(trimmed)?.let { return it.groupValues[1] }
    return trimmed.replace(NON_DIGIT_REGEX, "").take(13)
}

fun isValidGcashReference(digits: String): Boolean = GCASH_REF_REGEX.matches(digits)

/** Normalizes `+63...`, `63...`, or `9...` Philippine mobile numbers to `09XXXXXXXXX` (matching web `MockGcashCheckoutCard`). */
fun normalizePhMobile(raw: String): String {
    val cleaned = raw.replace(MOBILE_STRIP_REGEX, "")
    return when {
        cleaned.startsWith("+63") -> ("0" + cleaned.drop(3).replace(NON_DIGIT_REGEX, "")).take(11)
        cleaned.startsWith("63") && cleaned.length >= 12 -> ("0" + cleaned.drop(2).replace(NON_DIGIT_REGEX, "")).take(11)
        cleaned.startsWith("9") && cleaned.length <= 10 -> ("0" + cleaned.replace(NON_DIGIT_REGEX, "")).take(11)
        else -> cleaned.replace(NON_DIGIT_REGEX, "").take(11)
    }
}

fun isValidPhMobile(mobile: String): Boolean = PH_MOBILE_REGEX.matches(mobile)

fun isValidMockPin(pin: String): Boolean = MOCK_PIN_REGEX.matches(pin)

/** Masks an 11-digit PH mobile number as `0917 ••• 6315` for RA 10173 privacy. */
fun maskPhMobile(mobile: String): String =
    if (isValidPhMobile(mobile)) "${mobile.take(4)} \u2022\u2022\u2022 ${mobile.takeLast(4)}" else "09\u2022\u2022 \u2022\u2022\u2022 \u2022\u2022\u2022\u2022"

/** Validates a picked GCash receipt image before upload; returns null when valid. */
fun validateGcashReceiptImage(mimeType: String?, byteSize: Int): String? {
    val normalizedMime = mimeType?.trim()?.lowercase()
    if (normalizedMime !in ALLOWED_GCASH_RECEIPT_MIMES) {
        return "Choose a PNG or JPEG image of your GCash receipt."
    }
    if (byteSize <= 0) {
        return "Choose a PNG or JPEG image of your GCash receipt."
    }
    if (byteSize > MAX_GCASH_RECEIPT_BYTES) {
        return "The receipt image must be 3 MB or smaller."
    }
    return null
}
