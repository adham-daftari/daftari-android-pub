package com.daftari.app.review

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * زر «أبلغ عن خطأ» (v5) وتكامله مع سجل التصحيحات (بند ٧٣ من ملحق ١٢).
 *
 * البلاغ يُحفظ على جهاز المستخدم فقط، ولا يُرسل لأي مكان، ولا يُخزَّن معه أي
 * بيانات عن المبلّغ: لا اسم ولا رقم ولا معرّف جهاز ولا وقت دخول. التخزين محلي
 * بالكامل حتى يقدر صاحب المشروع يقرأه من النسخة الاحتياطية أو يشاركه بنفسه.
 */
object ErrorReports {

    private const val PREFS = "error_reports"
    private const val KEY = "list"

    data class Report(val id: String, val material: String, val what: String, val at: String)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun list(ctx: Context): List<Report> {
        val raw = try { prefs(ctx).getString(KEY, "[]") ?: "[]" } catch (e: Throwable) { "[]" }
        val arr = try { JSONArray(raw) } catch (e: Throwable) { return emptyList() }
        val out = ArrayList<Report>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Report(o.optString("id"), o.optString("material"), o.optString("what"), o.optString("at")))
        }
        return out
    }

    /** يضيف بلاغًا. يرفض الفاضي، ولا يكتب أي حقل عن المبلّغ. */
    fun add(ctx: Context, material: String, what: String, at: String): Boolean {
        val m = material.trim(); val w = what.trim()
        if (m.isEmpty() || w.isEmpty()) return false
        val all = list(ctx).toMutableList()
        all.add(Report(UUID.randomUUID().toString(), m, w, at))
        val arr = JSONArray()
        for (r in all) {
            arr.put(JSONObject().apply {
                put("id", r.id); put("material", r.material); put("what", r.what); put("at", r.at)
            })
        }
        return try {
            prefs(ctx).edit().putString(KEY, arr.toString()).commit()
        } catch (e: Throwable) { false }
    }

    fun clear(ctx: Context) {
        try { prefs(ctx).edit().remove(KEY).commit() } catch (e: Throwable) { }
    }
}
