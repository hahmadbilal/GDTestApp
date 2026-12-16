package com.gamedistrict.promo.data

/** Minimal JSON tree. Numbers keep their source text so integers are read exactly. */
internal sealed class JsonValue {
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue()
    data class Arr(val items: List<JsonValue>) : JsonValue()
    data class Str(val value: String) : JsonValue()
    data class Num(val text: String) : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    data object Null : JsonValue()
}

internal class JsonException(message: String) : Exception(message)

/**
 * Strict RFC 8259 reader with no dependencies, so every platform parses the same way
 * (edge case X-6). Rejects trailing content and nesting deeper than [maxDepth].
 */
internal class JsonReader private constructor(private val s: String, private val maxDepth: Int) {
    private var i = 0

    companion object {
        fun parse(text: String, maxDepth: Int = 64): JsonValue {
            val r = JsonReader(text, maxDepth)
            r.skipWs()
            val v = r.value(0)
            r.skipWs()
            if (r.i != text.length) r.fail("unexpected content after the JSON value")
            return v
        }
    }

    private fun fail(msg: String): Nothing = throw JsonException("$msg at offset $i")

    private fun skipWs() {
        while (i < s.length && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) i++
    }

    private fun value(depth: Int): JsonValue {
        if (depth > maxDepth) fail("nesting too deep")
        if (i >= s.length) fail("unexpected end")
        return when (val c = s[i]) {
            '{' -> obj(depth)
            '[' -> arr(depth)
            '"' -> JsonValue.Str(str())
            't' -> literal("true", JsonValue.Bool(true))
            'f' -> literal("false", JsonValue.Bool(false))
            'n' -> literal("null", JsonValue.Null)
            else -> if (c == '-' || c in '0'..'9') num() else fail("unexpected character '$c'")
        }
    }

    private fun literal(word: String, v: JsonValue): JsonValue {
        if (!s.startsWith(word, i)) fail("invalid literal")
        i += word.length
        return v
    }

    private fun obj(depth: Int): JsonValue {
        i++ // {
        val fields = LinkedHashMap<String, JsonValue>()
        skipWs()
        if (i < s.length && s[i] == '}') { i++; return JsonValue.Obj(fields) }
        while (true) {
            skipWs()
            if (i >= s.length || s[i] != '"') fail("expected a key")
            val key = str()
            skipWs()
            if (i >= s.length || s[i] != ':') fail("expected ':'")
            i++
            skipWs()
            fields[key] = value(depth + 1)
            skipWs()
            if (i >= s.length) fail("unexpected end in object")
            when (s[i]) {
                ',' -> i++
                '}' -> { i++; return JsonValue.Obj(fields) }
                else -> fail("expected ',' or '}'")
            }
        }
    }

    private fun arr(depth: Int): JsonValue {
        i++ // [
        val items = ArrayList<JsonValue>()
        skipWs()
        if (i < s.length && s[i] == ']') { i++; return JsonValue.Arr(items) }
        while (true) {
            skipWs()
            items += value(depth + 1)
            skipWs()
            if (i >= s.length) fail("unexpected end in array")
            when (s[i]) {
                ',' -> i++
                ']' -> { i++; return JsonValue.Arr(items) }
                else -> fail("expected ',' or ']'")
            }
        }
    }

    private fun str(): String {
        i++ // opening quote
        val sb = StringBuilder()
        while (true) {
            if (i >= s.length) fail("unterminated string")
            val c = s[i++]
            when {
                c == '"' -> return sb.toString()
                c == '\\' -> {
                    if (i >= s.length) fail("unterminated escape")
                    when (val e = s[i++]) {
                        '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                        'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                        'r' -> sb.append('\r'); 't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 > s.length) fail("short unicode escape")
                            val code = s.substring(i, i + 4).toIntOrNull(16) ?: fail("bad unicode escape")
                            sb.append(code.toChar()); i += 4
                        }
                        else -> fail("bad escape '\\$e'")
                    }
                }
                c.code < 0x20 -> fail("control character in string")
                else -> sb.append(c)
            }
        }
    }

    private fun num(): JsonValue {
        val start = i
        if (s[i] == '-') i++
        if (i >= s.length) fail("bad number")
        if (s[i] == '0') i++ else if (s[i] in '1'..'9') { while (i < s.length && s[i] in '0'..'9') i++ } else fail("bad number")
        if (i < s.length && s[i] == '.') {
            i++
            if (i >= s.length || s[i] !in '0'..'9') fail("bad fraction")
            while (i < s.length && s[i] in '0'..'9') i++
        }
        if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
            i++
            if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
            if (i >= s.length || s[i] !in '0'..'9') fail("bad exponent")
            while (i < s.length && s[i] in '0'..'9') i++
        }
        return JsonValue.Num(s.substring(start, i))
    }
}

// Typed reads. A key with the wrong JSON type is treated as missing, so the DTO default applies.
internal fun JsonValue.Obj.obj(key: String) = fields[key] as? JsonValue.Obj
internal fun JsonValue.Obj.arr(key: String) = (fields[key] as? JsonValue.Arr)?.items
internal fun JsonValue.Obj.str(key: String) = (fields[key] as? JsonValue.Str)?.value
internal fun JsonValue.Obj.bool(key: String, default: Boolean) = (fields[key] as? JsonValue.Bool)?.value ?: default
internal fun JsonValue.Obj.double(key: String, default: Double) = (fields[key] as? JsonValue.Num)?.text?.toDoubleOrNull() ?: default

/** Integers read exactly; fractions truncate toward zero; out-of-range values saturate. */
internal fun JsonValue.Obj.long(key: String, default: Long): Long {
    val text = (fields[key] as? JsonValue.Num)?.text ?: return default
    text.toLongOrNull()?.let { return it }
    val d = text.toDoubleOrNull() ?: return default
    return when {
        d >= Long.MAX_VALUE.toDouble() -> Long.MAX_VALUE
        d <= Long.MIN_VALUE.toDouble() -> Long.MIN_VALUE
        else -> d.toLong()
    }
}
