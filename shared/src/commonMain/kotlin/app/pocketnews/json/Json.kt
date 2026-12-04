package app.pocketnews.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray as KArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject as KObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * The small part of the org.json API the app uses, on top of kotlinx.serialization (works on Android and iOS).
 * Values: String, Boolean, Int/Long/Double, JSONObject, JSONArray.
 */
class JSONObject private constructor(private val m: LinkedHashMap<String, Any>) {
    constructor() : this(LinkedHashMap())
    constructor(text: String) : this(
        (Json.parseToJsonElement(text) as? KObject ?: throw JSONException("not an object")).let { fromObject(it) }
    )

    fun put(key: String, value: Any?): JSONObject { if (value == null) m.remove(key) else m[key] = wrap(value); return this }
    fun has(key: String) = key in m
    fun remove(key: String): Any? = m.remove(key)
    fun keys(): Iterator<String> = m.keys.toList().iterator()
    fun length() = m.size
    fun opt(key: String): Any? = m[key]

    fun getJSONObject(key: String) = m[key] as? JSONObject ?: throw JSONException("no object $key")
    fun getJSONArray(key: String) = m[key] as? JSONArray ?: throw JSONException("no array $key")
    fun optJSONObject(key: String) = m[key] as? JSONObject
    fun optJSONArray(key: String) = m[key] as? JSONArray
    fun getString(key: String): String = m[key]?.let { str(it) } ?: throw JSONException("no string $key")
    fun optString(key: String, def: String = ""): String = m[key]?.let { str(it) } ?: def
    fun getBoolean(key: String): Boolean = bool(m[key]) ?: throw JSONException("no boolean $key")
    fun optBoolean(key: String, def: Boolean = false): Boolean = bool(m[key]) ?: def
    fun getLong(key: String): Long = num(m[key])?.toLong() ?: throw JSONException("no number $key")
    fun optLong(key: String, def: Long = 0L): Long = num(m[key])?.toLong() ?: def
    fun getInt(key: String): Int = num(m[key])?.toInt() ?: throw JSONException("no number $key")
    fun optInt(key: String, def: Int = 0): Int = num(m[key])?.toInt() ?: def
    fun getDouble(key: String): Double = num(m[key])?.toDouble() ?: throw JSONException("no number $key")
    fun optDouble(key: String, def: Double = Double.NaN): Double = num(m[key])?.toDouble() ?: def

    internal fun toElement(): JsonElement = KObject(m.mapValues { toElement(it.value) })
    override fun toString(): String = toElement().toString()

    companion object {
        internal fun fromObject(o: KObject): LinkedHashMap<String, Any> =
            LinkedHashMap<String, Any>().apply { for ((k, v) in o) fromElement(v)?.let { put(k, it) } }
    }
}

class JSONArray private constructor(private val l: ArrayList<Any>) {
    constructor() : this(ArrayList())
    constructor(c: Collection<*>) : this(ArrayList<Any>().apply { c.forEach { if (it != null) add(wrap(it)) } })
    constructor(text: String) : this(
        (Json.parseToJsonElement(text) as? KArray ?: throw JSONException("not an array")).let { a -> ArrayList(a.mapNotNull { fromElement(it) }) }
    )

    fun put(value: Any?): JSONArray { if (value != null) l += wrap(value); return this }
    fun length() = l.size
    fun opt(i: Int): Any? = l.getOrNull(i)
    fun getJSONObject(i: Int) = l.getOrNull(i) as? JSONObject ?: throw JSONException("no object at $i")
    fun getJSONArray(i: Int) = l.getOrNull(i) as? JSONArray ?: throw JSONException("no array at $i")
    fun getString(i: Int): String = l.getOrNull(i)?.let { str(it) } ?: throw JSONException("no string at $i")
    fun getDouble(i: Int): Double = num(l.getOrNull(i))?.toDouble() ?: throw JSONException("no number at $i")
    fun getLong(i: Int): Long = num(l.getOrNull(i))?.toLong() ?: throw JSONException("no number at $i")

    internal fun toElement(): JsonElement = KArray(l.map { toElement(it) })
    override fun toString(): String = toElement().toString()

    internal companion object {
        fun of(list: List<Any>) = JSONArray(ArrayList(list))
    }
}

class JSONException(msg: String) : RuntimeException(msg)

private fun wrap(v: Any): Any = when (v) {
    is JSONObject, is JSONArray, is String, is Boolean, is Double, is Long -> v
    is Int -> v.toLong()
    is Float -> v.toDouble()
    is Number -> v.toDouble()
    is Collection<*> -> JSONArray(v)
    else -> v.toString()
}

private fun str(v: Any): String = when (v) {
    is Double -> if (v == kotlin.math.floor(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString() else v.toString()
    else -> v.toString()
}

private fun bool(v: Any?): Boolean? = when (v) {
    is Boolean -> v
    is String -> v.lowercase().toBooleanStrictOrNull()
    else -> null
}

private fun num(v: Any?): Number? = when (v) {
    is Long -> v
    is Double -> v
    is String -> v.toLongOrNull() ?: v.toDoubleOrNull()
    else -> null
}

private fun toElement(v: Any): JsonElement = when (v) {
    is JSONObject -> v.toElement()
    is JSONArray -> v.toElement()
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Long -> JsonPrimitive(v)
    is Double -> if (v.isNaN() || v.isInfinite()) JsonNull else JsonPrimitive(v)
    else -> JsonPrimitive(v.toString())
}

private fun fromElement(e: JsonElement): Any? = when (e) {
    is JsonNull -> null
    is KObject -> JSONObject().also { o -> for ((k, v) in e) fromElement(v)?.let { o.put(k, it) } }
    is KArray -> JSONArray(e.mapNotNull { fromElement(it) })
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.booleanOrNull != null -> e.booleanOrNull
        e.longOrNull != null -> e.longOrNull
        else -> e.doubleOrNull ?: e.content
    }
}
