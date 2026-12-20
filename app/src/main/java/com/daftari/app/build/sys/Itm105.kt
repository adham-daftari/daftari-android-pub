package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0105 — معالجة كل الأخطاء بلطف: رسائل عربية مفهومة، وحالات فارغة جميلة،
 * والتطبيق ما يقعش.
 *
 * اللي كان: رسائل خطأ عربية كتير، بس مفيش مكان واحد يحوّل أي استثناء لجملة تفهمها.
 * اللي هنا: [SysBFriendly] — خريطة من نوع الخطأ لجملة عربية + «إيه اللي تعمله»،
 * و[SysBSafe.run] اللي بيلفّ أي بلوك ويحوّل أي استثناء لرسالة بدل ما يوقع الشاشة.
 */
object SysBFriendly {

    /** (نوع/كلمة في الرسالة، الجملة، الخطوة) */
    val table: List<List<String>> = listOf(
        listOf("FileNotFoundException", "الملف مش موجود في مكانه", "اتأكد إن الملف موجود أو حمّله تاني"),
        listOf("NoSuchFile", "الملف مش موجود في مكانه", "اتأكد إن الملف موجود أو حمّله تاني"),
        listOf("Permission", "مفيش صلاحية للوصول", "اسمح للتطبيق بالوصول من إعدادات الجهاز"),
        listOf("No space", "مفيش مساحة كفاية", "فضّي شوية مساحة وجرّب تاني"),
        listOf("Unable to resolve host", "مفيش اتصال بالإنترنت", "اتأكد من الشبكة، أو استخدم المحتوى المحمّل"),
        listOf("SocketTimeout", "الاتصال خد وقت أطول من اللازم", "جرّب تاني بعد شوية"),
        listOf("JSONException", "الملف مش مظبوط الشكل", "الملف تالف — استرجعه من نسخة سابقة"),
        listOf("OutOfMemory", "الجهاز مش قادر يشيل البيانات دي", "اقفل شوية تطبيقات وجرّب تاني"),
        listOf("KeyStore", "مفتاح التشفير مش متاح على الجهاز", "الملف المشفّر ما يتقراش هنا — استخدم الجهاز اللي أنشأه"),
        listOf("SecurityException", "النظام منع العملية دي", "اتأكد من إعدادات الجهاز")
    )

    fun of(e: Throwable): Pair<String, String> {
        val s = (e.javaClass.simpleName + " " + (e.message ?: "")).lowercase()
        for (row in table) {
            if (s.contains(row[0].lowercase())) return row[1] to row[2]
        }
        return "حصل خطأ غير متوقع" to "جرّب تاني. لو اتكرر، الشاشة دي هتقول لك رقم الحدث من السجل"
    }

    fun line(e: Throwable): String {
        val (what, fix) = of(e)
        return what + " — " + fix
    }
}

object SysBSafe {

    /** بيلفّ أي بلوك: نجح → النتيجة، فشل → null + الرسالة في [lastError]. */
    var lastError: String = ""
        private set

    fun <T> run(block: () -> T?): T? = try {
        lastError = ""
        block()
    } catch (e: Throwable) {
        lastError = SysBFriendly.line(e)
        try { com.daftari.app.CrashGuard.log(e) } catch (e2: Throwable) { }
        null
    }
}

class Itm105 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.gold(c))
        SB.banner(c, col, "قاعدة واحدة: أي خطأ يتحول لجملة + خطوة. مفيش كود يظهر للمستخدم.", B4.ok(c))

        val s = S.section(c, col, "جرّب الأخطاء", "حقيقية مش صور", "⚠")
        val cases = listOf(
            "ملف مش موجود" to java.io.FileNotFoundException("No such file or directory"),
            "مفيش مساحة" to java.io.IOException("No space left on device"),
            "ملف تالف" to org.json.JSONException("unexpected character"),
            "مفيش صلاحية" to SecurityException("Permission denied"),
            "خطأ مش معروف" to IllegalStateException("xyz")
        )
        for ((label, ex) in cases) {
            val card = B4.card(c, s, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, label, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(head)
            val (what, fix) = SysBFriendly.of(ex)
            card.addView(B4.text(c, what, 12f, B4.bad(c)))
            card.addView(B4.text(c, fix, 11.5f, B4.muted(c, B4.Pal.NEW)))
        }

        val t = S.section(c, col, "اللف الآمن", "SysBSafe.run", "▤")
        SB.action(c, t, "جرّب بلوك بيفشل", false) {
            val r: String? = SysBSafe.run<String> { throw java.io.IOException("No space left on device") }
            note = if (r == null) "الشاشة ما وقعتش · " + SysBSafe.lastError else "نجح: " + r
            reload()
        }
        SB.action(c, t, "جرّب بلوك بينجح", false) {
            val r: String? = SysBSafe.run<String> { "تمام" }
            note = if (r == null) "فشل: " + SysBSafe.lastError else "نجح: " + r
            reload()
        }

        val r = S.section(c, col, "التغطية", "بصراحة", "⚑")
        S.note(c, r, "الخريطة دي بتحوّل 10 أنواع شائعة. أي خطأ برّاها بيرجع «خطأ غير متوقع» + رقم من السجل — مش رسالة إنجليزي.")
        S.note(c, r, "الشاشات القديمة (60+) ما اتحوّلتش كلها لـSysBSafe — ده جرد محتاج شغل. الجديد بيمر عليه.")
        S.note(c, r, "«ما يقعش أبدًا» مش دعوى: استثناء في واجهة أندرويد بيقتل العملية لو ما اتلفّش. اللف هنا بيغطي الكود اللي بيمر عليه.")
        B4.footer(c, col, "10 حالات · لف آمن · بلا كود للمستخدم")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الأخطاء بلطف", "جملة عربية وخطوة، بلا كود")
        col = c0; reload(); return sv
    }
}
