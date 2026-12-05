#!/usr/bin/env bash
# Phase 2: before/after check of making the voice feel human. Same voice (Bria) says each line twice:
# first flat, then with the mood's speed, pitch, loudness and pauses, like the app will play it.
# Usage: bash bench/make_expressive_demo.sh
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
work="$root/bench/build/expressive"
out="$root/bench/results/listen/before-after.wav"
mkdir -p "$work" "$root/bench/results/listen"
rm -f "$work"/*.wav "$work"/list.txt
pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --reference-audio=$p/test_wavs/bria.wav --num-steps=2"

silence() { ffmpeg -nostdin -loglevel error -y -f lavfi -i anullsrc=r=24000:cl=mono -t "$2" -sample_fmt s16 "$work/$1"; }

say() {  # $1 output name, $2 text
  timeout 60 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ./sherpa-onnx-offline-tts --num-threads=4 $pocket --output-filename=$remote/tts/demo.wav \"$2\" >/dev/null 2>&1"
  adb pull -q "$remote/tts/demo.wav" "$work/raw.wav"
  ffmpeg -nostdin -loglevel error -y -i "$work/raw.wav" -ar 24000 -ac 1 -sample_fmt s16 "$work/$1"
}

n=0
add() { echo "file '$1'" >> "$work/list.txt"; }

# One pair: $1 mood speed, $2 pitch, $3 volume, $4 pause seconds, rest = the sentences.
pair() {
  local speed=$1 pitch=$2 volume=$3 pause=$4
  shift 4
  n=$((n + 1))
  local i=0 flat_text="$*"
  say "p$n-flat.wav" "$flat_text"
  add "p$n-flat.wav"
  add "gap-short.wav"
  silence "p$n-pause.wav" "$pause"
  for sentence in "$@"; do
    i=$((i + 1))
    say "p$n-$i-raw.wav" "$sentence"
    ffmpeg -nostdin -loglevel error -y -i "$work/p$n-$i-raw.wav" -af "rubberband=tempo=$speed:pitch=$pitch,volume=$volume" -ar 24000 -ac 1 -sample_fmt s16 "$work/p$n-$i.wav"
    add "p$n-$i.wav"
    add "p$n-pause.wav"
  done
  add "gap-long.wav"
}

silence gap-short.wav 1.0
silence gap-long.wav 2.0
pair 0.90 0.95 0.85 0.45 "Oh no..." "I'm so sorry." "That sounds really hard."
pair 1.10 1.07 1.00 0.10 "Oh wow!" "That's amazing!" "Tell me everything!"
pair 0.95 0.98 0.90 0.30 "Hey, it's okay." "Take your time." "I'm right here."

(cd "$work" && ffmpeg -nostdin -loglevel error -y -f concat -safe 0 -i list.txt -c copy "$out")
ffprobe -v error -show_entries format=duration -of csv=p=0 "$out"
echo "wrote $out"
