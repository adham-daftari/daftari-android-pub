package com.daftari.app.build.sys

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0465 — صالة الألعاب التعليمية (بلا موسيقى).
 *
 * لعبتين حقيقيتين، كلها منطق على الجهاز:
 *   · **المطابقة**: أزواج حروف عربية مقلوبة، تفتح اتنين وتشوف متطابقين ولا لأ.
 *   · **الترتيب**: أرقام مبعترة تتضغط بالترتيب الصح.
 *
 * مفيش موسيقى ولا صوت في اللعبة نفسها. عدد الأزواج وحد الوقت من إعدادات ITM-0467،
 * والنتيجة بتتسجل عند المستخدم بس.
 */
class Itm465 : Fragment() {

    private lateinit var col: LinearLayout

    // حالة المطابقة
    private val faces = ArrayList<String>()
    private val open = ArrayList<Int>()
    private val done = ArrayList<Int>()
    private var moves = 0
    private var startedAt = 0L
    private var finished = false

    // حالة الترتيب
    private val order = ArrayList<Int>()
    private var nextInOrder = 1
    private var orderErrors = 0
    private var orderDone = false

    private val letters = listOf("ا", "ب", "ت", "ث", "ج", "ح", "خ", "د", "ذ", "ر", "ز", "س")

    private fun newMatch() {
        faces.clear(); open.clear(); done.clear(); moves = 0; finished = false
        startedAt = System.currentTimeMillis()
        val n = SysBGame.pairs(requireContext())
        val pool = ArrayList<String>()
        for (i in 0 until n) pool.add(letters[i % letters.size])
        val deck = ArrayList<String>()
        for (p in pool) { deck.add(p); deck.add(p) }
        deck.shuffle()
        faces.addAll(deck)
    }

    private fun newOrder() {
        order.clear(); nextInOrder = 1; orderErrors = 0; orderDone = false
        for (i in 1..6) order.add(i)
        order.shuffle()
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (faces.isEmpty()) newMatch()
        if (order.isEmpty()) newOrder()

        val head = SB.n(c, SysBGame.pairs(c).toLong()) + " أزواج · " + SysBGame.levels[SysBGame.level(c)] + " · بلا موسيقى"
        SB.banner(c, col, head, B4.blue(c, B4.Pal.NEW))

        val g = S.section(c, col, "المطابقة", "افتح اتنين — لو متطابقين بيفضلوا مكشوفين", "▦")
        val rowSize = 4
        var row = B4.hrow(c)
        var inRow = 0
        for (i in faces.indices) {
            val shown = open.contains(i) || done.contains(i)
            val cell = B4.text(c, if (shown) faces[i] else "؟", 20f, if (done.contains(i)) B4.ok(c) else B4.ink(c, B4.Pal.NEW), bold = true)
            cell.gravity = Gravity.CENTER
            cell.background = B4.rounded(c, if (done.contains(i)) B4.soft(c, B4.Pal.NEW) else B4.cream(c, B4.Pal.NEW), 12)
            cell.isClickable = true
            cell.setOnClickListener { tap(i) }
            row.addView(cell, LinearLayout.LayoutParams(0, B4.dp(c, 56), 1f).apply { marginStart = B4.dp(c, 4) })
            inRow++
            if (inRow == rowSize) { g.addView(row); row = B4.hrow(c); inRow = 0 }
        }
        if (inRow != 0) g.addView(row)
        SB.kv(c, g, "محاولات", SB.n(c, moves.toLong()))
        SB.kv(c, g, "متطابق", SB.n(c, done.size.toLong()) + " من " + SB.n(c, faces.size.toLong()))
        if (finished) {
            val sec = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
            SB.kv(c, g, "خلصت في", SB.n(c, sec.toLong()) + " ثانية", B4.ok(c))
        }
        SB.action(c, g, "لعبة جديدة", false) { newMatch(); reload() }

        val o = S.section(c, col, "الترتيب", "اضغط الأرقام من 1 لـ6", "◉")
        val orow = B4.hrow(c)
        for (n in order) {
            val isDone = n < nextInOrder
            val cell = B4.text(c, SB.n(c, n.toLong()), 18f, if (isDone) B4.ok(c) else B4.ink(c, B4.Pal.NEW), bold = true)
            cell.gravity = Gravity.CENTER
            cell.background = B4.rounded(c, if (isDone) B4.soft(c, B4.Pal.NEW) else B4.cream(c, B4.Pal.NEW), 12)
            cell.isClickable = true
            cell.setOnClickListener {
                if (orderDone) return@setOnClickListener
                if (n == nextInOrder) {
                    nextInOrder++
                    if (nextInOrder > 6) {
                        orderDone = true
                        SysBGame.record(requireContext(), "الترتيب", 6 - orderErrors, 0)
                    }
                } else {
                    orderErrors++
                }
                reload()
            }
            orow.addView(cell, LinearLayout.LayoutParams(0, B4.dp(c, 48), 1f).apply { marginStart = B4.dp(c, 4) })
        }
        o.addView(orow)
        SB.kv(c, o, "الجاي", SB.n(c, nextInOrder.toLong()))
        SB.kv(c, o, "أخطاء", SB.n(c, orderErrors.toLong()), if (orderErrors == 0) B4.ok(c) else B4.gold(c))
        SB.action(c, o, "خلط من جديد", false) { newOrder(); reload() }

        val r = S.section(c, col, "القواعد", "الحاجات اللي مش في اللعبة", "⚑")
        S.note(c, r, "مفيش موسيقى ولا مؤثرات صوتية. مفيش وقت إجباري — العدّاد اختياري من إعدادات الألعاب. مفيش لوحة صدارة ولا مقارنة بين الناس؛ النتيجة بتتسجل عندك بس.")
        S.note(c, r, "الحروف والأرقام للتدريب على التمييز والترتيب — مش أسئلة شرعية، فمفيش حكم ولا نسبة محتاجة مصدر.")
        B4.footer(c, col, "لعبتين · منطق محلي · بلا موسيقى")
    }

    private fun tap(i: Int) {
        if (finished) return
        if (done.contains(i) || open.contains(i)) return
        if (open.size >= 2) return
        open.add(i)
        if (open.size == 2) {
            moves++
            val a = open[0]
            val b = open[1]
            if (faces[a] == faces[b]) {
                done.add(a); done.add(b); open.clear()
                if (done.size == faces.size) {
                    finished = true
                    val sec = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                    SysBGame.record(requireContext(), "المطابقة", SysBGame.pairs(requireContext()), sec)
                }
                reload()
            } else {
                reload()
                col.postDelayed({
                    open.clear()
                    if (isAdded) reload()
                }, 700)
            }
        } else {
            reload()
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "صالة الألعاب", "مطابقة وترتيب — بلا موسيقى")
        col = c0; reload(); return sv
    }
}
