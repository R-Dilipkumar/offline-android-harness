#!/usr/bin/env bash
# Phase 0: how fast does EmbeddingGemma-300M turn a vault chunk into a vector on the phone?
# Uses llama-bench in embedding mode. The model reads the whole chunk at once (not left-to-right),
# so the batch size must be at least the chunk length.
# Usage: bash bench/run_embed_bench.sh [threads]
set -euo pipefail
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
threads=${1:-4}
out="$root/bench/results/embed-$(date +%Y%m%d-%H%M).md"
mkdir -p "$root/bench/results"

models=(
  "$root/models/embed/embeddinggemma-300M-qat-q4_0-GGUF/embeddinggemma-300M-qat-Q4_0.gguf"
  "$root/models/embed/embeddinggemma-300m-qat-q8_0-GGUF/embeddinggemma-300m-qat-Q8_0.gguf"
)
for m in "${models[@]}"; do
  f=$(basename "$m")
  adb shell "test -f $remote/models/$f" || adb push "$m" "$remote/models/$f"
done
adb shell "chmod 755 $remote/llama/llama-*"

{
  echo "# EmbeddingGemma speed $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "$threads threads. pp = tokens per second while reading a chunk of that many tokens."
  echo "Battery: $(adb shell dumpsys battery | grep -E 'temperature' | tr -d ' ')"
  echo
} > "$out"
for m in "${models[@]}"; do
  f=$(basename "$m")
  adb shell "cd $remote/llama && LD_LIBRARY_PATH=. ./llama-bench -m ../models/$f -embd 1 \
    -p 64,128,256,512 -n 0 -b 512 -ub 512 -fa 1 -t $threads -r 3 -o md 2>/dev/null" | tr -d '\r' | tee -a "$out"
  echo >> "$out"
  sleep 20
done
echo "report: $out"
