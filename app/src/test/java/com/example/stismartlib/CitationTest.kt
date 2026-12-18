package com.example.stismartlib

import com.example.stismartlib.data.buildApaBookReference
import com.example.stismartlib.data.buildApaResearchReference
import org.junit.Assert.assertEquals
import org.junit.Test

/** Vectors from the web's research-citation.ts and book-citation.ts. */
class CitationTest {

    @Test
    fun researchVectorMatchesTheWeb() {
        assertEquals(
            "Dela Cruz, J. P., & Santos, M. R. (2026). *SmartLib: A web and mobile-based smart library system* " +
                "[Unpublished undergraduate thesis, BS Information Technology]. STI College Ormoc.",
            buildApaResearchReference(
                "Dela Cruz, J. P., & Santos, M. R.",
                2026,
                "SmartLib: A web and mobile-based smart library system",
                "BS Information Technology",
            ),
        )
    }

    @Test
    fun bookVectorMatchesTheWeb() {
        assertEquals(
            "Martin, R. C. (2008). Clean code. Prentice Hall.",
            buildApaBookReference("Martin, R. C.", 2008, "Clean code", "Prentice Hall"),
        )
    }

    @Test
    fun blankAuthorIsUnknown() {
        assertEquals(
            "Unknown author. (2008). Clean code.",
            buildApaBookReference("  ", 2008, "Clean code", null),
        )
        assertEquals(
            "Unknown author. (2026). *Title* [Unpublished undergraduate thesis, BSIT]. STI College Ormoc.",
            buildApaResearchReference("", 2026, "Title", "BSIT"),
        )
    }

    @Test
    fun missingYearIsNd() {
        assertEquals("A. (n.d.). T. P.", buildApaBookReference("A.", null, "T", "P"))
        assertEquals("A. (n.d.). T. P.", buildApaBookReference("A.", 0, "T", "P"))
        assertEquals(
            "A. (n.d.). *T* [Unpublished undergraduate thesis, D]. STI College Ormoc.",
            buildApaResearchReference("A.", 0, "T", "D"),
        )
        assertEquals(
            "A. (n.d.). *T* [Unpublished undergraduate thesis, D]. STI College Ormoc.",
            buildApaResearchReference("A.", null, "T", "D"),
        )
    }

    @Test
    fun noDoubledPeriod() {
        assertEquals("Smith, J. (2020). Why?", buildApaBookReference("Smith, J.", 2020, "Why?", null))
        assertEquals("Smith, J. (2020). Why? Press!", buildApaBookReference("Smith, J.", 2020, "Why?", "Press!"))
    }

    @Test
    fun blankPublisherIsDropped() {
        assertEquals("A. (2020). T.", buildApaBookReference("A.", 2020, "T", ""))
        assertEquals("A. (2020). T.", buildApaBookReference("A.", 2020, "T", "   "))
        assertEquals("A. (2020). T.", buildApaBookReference("A.", 2020, "T", null))
    }

    @Test
    fun authorWithoutEndMarkGetsAPeriod() {
        assertEquals("Smith. (2020). T.", buildApaBookReference("Smith", 2020, "T", null))
    }
}
