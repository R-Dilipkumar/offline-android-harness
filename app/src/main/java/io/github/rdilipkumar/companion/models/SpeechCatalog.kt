package io.github.rdilipkumar.companion.models

import io.github.rdilipkumar.companion.voice.SpeechSlot
import java.io.File

/** A speech model the app can download, pinned to one exact file by its hash. */
data class SpeechPart(
  val id: String,
  val displayName: String,
  val description: String,
  val url: String,
  val fileName: String,
  val sizeBytes: Long,
  val sha256: String,
  val installedAs: String,
  val requiredFiles: List<String>,
) {
  /** The files this part still needs under [root]. */
  fun missingFiles(root: File): List<String> = requiredFiles.filter { !File(root, "$installedAs/$it").isFile }

  fun isInstalled(root: File): Boolean = if (requiredFiles.isEmpty()) File(root, installedAs).isFile else missingFiles(root).isEmpty()
}

object SpeechCatalog {
  private const val RELEASES = "https://github.com/k2-fsa/sherpa-onnx/releases/download"

  val WAKE_WORD = SpeechPart(
    id = "wake-word",
    displayName = "Wake word",
    description = "Listens for your wake phrase (\"Hey Companion\" unless you change it). English.",
    url = "$RELEASES/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2",
    fileName = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2",
    sizeBytes = 17_626_723L,
    sha256 = "f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a",
    installedAs = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01",
    requiredFiles = listOf(
      "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
      "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
      "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
      "tokens.txt",
    ),
  )

  val VOICE_DETECTOR = SpeechPart(
    id = "voice-detector",
    displayName = "Speech detector",
    description = "Notices when you start and stop talking. Always needed for hands-free.",
    url = "$RELEASES/asr-models/silero_vad.onnx",
    fileName = "silero_vad.onnx",
    sizeBytes = 643_854L,
    sha256 = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6",
    installedAs = "silero_vad.onnx",
    requiredFiles = emptyList(),
  )

  val PARAKEET = SpeechPart(
    id = "parakeet",
    displayName = "Parakeet",
    description = "Turns your speech into text. Choose it under Listening in Settings.",
    url = "$RELEASES/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8.tar.bz2",
    fileName = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8.tar.bz2",
    sizeBytes = 482_468_385L,
    sha256 = "157c157bc51155e03e37d2466522a3a737dd9c72bb25f36eb18912964161e1ad",
    installedAs = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8",
    requiredFiles = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt"),
  )

  val MOONSHINE = SpeechPart(
    id = "moonshine",
    displayName = "Moonshine",
    description = "Turns your speech into text. Choose it under Listening in Settings.",
    url = "$RELEASES/asr-models/sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2",
    fileName = "sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2",
    sizeBytes = 111_266_225L,
    sha256 = "43232c1d13013d37317163baec3135bd771a186a4356f28c889bab453bb0e891",
    installedAs = "sherpa-onnx-moonshine-base-en-quantized-2026-02-27",
    requiredFiles = listOf("encoder_model.ort", "decoder_model_merged.ort", "tokens.txt"),
  )

  val SENSE_VOICE = SpeechPart(
    id = "sensevoice",
    displayName = "SenseVoice",
    description = "Turns your speech into text. Choose it under Listening in Settings.",
    url = "$RELEASES/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2",
    fileName = "sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2",
    sizeBytes = 163_002_883L,
    sha256 = "7d1efa2138a65b0b488df37f8b89e3d91a60676e416f515b952358d83dfd347e",
    installedAs = "sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17",
    requiredFiles = listOf("model.int8.onnx", "tokens.txt"),
  )

  val POCKET = SpeechPart(
    id = "pocket",
    displayName = "Bria voice (Pocket)",
    description = "Speaks the replies. Choose it under Voice in Settings.",
    url = "$RELEASES/tts-models/sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2",
    fileName = "sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2",
    sizeBytes = 98_336_520L,
    sha256 = "2f3b88823cbbb9bf0b2477ec8ae7b3fec417b3a87b6bb5f256dba66f2ad967cb",
    installedAs = "sherpa-onnx-pocket-tts-int8-2026-01-26",
    requiredFiles = listOf(
      "lm_flow.int8.onnx",
      "lm_main.int8.onnx",
      "encoder.onnx",
      "decoder.int8.onnx",
      "text_conditioner.onnx",
      "vocab.json",
      "token_scores.json",
      "test_wavs/bria.wav",
    ),
  )

  val SUPERTONIC = SpeechPart(
    id = "supertonic",
    displayName = "Supertonic voices",
    description = "Speaks the replies, with real sighs and laughs. Choose it under Voice in Settings.",
    url = "$RELEASES/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2",
    fileName = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2",
    sizeBytes = 128_774_318L,
    sha256 = "82fa96f91c4ef8abaae3a14a3f4153facf88bed821d1f7331cec2700f432c427",
    installedAs = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11",
    requiredFiles = listOf(
      "duration_predictor.int8.onnx",
      "text_encoder.int8.onnx",
      "vector_estimator.int8.onnx",
      "vocoder.int8.onnx",
      "tts.json",
      "unicode_indexer.bin",
      "voice.bin",
    ),
  )

  val all = listOf(WAKE_WORD, VOICE_DETECTOR, SUPERTONIC, POCKET, PARAKEET, MOONSHINE, SENSE_VOICE)

  fun slotOf(part: SpeechPart): SpeechSlot = when (part) {
    WAKE_WORD -> SpeechSlot.WAKE_WORD
    VOICE_DETECTOR -> SpeechSlot.DETECTOR
    SUPERTONIC, POCKET -> SpeechSlot.VOICE
    else -> SpeechSlot.LISTEN
  }

  fun byId(id: String): SpeechPart = all.first { it.id == id }

  /** Null for a model the user added themselves, which has no download. */
  fun byIdOrNull(id: String): SpeechPart? = all.firstOrNull { it.id == id }
}
