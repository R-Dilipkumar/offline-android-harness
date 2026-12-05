#!/usr/bin/env bash
# Phase 0: text-to-speech speed and sound on the phone (sherpa-onnx 2.0.1 CLI).
# Renders the same lines with each engine, prints speed, and pulls the wavs back
# to bench/results/tts/ so you can listen and pick.
# Usage: [THREADS=4] bash bench/run_tts_bench.sh [engine names...]
set -euo pipefail
export MSYS_NO_PATHCONV=1  # stop Git Bash rewriting /data/... into Windows paths

root="$(cd "$(dirname "$0")/.." && pwd -W)"  # Windows-style path: adb.exe cannot read /c/... paths
speech="$root/models/speech"
remote=/data/local/tmp/companion-bench
sherpa="cd $remote/sherpa && LD_LIBRARY_PATH=. "
wav_dir="$root/bench/results/tts"
out="$root/bench/results/tts-$(date +%Y-%m-%d-%H%M).md"
mkdir -p "$wav_dir"

# Short spoken lines with different moods and Indian words, like real replies.
lines=(
  "Done! I've added green chillies and capsicum to your grocery list."
  "Oh no, that sounds like a rough day. Do you want to talk about it?"
  "Ha! A cat running a tea shop in Chennai? Okay, here's how it starts."
)

k=$remote/models/kokoro-int8-multi-lang-v1_0
kf=$remote/models/kokoro-multi-lang-v1_0
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
s=$remote/models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11
declare -A engines=(
  [kokoro-heart]="--kokoro-model=$k/model.int8.onnx --kokoro-voices=$k/voices.bin --kokoro-tokens=$k/tokens.txt --kokoro-lexicon=$k/lexicon-us-en.txt --kokoro-lang=en-us --sid=3"
  [kokoro-bella]="--kokoro-model=$k/model.int8.onnx --kokoro-voices=$k/voices.bin --kokoro-tokens=$k/tokens.txt --kokoro-lexicon=$k/lexicon-us-en.txt --kokoro-lang=en-us --sid=2"
  [kokoro-heart-fp32]="--kokoro-model=$kf/model.onnx --kokoro-voices=$kf/voices.bin --kokoro-tokens=$kf/tokens.txt --kokoro-lexicon=$kf/lexicon-us-en.txt --kokoro-lang=en-us --sid=3"
  [pocket-bria]="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --reference-audio=$p/test_wavs/bria.wav --num-steps=2"
  [supertonic-0]="--supertonic-duration-predictor=$s/duration_predictor.int8.onnx --supertonic-text-encoder=$s/text_encoder.int8.onnx --supertonic-vector-estimator=$s/vector_estimator.int8.onnx --supertonic-vocoder=$s/vocoder.int8.onnx --supertonic-tts-json=$s/tts.json --supertonic-unicode-indexer=$s/unicode_indexer.bin --supertonic-voice-style=$s/voice.bin --sid=0"
)
declare -A dirs=([kokoro]=kokoro-int8-multi-lang-v1_0 [kokoro-fp32]=kokoro-multi-lang-v1_0 [pocket]=sherpa-onnx-pocket-tts-int8-2026-01-26 [supertonic]=sherpa-onnx-supertonic-3-tts-int8-2026-05-11)

adb get-state >/dev/null
adb shell mkdir -p "$remote/models" "$remote/tts"
for d in "${dirs[@]}"; do
  adb shell "test -d $remote/models/$d" || { echo "pushing $d"; adb push -q "$speech/$d" "$remote/models/"; }
done

threads="${THREADS:-4}"
names=("$@")
[ ${#names[@]} -gt 0 ] || names=(kokoro-heart kokoro-bella kokoro-heart-fp32 pocket-bria supertonic-0)
echo "# TTS bench $(date '+%Y-%m-%d %H:%M') (sherpa-onnx 2.0.1, $threads threads)" > "$out"
for name in "${names[@]}"; do
  echo "running $name"
  echo; echo "## $name" >> "$out"
  for i in "${!lines[@]}"; do
    file="$name-t$threads-$i.wav"
    adb shell "$sherpa ./sherpa-onnx-offline-tts --num-threads=$threads ${engines[$name]} --output-filename=$remote/tts/$file \"${lines[$i]}\" 2>&1" \
      | tr -d '\r' | grep -E "Elapsed|Real-time|RTF|Audio duration|rror" | sed "s/^/line $i: /" >> "$out" || echo "line $i: FAILED" >> "$out"
    adb pull -q "$remote/tts/$file" "$wav_dir/$file" 2>/dev/null || true
  done
done
echo "report: $out  wavs: $wav_dir"
