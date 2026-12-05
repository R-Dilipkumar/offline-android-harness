#!/usr/bin/env bash
# Phase 2: why does the model write slower in real use than in muted tests? Asks for the same long
# story under different conditions and reads the writing speed. THE PHONE TALKS OUT LOUD during this.
# Runs the first condition again at the end, to show if the phone slowed down from heat instead.
# Needs: debug build installed, a model chosen, mic permission allowed.
# Usage: bash bench/run_realsound_test.sh
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
pkg=io.github.rdilipkumar.companion
remote=/data/local/tmp/companion-bench
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
app_dir=/storage/emulated/0/Android/data/$pkg/files/speech/test
local_dir="$root/bench/build/voice-test/bria"
out="$root/bench/results/realsound-$(date +%Y%m%d-%H%M).md"
mkdir -p "$local_dir" "$root/bench/results"

pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --reference-audio=$p/test_wavs/bria.wav --num-steps=2"
clip="$local_dir/long_wake.wav"
if [ ! -f "$clip" ]; then
  timeout 60 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ./sherpa-onnx-offline-tts --num-threads=4 $pocket --output-filename=$remote/tts/long_wake.wav \"Hey Companion, tell me a long story about a cat who runs a tea shop in Chennai.\" >/dev/null 2>&1"
  adb pull -q "$remote/tts/long_wake.wav" "$local_dir/raw-long_wake.wav"
  ffmpeg -nostdin -loglevel error -y -i "$local_dir/raw-long_wake.wav" -af "apad=pad_dur=2" -ar 16000 -ac 1 -sample_fmt s16 "$clip"
  rm -f "$local_dir/raw-long_wake.wav"
fi
adb push -q "$clip" "$app_dir/long_wake.wav"
adb shell "chmod a+r $app_dir/long_wake.wav"

{
  echo "# Real sound test $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "| condition | writing tok/s | reply tokens | first audio ms | underruns so far | battery |"
  echo "|---|---|---|---|---|---|"
} > "$out"

start_app() { adb shell "am start -n $pkg/.MainActivity $1" >/dev/null 2>&1; }

run_case() {  # $1 label, $2 mute, $3 silence mic, $4 pacing, $5 voice
  start_app "--ez debug_voice_stop true"
  sleep 4
  start_app "--ez debug_mute $2 --ez debug_silence_mic $3 --ez debug_pacing $4 --es debug_voice_option $5"
  sleep 2
  adb logcat -c
  start_app "--ez debug_voice_start true"
  local i
  for i in $(seq 1 60); do adb logcat -d -s Companion:I | grep -q "Mic: " && break; sleep 1; done
  sleep 2
  # The wake word misses about 1 in 9 computer voices, so say it again if needed.
  local try heard=no
  for try in 1 2 3 4; do
    start_app "--es debug_wav $app_dir/long_wake.wav"
    for i in $(seq 1 9); do
      if adb logcat -d -s Companion:I | grep -q "Wake word"; then heard=yes; break; fi
      sleep 1
    done
    [ "$heard" = yes ] && break
  done
  if [ "$heard" = no ]; then
    echo "| $1 | wake word missed 4 times | | | | |" | tee -a "$out"
    start_app "--ez debug_voice_stop true"
    sleep 10
    return 0
  fi
  for i in $(seq 1 150); do adb logcat -d -s Companion:I | grep -q "Turn:" && break; sleep 1; done
  sleep 1
  local log
  log=$(adb logcat -d -s Companion:I)
  local speed tokens latency underruns battery
  speed=$(echo "$log" | grep -oE "writingTokensPerSec=[0-9.]+" | tail -1 | cut -d= -f2 | cut -c1-4 || true)
  tokens=$(echo "$log" | grep -oE "replyTokens=[0-9]+" | tail -1 | cut -d= -f2 || true)
  latency=$(echo "$log" | grep -oE "first audio [0-9]+" | tail -1 | cut -d' ' -f3 || true)
  underruns=$(echo "$log" | grep -oE "[0-9]+ underruns" | tail -1 | cut -d' ' -f1 || true)
  battery=$(adb shell dumpsys battery | grep temperature | tr -dc '0-9')
  echo "| $1 | ${speed:-none} | ${tokens:-none} | ${latency:-none} | ${underruns:-none} | $battery |" | tee -a "$out"
  start_app "--ez debug_voice_stop true"
  sleep 15
}

run_case "muted, mic silent, pacing on" true true true supertonic-0
run_case "sound on, mic silent, pacing on" false true true supertonic-0
run_case "sound on, mic silent, pacing off" false true false supertonic-0
run_case "muted, real mic, pacing on" true false true supertonic-0
run_case "sound on, real mic, pacing on" false false true supertonic-0
run_case "sound on, real mic, Bria voice" false false true pocket-bria
run_case "muted, mic silent, pacing on (again)" true true true supertonic-0

start_app "--ez debug_mute false --ez debug_silence_mic false --ez debug_pacing true --es debug_voice_option supertonic-0"
echo "report: $out"
