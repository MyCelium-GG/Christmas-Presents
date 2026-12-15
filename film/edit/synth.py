"""Small offline synth for MyCelium video music samples. Usage: python synth.py <outdir>"""
import sys, os
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve

SR = 44100
rng = np.random.default_rng(7)


def midi(n):
    return 440.0 * 2 ** ((n - 69) / 12)


def env(n, a, d, s, r, total):
    """ADSR envelope in seconds; total = note length incl. release."""
    t = np.arange(n) / SR
    e = np.ones(n) * s
    a = max(a, 1e-4)
    e[t < a] = t[t < a] / a
    m = (t >= a) & (t < a + d)
    e[m] = 1 - (1 - s) * (t[m] - a) / max(d, 1e-4)
    rel = total - r
    m = t >= rel
    e[m] *= np.clip(1 - (t[m] - rel) / max(r, 1e-4), 0, 1)
    return e


def lp(x, f, order=2):
    return sosfilt(butter(order, min(f, SR / 2 - 100) / (SR / 2), 'low', output='sos'), x)


def hp(x, f, order=2):
    return sosfilt(butter(order, f / (SR / 2), 'high', output='sos'), x)


# ---------------------------------------------------------------- instruments
def music_box(f, dur):
    n = int((dur + 2.5) * SR); t = np.arange(n) / SR
    parts = [(1, 1.0, 2.2), (2.0, 0.25, 1.2), (3.01, 0.12, 0.7), (5.4, 0.05, 0.3), (8.9, 0.02, 0.15)]
    x = sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t / dk) for k, a, dk in parts)
    x *= np.minimum(1, t / 0.002)
    return x * 0.5


def celesta(f, dur):
    n = int((dur + 2) * SR); t = np.arange(n) / SR
    x = (np.sin(2 * np.pi * f * t) + 0.3 * np.sin(2 * np.pi * 4 * f * t) * np.exp(-t * 6)) * np.exp(-t / 1.1)
    return x * np.minimum(1, t / 0.003) * 0.45


def epiano(f, dur):
    n = int((dur + 1.2) * SR); t = np.arange(n) / SR
    mod = np.sin(2 * np.pi * f * 1.0 * t) * (1.6 * np.exp(-t * 3) + 0.2)
    x = np.sin(2 * np.pi * f * t + mod) * np.exp(-t / 1.6)
    x += 0.15 * np.sin(2 * np.pi * f * 7 * t) * np.exp(-t * 25)  # tine
    trem = 1 + 0.12 * np.sin(2 * np.pi * 4.5 * t)
    return x * trem * env(n, 0.004, 0.2, 0.7, 0.35, n / SR) * 0.32


def piano(f, dur, vel=1.0):
    n = int((dur + 2.5) * SR); t = np.arange(n) / SR
    x = np.zeros(n)
    for k in range(1, 9):
        fk = f * k * np.sqrt(1 + 0.0004 * k * k)  # slight inharmonicity
        x += (1 / k ** 1.3) * np.sin(2 * np.pi * fk * t + rng.random()) * np.exp(-t * (0.6 + 0.5 * k))
    x *= np.minimum(1, t / 0.003)
    x = lp(x, 1500 + 3500 * vel)
    rel = np.ones(n); m = t > dur; rel[m] = np.exp(-(t[m] - dur) * 6)
    return x * rel * 0.28 * vel


def pad(f, dur, bright=1200):
    n = int((dur + 2) * SR); t = np.arange(n) / SR
    x = np.zeros(n)
    for det in (-0.12, -0.04, 0.05, 0.11):
        ph = rng.random()
        x += ((f * (1 + det / 100) * t + ph) % 1) * 2 - 1  # saw
    x = lp(x / 4, bright)
    return x * env(n, 1.2, 0.5, 0.8, 1.8, n / SR) * 0.16


def pluck(f, dur):  # string pizzicato (Karplus-Strong)
    n = int((dur + 0.8) * SR); p = int(SR / f)
    buf = rng.uniform(-1, 1, p); out = np.zeros(n)
    for i in range(n):
        out[i] = buf[i % p]
        buf[i % p] = 0.5 * (buf[i % p] + buf[(i + 1) % p]) * 0.994
    return lp(out, 3000) * 0.5


def bass(f, dur):
    n = int((dur + 0.3) * SR); t = np.arange(n) / SR
    x = np.sin(2 * np.pi * f * t) + 0.25 * np.sin(4 * np.pi * f * t)
    return x * env(n, 0.01, 0.1, 0.8, 0.2, n / SR) * 0.38


def kick():
    n = int(0.35 * SR); t = np.arange(n) / SR
    f = 50 + 90 * np.exp(-t * 35)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 9) * 0.8


def snare(soft=True):
    n = int(0.25 * SR); t = np.arange(n) / SR
    nz = hp(rng.uniform(-1, 1, n), 1500) * np.exp(-t * (18 if soft else 12))
    tone = np.sin(2 * np.pi * 190 * t) * np.exp(-t * 30) * 0.4
    return (nz * 0.35 + tone) * (0.5 if soft else 0.8)


def hat():
    n = int(0.06 * SR); t = np.arange(n) / SR
    return hp(rng.uniform(-1, 1, n), 7000) * np.exp(-t * 70) * 0.18


def sleigh():
    n = int(0.18 * SR); t = np.arange(n) / SR
    x = np.zeros(n)
    for _ in range(7):
        fr = rng.uniform(4500, 9000); off = int(rng.uniform(0, 0.03) * SR)
        x[off:] += np.sin(2 * np.pi * fr * t[: n - off]) * np.exp(-t[: n - off] * 40)
    return hp(x, 3000) * 0.05


def crackle(n):
    x = np.zeros(n)
    idx = rng.integers(0, n, n // 2500)
    x[idx] = rng.uniform(-1, 1, len(idx))
    return lp(x, 4000) * 0.25 + lp(rng.normal(0, 0.004, n), 1200)


# ---------------------------------------------------------------- mixing
class Track:
    def __init__(self, seconds):
        self.n = int(seconds * SR)
        self.buses = {}

    def add(self, bus, sig, at, pan=0.0, gain=1.0):
        L, R = self.buses.setdefault(bus, (np.zeros(self.n + SR * 4), np.zeros(self.n + SR * 4)))
        i = int(at * SR); sig = sig[: len(L) - i] * gain
        L[i:i + len(sig)] += sig * np.sqrt(0.5 * (1 - pan))
        R[i:i + len(sig)] += sig * np.sqrt(0.5 * (1 + pan))

    def render(self, sends):
        outL = np.zeros(self.n + SR * 4); outR = np.zeros_like(outL)
        verbL = np.zeros_like(outL); verbR = np.zeros_like(outL)
        for bus, (L, R) in self.buses.items():
            outL += L; outR += R
            s = sends.get(bus, 0.2)
            verbL += L * s; verbR += R * s
        irn = int(2.8 * SR); t = np.arange(irn) / SR
        ir = lambda: lp(rng.normal(0, 1, irn), 6000) * np.exp(-t * 2.2)
        outL += fftconvolve(verbL, ir())[: len(outL)] * 0.03
        outR += fftconvolve(verbR, ir())[: len(outR)] * 0.03
        out = np.stack([outL, outR], 1)[: self.n + SR * 2]
        fade = int(2.5 * SR)
        out[-fade:] *= np.linspace(1, 0, fade)[:, None]
        out[: int(0.05 * SR)] *= np.linspace(0, 1, int(0.05 * SR))[:, None]
        out = np.tanh(out / np.max(np.abs(out)) * 1.15) * 0.89
        return out


CH = {  # chord tones (midi)
    'C': [48, 55, 60, 64, 67], 'Cmaj7': [48, 55, 59, 64, 67], 'Am7': [45, 52, 55, 60, 64], 'Am': [45, 52, 57, 60, 64],
    'Fmaj7': [41, 48, 57, 60, 64], 'F': [41, 48, 53, 57, 60], 'G': [43, 50, 55, 59, 62], 'G6': [43, 50, 55, 59, 64],
    'Em7': [40, 47, 55, 59, 62], 'Dm7': [38, 45, 53, 57, 60], 'Dm9': [38, 45, 53, 57, 64], 'G13': [43, 53, 57, 59, 64],
    'Cmaj9': [36, 52, 55, 59, 62], 'A7b9': [45, 52, 55, 58, 61], 'Ebmaj7': [39, 46, 55, 58, 62], 'Bbadd9': [46, 53, 58, 60, 62],
    'Fm6': [41, 48, 56, 60, 62],
}


def write(path, out):
    import wave
    pcm = (np.clip(out, -1, 1) * 32767).astype('<i2')
    with wave.open(path, 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())


# ---------------------------------------------------------------- pieces
def snowfall():
    """1: Christmas music box, warm pad, sleigh bells. 84 BPM."""
    bpm = 84; b = 60 / bpm; prog = ['Cmaj7', 'Am7', 'Fmaj7', 'G6'] * 3
    T = Track(len(prog) * 4 * b)
    mel = [[76, 79, 84, 83, 79, 76, 74, 76], [72, 76, 79, 81, 79, 76, 72, 74], [69, 72, 76, 77, 76, 72, 69, 72], [71, 74, 79, 78, 79, 81, 83, 79]]
    for i, c in enumerate(prog):
        t0 = i * 4 * b
        for k, m in enumerate(CH[c][1:]):
            T.add('pad', pad(midi(m), 4 * b, 900), t0, pan=(k - 2) * 0.25)
        T.add('bass', bass(midi(CH[c][0] - 12 + 12), 4 * b), t0)
        if i >= 1:
            for j, m in enumerate(mel[i % 4]):
                T.add('box', music_box(midi(m + 12), b / 2), t0 + j * b / 2 + rng.normal(0, 0.006), pan=0.15)
        if i >= 4:
            for j in range(8):
                T.add('bells', sleigh(), t0 + j * b / 2, pan=0.4, gain=1.0 if j % 2 == 0 else 0.6)
        if i >= 8:
            for j, m in enumerate(mel[i % 4][::2]):
                T.add('cel', celesta(midi(m + 24), b), t0 + j * b + b / 4, pan=-0.35, gain=0.6)
    return T.render({'box': 0.5, 'pad': 0.4, 'bells': 0.3, 'cel': 0.6, 'bass': 0.05})


def lofi():
    """2: cozy lo-fi, electric piano jazz chords, soft boom-bap, vinyl. 74 BPM, swung."""
    bpm = 74; b = 60 / bpm; prog = ['Dm9', 'G13', 'Cmaj9', 'A7b9'] * 3
    T = Track(len(prog) * 4 * b)
    sw = lambda j: j * b / 2 + (b * 0.08 if j % 2 else 0)
    for i, c in enumerate(prog):
        t0 = i * 4 * b
        for hit in (0, 2.5):
            for k, m in enumerate(CH[c][1:]):
                T.add('keys', epiano(midi(m + 12), 1.4 * b), t0 + hit * b + k * 0.012, pan=(k - 2) * 0.15)
        T.add('bass', bass(midi(CH[c][0]), 1.5 * b), t0); T.add('bass', bass(midi(CH[c][0] + 7), 0.8 * b), t0 + 2.5 * b)
        if i >= 2:
            for beat in range(4):
                if beat in (0, 2): T.add('drums', kick(), t0 + beat * b + (0.75 * b if beat == 2 and i % 2 else 0))
                if beat in (1, 3): T.add('drums', snare(), t0 + beat * b + 0.01)
            for j in range(8): T.add('drums', hat(), t0 + sw(j), pan=0.3, gain=0.8 if j % 2 else 1)
        if i >= 6 and i % 2 == 0:
            for j, m in enumerate([74, 77, 81, 79, 76, 72]):
                T.add('lead', celesta(midi(m + 12), b), t0 + sw(j * 2 + 1), pan=-0.3, gain=0.45)
    out = T.render({'keys': 0.4, 'drums': 0.08, 'bass': 0.0, 'lead': 0.6})
    cr = crackle(len(out)); out[:, 0] += cr * 0.5; out[:, 1] += np.roll(cr, 300) * 0.5
    return lp(out.T, 7000).T * 1.0


def overworld():
    """3: calm Minecraft-like ambient piano, sparse notes over soft pads. 62 BPM."""
    bpm = 62; b = 60 / bpm; prog = ['Ebmaj7', 'Bbadd9', 'Fm6', 'Bbadd9'] * 2
    T = Track(len(prog) * 4 * b)
    phr = [[(0, 79, .8), (1.5, 74, .6), (2, 75, .7), (3, 70, .5)], [(0.5, 77, .7), (2, 74, .6), (3.5, 72, .5)],
           [(0, 72, .7), (1, 75, .6), (2.5, 80, .8), (3, 79, .6)], [(1, 77, .6), (2, 74, .5), (3, 70, .4)]]
    for i, c in enumerate(prog):
        t0 = i * 4 * b
        for k, m in enumerate(CH[c][1:4]):
            T.add('pad', pad(midi(m), 4 * b, 700), t0, pan=(k - 1) * 0.3, gain=0.8)
        T.add('pno', piano(midi(CH[c][0]), 3 * b, 0.55), t0, pan=-0.1)
        T.add('pno', piano(midi(CH[c][2] + 12), 2 * b, 0.4), t0 + 1 * b, pan=0.05)
        for at, m, v in phr[i % 4]:
            T.add('pno', piano(midi(m), 1.5 * b, v), t0 + at * b + rng.normal(0, 0.015), pan=0.15)
    return T.render({'pno': 0.75, 'pad': 0.6})


def festive():
    """4: bright festive, pizzicato strings, glockenspiel, bells, light drums. 112 BPM."""
    bpm = 112; b = 60 / bpm; prog = ['C', 'Am', 'F', 'G'] * 4
    T = Track(len(prog) * 4 * b)
    mel = [[72, 74, 76, 79, 76, 74, 72, 67], [69, 72, 76, 77, 76, 72, 69, 72], [65, 69, 72, 74, 72, 69, 72, 77], [74, 71, 67, 71, 74, 77, 79, 74]]
    for i, c in enumerate(prog):
        t0 = i * 4 * b
        for j in range(8):  # pizzicato arpeggio
            T.add('pz', pluck(midi(CH[c][1 + j % 4] + 12), b / 2), t0 + j * b / 2, pan=-0.3 + 0.15 * (j % 4), gain=0.9)
        T.add('bass', bass(midi(CH[c][0]), b), t0); T.add('bass', bass(midi(CH[c][0]), b), t0 + 2 * b)
        if i >= 4:
            for j, m in enumerate(mel[i % 4]):
                T.add('glock', celesta(midi(m + 12), b / 2), t0 + j * b / 2, pan=0.25, gain=0.8)
            for beat in range(4):
                T.add('dr', kick(), t0 + beat * b, gain=0.6 if beat % 2 else 0.8)
                if beat % 2: T.add('dr', snare(False), t0 + beat * b, gain=0.6)
                T.add('bells', sleigh(), t0 + beat * b + b / 2, pan=0.5)
        if i >= 8:
            for k, m in enumerate(CH[c][2:]):
                T.add('pad', pad(midi(m + 12), 4 * b, 2200), t0, pan=(k - 1) * 0.4, gain=0.6)
    return T.render({'pz': 0.3, 'glock': 0.45, 'dr': 0.06, 'bells': 0.25, 'pad': 0.4, 'bass': 0.0})


if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for name, fn in [('1-snowfall', snowfall), ('2-cozy-lofi', lofi), ('3-overworld-calm', overworld), ('4-festive', festive)]:
        write(os.path.join(out, name + '.wav'), fn()); print('made', name)
