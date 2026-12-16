package com.gamedistrict.promo.data

/** Small JSON writer for request and event bodies. Escapes per RFC 8259; non-ASCII is written as-is (UTF-8). */
internal class JsonWriter {
    private val sb = StringBuilder()
    /** One entry per open object/array: true once it holds a value, so the next one needs a comma. */
    private val hasValue = ArrayList<Boolean>()

    fun beginObject() = apply { separate(); sb.append('{'); hasValue += false }
    fun beginObject(name: String) = apply { key(name); sb.append('{'); hasValue += false }
    fun endObject() = apply { sb.append('}'); hasValue.removeAt(hasValue.lastIndex) }
    fun beginArray(name: String) = apply { key(name); sb.append('['); hasValue += false }
    fun beginArray() = apply { separate(); sb.append('['); hasValue += false }
    fun endArray() = apply { sb.append(']'); hasValue.removeAt(hasValue.lastIndex) }
    fun field(name: String, value: String?) = apply { key(name); if (value == null) sb.append("null") else string(value) }
    fun field(name: String, value: Long) = apply { key(name); sb.append(value) }
    fun field(name: String, value: Boolean) = apply { key(name); sb.append(value) }
    fun element(value: String) = apply { separate(); string(value) }
    override fun toString() = sb.toString()

    private fun key(name: String) { separate(); string(name); sb.append(':') }

    private fun separate() {
        if (hasValue.isEmpty()) return
        if (hasValue.last()) sb.append(',') else hasValue[hasValue.lastIndex] = true
    }

    private fun string(s: String) {
        sb.append('"')
        for (c in s) when {
            c == '"' -> sb.append("\\\"")
            c == '\\' -> sb.append("\\\\")
            c == '\n' -> sb.append("\\n")
            c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t")
            c.code < 0x20 -> { sb.append("\\u"); sb.append(c.code.toString(16).padStart(4, '0')) }
            else -> sb.append(c)
        }
        sb.append('"')
    }
}

/** Body of POST /v1/promo (same keys as PromoRequestDto.cs, plus the SRS FR-80 additions). */
object PromoRequestBody {
    fun build(appKey: String, player: String, installed: List<String>, level: Int, sdkVersion: String, platform: String, host: String): String =
        JsonWriter().beginObject()
            .field("app_key", appKey).field("player", player)
            .beginArray("installed").also { w -> installed.forEach { w.element(it) } }.endArray()
            .field("level", level.toLong())
            .field("sdk_version", sdkVersion).field("platform", platform).field("host", host)
            // SRS FR-80: what this client can render; one format and one creative type today.
            .beginObject("capabilities")
            .beginArray("formats").element("icon_fullscreen").endArray()
            .beginArray("creatives").element("still").endArray()
            .endObject()
            .endObject().toString()
}
