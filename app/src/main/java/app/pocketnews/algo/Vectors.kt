package app.pocketnews.algo

import kotlin.math.ln
import kotlin.math.sqrt

/** Sparse TF-IDF vector (term -> weight), L2-normalised. */
class Vec(val w: Map<String, Double>) {
    fun dot(o: Vec): Double {
        val (a, b) = if (w.size <= o.w.size) this to o else o to this
        var s = 0.0
        for ((k, v) in a.w) { val x = b.w[k]; if (x != null) s += v * x }
        return s
    }

    companion object {
        val EMPTY = Vec(emptyMap())

        fun normalised(raw: Map<String, Double>): Vec {
            val n = sqrt(raw.values.sumOf { it * it })
            return if (n == 0.0) EMPTY else Vec(raw.mapValues { it.value / n })
        }

        /** Sum of vectors, normalised (centroid direction). */
        fun centroid(vs: Collection<Vec>): Vec {
            val acc = HashMap<String, Double>()
            for (v in vs) for ((k, x) in v.w) acc[k] = (acc[k] ?: 0.0) + x
            return normalised(acc)
        }
    }
}

/** Document frequencies of a corpus, for IDF weights. */
class Idf(docs: List<Collection<String>>) {
    private val n = docs.size.coerceAtLeast(1)
    private val df = HashMap<String, Int>().apply { for (d in docs) for (t in d.toSet()) merge(t, 1, Int::plus) }
    fun of(t: String): Double = ln((n + 1.0) / ((df[t] ?: 0) + 1.0)) + 1.0
    fun df(t: String) = df[t] ?: 0

    /** TF-IDF vector; [weighted] = term list where a term may appear several times (title terms twice). */
    fun vec(weighted: List<String>): Vec {
        val tf = HashMap<String, Double>()
        for (t in weighted) tf[t] = (tf[t] ?: 0.0) + 1.0
        // sub-linear tf; terms that occur in only one document carry no clustering signal but help summaries
        return Vec.normalised(tf.mapValues { (t, c) -> (1 + ln(c)) * of(t) })
    }
}
