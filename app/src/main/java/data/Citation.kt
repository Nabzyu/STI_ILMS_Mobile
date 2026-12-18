package com.example.stismartlib.data

private fun period(value: String): String = if (value.matches(Regex(".*[.!?]$"))) value else "$value."

// The app stores a missing publication year as 0.
private fun yearText(publicationYear: Int?): String = publicationYear?.takeIf { it > 0 }?.toString() ?: "n.d."

/**
 * Port of the web's `buildApaResearchReference` (apps/web/src/features/catalog/research-citation.ts).
 * The asterisks around the title are the web's plain-text italic marker, kept as the web copies them.
 */
fun buildApaResearchReference(authors: String, publicationYear: Int?, title: String, department: String): String {
    val author = period(authors.trim().ifEmpty { "Unknown author" })
    return "$author (${yearText(publicationYear)}). *${title.trim()}* " +
        "[Unpublished undergraduate thesis, ${department.trim()}]. STI College Ormoc."
}

/** Port of the web's `buildApaBookReference` (apps/web/src/features/catalog/book-citation.ts): Author. (Year). Title. Publisher. */
fun buildApaBookReference(author: String, publicationYear: Int?, title: String, publisher: String?): String {
    val authorText = period(author.trim().ifEmpty { "Unknown author" })
    val publisherText = publisher?.trim().orEmpty().let { if (it.isEmpty()) "" else " ${period(it)}" }
    return "$authorText (${yearText(publicationYear)}). ${period(title.trim())}$publisherText"
}
