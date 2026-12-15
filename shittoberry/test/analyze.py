#!/usr/bin/env python3
"""Pitch / level sanity check of the pure test tones written by RenderDemo."""
import math
import sys
import wave

import numpy as np

RATE = 16000
BASE = [26163, 27718, 29366, 31113, 32963, 34923, 36999, 39200, 41530, 44000, 46616, 49388]
ENG = ["SINE", "SQUARE", "SAW", "TRI", "NOISE", "FM", "SUPER", "PLUCK", "ORGAN", "WTAB", "BELL", "DRONE", "ZAP"]
NOTES = [36, 60, 84]


def expected_hz(note):
    o = note // 12 - 5
    f = BASE[note % 12]
    f = f << o if o >= 0 else f >> -o
    return f / 100.0


def peak_freq(x):
    n = 1 << 18
    win = np.hanning(len(x))
    spec = np.abs(np.fft.rfft(x * win, n))
    spec[: int(20 * n / RATE)] = 0  # ignore < 20 Hz
    k = int(np.argmax(spec))
    if 0 < k < len(spec) - 1:
        a, b, c = np.log(spec[k - 1] + 1e-9), np.log(spec[k] + 1e-9), np.log(spec[k + 1] + 1e-9)
        k = k + 0.5 * (a - c) / (a - 2 * b + c)
    return k * RATE / n


def main(d):
    fails = 0
    print("%-6s %4s %9s %9s %8s %6s %6s %6s" % ("eng", "note", "exp Hz", "meas Hz", "cents", "peak", "rms", "dc"))
    for e, name in enumerate(ENG):
        for note in NOTES:
            with wave.open("%s/pure_%s_%d.wav" % (d, name, note)) as w:
                assert w.getframerate() == RATE and w.getnchannels() == 1 and w.getsampwidth() == 2
                x = np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64)
            peak = int(np.max(np.abs(x)))
            rms = int(math.sqrt(np.mean(x ** 2)))
            dc = int(np.mean(x))
            exp = expected_hz(note)
            if name == "NOISE":
                print("%-6s %4d %9s %9s %8s %6d %6d %6d" % (name, note, "-", "-", "-", peak, rms, dc))
                ok = peak > 5000 and rms > 1000
            else:
                f = peak_freq(x)
                cents = 1200 * math.log2(f / exp)
                tol = 60 if name == "PLUCK" else 5  # integer delay line: coarse tuning at high notes
                if name == "PLUCK" and note == 84:
                    tol = 120
                ok = abs(cents) <= tol and peak > 3000 and peak <= 32767
                print("%-6s %4d %9.2f %9.2f %8.1f %6d %6d %6d %s" % (name, note, exp, f, cents, peak, rms, dc, "" if ok else "FAIL"))
            if not ok:
                fails += 1
    print("analysis: %s" % ("OK" if fails == 0 else "%d FAILED" % fails))
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
