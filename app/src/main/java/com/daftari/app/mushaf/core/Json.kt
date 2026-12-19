package com.daftari.app.mushaf.core

/**
 * A small, strict JSON reader.
 *
 * The mushaf word-pack loader runs on a background thread for every page, and the
 * coordinate files are produced by another tool, so the reader has to give a precise
 * error (file, key, offset) instead of silently producing a half-parsed page. It also
 * has to be usable from a plain JVM test, which is why this module does not depend on
 * org.json (Android only) or kotlinx.serialization (an extra dependency in the app).
 *
 * Supported: objects, arrays, strings with the standard escapes, numbers, true/false/null.
 * Rejected: trailing content, control characters inside strings, duplicate keys, nesting
 * deeper than [JsonParser.MAX_DEPTH].
 */
sealed class Json {
    object Null : Json()
    data class Bool(val value: Boolean) : Json()
    data class Num(val value: Double) : Json()
    data class Str(val value: String) : Json()
    data class Arr(val items: List<Json>) : Json()
    data class Obj(val fields: Map<String, Json>) : Json() {
        operator fun get(key: String): Json? = fields[key]
    }

    fun asObj(what: String): Obj = this as? Obj ?: throw JsonException("$what: expected an object")
    fun asArr(what: String): Arr = this as? Arr ?: throw JsonException("$what: expected an array")
    fun asStr(what: String): String = (this as? Str)?.value ?: throw JsonException("$what: expected a string")
    fun asInt(what: String): Int {
        val n = (this as? Num)?.value ?: throw JsonException("$what: expected a number")
        if (n != n.toLong().toDouble()) throw JsonException("$what: expected a whole number, got $n")
        return n.toInt()
    }
    fun asFloat(what: String): Float = (this as? Num)?.value?.toFloat() ?: throw JsonException("$what: expected a number")
}

class JsonException(message: String) : Exception(message)

object JsonParser {
    const val MAX_DEPTH = 64

    fun parse(text: String): Json {
        val p = Cursor(text)
        p.skipWs()
        val value = p.readValue(0)
        p.skipWs()
        if (!p.atEnd()) throw JsonException("trailing content at offset ${p.pos}")
        return value
    }

    private class Cursor(val s: String) {
        var pos = 0
        fun atEnd() = pos >= s.length
        fun skipWs() {
            while (pos < s.length) {
                val c = s[pos]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') pos++ else return
            }
        }
        fun expect(c: Char) {
            if (atEnd() || s[pos] != c) throw JsonException("expected '$c' at offset $pos")
            pos++
        }
        fun literal(word: String) {
            if (!s.startsWith(word, pos)) throw JsonException("expected '$word' at offset $pos")
            pos += word.length
        }
        fun readValue(depth: Int): Json {
            if (depth > MAX_DEPTH) throw JsonException("nesting deeper than $MAX_DEPTH at offset $pos")
            skipWs()
            if (atEnd()) throw JsonException("unexpected end of input")
            val c = s[pos]
            return when {
                c == '{' -> readObject(depth)
                c == '[' -> readArray(depth)
                c == '"' -> Json.Str(readString())
                c == 't' -> { literal("true"); Json.Bool(true) }
                c == 'f' -> { literal("false"); Json.Bool(false) }
                c == 'n' -> { literal("null"); Json.Null }
                c == '-' || c in '0'..'9' -> readNumber()
                else -> throw JsonException("unexpected '$c' at offset $pos")
            }
        }
        fun readObject(depth: Int): Json {
            expect('{')
            val fields = LinkedHashMap<String, Json>()
            skipWs()
            if (!atEnd() && s[pos] == '}') { pos++; return Json.Obj(fields) }
            while (true) {
                skipWs()
                val key = readString()
                skipWs()
                expect(':')
                val v = readValue(depth + 1)
                if (fields.put(key, v) != null) throw JsonException("duplicate key \"$key\" at offset $pos")
                skipWs()
                if (atEnd()) throw JsonException("unexpected end inside an object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return Json.Obj(fields) }
                    else -> throw JsonException("expected ',' or '}' at offset $pos")
                }
            }
        }
        fun readArray(depth: Int): Json {
            expect('[')
            val items = ArrayList<Json>()
            skipWs()
            if (!atEnd() && s[pos] == ']') { pos++; return Json.Arr(items) }
            while (true) {
                items.add(readValue(depth + 1))
                skipWs()
                if (atEnd()) throw JsonException("unexpected end inside an array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return Json.Arr(items) }
                    else -> throw JsonException("expected ',' or ']' at offset $pos")
                }
            }
        }
        fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) throw JsonException("unterminated string")
                val c = s[pos++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        if (atEnd()) throw JsonException("unterminated escape")
                        when (val e = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) throw JsonException("short \\u escape at offset $pos")
                                val hex = s.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: throw JsonException("bad \\u escape \"$hex\"")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw JsonException("unknown escape '\\$e' at offset $pos")
                        }
                    }
                    c < ' ' -> throw JsonException("raw control character in a string at offset ${pos - 1}")
                    else -> sb.append(c)
                }
            }
        }
        fun readNumber(): Json {
            val start = pos
            if (!atEnd() && s[pos] == '-') pos++
            while (!atEnd() && s[pos] in '0'..'9') pos++
            if (!atEnd() && s[pos] == '.') { pos++; while (!atEnd() && s[pos] in '0'..'9') pos++ }
            if (!atEnd() && (s[pos] == 'e' || s[pos] == 'E')) {
                pos++
                if (!atEnd() && (s[pos] == '+' || s[pos] == '-')) pos++
                while (!atEnd() && s[pos] in '0'..'9') pos++
            }
            val raw = s.substring(start, pos)
            val d = raw.toDoubleOrNull() ?: throw JsonException("bad number \"$raw\" at offset $start")
            if (d.isNaN() || d.isInfinite()) throw JsonException("bad number \"$raw\" at offset $start")
            return Json.Num(d)
        }
    }
}
