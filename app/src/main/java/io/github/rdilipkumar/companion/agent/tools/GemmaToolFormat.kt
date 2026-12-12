package io.github.rdilipkumar.companion.agent.tools

import io.github.rdilipkumar.companion.agent.GemmaPrompt

object GemmaToolFormat {
  const val QUOTE = "<|\"|>"
  const val CALL_START = "<|tool_call>"
  const val CALL_END = "<tool_call|>"
  const val RESPONSE_START = "<|tool_response>"
  const val RESPONSE_END = "<tool_response|>"

  fun declaration(spec: ToolSpec): String = buildString {
    append("<|tool>declaration:").append(spec.name)
    append("{description:").append(quoted(spec.description))
    append(",parameters:{")
    if (spec.params.isNotEmpty()) {
      append("properties:{")
      append(spec.params.sortedBy { it.name.lowercase() }.joinToString(",") { property(it) })
      append("},")
    }
    val required = spec.params.filter { it.required }
    if (required.isNotEmpty()) {
      append("required:[").append(required.joinToString(",") { quoted(it.name) }).append("],")
    }
    append("type:").append(quoted("OBJECT")).append("}}<tool|>")
  }

  fun call(call: ToolCall): String =
    CALL_START + "call:" + call.name + "{" +
      call.arguments.entries.sortedBy { it.key.lowercase() }.joinToString(",") { "${it.key}:${value(it.value)}" } +
      "}" + CALL_END

  fun response(toolName: String, result: String): String =
    RESPONSE_START + "response:" + toolName + "{value:" + quoted(result) + "}" + RESPONSE_END

  fun parseCall(text: String): ToolCall = CallParser(text).parse()

  private fun property(param: ToolParam): String = buildString {
    append(param.name).append(":{description:").append(quoted(param.description))
    if (param.type == ParamType.TEXT && param.choices.isNotEmpty()) {
      append(",enum:[").append(param.choices.joinToString(",") { quoted(it) }).append("]")
    }
    if (param.type == ParamType.TEXT_LIST) {
      append(",items:{type:").append(quoted(ParamType.TEXT.gemmaName)).append("}")
    }
    append(",type:").append(quoted(param.type.gemmaName)).append("}")
  }

  private fun value(item: Any?): String = when (item) {
    is String -> quoted(item)
    is Boolean -> if (item) "true" else "false"
    is Map<*, *> -> item.entries.sortedBy { it.key.toString().lowercase() }.joinToString(",", "{", "}") { "${it.key}:${value(it.value)}" }
    is List<*> -> item.joinToString(",", "[", "]") { value(it) }
    null -> "null"
    else -> item.toString()
  }

  private fun quoted(text: String): String = QUOTE + GemmaPrompt.asText(text.replace(QUOTE, "")) + QUOTE
}

class ToolCallFormatException(message: String) : IllegalArgumentException(message)

private class CallParser(private val text: String) {
  private var position = 0

  fun parse(): ToolCall {
    skipSpaces()
    expect("call:")
    val name = readName()
    if (name.isEmpty()) fail("the tool name is missing")
    // Gemma sometimes writes call:screen:tap{number:3} for a tool that takes an action.
    val action = if (peek() == ':') {
      position++
      readName().ifEmpty { fail("the action after ${name}: is missing") }
    } else {
      null
    }
    val arguments = readObject()
    skipSpaces()
    if (position != text.length) fail("unexpected text after the arguments")
    return ToolCall(name, if (action == null || "action" in arguments) arguments else mapOf("action" to action) + arguments)
  }

  private fun readValue(): Any? {
    skipSpaces()
    return when {
      text.startsWith(GemmaToolFormat.QUOTE, position) -> readQuoted()
      peek() == '{' -> readObject()
      peek() == '[' -> readList()
      text.startsWith("true", position) -> { position += 4; true }
      text.startsWith("false", position) -> { position += 5; false }
      text.startsWith("null", position) -> { position += 4; null }
      else -> readNumber()
    }
  }

  private fun readObject(): Map<String, Any?> {
    skipSpaces()
    expect("{")
    val values = linkedMapOf<String, Any?>()
    skipSpaces()
    if (peek() == '}') { position++; return values }
    while (true) {
      skipSpaces()
      val key = if (text.startsWith(GemmaToolFormat.QUOTE, position)) readQuoted() else readName()
      if (key.isEmpty()) fail("an argument name is missing")
      skipSpaces()
      expect(":")
      values[key] = readValue()
      skipSpaces()
      when (peek()) {
        ',' -> position++
        '}' -> { position++; return values }
        else -> fail("expected , or }")
      }
    }
  }

  private fun readList(): List<Any?> {
    expect("[")
    val items = mutableListOf<Any?>()
    skipSpaces()
    if (peek() == ']') { position++; return items }
    while (true) {
      items += readValue()
      skipSpaces()
      when (peek()) {
        ',' -> position++
        ']' -> { position++; return items }
        else -> fail("expected , or ]")
      }
    }
  }

  private fun readQuoted(): String {
    expect(GemmaToolFormat.QUOTE)
    val end = text.indexOf(GemmaToolFormat.QUOTE, position)
    if (end < 0) fail("a text value is not closed")
    val value = text.substring(position, end)
    position = end + GemmaToolFormat.QUOTE.length
    return value
  }

  private fun readNumber(): Any {
    val start = position
    while (position < text.length && (text[position].isDigit() || text[position] in "-+.eE")) position++
    val raw = text.substring(start, position)
    return raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: fail("unreadable value at \"${text.substring(start).take(20)}\"")
  }

  private fun readName(): String {
    val start = position
    while (position < text.length && (text[position].isLetterOrDigit() || text[position] == '_')) position++
    return text.substring(start, position)
  }

  private fun expect(token: String) {
    if (!text.startsWith(token, position)) fail("expected \"$token\"")
    position += token.length
  }

  private fun peek(): Char? = text.getOrNull(position)

  private fun skipSpaces() {
    while (position < text.length && text[position].isWhitespace()) position++
  }

  private fun fail(reason: String): Nothing =
    throw ToolCallFormatException("Could not read the tool call ($reason at character $position): ${text.take(200)}")
}
