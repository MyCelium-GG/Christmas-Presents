"""Minecraft-style UI drawing: bitmap font, vanilla tooltip, cursor. All output is RGBA PIL images."""
import os
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, 'assets')

COLORS = {'0': 0x000000, '1': 0x0000AA, '2': 0x00AA00, '3': 0x00AAAA, '4': 0xAA0000, '5': 0xAA00AA, '6': 0xFFAA00,
          '7': 0xAAAAAA, '8': 0x555555, '9': 0x5555FF, 'a': 0x55FF55, 'b': 0x55FFFF, 'c': 0xFF5555, 'd': 0xFF55FF,
          'e': 0xFFFF55, 'f': 0xFFFFFF}

_font = None


def font():
    global _font
    if _font is None:
        im = np.array(Image.open(os.path.join(A, 'ascii.png')).convert('RGBA'))
        glyphs, widths = {}, {}
        for c in range(256):
            gx, gy = (c % 16) * 8, (c // 16) * 8
            g = im[gy:gy + 8, gx:gx + 8, 3] > 0
            cols = np.where(g.any(0))[0]
            widths[c] = (cols.max() + 1) if len(cols) else 0
            glyphs[c] = g
        widths[32] = 4
        _font = (glyphs, widths)
    return _font


def parse(text):
    """'§eHello §7world' -> [(char, rgb, bold, italic)]"""
    out, color, bold, italic, i = [], 0xFFFFFF, False, False, 0
    while i < len(text):
        ch = text[i]
        if ch == '§' and i + 1 < len(text):
            k = text[i + 1].lower(); i += 2
            if k in COLORS: color, bold, italic = COLORS[k], False, False
            elif k == 'l': bold = True
            elif k == 'o': italic = True
            elif k == 'r': color, bold, italic = 0xFFFFFF, False, False
            continue
        out.append((ch, color, bold, italic)); i += 1
    return out


def text_width(text):
    glyphs, widths = font()
    w = 0
    for ch, _, bold, _ in parse(text):
        c = ord(ch) if ord(ch) < 256 else ord('?')
        w += widths[c] + 1 + (1 if bold else 0)
    return max(0, w - 1)


def draw_text(canvas, x, y, text, shadow=True):
    """canvas: float RGBA array in GUI texels (H, W, 4), straight alpha."""
    glyphs, widths = font()
    for pass_ in ((1, 0.25), (0, 1.0)) if shadow else ((0, 1.0),):
        off, mul = pass_
        cx = x
        for ch, color, bold, italic in parse(text):
            c = ord(ch) if ord(ch) < 256 else ord('?')
            g = glyphs[c]
            rgb = np.array([(color >> 16) & 255, (color >> 8) & 255, color & 255], float) * mul
            for b in ((0, 1) if bold else (0,)):
                for gy in range(8):
                    shear = int(round((7 - gy) * 0.25)) if italic else 0
                    for gx in range(8):
                        if g[gy, gx]:
                            px, py = cx + gx + b + off + shear, y + gy + off
                            if 0 <= px < canvas.shape[1] and 0 <= py < canvas.shape[0]:
                                canvas[py, px, :3] = rgb
                                canvas[py, px, 3] = 255
            cx += widths[c] + 1 + (1 if bold else 0)


def nine_slice(sprite, w, h, border, stretch_inner=False):
    s = np.array(sprite)
    H, W = s.shape[:2]
    out = np.zeros((h, w, 4), np.uint8)
    b = border

    def tile(src, tw, th, stretch):
        if tw <= 0 or th <= 0: return np.zeros((max(th, 0), max(tw, 0), 4), np.uint8)
        if stretch:
            return np.array(Image.fromarray(src).resize((tw, th), Image.NEAREST))
        reps_y = -(-th // src.shape[0]); reps_x = -(-tw // src.shape[1])
        return np.tile(src, (reps_y, reps_x, 1))[:th, :tw]

    iw, ih = w - 2 * b, h - 2 * b
    out[:b, :b] = s[:b, :b]; out[:b, w - b:] = s[:b, W - b:]
    out[h - b:, :b] = s[H - b:, :b]; out[h - b:, w - b:] = s[H - b:, W - b:]
    out[:b, b:w - b] = tile(s[:b, b:W - b], iw, b, False)
    out[h - b:, b:w - b] = tile(s[H - b:, b:W - b], iw, b, False)
    out[b:h - b, :b] = tile(s[b:H - b, :b], b, ih, False)
    out[b:h - b, w - b:] = tile(s[b:H - b, W - b:], b, ih, False)
    out[b:h - b, b:w - b] = tile(s[b:H - b, b:W - b], iw, ih, stretch_inner)
    return out


def over(dst, src, x, y):
    """Alpha-composite uint8 RGBA src onto float RGBA dst at (x, y)."""
    h, w = src.shape[:2]
    a = src[..., 3:4] / 255.0
    region = dst[y:y + h, x:x + w]
    region[..., :3] = src[..., :3] * a + region[..., :3] * (1 - a)
    region[..., 3:4] = 255 * (a + region[..., 3:4] / 255 * (1 - a))


def tooltip(lines, scale=4, item=None, item_size=0):
    """A vanilla tooltip with the given lines (first line is the title, a 2 texel gap after it).
    item: optional RGBA PIL image drawn left of the tooltip, item_size texels big."""
    widths = [text_width(l) for l in lines]
    w = max(widths) if widths else 0
    h = 8 + (len(lines) - 1) * 10 + (2 if len(lines) > 1 else 0)
    pad = 3 + 9
    ix = item_size + 6 if item is not None else 0
    W, H = ix + w + 2 * pad, max(h + 2 * pad, item_size)
    canvas = np.zeros((H, W, 4), float)
    if item is not None:
        im = np.array(item.convert('RGBA').resize((item_size, item_size), Image.NEAREST))
        over(canvas, im, 0, (H - item_size) // 2)
    bg = Image.open(os.path.join(A, 'tt_background.png')).convert('RGBA')
    fr = Image.open(os.path.join(A, 'tt_frame.png')).convert('RGBA')
    ty = (H - (h + 2 * pad)) // 2
    over(canvas, nine_slice(bg, w + 2 * pad, h + 2 * pad, 9), ix, ty)
    over(canvas, nine_slice(fr, w + 2 * pad, h + 2 * pad, 10, True), ix, ty)
    y = ty + pad
    for i, l in enumerate(lines):
        draw_text(canvas, ix + pad, y, l)
        y += 10 + (2 if i == 0 else 0)
    img = Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8), 'RGBA')
    return img.resize((W * scale, H * scale), Image.NEAREST)


def cursor(scale=3):
    """A plain arrow cursor (white, black outline)."""
    rows = ["X...........",
            "XX..........",
            "XWX.........",
            "XWWX........",
            "XWWWX.......",
            "XWWWWX......",
            "XWWWWWX.....",
            "XWWWWWWX....",
            "XWWWWWWWX...",
            "XWWWWWWWWX..",
            "XWWWWWXXXXX.",
            "XWWXWWX.....",
            "XWX.XWWX....",
            "XX..XWWX....",
            "X....XWWX...",
            ".....XWWX...",
            "......XX...."]
    a = np.zeros((len(rows), len(rows[0]), 4), np.uint8)
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c == 'X': a[y, x] = (0, 0, 0, 255)
            if c == 'W': a[y, x] = (255, 255, 255, 255)
    return Image.fromarray(a, 'RGBA').resize((a.shape[1] * scale, a.shape[0] * scale), Image.NEAREST)


if __name__ == '__main__':
    t = tooltip(['§eChristmas Presents', '§7Wrap gifts in presents', '§7you design yourself', '§9Fabric  Forge  NeoForge', '§9§oMyCelium'], 5)
    bg = Image.new('RGBA', (t.width + 80, t.height + 80), (70, 110, 150, 255))
    bg.alpha_composite(t, (40, 40)); bg.alpha_composite(cursor(), (60, 60))
    bg.save('/tmp/claude-1000/s/058766668284/scratchpad/edit/tooltip-test.png')
