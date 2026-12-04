package app.pocketnews

/** java.util.Map helpers that are not in Kotlin's common library (on Android the JDK member is used). */
fun <K, V : Any> MutableMap<K, V>.merge(key: K, value: V, f: (V, V) -> V): V {
    val old = this[key]
    val n = if (old == null) value else f(old, value)
    this[key] = n
    return n
}

fun <K, V : Any> MutableMap<K, V>.putIfAbsent(key: K, value: V): V? = this[key] ?: run { this[key] = value; null }
