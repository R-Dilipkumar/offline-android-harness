#!/usr/bin/env bash
# Phase 0: does the MTP helper (multi-token prediction draft) speed up writing on the phone?
# Runs llama-server on the phone without and with the draft, sends the same chat turns from the PC
# through an adb port forward, and reads the server's own timings.
# Usage: bash bench/run_mtp_bench.sh [model.gguf] [draft.gguf] [threads] [draft_max...]
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
model=${1:-gemma-4-E4B-abliterated-qat-Q4_0.gguf}
draft=${2:-mtp-gemma-4-E4B-abliterated-Q4_0.gguf}
threads=${3:-4}
shift $(( $# < 3 ? $# : 3 ))
draft_max=("$@")
[ ${#draft_max[@]} -eq 0 ] && draft_max=(default)
port=8089
out="$root/bench/results/mtp-$(date +%Y%m%d-%H%M).md"
mkdir -p "$root/bench/results"

for f in "$model" "$draft"; do
  if ! adb shell "test -f $remote/models/$f"; then
    local_path=$(find "$root/models/llm" -name "$f" | head -1)
    [ -n "$local_path" ] || { echo "missing $f"; exit 1; }
    adb push "$local_path" "$remote/models/$f"
  fi
done
adb shell "chmod 755 $remote/llama/llama-*"
adb forward tcp:$port tcp:$port >/dev/null

prompts=(
  "Tell me a short story about a cat who learns to cook, in about 120 words."
  "How do I make masala chai at home? Keep it short and simple."
  "Give me three ideas for a relaxed Sunday evening at home."
)

stop_server() { adb shell "pkill -x llama-server" >/dev/null 2>&1 || true; sleep 2; }

run_case() {  # $1 label, rest = extra server args
  local label=$1; shift
  stop_server
  timeout 30 adb shell "cd $remote/llama; LD_LIBRARY_PATH=. nohup ./llama-server -m ../models/$model \
    -t $threads -fa on -ub 32 -c 4096 --host 127.0.0.1 --port $port --reasoning off -np 1 $* \
    > $remote/server.log 2>&1 < /dev/null &"  # "cd x; cmd &", not "cd x && cmd &": that form makes adb wait until cmd exits
  for _ in $(seq 1 90); do
    curl -s -m 5 "http://127.0.0.1:$port/health" | grep -q '"ok"' && break
    sleep 2
  done
  curl -s -m 5 "http://127.0.0.1:$port/health" | grep -q '"ok"' || { adb shell "tail -20 $remote/server.log"; exit 1; }
  for p in "${prompts[@]}"; do
    for temp in 0 0.7; do
      body=$(printf '{"messages":[{"role":"user","content":"%s"}],"max_tokens":160,"temperature":%s,"seed":7,"cache_prompt":false}' "$p" "$temp")
      curl -s -m 300 "http://127.0.0.1:$port/v1/chat/completions" -H 'Content-Type: application/json' -d "$body" \
        | "$root/.venv/Scripts/python.exe" -I -c "
import json,sys
t=json.load(sys.stdin)['timings']
acc=f\"{t['draft_n_accepted']}/{t['draft_n']}\" if t.get('draft_n') else '-'
print(f\"| $label | $temp | {t['predicted_n']} | {t['prompt_per_second']:.1f} | {t['predicted_per_second']:.1f} | {acc} |\")
" | tee -a "$out"
    done
  done
}

{
  echo "# MTP test $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "Model \`$model\`, draft \`$draft\`, $threads threads, \`-fa on -ub 32\`, thinking off."
  echo "Battery: $(adb shell dumpsys battery | grep -E 'temperature' | tr -d ' ')"
  echo
  echo "| case | temp | tokens | prompt tok/s | writing tok/s | draft accepted |"
  echo "|---|---|---|---|---|---|"
} > "$out"

run_case "no draft"
sleep 30
for n in "${draft_max[@]}"; do
  extra="-md ../models/$draft --spec-type draft-mtp"
  [ "$n" != default ] && extra="$extra --spec-draft-n-max $n"
  run_case "mtp n=$n" $extra
  sleep 30
done
run_case "no draft again"  # same case last: shows if the phone got slower as it warmed up
stop_server
adb forward --remove tcp:$port || true
echo "report: $out"
