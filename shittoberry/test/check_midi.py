"""Structural check of the MIDI files written by TonesDemo (no extra packages needed)."""
import os
import sys


def vlq(b, i):
    v = 0
    while True:
        c = b[i]
        i += 1
        v = (v << 7) | (c & 0x7F)
        if not c & 0x80:
            return v, i


def check(path):
    b = open(path, "rb").read()
    assert b[:4] == b"MThd" and int.from_bytes(b[4:8], "big") == 6, "header"
    assert b[8:10] == b"\x00\x00" and b[10:12] == b"\x00\x01", "format 0, 1 track"
    assert b[14:18] == b"MTrk", "track tag"
    ln = int.from_bytes(b[18:22], "big")
    assert 22 + ln == len(b), "track length"
    i, t, on, ended = 22, 0, {}, False
    notes = 0
    while i < len(b):
        d, i = vlq(b, i)
        t += d
        s = b[i]
        i += 1
        if s == 0xFF:
            typ = b[i]
            n, i = vlq(b, i + 1)
            i += n
            if typ == 0x2F:
                ended = True
                assert i == len(b), "data after end of track"
        elif s & 0xF0 in (0x80, 0x90, 0xB0, 0xE0):
            k, v = b[i], b[i + 1]
            assert k < 128 and v < 128, "data byte"
            i += 2
            if s & 0xF0 == 0x90 and v > 0:
                on[k] = on.get(k, 0) + 1
                notes += 1
            elif s & 0xF0 in (0x80, 0x90):
                assert on.get(k, 0) > 0, "note off without note on (key %d at %d)" % (k, t)
                on[k] -= 1
        elif s & 0xF0 == 0xC0:
            assert b[i] < 128
            i += 1
        else:
            raise AssertionError("bad status %02x" % s)
    assert ended, "no end of track"
    assert notes > 0 and not any(on.values()), "hanging notes"
    return t


d = sys.argv[1]
files = sorted(f for f in os.listdir(d) if f.endswith(".mid"))
longest = 0
for f in files:
    try:
        longest = max(longest, check(os.path.join(d, f)))
    except AssertionError as e:
        print("FAIL", f, e)
        sys.exit(1)
print("midi: %d files OK, longest %.1f s" % (len(files), longest / 1000.0))
