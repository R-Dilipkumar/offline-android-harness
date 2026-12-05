#!/usr/bin/env bash
# Phase 0: LLM speed on the phone with the official llama.cpp Android build.
# Pushes llama.cpp + models to /data/local/tmp, runs llama-bench, saves a report.
# Usage: bash bench/run_llm_bench.sh [threads, default 4,6,8] [depth, default 0]
set -euo pipefail
export MSYS_NO_PATHCONV=1  # stop Git Bash rewriting /data/... into Windows paths

root="$(cd "$(dirname "$0")/.." && pwd -W)"  # Windows-style path: adb.exe cannot read /c/... paths
llama_dir="$root/bench/build/llama-b12020/llama-b12020"
models_dir="$root/models/llm"
threads="${1:-4,6,8}"
depth="${2:-0}"
remote=/data/local/tmp/companion-bench
out="$root/bench/results/llm-$(date +%Y-%m-%d-%H%M).md"
mkdir -p "$root/bench/results"

adb get-state >/dev/null
adb shell mkdir -p "$remote/llama" "$remote/models"
adb push -q "$llama_dir/." "$remote/llama/"
adb shell chmod 755 "$remote/llama/llama-bench"

models=(
  "ggml-org/gemma-4-E4B-it-Q4_0.gguf"
  "unsloth/gemma-4-E4B-it-Q4_K_M.gguf"
  "unsloth/gemma-4-E2B-it-Q4_0.gguf"
)

{
  echo "# LLM bench $(date '+%Y-%m-%d %H:%M')"
  echo "llama.cpp b12020 (official android-arm64), threads=$threads, depth=$depth"
  echo
} > "$out"

for m in "${models[@]}"; do
  name="$(basename "$m")"
  local_size=$(stat -c %s "$models_dir/$m")
  remote_size=$(adb shell "stat -c %s $remote/models/$name 2>/dev/null || echo 0" | tr -d '\r')
  if [ "$local_size" != "$remote_size" ]; then
    echo "pushing $name"
    adb push -q "$models_dir/$m" "$remote/models/$name"
  fi
  temp=$(adb shell dumpsys battery | grep -m1 temperature | tr -d '\r ')
  echo "running $name ($temp)"
  {
    echo "## $name"
    echo "battery before: $temp"
    adb shell "cd $remote/llama && LD_LIBRARY_PATH=. ./llama-bench -m $remote/models/$name -p 300 -n 64 -t $threads -d $depth -r 2 -o md" | tr -d '\r'
    echo
  } >> "$out"
  sleep 60  # let the phone cool between models
done

echo "report: $out"
