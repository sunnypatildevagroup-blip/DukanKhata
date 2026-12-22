package com.dukaankhata.app.domain

/** One display convention everywhere: Indian digit grouping, no decimals when the paise part is zero. */
object Money {
    fun format(paise: Long): String {
        val neg = paise < 0
        val abs = Math.abs(paise)
        val rupees = (abs / 100).toString()
        val p = (abs % 100).toInt()
        val grouped = if (rupees.length <= 3) rupees else {
            val last3 = rupees.takeLast(3)
            val rest = rupees.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
            "$rest,$last3"
        }
        val body = if (p == 0) grouped else "$grouped.${p.toString().padStart(2, '0')}"
        return (if (neg) "-" else "") + "\u20B9" + body
    }

    /** "1250", "1,250.5", "99.99" -> paise. Returns null when the text is not a valid non-negative amount. */
    fun parse(text: String): Long? {
        val t = text.trim().replace(",", "")
        if (!Regex("^\\d{1,9}(\\.\\d{0,2})?$").matches(t)) return null
        val parts = t.split(".")
        val whole = parts[0].toLong()
        val frac = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLong() else 0L
        return whole * 100 + frac
    }

    /** Plain number for CSV, e.g. 125050 -> "1250.50" */
    fun plain(paise: Long): String {
        val neg = paise < 0
        val abs = Math.abs(paise)
        return (if (neg) "-" else "") + (abs / 100) + "." + (abs % 100).toString().padStart(2, '0')
    }
}
