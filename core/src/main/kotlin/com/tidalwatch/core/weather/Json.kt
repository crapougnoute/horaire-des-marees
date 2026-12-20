package com.tidalwatch.core.weather

/**
 * Lecteur JSON minimal (objets, tableaux, nombres, chaînes, booléens, null) : le module :core reste sans dépendance.
 * Renvoie Map<String, Any?>, List<Any?>, Double, String, Boolean ou null. Lève IllegalArgumentException si invalide.
 */
internal class Json private constructor(private val s: String) {
    private var i = 0

    companion object {
        fun parse(text: String): Any? = Json(text).run { val v = value(); ws(); require(i == s.length) { "JSON : fin inattendue" }; v }
    }

    private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }

    private fun value(): Any? {
        ws()
        require(i < s.length) { "JSON tronqué" }
        return when (val ch = s[i]) {
            '{' -> obj()
            '[' -> arr()
            '"' -> str()
            't' -> lit("true", true)
            'f' -> lit("false", false)
            'n' -> lit("null", null)
            else -> if (ch == '-' || ch.isDigit()) num() else throw IllegalArgumentException("JSON : caractère « $ch »")
        }
    }

    private fun lit(word: String, v: Any?): Any? {
        require(s.startsWith(word, i)) { "JSON : $word attendu" }
        i += word.length
        return v
    }

    private fun num(): Double {
        val start = i
        while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
        return s.substring(start, i).toDouble()
    }

    private fun str(): String {
        val sb = StringBuilder()
        i++
        while (true) {
            require(i < s.length) { "JSON : chaîne non fermée" }
            val ch = s[i++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    val e = s[i++]
                    when (e) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                        'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                        'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> sb.append(e)
                    }
                }
                else -> sb.append(ch)
            }
        }
    }

    private fun arr(): List<Any?> {
        val out = ArrayList<Any?>()
        i++
        ws()
        if (s[i] == ']') { i++; return out }
        while (true) {
            out += value()
            ws()
            when (s[i++]) { ',' -> continue; ']' -> return out; else -> throw IllegalArgumentException("JSON : , ou ] attendu") }
        }
    }

    private fun obj(): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        i++
        ws()
        if (s[i] == '}') { i++; return out }
        while (true) {
            ws()
            val k = str()
            ws()
            require(s[i++] == ':') { "JSON : « : » attendu" }
            out[k] = value()
            ws()
            when (s[i++]) { ',' -> continue; '}' -> return out; else -> throw IllegalArgumentException("JSON : , ou } attendu") }
        }
    }
}
