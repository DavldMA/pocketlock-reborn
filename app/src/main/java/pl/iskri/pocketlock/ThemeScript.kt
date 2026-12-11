package pl.iskri.pocketlock

object ThemeScript {

    const val HIDE = "hide"

    fun evaluate(script: String, variables: Map<String, Any>): String? {
        for (raw in script.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val colon = line.indexOf(':')
            if (colon < 0) return line
            val condition = line.substring(0, colon).trim()
            if (matches(condition, variables)) return line.substring(colon + 1).trim()
        }
        return null
    }

    private fun matches(condition: String, variables: Map<String, Any>): Boolean {
        val lower = condition.lowercase()
        if (lower == "else" || lower == "default" || lower == "*") return true
        return condition.split(OR).any { part -> part.split(AND).all { atom(it.trim(), variables) } }
    }

    private fun atom(text: String, variables: Map<String, Any>): Boolean {
        if (text.startsWith("not ", ignoreCase = true)) return !atom(text.substring(4).trim(), variables)
        val match = COMPARISON.matchEntire(text) ?: return truthy(variables[text.lowercase()])
        val left = variables[match.groupValues[1].lowercase()] ?: return false
        val right = match.groupValues[3].trim().removeSurrounding("\"").removeSurrounding("'")
        val leftNumber = number(left)
        val rightNumber = right.toDoubleOrNull()
        val compared = if (leftNumber != null && rightNumber != null) leftNumber.compareTo(rightNumber)
        else text(left).compareTo(right, ignoreCase = true)
        return when (match.groupValues[2].trim().lowercase()) {
            ">" -> compared > 0
            ">=" -> compared >= 0
            "<" -> compared < 0
            "<=" -> compared <= 0
            "!=" -> compared != 0
            "has" -> text(left).contains(right, ignoreCase = true)
            else -> compared == 0
        }
    }

    private fun number(value: Any): Double? = when (value) {
        is Number -> value.toDouble()
        is Boolean -> if (value) 1.0 else 0.0
        else -> value.toString().toDoubleOrNull()
    }

    private fun text(value: Any): String = when (value) {
        is Boolean -> if (value) "1" else "0"
        else -> value.toString()
    }

    private fun truthy(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        else -> value.toString().isNotEmpty()
    }

    private val OR = Regex("\\s+or\\s+|\\s*\\|\\|\\s*", RegexOption.IGNORE_CASE)
    private val AND = Regex("\\s+and\\s+|\\s*&&\\s*", RegexOption.IGNORE_CASE)
    private val COMPARISON = Regex("([a-zA-Z_]+)\\s*(>=|<=|!=|==|=|>|<|\\s[hH][aA][sS]\\s)\\s*(.+)")
}
