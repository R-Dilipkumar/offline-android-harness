#!/usr/bin/env bash
# Phase 2: do Supertonic 3's expression tags (<sigh>, <laugh>, <breath>...) work through sherpa-onnx on
# the phone, and how fast is it? Says each line plain and then with tags, and prints the speed.
# Usage: [THREADS=2] [SID=2] bash bench/make_supertonic_demo.sh
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
s=$remote/models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11
threads=${THREADS:-2}
sid=${SID:-0}
work="$root/bench/build/supertonic"
out="$root/bench/results/listen/supertonic-tags-sid$sid.wav"
mkdir -p "$work" "$root/bench/results/listen"
rm -f "$work"/*.wav "$work"/list.txt

args="--supertonic-duration-predictor=$s/duration_predictor.int8.onnx --supertonic-text-encoder=$s/text_encoder.int8.onnx --supertonic-vector-estimator=$s/vector_estimator.int8.onnx --supertonic-vocoder=$s/vocoder.int8.onnx --supertonic-tts-json=$s/tts.json --supertonic-unicode-indexer=$s/unicode_indexer.bin --supertonic-voice-style=$s/voice.bin --sid=$sid --num-threads=$threads"

ffmpeg -nostdin -loglevel error -y -f lavfi -i anullsrc=r=44100:cl=mono -t 1.0 -sample_fmt s16 "$work/gap.wav"
echo "file 'gap.wav'" > "$work/list.txt"

n=0
say() {  # $1 text
  n=$((n + 1))
  local line
  line=$(timeout 60 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ./sherpa-onnx-offline-tts $args --output-filename=$remote/tts/st.wav \"$1\" 2>&1" | tr -d '\r' | grep -E "RTF|rror" | sed -E 's/.*RTF\): *//')
  echo "  $line  :: $1"
  adb pull -q "$remote/tts/st.wav" "$work/raw$n.wav"
  ffmpeg -nostdin -loglevel error -y -i "$work/raw$n.wav" -ar 44100 -ac 1 -sample_fmt s16 "$work/c$n.wav"
  echo "file 'c$n.wav'" >> "$work/list.txt"
  echo "file 'gap.wav'" >> "$work/list.txt"
}

say "Oh no. I'm so sorry. That sounds really hard."
say "<sigh> Oh no. I'm so sorry. <breath> That sounds really hard."
say "Oh wow! That's amazing! Tell me everything!"
say "<laugh> Oh wow! That's amazing! Tell me everything!"
say "Hey, it's okay. Take your time. I'm right here."
say "<breath> Hey, it's okay. <breath> Take your time. I'm right here."

(cd "$work" && ffmpeg -nostdin -loglevel error -y -f concat -safe 0 -i list.txt -c copy "$out")
echo "wrote $out"
