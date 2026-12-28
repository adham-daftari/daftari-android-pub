import com.daftari.app.ui.misc.PrefsDump
import com.daftari.app.library.KhatmaStore
import com.daftari.sync.SyncPolicy
import com.daftari.app.hifz.PracticeRanges
import com.daftari.app.tools.ToolsBackup
import org.json.JSONObject
import com.daftari.app.ui.design.ColorStudio
import com.daftari.app.ui.design.AppColors

var pass = 0; var fail = 0
fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) { pass++; println("PASS  $name ${detail}") } else { fail++; println("FAIL  $name ${detail}") }
}

fun main() {
    // ——— النسخة الاحتياطية: تصنيف المفاتيح ———
    check("B1 mayBackUp daftari_tools/qada_state", PrefsDump.mayBackUp("daftari_tools", "qada_state"))
    check("B2 mayBackUp daftari_tools/ledger", PrefsDump.mayBackUp("daftari_tools", "ledger"))
    check("B3 mayBackUp error_reports", PrefsDump.mayBackUp("error_reports", "report_x"))
    check("B4 mayBackUp daftari_tilawa", PrefsDump.mayBackUp("daftari_tilawa", "last_session"))
    check("B5 mayBackUp daftari_occasions", PrefsDump.mayBackUp("daftari_occasions", "occ_1"))
    check("B6 mayBackUp daftari_nav", PrefsDump.mayBackUp("daftari_nav", "last_screen"))
    check("B7 mayBackUp daftari_scroll", PrefsDump.mayBackUp("daftari_scroll", "pos_1"))
    check("B8 NEVER: sync_auth لا يطلع", !PrefsDump.mayBackUp("daftari_sync_auth", "refresh_token"))
    check("B9 NEVER: mosque_lat لا يطلع", !PrefsDump.mayBackUp("daftari", "mosque_lat"))
    check("B10 NEVER: mosque_lon لا يطلع", !PrefsDump.mayBackUp("daftari", "mosque_lon"))
    check("B11 newerWins(200,100)", PrefsDump.newerWins(200L, 100L))
    check("B12 newerWins(100,200)==false", !PrefsDump.newerWins(100L, 200L))
    check("B13 newerWins(0,100)==false", !PrefsDump.newerWins(0L, 100L))
    check("B14 newerWins(100,0)==false", !PrefsDump.newerWins(100L, 0L))
    // ——— تقدّم الختمة: ترميز/فك/بادئة ———
    check("K1 encode({1,2,3,5})", KhatmaStore.encode(setOf(1,2,3,5)) == "1-3,5", KhatmaStore.encode(setOf(1,2,3,5)))
    check("K2 decode(encode) round-trip", KhatmaStore.decode(KhatmaStore.encode(setOf(1,2,3,5,7,9,10,11))) == setOf(1,2,3,5,7,9,10,11))
    check("K3 prefix({1,2,3,5})==3", KhatmaStore.prefix(setOf(1,2,3,5)) == 3, "${KhatmaStore.prefix(setOf(1,2,3,5))}")
    check("K4 prefix(∅)==0", KhatmaStore.prefix(emptySet()) == 0)
    check("K5 encode filters <1", KhatmaStore.encode(setOf(0,1,2)) == "1-2", KhatmaStore.encode(setOf(0,1,2)))
    check("K6 decode('') empty", KhatmaStore.decode("").isEmpty())
    // ——— التصنيف: كل مخزن في SyncPolicy مصنَّف ———
    val types = SyncPolicy.dataTypes
    check("S1 SyncPolicy فيه بيانات", types.isNotEmpty(), "${types.size} نوع")
    val neverIds = types.filter { it.level.name == "NEVER" }.map { it.id }
    check("S2 فيه نوع NEVER واحد على الأقل", neverIds.isNotEmpty(), neverIds.joinToString())

    // ——— JSON: بلوك النسخة الاحتياطية (org.json حقيقي على الـclasspath) ———
    check("J1 blockOf نص فيه prefs_all", PrefsDump.blockOf("""{"prefs_all":{"daftari":{"k":{"t":"s","v":"x"}}}}""") != null)
    check("J2 blockOf نص مش JSON -> null", PrefsDump.blockOf("مش جيسون") == null)
    check("J3 blockOf JSON بلا prefs_all -> null", PrefsDump.blockOf("""{"meta":{}}""") == null)


    // ——— النسخة الاحتياطية: dump/restore على fake (مش SharedPreferences) ———
    class FakePrefs(val map: MutableMap<String, MutableMap<String, Any?>>, val stamps: MutableMap<String, Long>) : PrefsDump.PrefsPort {
        override fun names(): List<String> = map.keys.toList()
        override fun all(name: String): Map<String, Any?> = map[name] ?: emptyMap()
        override fun stamp(name: String): Long = stamps[name] ?: 0L
        override fun write(name: String, cells: Map<String, Any?>) {
            val m = map.getOrPut(name) { mutableMapOf() }
            for ((k, v) in cells) if (v == null) m.remove(k) else m[k] = v
        }
    }
    val fp = FakePrefs(mutableMapOf(
        "daftari_tools" to mutableMapOf<String, Any?>("qada_state" to "[]", "ledger" to "[{\"a\":1}]"),
        "daftari" to mutableMapOf<String, Any?>("mosque_lat" to "21.4", "city" to "Cairo"),
        "daftari_sync_auth" to mutableMapOf<String, Any?>("refresh_token" to "SECRET")
    ), mutableMapOf("daftari_tools" to 200L, "daftari" to 100L, "daftari_sync_auth" to 50L))
    val d = PrefsDump.dump(fp)
    check("D1 dump بيحجب NEVER (mosque_lat)", !d.block.toString().contains("mosque_lat"))
    check("D2 dump بيحجب refresh_token", !d.block.toString().contains("SECRET"))
    check("D3 dump فيه qada_state", d.block.toString().contains("qada_state"), "withheld=${d.withheld}")
    check("D4 dump فيه الطابع الزمني", d.block.getJSONObject(PrefsDump.META).optLong("daftari_tools") == 200L)

    // restore: الأحدث يكسب
    // restore بياخد البلوك نفسه (مخرج dump): الملفات على المستوى الأعلى + __meta.
    val full = JSONObject()
        .put("daftari_tools", JSONObject().put("qada_state", JSONObject().put("t", "s").put("v", "NEW")))
        .put("daftari", JSONObject().put("city", JSONObject().put("t", "s").put("v", "Alex")))
        .put(PrefsDump.META, JSONObject().put("daftari_tools", 300L).put("daftari", 50L))
    val fp2 = FakePrefs(mutableMapOf(
        "daftari_tools" to mutableMapOf<String, Any?>("qada_state" to "OLD"),
        "daftari" to mutableMapOf<String, Any?>("city" to "Cairo")
    ), mutableMapOf("daftari_tools" to 100L, "daftari" to 900L))
    val r = PrefsDump.restore(fp2, full)
    check("R1 الأحدث (نسخة 300 > جهاز 100) بيكتب فوق", fp2.map["daftari_tools"]?.get("qada_state") == "NEW")
    check("R2 الأقدم (نسخة 50 < جهاز 900) ما بيغلبش", fp2.map["daftari"]?.get("city") == "Cairo")
    check("R3 مفتاح غير مصنَّف ما بيتكتبش ولا بيتحسب", r.kept == 0 && fp2.map["daftari"]?.get("city") == "Cairo", "written=${r.written} kept=${r.kept}")
    // R5: مفتاح مصنَّف فعلاً (daftari_tools/qada_state) + نسخة أقدم من الجهاز -> القيمة المحلية تفضل
    val blk5 = JSONObject().put("daftari_tools", JSONObject().put("qada_state", JSONObject().put("t", "s").put("v", "BACKUP")))
        .put(PrefsDump.META, JSONObject().put("daftari_tools", 10L))
    val fp5 = FakePrefs(mutableMapOf("daftari_tools" to mutableMapOf<String, Any?>("qada_state" to "LOCAL")), mutableMapOf("daftari_tools" to 999L))
    val r5 = PrefsDump.restore(fp5, blk5)
    check("R5 backup-stamp=10 local-stamp=999 -> local wins", fp5.map["daftari_tools"]?.get("qada_state") == "LOCAL" && r5.kept == 1, "written=${r5.written} kept=${r5.kept}")
    // R6: نفس المفتاح لكن النسخة أحدث -> بتغلب
    val fp6 = FakePrefs(mutableMapOf("daftari_tools" to mutableMapOf<String, Any?>("qada_state" to "LOCAL")), mutableMapOf("daftari_tools" to 10L))
    val r6 = PrefsDump.restore(fp6, blk5)
    check("R6 backup-stamp=10 local-stamp=10 -> not newer, local stays", fp6.map["daftari_tools"]?.get("qada_state") == "LOCAL")
    val blk7 = JSONObject().put("daftari_tools", JSONObject().put("qada_state", JSONObject().put("t", "s").put("v", "BACKUP")))
        .put(PrefsDump.META, JSONObject().put("daftari_tools", 999L))
    val fp7 = FakePrefs(mutableMapOf("daftari_tools" to mutableMapOf<String, Any?>("qada_state" to "LOCAL")), mutableMapOf("daftari_tools" to 10L))
    PrefsDump.restore(fp7, blk7)
    check("R7 backup-stamp=999 > local-stamp=10 -> backup wins", fp7.map["daftari_tools"]?.get("qada_state") == "BACKUP")

    // ——— ToolsBackup: بلوك tools القديم ———
    class FakeTools(val rawMap: MutableMap<String, String>, val prefs: MutableMap<String, Any?>) : ToolsBackup.ToolsPort {
        override fun storeKeys(): List<String> = listOf("ledger", "qada")
        override fun raw(key: String): String = rawMap[key] ?: "[]"
        override fun setRaw(key: String, raw: String) { rawMap[key] = raw }
        override fun prefAll(): Map<String, Any?> = prefs
        override fun putInt(key: String, value: Int) { prefs[key] = value }
        override fun putString(key: String, value: String) { prefs[key] = value }
        override fun commit() {}
    }
    val ft = FakeTools(mutableMapOf("ledger" to "[]", "qada" to "[]"), mutableMapOf())
    val n1 = ToolsBackup.restore(ft, JSONObject("""{"tools":{"ledger":"[{\"v\":5}]","qada":"[{\"v\":9}]","qada_state":"S1","quiz_best":"7"}}"""))
    check("T1 بلوك tools القديم بيرجع في مخزن فاضي", n1 == 4 && ft.rawMap["ledger"] == "[{\"v\":5}]", "filled=$n1")
    check("T2 quiz_best اتحوّل Int", ft.prefs["quiz_best"] == 7)
    val ft2 = FakeTools(mutableMapOf("ledger" to "[{\"v\":1}]", "qada" to "[]"), mutableMapOf("qada_state" to "EXISTING"))
    val n2 = ToolsBackup.restore(ft2, JSONObject("""{"tools":{"ledger":"[{\"v\":5}]","qada":"[{\"v\":9}]","qada_state":"S1","quiz_best":"7"}}"""))
    check("T3 ما بيغلبش مخزن فيه بيانات", ft2.rawMap["ledger"] == "[{\"v\":1}]")
    check("T4 ما بيغلبش مفتاح موجود", ft2.prefs["qada_state"] == "EXISTING")
    check("T5 عدّ اللي اتمل بس", n2 == 2, "filled=$n2")

    // ——— تقدّم الختمة: المسارات + undo + المرآة ———
    val afterRead = KhatmaStore.applyMark(setOf(1, 2), PracticeRanges.pagesAddedByRead(2, 5).toList(), true)
    check("P1 تأكيد قراءة بيضيف المدى", afterRead == setOf(1, 2, 3, 4, 5), "$afterRead")
    val mushafOnly = KhatmaStore.applyMark(afterRead, setOf(9, 10), true)
    val afterUndo = KhatmaStore.applyMark(mushafOnly, PracticeRanges.pagesAddedByUndo(2, 5).toList(), false)
    check("P2 undo بيشيل اللي التأكيد ضافه بس", afterUndo == setOf(1, 2, 9, 10), "$afterUndo")
    check("P3 المرآة بعد تأكيد = last", PracticeRanges.pagesAddedByRead(0, 3).last == 3)
    check("P4 undo بيرجّع المرآة لآخر صفحة قبل الحدث", PracticeRanges.pagesAddedByUndo(0, 3).first == 1)


    // ——— ألوان العناوين: النِسب محسوبة من ColorStudio.contrastRatio نفسه ———
    val card = 0xFFFAF7F1.toInt()      // c_card (لوحة ٧٤)
    val bgDark = 0xFF0A1224.toInt()    // c_bg
    val headingDay = AppColors.c_12402f
    val accentDay = AppColors.c_c9a227
    val headingNight = 0xFF6FB894.toInt()
    println("RATIO accent(day) #C9A227 on card #FAF7F1  = ${"%.2f".format(ColorStudio.contrastRatio(accentDay, card))}")
    println("RATIO heading(day) #12402F on card #FAF7F1 = ${"%.2f".format(ColorStudio.contrastRatio(headingDay, card))}")
    println("RATIO accent(day) #C9A227 on bg   #0A1224  = ${"%.2f".format(ColorStudio.contrastRatio(accentDay, bgDark))}")
    println("RATIO heading(day) #12402F on bg  #0A1224  = ${"%.2f".format(ColorStudio.contrastRatio(headingDay, bgDark))}")
    val cardNight = 0xFF1B1815.toInt() // values-night card
    println("RATIO accent(night) #6FB894 on night card #1B1815 = ${"%.2f".format(ColorStudio.contrastRatio(headingNight, cardNight))}")
    println("RATIO heading(night) #6FB894 on night card #1B1815 = ${"%.2f".format(ColorStudio.contrastRatio(headingNight, cardNight))}")
    check("C1 heading(day) على الكارت >= 4.5 (AA)", ColorStudio.contrastRatio(headingDay, card) >= 4.5, "%.2f".format(ColorStudio.contrastRatio(headingDay, card)))
    check("C2 accent(day) على الكارت < 4.5 (سبب النقل)", ColorStudio.contrastRatio(accentDay, card) < 4.5, "%.2f".format(ColorStudio.contrastRatio(accentDay, card)))
    check("C3 heading(night) على كارت الليل >= 4.5", ColorStudio.contrastRatio(headingNight, cardNight) >= 4.5, "%.2f".format(ColorStudio.contrastRatio(headingNight, cardNight)))

    check("U1 (0,{1,2,3}) -> 3", PracticeRanges.seededLast(0, setOf(1, 2, 3)) == 3, "${PracticeRanges.seededLast(0,setOf(1,2,3))}")
    check("U2 (40,∅) -> 40 (الحالة اللي كانت بتضيع)", PracticeRanges.seededLast(40, emptySet()) == 40, "${PracticeRanges.seededLast(40,emptySet())}")
    check("U3 (40,{1,2,3}) -> 40", PracticeRanges.seededLast(40, setOf(1, 2, 3)) == 40)
    check("U4 (5,{1..10}) -> 10", PracticeRanges.seededLast(5, (1..10).toSet()) == 10, "${PracticeRanges.seededLast(5,(1..10).toSet())}")
    check("U5 (0,{1,2,5}) -> 2 (الفجوة بتوقف البادئة)", PracticeRanges.seededLast(0, setOf(1, 2, 5)) == 2)

    println("RESULT pass=$pass fail=$fail")
    if (fail > 0) System.exit(1)
}
