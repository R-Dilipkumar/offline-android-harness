package io.github.rdilipkumar.companion.models

/** A model the app can download. Pinned to one exact file: the URL names a commit, and the hash is checked. */
data class CatalogModel(
  val id: String,
  val displayName: String,
  val note: String,
  val url: String,
  val fileName: String,
  val sizeBytes: Long,
  val sha256: String,
)

object ModelCatalog {
  /** A plain name for a model file, for the Models tab. */
  fun friendlyName(fileName: String): String {
    val name = fileName.lowercase()
    val size = when {
      "e4b" in name -> "Gemma 4 E4B"
      "e2b" in name -> "Gemma 4 E2B"
      else -> return "Your own model"
    }
    return if ("abliterated" in name) "$size, abliterated" else size
  }

  /** What a model file is good for, in a sentence. */
  fun describe(fileName: String): String {
    val name = fileName.lowercase()
    val kind = when {
      "e4b" in name -> "The bigger brain: smarter, and takes a moment longer to reply."
      "e2b" in name -> "The smaller brain: replies faster, but isn't as smart."
      else -> return "A file you added. It has to be a Gemma 4 model to work properly."
    }
    return if ("abliterated" in name) "$kind It doesn't refuse things." else "$kind It's Google's original, so it can refuse things."
  }

  val models = listOf(
    CatalogModel(
      id = "gemma-4-e2b-stock-q4_0",
      displayName = "Gemma 4 E2B, recommended start",
      note = "Google's original, 2.8 GB. Quick on most phones, and it can refuse things. Your own Gemma 4 file works too.",
      url = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/2a8538c2e2d4687953a86c422c7c623cfd022880/gemma-4-E2B-it-Q4_0.gguf",
      fileName = "gemma-4-E2B-it-Q4_0.gguf",
      sizeBytes = 2_841_481_184L,
      sha256 = "8e30dff3ac4c8434c49a7036fa15564bdbb6044e42bf04550bf1a096ad7e6a52",
    ),
    // The abliterated Q4_0 isn't on Hugging Face (huihui-ai only publishes the 15 GB source file; we
    // make the Q4_0 from it on the PC), so that one is pasted in for now.
    CatalogModel(
      id = "gemma-4-e4b-stock-q4_0",
      displayName = "Gemma 4 E4B, stock",
      note = "Google's original, so it can refuse things. For the abliterated one, paste your own file.",
      url = "https://huggingface.co/ggml-org/gemma-4-E4B-it-GGUF/resolve/a69f018d7678a2b9f5e705f8903d6fb29b9b25dc/gemma-4-E4B-it-Q4_0.gguf",
      fileName = "gemma-4-E4B-it-Q4_0.gguf",
      sizeBytes = 4_590_807_392L,
      sha256 = "a555b900214b477d8880e7832e0b8925e139b0159640036b09fe472b6f2097f2",
    ),
  )
}
