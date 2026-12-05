#!/usr/bin/env bash
# Phase 0: wake word test on the phone (sherpa-onnx keyword spotter, gigaspeech 3.3M).
# Misses: Pocket TTS says each wake word in a few voices, and we count the clips it catches.
# False alarms: ~44 min of real people talking (Kyutai expresso + EARS clips, no wake word),
# made by hand into bench/build/kws/negatives-16k.wav, and we count every trigger.
# Synthetic voices are only a first check; your own voice in a real room is the final test.
# Usage: bash bench/run_kws_bench.sh [threshold...]
set -euo pipefail
trap 'echo "failed at line $LINENO (exit $?)" >&2' ERR
export MSYS_NO_PATHCONV=1

root=$(cd "$(dirname "$0")/.." && pwd -W)
remote=/data/local/tmp/companion-bench
kws_name=sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01
kws=$remote/models/$kws_name
p=$remote/models/sherpa-onnx-pocket-tts-int8-2026-01-26
work=$remote/kws
sherpa="cd $remote/sherpa && LD_LIBRARY_PATH=. "
score=${KWS_SCORE:-1.0}  # bonus per token: raises catches when the threshold alone changes nothing
thresholds=("$@")
[ ${#thresholds[@]} -eq 0 ] && thresholds=(0.25)
out="$root/bench/results/kws-$(date +%Y%m%d-%H%M).md"
py="$root/.venv/Scripts/python.exe"

# Candidate wake words: tokens come from the model's own bpe.model (sentencepiece).
words=("HEY COMPANION" "HEY JARVIS" "HEY BUDDY")
kw_file="$root/bench/build/kws/keywords.txt"
"$py" -I -c "
import sentencepiece as spm, sys
sp = spm.SentencePieceProcessor(model_file=sys.argv[1])
with open(sys.argv[2], 'w', encoding='utf-8', newline='\n') as f:
    for w in sys.argv[3:]:
        f.write(' '.join(sp.encode(w, out_type=str)) + ' @' + w.replace(' ', '_') + '\n')
" "$root/models/speech/$kws_name/bpe.model" "$kw_file" "${words[@]}"

adb shell "mkdir -p $work/pos $work/ref"
adb shell "test -d $kws" || adb push -q "$root/models/speech/$kws_name" "$remote/models/"
adb shell "test -f $work/negatives-16k.wav" || adb push "$root/bench/build/kws/negatives-16k.wav" "$work/"
adb push -q "$kw_file" "$work/keywords.txt"
adb push -q "$root/bench/build/kws/ref/." "$work/ref/"

# Positive clips: wake word alone, before a request, and after a filler word.
voices=("$p/test_wavs/bria.wav" "$p/test_wavs/loona.wav" "$work/ref/ears-p003.wav" "$work/ref/ears-p031.wav")
pocket="--pocket-lm-flow=$p/lm_flow.int8.onnx --pocket-lm-main=$p/lm_main.int8.onnx --pocket-encoder=$p/encoder.onnx --pocket-decoder=$p/decoder.int8.onnx --pocket-text-conditioner=$p/text_conditioner.onnx --pocket-vocab-json=$p/vocab.json --pocket-token-scores-json=$p/token_scores.json --num-steps=2"
if ! adb shell "test -f $work/pos/.done"; then
  for w in "${words[@]}"; do
    nice=$(echo "$w" | tr 'A-Z' 'a-z' | sed 's/^hey /Hey /; s/ \(.\)/ \u\1/')
    lines=("$nice." "$nice, add milk to my list." "Um, $nice, are you there?")
    tag=$(echo "$w" | tr ' ' '_')
    for vi in "${!voices[@]}"; do
      for li in "${!lines[@]}"; do
        adb shell "$sherpa ./sherpa-onnx-offline-tts --num-threads=4 $pocket --reference-audio=${voices[$vi]} \
          --output-filename=$work/pos/$tag-v$vi-l$li.wav \"${lines[$li]}\" >/dev/null 2>&1" || echo "tts failed: $tag v$vi l$li"
      done
    done
  done
  adb shell "touch $work/pos/.done"
fi

kws_args="--tokens=$kws/tokens.txt --encoder=$kws/encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx \
  --decoder=$kws/decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx --joiner=$kws/joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx \
  --keywords-file=$work/keywords.txt --num-threads=1"

{
  echo "# Wake word test $(date '+%Y-%m-%d %H:%M')"
  echo
  echo "Model \`$kws_name\` (int8, 1 thread). Positives: Pocket TTS, 4 voices × 3 lines per word."
  echo "Negatives: 43.8 min of real speech with no wake word."
  echo
} > "$out"

for th in "${thresholds[@]}"; do
  echo "## threshold $th, score $score" >> "$out"
  pos_log=$(adb shell "cd $remote/sherpa; for f in $work/pos/*.wav; do echo \$f; LD_LIBRARY_PATH=. ./sherpa-onnx-keyword-spotter $kws_args --keywords-threshold=$th --keywords-score=$score \$f 2>/dev/null; done" | tr -d '\r')
  start=$(date +%s)
  neg_log=$(adb shell "$sherpa ./sherpa-onnx-keyword-spotter $kws_args --keywords-threshold=$th --keywords-score=$score $work/negatives-16k.wav 2>/dev/null" | tr -d '\r')
  secs=$(( $(date +%s) - start ))
  printf '%s\n' "$pos_log" > "$root/bench/build/kws/pos-$th-$score.log"
  printf '%s\n' "$neg_log" > "$root/bench/build/kws/neg-$th-$score.log"
  "$py" -I "$root/bench/kws_score.py" "$root/bench/build/kws/pos-$th-$score.log" "$root/bench/build/kws/neg-$th-$score.log" "$secs" "${words[@]}" | tee -a "$out"
  echo >> "$out"
done
echo "report: $out"
