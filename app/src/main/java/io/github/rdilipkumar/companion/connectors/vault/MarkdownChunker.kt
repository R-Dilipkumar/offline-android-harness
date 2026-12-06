package io.github.rdilipkumar.companion.connectors.vault

data class Chunk(val heading: String, val text: String)

object MarkdownChunker {
  const val MAX_CHUNK_CHARS = 600

  fun chunks(markdown: String): List<Chunk> {
    val chunks = mutableListOf<Chunk>()
    var heading = ""
    val current = StringBuilder()

    fun flush() {
      val text = current.toString().trim()
      if (text.isNotEmpty()) chunks += Chunk(heading, text)
      current.clear()
    }

    for (block in blocks(markdown)) {
      if (block.startsWith("#")) {
        flush()
        heading = block.lineSequence().first().trimStart('#').trim()
        val rest = block.lineSequence().drop(1).joinToString("\n").trim()
        if (rest.isNotEmpty()) current.append(rest)
        continue
      }
      for (piece in split(block)) {
        if (current.isNotEmpty() && current.length + piece.length + 2 > MAX_CHUNK_CHARS) flush()
        if (current.isNotEmpty()) current.append("\n\n")
        current.append(piece)
      }
    }
    flush()
    return chunks
  }

  private fun blocks(markdown: String): List<String> =
    markdown.replace("\r\n", "\n").split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }

  private fun split(block: String): List<String> {
    if (block.length <= MAX_CHUNK_CHARS) return listOf(block)
    val pieces = mutableListOf<String>()
    val current = StringBuilder()
    for (line in block.lines()) {
      var rest = line
      while (rest.length > MAX_CHUNK_CHARS) {
        if (current.isNotEmpty()) { pieces += current.toString(); current.clear() }
        pieces += rest.take(MAX_CHUNK_CHARS)
        rest = rest.drop(MAX_CHUNK_CHARS)
      }
      if (current.isNotEmpty() && current.length + rest.length + 1 > MAX_CHUNK_CHARS) {
        pieces += current.toString()
        current.clear()
      }
      if (current.isNotEmpty()) current.append('\n')
      current.append(rest)
    }
    if (current.isNotEmpty()) pieces += current.toString()
    return pieces
  }
}
