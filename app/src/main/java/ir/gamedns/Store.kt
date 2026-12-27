package ir.gamedns

import android.content.Context

/** User-added DNS servers, one per line: name|ip|ip2 */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("dns", Context.MODE_PRIVATE)

    fun load(c: Context): List<Server> =
        (prefs(c).getString("list", "") ?: "").lines().mapNotNull {
            val p = it.split("|")
            if (p.size == 3) Server(p[0], p[1], p[2], true) else null
        }

    fun save(c: Context, list: List<Server>) =
        prefs(c).edit().putString("list", list.joinToString("\n") { "${it.name}|${it.ip}|${it.ip2}" }).apply()

    fun isIPv4(s: String): Boolean {
        val p = s.split(".")
        return p.size == 4 && p.all { it.length in 1..3 && it.all(Char::isDigit) && it.toInt() <= 255 }
    }
}
