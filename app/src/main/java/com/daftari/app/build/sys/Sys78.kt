package com.daftari.app.build.sys

import android.database.sqlite.SQLiteException
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * SYS-78 — معالجة أخطاء الشبكة والملفات.
 *
 * اللي كان: رسائل عربية متفرقة وتغطية شبكة محدودة. اللي هنا: ماب واحد
 * ([SysBErrors.arabic]) بيحوّل أي خطأ لرسالة عربية + قرار «ينفع تعيد المحاولة؟»،
 * والشاشة بتجرّبه على أخطاء حقيقية مش على كلام.
 */
class Sys78 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s = S.section(c, col, "الماب", "نوع الخطأ ← الرسالة اللي المستخدم بيقراها", "▤")
        val samples = listOf<Throwable>(
            UnknownHostException("host"),
            SocketTimeoutException("timeout"),
            FileNotFoundException("missing"),
            IOException("io"),
            JSONException("bad json"),
            SQLiteException("db"),
            SecurityException("denied"),
            OutOfMemoryError("oom"),
            IllegalStateException("other")
        )
        for (e in samples) {
            val r = SysBErrors.arabic(e)
            B4.hr(c, s, 5, 4)
            s.addView(B4.text(c, e.javaClass.simpleName, 12f, B4.ink(c, B4.Pal.NEW), bold = true))
            s.addView(B4.text(c, r.first, 11.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
            s.addView(B4.pill(c, if (r.second) "ينفع تعيد المحاولة" else "مش هينفع تعيد", r.second))
        }

        val live = S.section(c, col, "تجربة حقيقية", "أخطاء بتتولّد دلوقتي، مش منسوخة", "⚡")
        SB.action(c, live, "اقرا ملف مش موجود", false) {
            val msg = try {
                val f = File(SB.dir(c), "no-such-file-" + System.currentTimeMillis() + ".json")
                f.readText()
                "الملف اتقرا — غريب"
            } catch (e: Throwable) {
                SysBErrors.line(e)
            }
            S.info(c, "نتيجة القراءة", msg)
        }
        SB.action(c, live, "اقرا JSON تالف", false) {
            val msg = try {
                JSONObject("{ \"a\": ")
                "اتقرا — غريب"
            } catch (e: Throwable) {
                SysBErrors.line(e)
            }
            S.info(c, "نتيجة التحليل", msg)
        }
        SB.action(c, live, "اكتب في مسار ممنوع", false) {
            val msg = try {
                File("/proc/daftari-denied/x.json").writeText("x")
                "اتكتب — غريب"
            } catch (e: Throwable) {
                SysBErrors.line(e)
            }
            S.info(c, "نتيجة الكتابة", msg)
        }

        val rule = S.section(c, col, "القاعدة", "ليه الماب مش رسالة عامة", "⌘")
        S.note(c, rule, "المستخدم مش محتاج يعرف اسم الاستثناء. محتاج يعرف: إيه اللي حصل، وهل يعيد المحاولة، وإيه اللي مش هيتأثر. الرسالة اللي بتقول «حدث خطأ» بتسيب المستخدم مكانه.")
        S.note(c, rule, "الأخطاء اللي مش هينفع تعيدها (ملف تالف · صلاحية مرفوضة) بترجع بخطوة تانية بدل زرار «جرّب تاني» بيعيد نفس الفشل.")
        B4.footer(c, col, "9 أنواع أخطاء · رسالة عربية + قرار")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "أخطاء الشبكة والملفات", "رسالة مفهومة وقرار واضح")
        col = c0; reload(); return sv
    }
}
