// Test double: الثابت فقط، عشان KhatmaStore.kt يتكومبايل لوحده.
// الدوال اللي بتتختبر (encode/decode/prefix) ما بتقراش الثابت ده خالص.
package com.daftari.app.library
object Khatma { const val TOTAL_PAGES = 604; const val TOTAL_JUZ = 30; const val TOTAL = 6236 }
