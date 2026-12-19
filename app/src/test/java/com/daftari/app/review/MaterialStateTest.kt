package com.daftari.app.review

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-0243 (حالة لكل مادة) و ITM-0245 (البوابة). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MaterialStateTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun stateIsSavedAndRead() {
        assertNull(MaterialStates.saved(ctx, "m1"))
        MaterialStates.save(ctx, "m1", MaterialState.IN_REVIEW)
        assertEquals(MaterialState.IN_REVIEW, MaterialStates.saved(ctx, "m1"))
        MaterialStates.save(ctx, "m1", MaterialState.APPROVED)
        assertEquals(MaterialState.APPROVED, MaterialStates.saved(ctx, "m1"))
    }

    @Test
    fun clearingRestoresDefault() {
        MaterialStates.save(ctx, "m2", MaterialState.APPROVED)
        MaterialStates.clear(ctx, "m2")
        assertNull(MaterialStates.saved(ctx, "m2"))
    }

    @Test
    fun effectiveFallsBackToTheReviewRegistry() {
        assertEquals(MaterialState.APPROVED, MaterialStates.effective(ctx, "m3", approvedInRegistry = true))
        assertEquals(MaterialState.DRAFT, MaterialStates.effective(ctx, "m4", approvedInRegistry = false))
        MaterialStates.save(ctx, "m5", MaterialState.IN_REVIEW)
        assertEquals(MaterialState.IN_REVIEW, MaterialStates.effective(ctx, "m5", approvedInRegistry = true))
    }

    @Test
    fun everythingIsPublishedByDefault() {
        assertTrue(MaterialStates.isPublished(ctx, "never-touched"))
        MaterialStates.save(ctx, "m6", MaterialState.IN_REVIEW)
        assertTrue("مراجعة تفضل ظاهرة", MaterialStates.isPublished(ctx, "m6"))
        MaterialStates.save(ctx, "m7", MaterialState.APPROVED)
        assertTrue(MaterialStates.isPublished(ctx, "m7"))
    }

    @Test
    fun onlyAnExplicitDraftIsHidden() {
        MaterialStates.save(ctx, "m8", MaterialState.DRAFT)
        assertFalse(MaterialStates.isPublished(ctx, "m8"))
        assertEquals(listOf("m9", "m10"), MaterialStates.published(ctx, listOf("m8", "m9", "m10")))
    }

    @Test
    fun countsPerState() {
        MaterialStates.save(ctx, "a", MaterialState.DRAFT)
        MaterialStates.save(ctx, "b", MaterialState.IN_REVIEW)
        val c = MaterialStates.counts(ctx, listOf("a", "b", "c"), approvedIds = setOf("c"))
        assertEquals(1, c[MaterialState.DRAFT])
        assertEquals(1, c[MaterialState.IN_REVIEW])
        assertEquals(1, c[MaterialState.APPROVED])
    }
}
