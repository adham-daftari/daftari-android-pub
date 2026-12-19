package com.daftari.app.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class SajdaTest {

    @Test fun fifteenSajdasMatchThePrintedEdition() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val list = Sajda.all(ctx)
        assertEquals("عدد مواضع السجدة", 15, list.size)
        assertEquals("أرقام الصفحات داخل 1..604", 15, list.count { it.page in 1..604 })
        assertEquals("مفيش تكرار لموضع", 15, list.map { it.surah to it.ayah }.distinct().size)
        // أول موضع وآخره من الملف المتحقق
        assertEquals("الأول 7:206", Sajda.At(7, 206, 176), list.first())
        assertTrue("فيه سجدة في 32", list.any { it.surah == 32 })
        println("SAJDA " + list.joinToString { "${it.surah}:${it.ayah}@${it.page}" })
    }

    @Test fun sajdaAyahsExistInTheQuranDb() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val list = Sajda.all(ctx)
        val f = File("src/main/assets/quran.db")
        val db = android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
        var missing = 0
        for (s in list) {
            val c = db.rawQuery("SELECT count(*) FROM ayahs WHERE sura=? AND ayah=?", arrayOf(s.surah.toString(), s.ayah.toString()))
            val n = if (c.moveToFirst()) c.getInt(0) else 0
            c.close()
            if (n != 1) { missing++; println("MISSING ${s.surah}:${s.ayah} count=$n") }
        }
        db.close()
        assertEquals("كل مواضع السجدة موجودة في قاعدة القرآن", 0, missing)
    }
}
