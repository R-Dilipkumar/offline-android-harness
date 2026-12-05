#!/usr/bin/env bash
# Phase 0: speech-to-text speed and accuracy on the phone (sherpa-onnx 2.0.1 CLI).
# Speed: each model's own test wav. Accuracy: bench/recordings/sentences.wav if present
# (read bench/stt_sentences.txt with pauses), split by Silero VAD.
# Usage: bash bench/run_stt_bench.sh
set -euo pipefail
export MSYS_NO_PATHCONV=1  # stop Git Bash rewriting /data/... into Windows paths

root="$(cd "$(dirname "$0")/.." && pwd -W)"  # Windows-style path: adb.exe cannot read /c/... paths
speech="$root/models/speech"
remote=/data/local/tmp/companion-bench
sherpa="cd $remote/sherpa && LD_LIBRARY_PATH=. "
out_dir="$root/bench/results"
out="$out_dir/stt-$(date +%Y-%m-%d-%H%M).md"
recording="$root/bench/recordings/sentences.wav"
mkdir -p "$out_dir/raw"

push_dir() {
  local name="$1"
  if ! adb shell "test -d $remote/models/$name" ; then
    echo "pushing $name"
    adb push -q "$speech/$name" "$remote/models/"
  fi
}

declare -A args
p=$remote/models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8
args[parakeet-v2]="--encoder=$p/encoder.int8.onnx --decoder=$p/decoder.int8.onnx --joiner=$p/joiner.int8.onnx --tokens=$p/tokens.txt --model-type=nemo_transducer"
m=$remote/models/sherpa-onnx-moonshine-base-en-quantized-2026-02-27
args[moonshine-v2-base]="--moonshine-encoder=$m/encoder_model.ort --moonshine-merged-decoder=$m/decoder_model_merged.ort --tokens=$m/tokens.txt"
s=$remote/models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17
args[sensevoice]="--sense-voice-model=$s/model.int8.onnx --tokens=$s/tokens.txt --sense-voice-use-itn=1 --sense-voice-language=en"
declare -A dirs=([parakeet-v2]=sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8 [moonshine-v2-base]=sherpa-onnx-moonshine-base-en-quantized-2026-02-27 [sensevoice]=sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17)

adb get-state >/dev/null
adb shell mkdir -p "$remote/models" "$remote/rec"
adb push -q "$speech/silero_vad.onnx" "$remote/models/"
if [ -f "$recording" ]; then adb push -q "$recording" "$remote/rec/sentences.wav"; fi

echo "# STT bench $(date '+%Y-%m-%d %H:%M') (sherpa-onnx 2.0.1, 4 threads)" > "$out"
for name in parakeet-v2 moonshine-v2-base sensevoice; do
  push_dir "${dirs[$name]}"
  test_wav=$(adb shell "ls $remote/models/${dirs[$name]}/test_wavs/*.wav | head -1" | tr -d '\r')
  echo "running $name"
  {
    echo; echo "## $name"
    echo "speed on $(basename "$test_wav"):"
    adb shell "$sherpa ./sherpa-onnx-offline --num-threads=4 ${args[$name]} $test_wav 2>&1" | tr -d '\r' | grep -E "Elapsed|Real time|^\{|text" | head -5
  } >> "$out"
  if [ -f "$recording" ]; then
    adb shell "$sherpa ./sherpa-onnx-vad-with-offline-asr --num-threads=4 --silero-vad-model=$remote/models/silero_vad.onnx ${args[$name]} $remote/rec/sentences.wav 2>&1" \
      | tr -d '\r' > "$out_dir/raw/stt-$name.txt"
    python "$root/bench/wer.py" "$root/bench/stt_sentences.txt" "$out_dir/raw/stt-$name.txt" >> "$out"
  fi
done
echo "report: $out"
