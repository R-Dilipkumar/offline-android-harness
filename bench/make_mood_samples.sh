#!/usr/bin/env bash
# Phase 2: can Pocket TTS sound different by mood? Its only control is the voice clip it copies, so
# this says one line using clips of one speaker in different emotions (EARS dataset: non-commercial).
# Writes one wav per speaker with the moods in a fixed order, to judge by ear.
# Usage: bash bench/make_mood_samples.sh [speaker...]
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
voices="$root/downloads/later/voices/tts-voices/ears"
out_dir="$root/bench/results/listen"
work="$root/bench/build/mood"
mkdir -p "$out_dir" "$work"
speakers=("$@")
[ ${#speakers[@]} -eq 0 ] && speakers=(p031 p003)

line="Oh wow, I really did not expect that. Tell me what happened next."
pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --num-steps=2"

# Our mood, then the EARS emotion standing in for it.
moods=("neutral:neutral" "happy:amusement" "sad:sadness" "excited:amazement" "calm:serenity" "serious:pride")

adb shell "mkdir -p $remote/mood"
ffmpeg -nostdin -loglevel error -y -f lavfi -i anullsrc=r=24000:cl=mono -t 0.8 -sample_fmt s16 "$work/gap.wav"

for speaker in "${speakers[@]}"; do
  list="$work/$speaker.txt"
  : > "$list"
  for m in "${moods[@]}"; do
    mood=${m%%:*}
    emotion=${m##*:}
    clip="$work/$speaker-$mood-ref.wav"
    ffmpeg -nostdin -loglevel error -y -ss 0.5 -t 8 -i "$voices/$speaker/emo_${emotion}_freeform_enhanced.wav" -ar 24000 -ac 1 -sample_fmt s16 "$clip"
    adb push -q "$clip" "$remote/mood/ref.wav"
    timeout 60 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ./sherpa-onnx-offline-tts --num-threads=4 $pocket --reference-audio=$remote/mood/ref.wav --output-filename=$remote/mood/out.wav \"$line\" >/dev/null 2>&1"
    adb pull -q "$remote/mood/out.wav" "$work/$speaker-$mood.wav"
    ffmpeg -nostdin -loglevel error -y -i "$work/$speaker-$mood.wav" -ar 24000 -ac 1 -sample_fmt s16 "$work/$speaker-$mood-s16.wav"
    echo "file '$speaker-$mood-s16.wav'" >> "$list"
    echo "file 'gap.wav'" >> "$list"
  done
  (cd "$work" && ffmpeg -nostdin -loglevel error -y -f concat -safe 0 -i "$speaker.txt" -c copy "$out_dir/moods-$speaker.wav")
  echo "wrote $out_dir/moods-$speaker.wav (neutral, happy, sad, excited, calm, serious)"
done
