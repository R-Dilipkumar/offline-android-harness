#!/usr/bin/env bash
# Phase 2: tests the whole voice loop on the phone with no one talking and no sound out. Pocket TTS
# makes spoken test clips, and the debug app hears them in place of the mic.
# Needs: debug build installed, a model chosen, mic permission already allowed.
# Usage: bash bench/run_voice_test.sh [voice clip name in test_wavs, default bria] [scenario letters, default ABCDE]
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
pkg=io.github.rdilipkumar.companion
remote=/data/local/tmp/companion-bench
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
voice=${1:-bria}
only=${2:-ABCDE}
app_dir=/storage/emulated/0/Android/data/$pkg/files/speech/test
local_dir="$root/bench/build/voice-test/$voice"
mkdir -p "$local_dir" "$root/bench/results"
out="$root/bench/results/voice-$(date +%Y%m%d-%H%M).md"

pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --reference-audio=$p/test_wavs/$voice.wav --num-steps=2"

make_clip() {  # $1 name, $2 text: a 16 kHz mono wav with 2 s of silence after it, so the VAD sees the end
  [ -f "$local_dir/$1.wav" ] && return 0
  timeout 60 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ./sherpa-onnx-offline-tts --num-threads=4 $pocket --output-filename=$remote/tts/$1.wav \"$2\" >/dev/null 2>&1"
  adb pull -q "$remote/tts/$1.wav" "$local_dir/raw-$1.wav"
  ffmpeg -nostdin -loglevel error -y -i "$local_dir/raw-$1.wav" -af "apad=pad_dur=2" -ar 16000 -ac 1 -sample_fmt s16 "$local_dir/$1.wav"
  rm -f "$local_dir/raw-$1.wav"
}

make_clip one_breath "Hey Companion, add green chillies and capsicum to my grocery list."
make_clip wake_only "Hey Companion."
make_clip request "What is the capital of Japan?"
make_clip follow_up "And what about France?"
make_clip long_ask "Tell me a long story about a cat who runs a tea shop in Chennai."
make_clip talk_over "Stop, tell me a joke instead."
make_clip not_for_you "I think we should have dinner at eight tonight."

adb shell "mkdir -p $app_dir"
for f in "$local_dir"/*.wav; do adb push -q "$f" "$app_dir/"; done
adb shell "chmod -R a+rX $app_dir"

feed() { adb shell "am start -n $pkg/.MainActivity --es debug_wav $app_dir/$1.wav" >/dev/null 2>&1; }
mark() { adb logcat -c; }
wait_for() {  # $1 pattern, $2 seconds: true if it shows up in the app's log
  local i
  for i in $(seq 1 "$2"); do
    adb logcat -d -s Companion:I | grep -qE "$1" && return 0
    sleep 1
  done
  return 1
}
report() {
  adb logcat -d -s Companion:I AndroidRuntime:E | sed 's/^.* Companion: //' \
    | grep -E "Wake word|Heard|Latency|ready after|Voice: finished|Turn:|Interrupted|FATAL" | cut -c1-170 | sed 's/^/    /' | tee -a "$out" || true  # no lines can be the right answer
}
scenario() { echo; echo "## $1" | tee -a "$out"; }
wanted() { [[ "$only" == *"$1"* ]]; }

echo "# Voice loop test $(date '+%Y-%m-%d %H:%M'), voice $voice, $(adb shell dumpsys battery | grep temperature | tr -d ' \r')" > "$out"

adb shell "am start -n $pkg/.MainActivity --ez debug_voice_stop true" >/dev/null 2>&1
sleep 3
adb logcat -c
adb shell "am start -n $pkg/.MainActivity --ez debug_mute true --ez debug_silence_mic true --ez debug_voice_start true" >/dev/null 2>&1
wait_for "Mic: " 60 || { echo "voice did not start"; adb logcat -d -s Companion:* | tail -10; exit 1; }

if wanted A; then
scenario "A. Wake word and request in one breath"
mark; feed one_breath
wait_for "Voice: finished" 90 || echo "    TIMED OUT" | tee -a "$out"
report
fi

if wanted B; then
scenario "B. Follow-up with no wake word, right after the reply"
mark; feed follow_up
wait_for "Voice: finished" 60 || echo "    TIMED OUT" | tee -a "$out"
report
fi

if wanted C; then
scenario "C. After the follow-up window ends, talk that isn't for it must be ignored"
sleep 10
mark; feed not_for_you
sleep 8
report
adb logcat -d -s Companion:I | grep -q "Heard" && echo "    FAILED: it listened without the wake word" | tee -a "$out" || echo "    ok: ignored" | tee -a "$out"
fi

if wanted D; then
scenario "D. Wake word alone, a pause, then the request"
sleep 10
mark; feed wake_only
wait_for "Wake word" 15 || echo "    wake word missed" | tee -a "$out"
sleep 3
feed request
wait_for "Voice: finished" 60 || echo "    TIMED OUT" | tee -a "$out"
report
fi

if wanted E; then
scenario "E. Talking over a long reply stops it"
sleep 10
mark; feed one_breath
if ! wait_for "Voice: finished" 60; then
  report
  echo "    FAILED: no reply to the wake word and request, so the rest can't run" | tee -a "$out"
else
mark; feed long_ask
wait_for "Latency: first" 60 || echo "    TIMED OUT waiting for the reply" | tee -a "$out"
sleep 3
feed talk_over
wait_for "Interrupted" 15 || echo "    FAILED: not interrupted" | tee -a "$out"
wait_for "Heard.*(joke|Stop)" 15 || echo "    FAILED: did not hear the new request" | tee -a "$out"
wait_for "Voice: finished" 90 || echo "    TIMED OUT" | tee -a "$out"
report
fi
fi

echo >> "$out"
echo "Memory: $(adb shell dumpsys meminfo $pkg | grep 'TOTAL PSS' | tr -s ' ' | cut -c1-40). $(adb shell dumpsys battery | grep temperature | tr -d ' \r')" | tee -a "$out"
adb shell "am start -n $pkg/.MainActivity --ez debug_voice_stop true --ez debug_mute false --ez debug_silence_mic false" >/dev/null 2>&1
echo "report: $out"
