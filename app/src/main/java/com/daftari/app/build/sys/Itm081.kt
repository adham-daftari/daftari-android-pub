package com.daftari.app.build.sys

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0081 — إملاء صوتي بالميكروفون في الحقول النصية.
 *
 * اللي كان: `ToolScreen` فيه `dictLauncher` بـ`RecognizerIntent`، وكل form بيختار
 * الحقول اللي فيها مايك — يعني الإملاء موجود بس **باختيار**.
 *
 * اللي هنا: مساعد واحد ([SysBDictate]) + زر مايك جاهز + نيّة عربية، والكلام بيتحوّل
 * لنص في نفس الحقل.
 */
object SysBDictate {

    fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "اتكلم…")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }

    fun available(c: Context): Boolean = try {
        c.packageManager.queryIntentActivities(intent(), 0).isNotEmpty()
    } catch (e: Throwable) { false }

    fun text(data: Intent?): String {
        val l = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        return l?.firstOrNull()?.trim() ?: ""
    }

    fun button(c: Context, onClick: () -> Unit): View = B4.text(c, "🎙", 16f, B4.ink(c, B4.Pal.NEW)).apply {
        setPadding(B4.dp(c, 8), B4.dp(c, 6), B4.dp(c, 8), B4.dp(c, 6))
        background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
        setOnClickListener { onClick() }
        contentDescription = "إملاء صوتي"
    }
}

class Itm081 : Fragment() {

    private lateinit var col: LinearLayout
    private var last = ""
    private var field: EditText? = null

    private val launcher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val t = SysBDictate.text(r.data)
            if (t.isNotBlank()) {
                field?.setText(t)
                last = t
                if (isAdded) reload()
            }
        }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val avail = SysBDictate.available(c)
        SB.banner(c, col, if (avail) "محرّك الإملاء موجود على الجهاز" else "مفيش محرّك إملاء على الجهاز", if (avail) B4.ok(c) else B4.gold(c))
        if (last.isNotBlank()) SB.banner(c, col, "آخر إملاء: " + last, B4.gold(c))

        val s = S.section(c, col, "جرّب", "اكتب أو اتكلم", "🎙")
        val ed = EditText(c).apply {
            hint = "اكتب هنا أو اضغط المايك"
            textSize = 15f
            setPadding(B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        field = ed
        s.addView(ed)
        val row = B4.hrow(c)
        row.addView(SysBDictate.button(c) {
            if (!avail) { last = "مفيش محرّك إملاء"; reload() }
            else try { launcher.launch(SysBDictate.intent()) } catch (e: Throwable) { last = "الإملاء مش متاح"; reload() }
        })
        row.addView(B4.text(c, "اللغة: عربي · النتائج: 3", 11f, B4.muted(c, B4.Pal.NEW)))
        s.addView(row)

        val r = S.section(c, col, "القواعد", "إزاي بيتطبق على الحقول", "⌘")
        S.note(c, r, "الزر جنب الحقل، مش جوّه الشريط العلوي — عشان المستخدم يعرف الحقل اللي هيتكلم فيه.")
        S.note(c, r, "النص بيتحط في الحقل وبيعدي على نفس التحقق (أرقام، حدود، مصدر) — الإملاء مش طريق مختصر.")
        S.note(c, r, "الإملاء اختياري: ما بيفتحش المايك لوحده ولا بيطلب صلاحية من غير ضغطة.")
        S.note(c, r, "لو محرّك الجهاز محتاج إنترنت، ده قرار النظام. التطبيق ما بيبعتش الصوت لأي سيرفر بتاعه.")

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "تفعيل الإملاء افتراضيًا في كل حقل لسه ما اتعملش — محتاج تعديل في الهيكل العام للحقول، ومش هعدّله من غير ما أقرا سطوره.")
        B4.footer(c, col, "إملاء عربي · زر جاهز · اختياري")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الإملاء الصوتي", "مايك لكل حقل، بالعربي")
        col = c0; reload(); return sv
    }
}
