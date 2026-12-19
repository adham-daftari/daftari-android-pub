package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.PackUpdate
import com.daftari.app.library.PrefsPackIo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ITM-0604: الوصلة الحقيقية بالتخزين — التبديل بيتحفظ فعلًا، والحزمة المجهولة بترفض. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrefsPackIoTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun clean() {
        ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun io(known: Set<String>) = PrefsPackIo(ctx, { it in known })

    private fun stored(): String? = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE).getString("ui_pack", "v8")

    @Test
    fun knownPackIsAppliedAndPersisted() {
        val r = PackUpdate.apply("v9", io(setOf("v8", "v9")))
        assertTrue("$r", r is PackUpdate.Result.Applied)
        assertEquals("v9", stored())
    }

    @Test
    fun unknownPackIsRejectedAndStorageUntouched() {
        val r = PackUpdate.apply("ghost", io(setOf("v8")))
        assertTrue("$r", r is PackUpdate.Result.Rejected)
        assertEquals("v8", stored())
    }
}
