"""Full-length 'snowfall' track for a video: python music.py seconds out.wav"""
import sys
import numpy as np
import synth as S
from synth import midi, pad, bass, music_box, celesta, sleigh, Track, CH


def snowfall(seconds):
    bpm = 96; b = 60 / bpm
    bars = int(np.ceil(seconds / (4 * b)))
    prog = (['Cmaj7', 'Am7', 'Fmaj7', 'G6'] * 40)[:bars - 1] + ['C']
    T = Track(bars * 4 * b + 3)
    mel = [[76, 79, 84, 83, 79, 76, 74, 76], [72, 76, 79, 81, 79, 76, 72, 74], [69, 72, 76, 77, 76, 72, 69, 72], [71, 74, 79, 78, 79, 81, 83, 79]]
    mel2 = [[84, 83, 81, 79, 76, 79, 81, 83], [84, 88, 86, 84, 81, 79, 76, 79], [77, 81, 84, 86, 84, 81, 77, 81], [79, 83, 86, 84, 83, 79, 74, 79]]
    for i, c in enumerate(prog):
        t0 = i * 4 * b
        last = i == len(prog) - 1
        section = (i // 8) % 2  # A / B every 8 bars
        for k, m in enumerate(CH[c][1:]):
            T.add('pad', pad(midi(m), (8 if last else 4) * b, 900 + 500 * section), t0, pan=(k - 2) * 0.25)
        T.add('bass', bass(midi(CH[c][0]), (6 if last else 4) * b), t0)
        if last:
            T.add('box', music_box(midi(84), 4 * b), t0)
            T.add('cel', celesta(midi(96), 4 * b), t0 + b * 0.5, pan=-0.3, gain=0.6)
            continue
        if i >= 2:
            line = (mel2 if section else mel)[i % 4]
            for j, m in enumerate(line):
                T.add('box', music_box(midi(m + 12), b / 2), t0 + j * b / 2, pan=0.15)
        if i >= 6:
            for j in range(8):
                T.add('bells', sleigh(), t0 + j * b / 2, pan=0.4, gain=1.0 if j % 2 == 0 else 0.55)
        if section and i % 2 == 0:
            for j, m in enumerate(mel[i % 4][::2]):
                T.add('cel', celesta(midi(m + 24), b), t0 + j * b + b / 4, pan=-0.35, gain=0.55)
    out = T.render({'box': 0.5, 'pad': 0.4, 'bells': 0.3, 'cel': 0.6, 'bass': 0.05})
    return out[: int((seconds + 0.5) * S.SR)]


if __name__ == '__main__':
    S.write(sys.argv[2], snowfall(float(sys.argv[1])))
