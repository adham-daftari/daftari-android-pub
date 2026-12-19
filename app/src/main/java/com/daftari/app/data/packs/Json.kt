package com.daftari.app.data.packs

/**
 * Minimal JSON reader/writer.
 *
 * The pack system must not add a dependency to the app's build: manifests, the catalog and the
 * index are all machine-written by our own tooling, so a strict, small parser is enough. It also
 * keeps the whole data layer testable on a plain JVM, which is where the self-test runs.
 *
 * Numbers are held as Double; every byte count in the manifest is read through asLong() which
 * rejects fractional values, so a size of 1234.5 can never become 1234.
 */
sealed class Json {
    object Null : Json()
    data class Bool(val value: Boolean) : Json()
    data class Num(val value: Double) : Json()
    data class Str(val value: String) : Json()
    data class Arr(val items: List<Json>) : Json()
    data class Obj(val fields: Map<String, Json>) : Json()

    operator fun get(key: String): Json? = (this as? Obj)?.fields?.get(key)

    fun asStringOrNull(): String? = (this as? Str)?.value
    fun asBoolOrNull(): Boolean? = (this as? Bool)?.value

    fun asLongOrNull(): Long? {
        val d = (this as? Num)?.value ?: return null
        if (d.isNaN() || d.isInfinite() || d != Math.floor(d)) return null
        if (d > 9.007199254740992E15 || d < -9.007199254740992E15) return null
        return d.toLong()
    }

    fun asIntOrNull(): Int? = asLongOrNull()?.let {
        if (it < Int.MIN_VALUE || it > Int.MAX_VALUE) null else it.toInt()
    }

    fun asArrayOrNull(): List<Json>? = (this as? Arr)?.items
    fun asObjectOrNull(): Map<String, Json>? = (this as? Obj)?.fields

    fun toJsonString(): String = buildString { Json.write(this@Json, this) }

    companion object {
        fun obj(vararg pairs: Pair<String, Json>): Obj = Obj(linkedMapOf(*pairs))
        fun arr(items: List<Json>): Arr = Arr(items)
        fun of(value: String): Str = Str(value)
        fun of(value: Long): Num = Num(value.toDouble())
        fun of(value: Int): Num = Num(value.toDouble())
        fun of(value: Boolean): Bool = Bool(value)

        fun parse(text: String): Json {
            val p = Parser(text)
            val v = p.value()
            p.skipWhitespace()
            if (!p.atEnd()) throw PackFormatException("trailing content at offset ${p.pos}")
            return v
        }

        private fun write(v: Json, sb: StringBuilder) {
            when (v) {
                is Null -> sb.append("null")
                is Bool -> sb.append(if (v.value) "true" else "false")
                is Num -> {
                    val d = v.value
                    sb.append(if (d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 9.0E15) d.toLong().toString() else d.toString())
                }
                is Str -> writeString(v.value, sb)
                is Arr -> {
                    sb.append('[')
                    v.items.forEachIndexed { i, item -> if (i > 0) sb.append(','); write(item, sb) }
                    sb.append(']')
                }
                is Obj -> {
                    sb.append('{')
                    var first = true
                    for ((k, item) in v.fields) {
                        if (!first) sb.append(',')
                        first = false
                        writeString(k, sb)
                        sb.append(':')
                        write(item, sb)
                    }
                    sb.append('}')
                }
            }
        }

        private fun writeString(s: String, sb: StringBuilder) {
            sb.append('"')
            for (c in s) {
                when (c) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
                }
            }
            sb.append('"')
        }
    }

    private class Parser(private val s: String) {
        var pos = 0

        fun atEnd(): Boolean = pos >= s.length

        fun skipWhitespace() {
            while (pos < s.length && s[pos].let { it == ' ' || it == '\t' || it == '\n' || it == '\r' }) pos++
        }

        fun value(): Json {
            skipWhitespace()
            if (atEnd()) throw PackFormatException("unexpected end of input")
            return when (val c = s[pos]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> Str(string())
                't' -> literal("true", Bool(true))
                'f' -> literal("false", Bool(false))
                'n' -> literal("null", Null)
                else -> if (c == '-' || c.isDigit()) number() else throw PackFormatException("unexpected character '$c' at offset $pos")
            }
        }

        private fun literal(word: String, v: Json): Json {
            if (!s.startsWith(word, pos)) throw PackFormatException("bad literal at offset $pos")
            pos += word.length
            return v
        }

        private fun obj(): Json {
            pos++ // {
            val map = LinkedHashMap<String, Json>()
            skipWhitespace()
            if (pos < s.length && s[pos] == '}') { pos++; return Obj(map) }
            while (true) {
                skipWhitespace()
                if (atEnd() || s[pos] != '"') throw PackFormatException("expected key at offset $pos")
                val k = string()
                skipWhitespace()
                if (atEnd() || s[pos] != ':') throw PackFormatException("expected ':' at offset $pos")
                pos++
                map[k] = value()
                skipWhitespace()
                if (atEnd()) throw PackFormatException("unterminated object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return Obj(map) }
                    else -> throw PackFormatException("expected ',' or '}' at offset $pos")
                }
            }
        }

        private fun arr(): Json {
            pos++ // [
            val items = ArrayList<Json>()
            skipWhitespace()
            if (pos < s.length && s[pos] == ']') { pos++; return Arr(items) }
            while (true) {
                items.add(value())
                skipWhitespace()
                if (atEnd()) throw PackFormatException("unterminated array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return Arr(items) }
                    else -> throw PackFormatException("expected ',' or ']' at offset $pos")
                }
            }
        }

        private fun string(): String {
            pos++ // opening quote
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) throw PackFormatException("unterminated string")
                when (val c = s[pos++]) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (atEnd()) throw PackFormatException("unterminated escape")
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
                                if (pos + 4 > s.length) throw PackFormatException("bad unicode escape")
                                val hex = s.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> throw PackFormatException("bad escape '\\$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun number(): Json {
            val start = pos
            if (pos < s.length && s[pos] == '-') pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.' || s[pos] == 'e' || s[pos] == 'E' || s[pos] == '+' || s[pos] == '-')) pos++
            val raw = s.substring(start, pos)
            val d = raw.toDoubleOrNull() ?: throw PackFormatException("bad number '$raw'")
            return Num(d)
        }
    }
}

/** Any malformed pack file, manifest, catalog or index. Never a crash path for the UI. */
class PackFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
