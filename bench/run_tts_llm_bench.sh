#!/usr/bin/env bash
# Phase 0: can Pocket TTS keep up while E4B is still writing? That's the real voice loop: the model
# writes the next sentence while the voice speaks the last one. Measures each alone and both together.
# TTS RTF must stay under 1 (faster than it speaks), or the voice stutters.
# Usage: [LLM_PIN=f0] [TTS_PIN=0f] [POLL=0] bash bench/run_tts_llm_bench.sh [model.gguf] [llm_threads] [tts_threads...]
# LLM_PIN/TTS_PIN are CPU masks for taskset: on the Dimensity 8400, f0 = the 4 fast cores, 0f = the 4 slow ones.
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
model=${1:-gemma-4-E4B-abliterated-qat-Q4_0.gguf}
llm_threads=${2:-4}
shift $(( $# < 2 ? $# : 2 ))
tts_threads=("$@")
[ ${#tts_threads[@]} -eq 0 ] && tts_threads=(2 3)
port=8089
py="$root/.venv/Scripts/python.exe"
out="$root/bench/results/tts-llm-$(date +%Y%m%d-%H%M).md"
tmp="$root/bench/build/tts-llm"
mkdir -p "$root/bench/results" "$tmp"

p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --reference-audio=$p/test_wavs/bria.wav --num-steps=2"
lines=(
  "Done! I've added green chillies and capsicum to your grocery list."
  "Oh no, that sounds like a rough day. Do you want to talk about it?"
  "Ha! A cat running a tea shop in Chennai? Okay, here's how it starts."
)

llm_request() {  # $1 max tokens: prints writing and prompt speed
  local body
  body=$(printf '{"messages":[{"role":"user","content":"Tell me a long story about a cat who runs a tea shop in Chennai."}],"max_tokens":%s,"temperature":0.7,"seed":7,"cache_prompt":false}' "$1")
  curl -s -m 200 "http://127.0.0.1:$port/v1/chat/completions" -H 'Content-Type: application/json' -d "$body" \
    | "$py" -I -c "import json,sys; t=json.load(sys.stdin)['timings']; print(f\"{t['predicted_per_second']:.1f}\")"
}

tts_run() {  # $1 threads: speaks each line, prints the RTF of each
  local i
  for i in "${!lines[@]}"; do
    timeout 120 adb shell "cd $remote/sherpa; LD_LIBRARY_PATH=. ${TTS_PIN:+taskset $TTS_PIN }./sherpa-onnx-offline-tts --num-threads=$1 $pocket \
      --output-filename=$remote/tts/both-$i.wav \"${lines[$i]}\" 2>&1" \
      | tr -d '\r' | grep -oE "[0-9.]+/[0-9.]+ *= *[0-9.]+" | sed -E 's/.*= *//' | tr '\n' ' '  # "made/spoken = RTF"
  done
  echo
}

stop_server() { adb shell "pkill -x llama-server" >/dev/null 2>&1 || true; sleep 2; }

adb forward tcp:$port tcp:$port >/dev/null
stop_server
timeout 30 adb shell "cd $remote/llama; LD_LIBRARY_PATH=. ${LLM_PIN:+taskset $LLM_PIN }nohup ./llama-server -m ../models/$model \
  -t $llm_threads -fa on -ub 32 -c 4096 --host 127.0.0.1 --port $port --reasoning off -np 1 ${POLL:+--poll $POLL} \
  > $remote/server.log 2>&1 < /dev/null &"
for _ in $(seq 1 60); do
  curl -s -m 5 "http://127.0.0.1:$port/health" | grep -q '"ok"' && break
  sleep 2
done

{
  echo "# Pocket TTS while E4B writes $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "Model \`$model\`, $llm_threads LLM threads. RTF under 1 means the voice keeps up."
  echo "LLM_PIN=${LLM_PIN:-none} TTS_PIN=${TTS_PIN:-none} POLL=${POLL:-default}"
  echo "Battery at start: $(adb shell dumpsys battery | grep temperature | tr -d ' \r')"
  echo
  echo "| case | LLM writing tok/s | TTS RTF (3 lines) |"
  echo "|---|---|---|"
} > "$out"

echo "| LLM alone | $(llm_request 120) | - |" | tee -a "$out"
for th in "${tts_threads[@]}"; do
  echo "| TTS alone, $th threads | - | $(tts_run "$th") |" | tee -a "$out"
  llm_request 300 > "$tmp/llm.txt" &
  llm_pid=$!
  sleep 4  # let the model get past reading the prompt and start writing
  rtf=$(tts_run "$th")
  wait $llm_pid
  echo "| both, TTS $th threads | $(cat "$tmp/llm.txt") | $rtf |" | tee -a "$out"
  sleep 20
done
echo "| LLM alone again | $(llm_request 120) | - |" | tee -a "$out"
echo >> "$out"
echo "Battery at end: $(adb shell dumpsys battery | grep temperature | tr -d ' \r')" >> "$out"

stop_server
adb forward --remove tcp:$port || true
echo "report: $out"
