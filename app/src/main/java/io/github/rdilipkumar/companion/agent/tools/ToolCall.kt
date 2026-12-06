package io.github.rdilipkumar.companion.agent.tools

data class ToolCall(val name: String, val arguments: Map<String, Any?>)

class ToolInputException(message: String) : IllegalArgumentException(message)

class ToolFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

class ToolArguments(private val values: Map<String, Any?>) {
  fun text(name: String): String = textOrNull(name) ?: throw ToolInputException("$name is missing")

  fun textOrNull(name: String): String? = when (val value = values[name]) {
    null -> null
    is String -> value.trim().ifEmpty { null }
    is List<*>, is Map<*, *> -> throw ToolInputException("$name must be plain text")
    else -> value.toString()
  }

  fun textList(name: String): List<String> {
    val items = when (val value = values[name]) {
      null -> emptyList()
      is List<*> -> value.map { it?.toString()?.trim().orEmpty() }
      is String -> value.split(',', '\n').map { it.trim() }
      else -> throw ToolInputException("$name must be a list of text")
    }.filter { it.isNotEmpty() }
    if (items.isEmpty()) throw ToolInputException("$name is missing")
    return items
  }

  fun yesNoOrNull(name: String): Boolean? = when (val value = values[name]) {
    null -> null
    is Boolean -> value
    is String -> when (value.trim().lowercase()) {
      "true", "yes" -> true
      "false", "no" -> false
      else -> throw ToolInputException("$name must be true or false, got \"$value\"")
    }
    else -> throw ToolInputException("$name must be true or false")
  }

  fun wholeNumber(name: String): Long = wholeNumberOrNull(name) ?: throw ToolInputException("$name is missing")

  fun wholeNumberOrNull(name: String): Long? = when (val value = values[name]) {
    null -> null
    is Long -> value
    is Int -> value.toLong()
    is Double -> if (value % 1.0 == 0.0) value.toLong() else throw ToolInputException("$name must be a whole number, got $value")
    is String -> value.trim().toLongOrNull() ?: throw ToolInputException("$name must be a whole number, got \"$value\"")
    else -> throw ToolInputException("$name must be a whole number")
  }
}
