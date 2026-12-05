"""How much silence is at the start and end of speech clips, and the longest gap inside them.

Usage: python voice_silence.py a.wav b.wav ...
Silence means below 2% of the clip's loudest sample, checked every 10 ms.
"""
import sys
import wave

import numpy as np


def read(path):
    with wave.open(path) as w:
        rate, width, channels, count = w.getframerate(), w.getsampwidth(), w.getnchannels(), w.getnframes()
        raw = w.readframes(count)
    kind = {2: np.int16, 4: np.int32}[width]
    return np.frombuffer(raw, dtype=kind).astype(np.float64)[::channels], rate


print(f"{'file':34} {'sec':>5} {'start':>6} {'end':>6} {'longest gap inside':>19}")
for path in sys.argv[1:]:
    x, rate = read(path)
    step = rate // 100
    level = np.array([np.max(np.abs(x[i:i + step])) for i in range(0, len(x) - step, step)])
    loud = level > 0.02 * level.max()
    where = np.flatnonzero(loud)
    start, end = where[0], len(loud) - 1 - where[-1]
    gaps = np.diff(where) - 1
    name = path.replace("\\", "/").rsplit("/", 1)[-1]
    print(f"{name:34} {len(x) / rate:5.2f} {start / 100:6.2f} {end / 100:6.2f} {gaps.max() / 100 if len(gaps) else 0:19.2f}")
