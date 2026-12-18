package com.example.stismartlib

import com.example.stismartlib.data.detailLine
import com.example.stismartlib.data.shelfText
import com.example.stismartlib.network.ApiClient
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.BookLocationDto
import com.example.stismartlib.network.dto.FloorPlanImageDto
import com.example.stismartlib.ui.dashboard.floorplan.MAX_ZOOM
import com.example.stismartlib.ui.dashboard.floorplan.ZOOM_STEP
import com.example.stismartlib.ui.dashboard.floorplan.canZoomIn
import com.example.stismartlib.ui.dashboard.floorplan.canZoomOut
import com.example.stismartlib.ui.dashboard.floorplan.panLimit
import com.example.stismartlib.ui.dashboard.floorplan.zoomedOffset
import com.example.stismartlib.ui.dashboard.floorplan.zoomedScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class FloorPlanTest {
    private val gson = Gson()

    @Test
    fun imageParsesServerShape() {
        val json = """{"success":true,"data":{"id":3,"originalName":"floor.png",
            "uploadedAt":"2026-10-10T08:15:00.000Z","uploadedBy":"LIB-001",
            "imageUrl":"https://x.supabase.co/storage/v1/object/public/floor-plan-images/a.png"}}"""
        val type = object : TypeToken<ApiEnvelope<FloorPlanImageDto>>() {}.type
        val image = gson.fromJson<ApiEnvelope<FloorPlanImageDto>>(json, type).data!!
        assertEquals("https://x.supabase.co/storage/v1/object/public/floor-plan-images/a.png", image.imageUrl)
        assertEquals("LIB-001", image.uploadedBy)
        assertEquals("2026-10-10T08:15:00.000Z", image.uploadedAt)
    }

    @Test
    fun locationAcceptsNumericAccession() {
        val json = """{"success":true,"data":{"title":"Clean Code","shelfLabel":"A-3",
            "accession":10042,"callNumber":"QA76.76 .M37"}}"""
        val type = object : TypeToken<ApiEnvelope<BookLocationDto>>() {}.type
        val location = gson.fromJson<ApiEnvelope<BookLocationDto>>(json, type).data!!
        assertEquals("A-3", location.shelfLabel)
        assertEquals("Accession 10042 · Call number QA76.76 .M37", location.detailLine())
    }

    @Test
    fun detailLineNeedsAnAccession() {
        assertEquals("Accession 7", BookLocationDto(accession = "7", callNumber = " ").detailLine())
        assertNull(BookLocationDto(accession = "", callNumber = "QA1").detailLine())
    }

    @Test
    fun nullDataMeansNothingPublished() {
        val response = Response.success(ApiEnvelope<FloorPlanImageDto>(success = true, data = null))
        assertNull(ApiClient.unwrapOrNull(response))
    }

    @Test
    fun presentDataIsReturned() {
        val image = FloorPlanImageDto(imageUrl = "https://example.test/a.png")
        val response = Response.success(ApiEnvelope(success = true, data = image))
        assertEquals(image, ApiClient.unwrapOrNull(response))
    }

    @Test
    fun zoomInStopsAtMax() {
        assertEquals(MAX_ZOOM, zoomedScale(4f, ZOOM_STEP), 0f)
    }

    @Test
    fun zoomOutStopsAtOne() {
        assertEquals(1f, zoomedScale(1.2f, 1f / ZOOM_STEP), 0f)
    }

    @Test
    fun zoomInThenOutReturnsToOneExactly() {
        assertEquals(1f, zoomedScale(zoomedScale(1f, ZOOM_STEP), 1f / ZOOM_STEP), 0f)
    }

    @Test
    fun fourZoomInTapsReachMax() {
        var scale = 1f
        repeat(4) { scale = zoomedScale(scale, ZOOM_STEP) }
        assertEquals(MAX_ZOOM, scale, 0f)
    }

    @Test
    fun panLimitIsZeroAtOneX() {
        assertEquals(0f, panLimit(1000, 1f), 0f)
    }

    @Test
    fun panLimitIsHalfTheExtraExtent() {
        assertEquals(2000f, panLimit(1000, 5f), 0f)
    }

    @Test
    fun buttonZoomKeepsThePannedPoint() {
        val frame = IntSize(1000, 1000)
        assertEquals(Offset(150f, -60f), zoomedOffset(Offset(100f, -40f), 2f, 3f, frame))
        assertEquals(Offset(100f, -40f), zoomedOffset(Offset(200f, -80f), 4f, 2f, frame))
    }

    @Test
    fun buttonZoomOffsetIsClampedToTheFrame() {
        // At 3x a 1000 px frame allows 1000 px of pan; 800 * 1.5 = 1200 is clamped.
        assertEquals(Offset(1000f, 0f), zoomedOffset(Offset(800f, 0f), 2f, 3f, IntSize(1000, 1000)))
    }

    @Test
    fun buttonZoomBackToOneCentresTheImage() {
        val centred = zoomedOffset(Offset(300f, -200f), ZOOM_STEP, 1f, IntSize(1000, 800))
        // Compared by value: the clamp can yield -0f, which a packed Offset does not treat as equal to 0f.
        assertEquals(0f, centred.x, 0f)
        assertEquals(0f, centred.y, 0f)
    }

    @Test
    fun zoomInDisabledOnlyAtMax() {
        assertTrue(canZoomIn(1f))
        assertTrue(canZoomIn(zoomedScale(1f, ZOOM_STEP)))
        assertFalse(canZoomIn(MAX_ZOOM))
    }

    @Test
    fun zoomOutAndResetDisabledOnlyAtOneX() {
        assertFalse(canZoomOut(1f))
        assertTrue(canZoomOut(zoomedScale(1f, ZOOM_STEP)))
        assertTrue(canZoomOut(MAX_ZOOM))
    }

    @Test
    fun missingShelfFallsBackToText() {
        val none: BookLocationDto? = null
        assertEquals("Location not recorded", none.shelfText(loading = false))
        assertEquals("Location not recorded", BookLocationDto(shelfLabel = "").shelfText(loading = false))
        assertEquals("Location not recorded", BookLocationDto(shelfLabel = "  ").shelfText(loading = false))
        assertEquals("Location not recorded", BookLocationDto(shelfLabel = " ").shelfText(loading = false))
    }

    @Test
    fun failedLookupSaysUnavailableNotUnrecorded() {
        val none: BookLocationDto? = null
        assertEquals("Unavailable", none.shelfText(loading = false, failed = true))
        assertEquals("Unavailable", BookLocationDto(shelfLabel = " ").shelfText(loading = false, failed = true))
    }

    @Test
    fun shelfLabelStillShownWhenSomethingElseFailed() {
        assertEquals("A-3", BookLocationDto(shelfLabel = "A-3").shelfText(loading = false, failed = true))
    }

    @Test
    fun shelfLabelIsShownVerbatim() {
        val label = "Circulation · Shelf A-3"
        assertEquals(label, BookLocationDto(shelfLabel = label).shelfText(loading = false))
    }

    @Test
    fun loadingShowsLoadingText() {
        val none: BookLocationDto? = null
        assertEquals("Loading…", none.shelfText(loading = true))
        assertEquals("Loading…", BookLocationDto(shelfLabel = "A-3").shelfText(loading = true))
    }

    @Test
    fun buttonPathReachesBothDisabledStates() {
        var scale = 1f
        repeat(4) { scale = zoomedScale(scale, ZOOM_STEP) }
        assertFalse(canZoomIn(scale))
        repeat(4) { scale = zoomedScale(scale, 1f / ZOOM_STEP) }
        assertFalse(canZoomOut(scale))
    }
}
