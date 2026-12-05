"""Measures things about speech audio that show up as screeching or crackling, since a script can't listen.

Usage: python voice_quality.py a.wav b.wav ...
- clipped: share of samples at full scale (hard distortion)
- peak: loudest sample, where 1.0 is full scale
- high: share of the sound's energy above 8 kHz (harsh or noisy if it's large)
- flat: how noise-like the sound is, 0 to 1 (speech is low, hiss is high)
- jump: biggest change between two samples, relative to peak (clicks if large)
"""
import sys
import wave

import numpy as np


def read(path):
    with wave.open(path) as w:
        rate, width, channels, count = w.getframerate(), w.getsampwidth(), w.getnchannels(), w.getnframes()
        raw = w.readframes(count)
    if width == 2:
        data = np.frombuffer(raw, dtype=np.int16).astype(np.float64) / 32768
    elif width == 4:
        data = np.frombuffer(raw, dtype=np.int32).astype(np.float64) / 2147483648
    else:
        raise SystemExit(f"{path}: {width}-byte samples not handled")
    return data[::channels], rate


def measure(path):
    x, rate = read(path)
    peak = np.max(np.abs(x))
    clipped = np.mean(np.abs(x) >= 0.999)
    size = 2048
    frames = [x[i:i + size] * np.hanning(size) for i in range(0, len(x) - size, size // 2)]
    power = np.abs(np.fft.rfft(np.array(frames), axis=1)) ** 2 + 1e-12
    loud = power.sum(axis=1) > 0.1 * np.median(power.sum(axis=1)) + 1e-9  # ignore silence
    power = power[loud]
    freq = np.fft.rfftfreq(size, 1 / rate)
    high = power[:, freq >= 8000].sum() / power.sum()
    flat = np.mean(np.exp(np.mean(np.log(power), axis=1)) / np.mean(power, axis=1))
    jump = np.max(np.abs(np.diff(x))) / (peak + 1e-9)
    return len(x) / rate, peak, clipped, high, flat, jump


print(f"{'file':42} {'sec':>5} {'peak':>6} {'clipped':>8} {'high':>6} {'flat':>6} {'jump':>6}")
for path in sys.argv[1:]:
    sec, peak, clipped, high, flat, jump = measure(path)
    name = path.replace("\\", "/").rsplit("/", 1)[-1]
    print(f"{name:42} {sec:5.1f} {peak:6.3f} {clipped:8.4f} {high:6.3f} {flat:6.3f} {jump:6.3f}")
