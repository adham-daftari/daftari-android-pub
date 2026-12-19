package com.daftari.app

import com.daftari.app.tools.QiblaMath
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * تثبيت حساب القبلة على أرقام مرجعية معروفة، بدل التقدير بالعين.
 * المرجع: الكعبة ٢١٫٤٢٢٥ شمال / ٣٩٫٨٢٦٢ شرق.
 */
class QiblaMathTest {

    private val kaaba = 21.4225 to 39.8262

    @Test fun cairo() {
        val (lat, lon) = 30.04 to 31.24
        val b = QiblaMath.bearing(lat, lon)
        val d = QiblaMath.distanceKm(lat, lon)
        println("CAIRO bearing=${"%.2f".format(b)} distance=${"%.1f".format(d)} km")
        assertEquals("زاوية القاهرة", 136.2, b, 0.5)
        assertEquals("مسافة القاهرة", 1289.0, d, 10.0)
    }

    @Test fun suez() {
        val (lat, lon) = 29.97371 to 32.52627
        val b = QiblaMath.bearing(lat, lon)
        val d = QiblaMath.distanceKm(lat, lon)
        println("SUEZ bearing=${"%.2f".format(b)} distance=${"%.1f".format(d)} km")
        assertEquals("زاوية السويس", 141.0, b, 0.5)
    }

    @Test fun kaabaItself() {
        // عند الكعبة نفسها الزاوية غير معرّفة عمليًا، والمسافة صفر
        assertEquals("مسافة الكعبة", 0.0, QiblaMath.distanceKm(kaaba.first, kaaba.second), 0.001)
    }
}
