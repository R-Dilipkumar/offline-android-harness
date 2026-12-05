"""Word error rate of a sherpa-onnx VAD+ASR run against the reference sentences.

VAD pieces don't line up 1:1 with sentences, so both sides are joined and compared
as one word sequence. Numbers written as digits vs words count as errors, so read
the printed text too.
Usage: python bench/wer.py <reference.txt> <sherpa_output.txt>
"""
import re
import sys

SEGMENT = re.compile(r"^\s*([\d.]+)\s*--\s*([\d.]+):\s*(.*)$")


def words(text: str) -> list[str]:
    return re.sub(r"[^a-z0-9' ]+", " ", text.lower()).split()


def edit_distance(ref: list[str], hyp: list[str]) -> int:
    prev = list(range(len(hyp) + 1))
    for i, r in enumerate(ref, 1):
        cur = [i] + [0] * len(hyp)
        for j, h in enumerate(hyp, 1):
            cur[j] = min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (r != h))
        prev = cur
    return prev[-1]


def main() -> None:
    reference = open(sys.argv[1], encoding="utf-8").read()
    lines = open(sys.argv[2], encoding="utf-8").read().splitlines()
    segments = [m.group(3) for m in map(SEGMENT.match, lines) if m]
    timing = [line for line in lines if line.startswith(("Elapsed", "Real time"))]
    ref, hyp = words(reference), words(" ".join(segments))
    wer = edit_distance(ref, hyp) / max(len(ref), 1)
    print(f"accuracy on your recording: WER {wer:.1%} ({len(ref)} reference words, {len(segments)} pieces)")
    for line in timing:
        print(line)
    print("heard:")
    for text in segments:
        print(f"- {text}")


if __name__ == "__main__":
    main()
