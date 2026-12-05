"""Score a wake word run: misses on the positive clips, false alarms on the negative audio.

Usage: python kws_score.py pos.log neg.log neg_seconds_taken WORD [WORD...]
The positive log has each clip's path, then a JSON line for every detection (the script runs one
clip at a time, because the tool's stderr and stdout don't stay in order across several files).
Positive clip names start with the word they say, e.g. HEY_JARVIS-v2-l1.wav.
"""
import json
import re
import sys

NEG_MINUTES = 43.8  # length of bench/build/kws/negatives-16k.wav


def detections(path):
    """Yield (clip, keyword) for every trigger in a spotter log."""
    clip = None
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.strip()
            if line.endswith(".wav"):
                clip = line.rsplit("/", 1)[-1]
                continue
            m = re.search(r"\{.*\}", line)
            if not m:
                continue
            try:
                r = json.loads(m.group(0))
            except json.JSONDecodeError:
                continue
            if r.get("keyword"):
                yield clip, r["keyword"].replace(" ", "_")


def main():
    pos_log, neg_log, secs = sys.argv[1], sys.argv[2], int(sys.argv[3])
    words = [w.replace(" ", "_") for w in sys.argv[4:]]

    caught = {}  # clip -> set of keywords heard in it
    for clip, kw in detections(pos_log):
        caught.setdefault(clip, set()).add(kw)
    false = {}
    for _, kw in detections(neg_log):
        false[kw] = false.get(kw, 0) + 1

    print("| wake word | caught | wrong word heard | false alarms in 43.8 min | per hour |")
    print("|---|---|---|---|---|")
    for w in words:
        clips = [c for c in caught if c and c.startswith(w + "-")]
        hits = sum(1 for c in clips if w in caught[c])
        wrong = sum(1 for c, kws in caught.items() if c and not c.startswith(w + "-") and w in kws)
        fa = false.get(w, 0)
        print(f"| {w} | {hits}/12 | {wrong} | {fa} | {fa * 60 / NEG_MINUTES:.1f} |")
    print()
    print(f"Spotter took {secs} s for 43.8 min of audio (RTF {secs / (NEG_MINUTES * 60):.3f}, 1 thread).")


if __name__ == "__main__":
    main()
