package com.daftari.sync

enum class OpKind { SET, DEL, ADD, REM, DELTA, RESET }

/**
 * One change, as it travels between devices.
 *
 * - SET   field = scalar value (text, number, flag, or a whole JSON blob)
 * - DEL   the record was deleted (field and value are empty)
 * - ADD   a member entered a set field (bookmarks, fasting days, saved cards)
 * - REM   a member left a set field
 * - DELTA a counter moved by value (sabha counts, khatma progress)
 * - RESET a counter was set to value (the user cleared it)
 *
 * [seen] is the highest stamp the writing device had observed when it wrote this op. It is not
 * bookkeeping: without it a merge cannot tell "edited before the delete arrived" from "edited after
 * the user deliberately deleted it".
 */
data class Op(
    val kind: OpKind,
    val record: String,
    val field: String,
    val value: String,
    val hlc: Hlc,
    val seen: Hlc
) {
    val device: String get() = hlc.device
    val id: String get() = kind.name + "|" + record + "|" + this.field + "|" + value + "|" + hlc.encode()
}
