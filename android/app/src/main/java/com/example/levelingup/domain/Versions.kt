// App versions ("x.y.z"): compare them, and decide if an update is offered or required.
// Same rules as the server and the PC; shared/test-vectors/versions.json keeps them equal.
package com.example.levelingup.domain

object Versions {
    data class UpdateState(val available: Boolean, val required: Boolean)

    /** Leading digits of each part; a missing or empty part counts as 0 ("1.2" = "1.2.0"). */
    private fun parts(v: String) = v.split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    /** -1 when a is older, 0 when equal, 1 when a is newer. */
    fun compare(a: String, b: String): Int {
        val x = parts(a)
        val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return if (d > 0) 1 else -1
        }
        return 0
    }

    /** Offered when the server has a newer version. Required when this app is older than min_version. */
    fun updateState(current: String, latest: String, min: String) = UpdateState(compare(latest, current) > 0, compare(current, min) < 0)
}
