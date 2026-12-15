"""Cuts the rendered scene clips into the final video.

python compose.py edit.json clips_dir out.mp4

edit.json:
{
  "music": "music.wav",           # optional, mixed under everything
  "segments": [ {"clip": "intro", "in": 0, "out": 6.5, "xfade": 0.6}, ... ],   # xfade: crossfade into the NEXT segment
  "cards": [ {"at": 1.0, "dur": 4.5, "lines": ["§eTitle", "§7text"], "pos": "center"|"left"|"right"|[x,y], "scale": 5,
              "item": "items/red.png", "item_size": 32} ],
  "sfx": [ {"at": 3.2, "sound": "random/click", "vol": 0.6} ],
  "fade_out": 1.2
}
Times in cards and sfx are on the final timeline. Clip side files (<clip>.csv) give the cursor per frame.
"""
import json, os, subprocess, sys, wave
import numpy as np
from PIL import Image, ImageFilter
import mcui

FPS, W, H = 60, 1920, 1080


class Reader:
    def __init__(self, path, start, frames):
        self.p = subprocess.Popen(['ffmpeg', '-loglevel', 'error', '-ss', f'{start:.4f}', '-i', path, '-frames:v', str(frames),
                                   '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE)
        self.last = np.zeros((H, W, 3), np.uint8)

    def next(self):
        b = self.p.stdout.read(W * H * 3)
        if len(b) == W * H * 3:
            self.last = np.frombuffer(b, np.uint8).reshape(H, W, 3)
        return self.last


def ease(x):
    x = min(1, max(0, x))
    return x * x * (3 - 2 * x)


def back_out(x):
    x = min(1, max(0, x)); c = 1.4
    return 1 + (c + 1) * (x - 1) ** 3 + c * (x - 1) ** 2


def load_csv(path):
    rows = {}
    if os.path.exists(path):
        for line in open(path).read().splitlines()[1:]:
            f, cx, cy, cur, click = line.split(',')
            rows[int(f)] = (float(cx), float(cy), cur == '1', click == '1')
    return rows


def paste(frame, img, x, y, alpha):
    """frame float RGB; img RGBA uint8 array."""
    h, w = img.shape[:2]
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(W, x + w), min(H, y + h)
    if x1 <= x0 or y1 <= y0: return
    src = img[y0 - y:y1 - y, x0 - x:x1 - x].astype(float)
    a = src[..., 3:4] / 255 * alpha
    frame[y0:y1, x0:x1] = src[..., :3] * a + frame[y0:y1, x0:x1] * (1 - a)


def length(edit_path):
    E = json.load(open(edit_path))
    segs = E['segments']
    return sum(s['out'] - s['in'] for s in segs) - sum(s.get('xfade', 0) for s in segs[:-1])


def main(edit_path, clips, out):
    if out == '--length':
        print(round(length(edit_path), 2)); return
    E = json.load(open(edit_path))
    base = os.path.dirname(os.path.abspath(edit_path))
    segs = E['segments']
    # timeline
    t = 0.0
    for i, s in enumerate(segs):
        s['len'] = s['out'] - s['in']
        s['start'] = t
        xf = s.get('xfade', 0) if i + 1 < len(segs) else 0
        t += s['len'] - xf
    total = t + 0  # last segment ends at t
    nframes = int(round(total * FPS))
    print('total', round(total, 2), 's', nframes, 'frames')
    names = {s['clip']: s for s in segs}
    for c in E.get('cards', []) + E.get('sfx', []):
        if 'seg' in c: c['at'] = names[c['seg']]['start'] + c['at']
    cards = []
    for c in E.get('cards', []):
        item = Image.open(os.path.join(base, c['item'])) if c.get('item') else None
        img = np.array(mcui.tooltip(c['lines'], c.get('scale', 4), item, c.get('item_size', 0)))
        cards.append((c, img))
    cur = np.array(mcui.cursor(3))
    enc = subprocess.Popen(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS),
                            '-i', '-', '-c:v', 'libx264', '-preset', 'slow', '-crf', '16', '-pix_fmt', 'yuv420p', '/tmp/compose_video.mp4'],
                           stdin=subprocess.PIPE)
    readers, csvs = {}, {}
    auto_sfx, clicks_seen = [], {}
    fade_out = E.get('fade_out', 1.0)
    for fi in range(nframes):
        tt = fi / FPS
        layers = []
        for i, s in enumerate(segs):
            if s['start'] - 1e-6 <= tt < s['start'] + s['len']:
                if i not in readers:
                    path = os.path.join(clips, s['clip'] + '.mp4')
                    readers[i] = Reader(path, s['in'], int(round(s['len'] * FPS)) + 2)
                    csvs[i] = load_csv(os.path.join(clips, s['clip'] + '.csv'))
                local = tt - s['start']
                img = readers[i].next().astype(float)
                row = csvs[i].get(int(round((s['in'] + local) * FPS)))
                if row and row[2]:
                    paste(img, cur, int(row[0]) - 3, int(row[1]) - 3, 1.0)
                    prev = csvs[i].get(int(round((s['in'] + local) * FPS)) - 1)
                    if row[3] and not (prev and prev[3]) and not clicks_seen.get((i, int(local * 10))):
                        clicks_seen[(i, int(local * 10))] = True
                        auto_sfx.append({'at': tt, 'sound': 'random_click', 'vol': 0.35})
                    if row[3]:
                        r = 18
                        yy, xx = np.ogrid[-r:r + 1, -r:r + 1]
                        ring = (np.abs(np.hypot(xx, yy) - 13) < 2.2)
                        x0, y0 = int(row[0]) - r, int(row[1]) - r
                        if 0 <= x0 and 0 <= y0 and x0 + 2 * r + 1 < W and y0 + 2 * r + 1 < H:
                            img[y0:y0 + 2 * r + 1, x0:x0 + 2 * r + 1][ring] = img[y0:y0 + 2 * r + 1, x0:x0 + 2 * r + 1][ring] * 0.4 + 255 * 0.6
                a = 1.0
                xf_in = segs[i - 1].get('xfade', 0) if i > 0 else 0
                if xf_in and local < xf_in: a = ease(local / xf_in)
                layers.append((img, a))
        frame = np.zeros((H, W, 3))
        for li, (img, a) in enumerate(layers):
            frame = img if li == 0 else img * a + frame * (1 - a)
        for c, img in cards:
            if c['at'] <= tt < c['at'] + c['dur']:
                lt = tt - c['at']
                fin, fout = 0.35, 0.35
                a = ease(lt / fin) * (1 - ease((lt - (c['dur'] - fout)) / fout))
                slide = (1 - back_out(lt / 0.5)) * 30
                pos = c.get('pos', 'left')
                h, w = img.shape[:2]
                if pos == 'center': x, y = (W - w) // 2, (H - h) // 2
                elif pos == 'left': x, y = 80, H - h - 90
                elif pos == 'right': x, y = W - w - 80, H - h - 90
                elif pos == 'top-left': x, y = 80, 80
                else: x, y = pos
                paste(frame, img, int(x), int(y + slide), a)
        if tt > total - fade_out:
            frame *= max(0, (total - tt) / fade_out)
        if tt < E.get('fade_in', 0.6):
            frame *= tt / E.get('fade_in', 0.6)
        enc.stdin.write(np.clip(frame, 0, 255).astype(np.uint8).tobytes())
        for i in list(readers):
            if tt >= segs[i]['start'] + segs[i]['len']:
                readers[i].p.kill(); del readers[i]
        if fi % 300 == 0: print('frame', fi, '/', nframes, flush=True)
    enc.stdin.close(); enc.wait()
    # audio
    sr = 48000
    mix = np.zeros((int(total * sr) + sr, 2))
    if E.get('music'):
        m = decode(os.path.join(base, E['music']), sr)
        n = min(len(m), len(mix)); mix[:n] += m[:n] * E.get('music_vol', 0.8)
    for fx in E.get('sfx', []) + auto_sfx:
        snd = decode(fx['file'] if 'file' in fx else os.path.join(base, 'assets', 'sfx', fx['sound'] + '.ogg'), sr)
        i = int(fx['at'] * sr)
        n = min(len(snd), len(mix) - i)
        if n > 0: mix[i:i + n] += snd[:n] * fx.get('vol', 0.7)
    mix = mix[:int(total * sr)]
    fo = int(fade_out * sr); mix[-fo:] *= np.linspace(1, 0, fo)[:, None]
    peak = np.max(np.abs(mix)) or 1
    if peak > 0.95: mix *= 0.95 / peak
    pcm = (mix * 32767).astype('<i2')
    with wave.open('/tmp/compose_audio.wav', 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(sr); w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', '/tmp/compose_video.mp4', '-i', '/tmp/compose_audio.wav', '-c:v', 'copy',
                    '-c:a', 'aac', '-b:a', '256k', '-af', 'loudnorm=I=-14:TP=-1.5', '-movflags', '+faststart', out], check=True)
    print('wrote', out)


def decode(path, sr):
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', path, '-f', 's16le', '-ac', '2', '-ar', str(sr), '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<i2').reshape(-1, 2).astype(float) / 32768


if __name__ == '__main__':
    main(*sys.argv[1:4])
