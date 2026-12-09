#!/usr/bin/env python3
"""THROWAWAY trial code (test A1). Writes the test app's own alarm sound.

A 2.0 s loopable two-tone beep (880 Hz / 1320 Hz, alternating every 0.25 s),
44.1 kHz, mono, 16-bit PCM WAV. Soft-clipped so it sounds loud and harsh.
Each tone starts and ends with a 5 ms fade, so the loop point does not click.

Usage: python3 -I make_sound.py <output.wav>
Standard library only.
"""
import math
import struct
import sys
import wave

RATE = 44100
TONES = [(880.0, 0.25), (1320.0, 0.25)] * 4  # 8 x 0.25 s = 2.0 s
PEAK = 0.92
DRIVE = 3.0  # soft-clip strength: more harmonics, louder to the ear
FADE_S = 0.005


def main(path):
    frames = bytearray()
    norm = math.tanh(DRIVE)
    fade = int(RATE * FADE_S)
    for freq, dur in TONES:
        n = int(RATE * dur)
        for i in range(n):
            env = min(1.0, i / fade, (n - 1 - i) / fade)
            x = math.tanh(DRIVE * math.sin(2 * math.pi * freq * i / RATE)) / norm
            frames += struct.pack("<h", int(32767 * PEAK * env * x))
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(bytes(frames))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("usage: make_sound.py <output.wav>")
    main(sys.argv[1])
