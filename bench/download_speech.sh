#!/usr/bin/env bash
# Download Phase 0 speech models from sherpa-onnx GitHub releases.
# Each file is checked against the SHA-256 GitHub lists for it, then unpacked.
# Usage: bash bench/download_speech.sh <models_dir> [later]
#   "later" fetches the spare models (accent fallback STT, noise removal) instead.
set -euo pipefail

dest="$1"
set_name="${2:-now}"
mkdir -p "$dest"
cd "$dest"

fetch() {
  local tag="$1" name="$2"
  if [ -e "$name.ok" ]; then echo "skip $name: already verified"; return; fi
  echo "downloading $name"
  # The mobile connection drops now and then: retry a few times before failing.
  local try
  for try in 1 2 3 4 5; do
    rm -f "$name"
    gh release download "$tag" -R k2-fsa/sherpa-onnx -p "$name" && break
    [ "$try" = 5 ] && { echo "FAIL $name: download failed 5 times"; exit 1; }
    echo "retry $try for $name"; sleep $((try * 5))
  done
  local meta expected expected_size actual
  meta=$(gh api "repos/k2-fsa/sherpa-onnx/releases/tags/$tag" --jq ".assets[] | select(.name==\"$name\") | (.digest // \"\") + \" \" + (.size|tostring)")
  expected=$(echo "$meta" | cut -d' ' -f1 | sed 's/^sha256://')
  expected_size=$(echo "$meta" | cut -d' ' -f2)
  if [ -n "$expected" ]; then
    actual=$(sha256sum "$name" | cut -d' ' -f1)
    if [ "$expected" != "$actual" ]; then echo "FAIL $name: sha256 $actual != $expected"; exit 1; fi
  else
    # Files uploaded before GitHub added digests (2025) have none: check the size instead.
    actual=$(stat -c %s "$name")
    if [ "$expected_size" != "$actual" ]; then echo "FAIL $name: size $actual != $expected_size"; exit 1; fi
    echo "note $name: no hash listed on GitHub, size checked only"
  fi
  case "$name" in *.tar.bz2) tar -xjf "$name" && rm "$name" ;; esac
  touch "$name.ok"
  echo "ok $name"
}

if [ "$set_name" = "later" ]; then
  fetch asr-models sherpa-onnx-whisper-base.en.tar.bz2
  fetch asr-models sherpa-onnx-whisper-distil-small.en.tar.bz2
  fetch speech-enhancement-models gtcrn_simple.onnx
  echo "all later speech models verified"
  exit 0
fi

fetch asr-models sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8.tar.bz2
fetch asr-models sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2
fetch asr-models sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2
fetch asr-models silero_vad.onnx
fetch tts-models kokoro-int8-multi-lang-v1_0.tar.bz2
fetch tts-models kokoro-multi-lang-v1_0.tar.bz2
fetch tts-models sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2
fetch tts-models sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2
# Not the -mobile build: on sherpa-onnx 2.0.1 it crashes on its own test clips (Reshape error, 17 vs 16 frames).
fetch kws-models sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2
echo "all speech models verified"
