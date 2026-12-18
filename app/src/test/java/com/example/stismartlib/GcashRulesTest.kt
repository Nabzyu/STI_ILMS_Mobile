package com.example.stismartlib

import com.example.stismartlib.data.MAX_GCASH_RECEIPT_BYTES
import com.example.stismartlib.data.extractGcashReference
import com.example.stismartlib.data.formatGcashReference
import com.example.stismartlib.data.isValidGcashReference
import com.example.stismartlib.data.isValidMockPin
import com.example.stismartlib.data.isValidPhMobile
import com.example.stismartlib.data.maskPhMobile
import com.example.stismartlib.data.normalizePhMobile
import com.example.stismartlib.data.validateGcashReceiptImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GcashRulesTest {
    @Test
    fun formatAndExtractGcashReferenceMatchWebHelpers() {
        assertEquals("0012 345 678901", formatGcashReference("0012345678901"))
        assertEquals("0012 345", formatGcashReference("0012-345"))
        assertEquals("0012", formatGcashReference("0012"))

        assertEquals(
            "9001234567890",
            extractGcashReference("You sent PHP 50.00. Ref. No. 9001 234 567890. Thank you!"),
        )
        assertEquals("9009876543210", extractGcashReference("gcash-receipt-9009876543210.png"))
        assertEquals("1234567890123", extractGcashReference("1234 567 890123"))

        assertTrue(isValidGcashReference("9001234567890"))
        assertFalse(isValidGcashReference("900123456789"))
        assertFalse(isValidGcashReference("90012345678901"))
    }

    @Test
    fun normalizeValidateAndMaskPhMobile() {
        assertEquals("09171236315", normalizePhMobile("+63 917 123 6315"))
        assertEquals("09171236315", normalizePhMobile("639171236315"))
        assertEquals("09171236315", normalizePhMobile("9171236315"))
        assertEquals("09171236315", normalizePhMobile("0917-123-6315"))

        assertTrue(isValidPhMobile("09171236315"))
        assertFalse(isValidPhMobile("08171236315"))
        assertFalse(isValidPhMobile("0917123631"))

        assertEquals("0917 \u2022\u2022\u2022 6315", maskPhMobile("09171236315"))
        assertEquals("09\u2022\u2022 \u2022\u2022\u2022 \u2022\u2022\u2022\u2022", maskPhMobile("bad"))
    }

    @Test
    fun mockPinAndReceiptImageValidation() {
        assertTrue(isValidMockPin("1234"))
        assertFalse(isValidMockPin("123"))
        assertFalse(isValidMockPin("12345"))
        assertFalse(isValidMockPin("12ab"))

        assertNull(validateGcashReceiptImage("image/png", 1024))
        assertNull(validateGcashReceiptImage("image/jpeg", MAX_GCASH_RECEIPT_BYTES))
        assertNotNull(validateGcashReceiptImage("application/pdf", 1024))
        assertNotNull(validateGcashReceiptImage("image/png", 0))
        assertNotNull(validateGcashReceiptImage("image/png", MAX_GCASH_RECEIPT_BYTES + 1))
    }
}
