"""Procedural material painters (float RGBA arrays)."""
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

FONT_STENCIL = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
FONT_MONO = '/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf'


def noise(h, w, cell, seed, octaves=1):
    rng = np.random.default_rng(seed)
    out = np.zeros((h, w), np.float32); amp = 1.0; tot = 0.0
    for _ in range(octaves):
        gh, gw = max(2, int(h / cell) + 3), max(2, int(w / cell) + 3)
        g = rng.random((gh, gw)).astype(np.float32)
        im = Image.fromarray((g * 255).astype(np.uint8)).resize((int(gw * cell), int(gh * cell)), Image.BICUBIC)
        a = np.asarray(im, np.float32)[:h, :w] / 255.0
        out += a * amp; tot += amp; amp *= 0.5; cell = max(1.0, cell / 2)
    return out / tot - 0.5


def grain(h, w, seed, amt):
    return (np.random.default_rng(seed).random((h, w)).astype(np.float32) - 0.5) * amt


def col(c):
    return np.array(c, np.float32) / 255.0


def solid(h, w, c):
    a = np.zeros((h, w, 4), np.float32); a[..., :3] = col(c); a[..., 3] = 1; return a


def mul(a, m):
    a[..., :3] *= np.clip(m, 0, 3)[..., None]; return a


def lerp_col(a, c, t):
    """blend colour c into a by mask t"""
    t = np.clip(t, 0, 1)[..., None]
    a[..., :3] = a[..., :3] * (1 - t) + col(c) * t
    return a


def edge_dist(h, w):
    y = np.arange(h, dtype=np.float32)[:, None]; x = np.arange(w, dtype=np.float32)[None, :]
    return np.minimum(np.minimum(y, h - 1 - y), np.minimum(x, w - 1 - x))


def bevel(a, px, dark=0.72, light=1.12):
    """darkened rim with a thin bright lip on top/left (sells the 3D edge)"""
    h, w = a.shape[:2]
    d = edge_dist(h, w)
    m = 1 - (1 - dark) * np.clip(1 - d / px, 0, 1) ** 1.5
    y = np.arange(h)[:, None]; x = np.arange(w)[None, :]
    lip = ((y < max(1, px * 0.35)) | (x < max(1, px * 0.35))) & (d < px * 0.35)
    m = np.where(lip, light, m)
    return mul(a, m)


def seed_of(box, face):
    return (abs(hash((box.name or box.mat, face, box.pos))) % 100000)


# ---------------------------------------------------------------- materials
def painted_metal(face, W, H, box, S, base=(78, 86, 52), seed=0, chips=1.0, frost=True, streaks=True, rust=0.6):
    s = seed or seed_of(box, face)
    a = solid(H, W, base)
    n = 1 + 0.07 * noise(H, W, 18, s, 3) + grain(H, W, s + 1, 0.05)
    mul(a, n)
    # sun-faded blotches
    lerp_col(a, (104, 108, 74), np.clip(noise(H, W, 40, s + 2, 2) * 3, 0, 1) * 0.35)
    # vertical grime streaks running down from top
    if streaks and face not in ('top', 'bottom'):
        x = noise(1, W, 3, s + 3, 2)[0]
        st = np.clip(x * 4 - 0.2, 0, 1)[None, :] * np.linspace(1, 0.25, H)[:, None]
        st *= 0.6 + 0.4 * noise(H, W, 8, s + 4)[..., ] * 2
        lerp_col(a, (44, 40, 30), np.clip(st, 0, 1) * 0.55)
    # chipped paint near edges -> bare dark steel and rust
    d = edge_dist(H, W) / S
    chipmask = (noise(H, W, 2.5 * S / 4, s + 5, 3) + 0.5) - np.clip(d / 3.0, 0, 1) * 0.9
    chip = chipmask > 0.62 - 0.05 * chips
    chip |= (noise(H, W, 1.5 * S / 4, s + 6, 2) > 0.36 * (2 - chips)) & (np.random.default_rng(s).random((H, W)) > 0.5)
    rustm = chip & (noise(H, W, 4, s + 7) > -0.1)
    a = lerp_col(a, (58, 58, 60), chip.astype(np.float32) * 0.95)
    a = lerp_col(a, (112, 62, 30), rustm.astype(np.float32) * rust)
    # rust drip under chips
    if face not in ('top', 'bottom'):
        rr = np.asarray(Image.fromarray((rustm * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(3)), np.float32) / 255
        drip = np.zeros_like(rr)
        for k in range(1, int(2.5 * S)):
            drip[k:] = np.maximum(drip[k:], rr[:-k] * (1 - k / (2.5 * S)) * 0.55)
        drip *= (noise(1, W, 2, s + 8)[0] > 0.05)[None, :]
        lerp_col(a, (96, 54, 28), drip * 0.5)
    if frost and face == 'top':
        a = frost_layer(a, S, s)
    return a


def bare_steel(face, W, H, box, S, base=(70, 72, 74), seed=0):
    s = seed or seed_of(box, face)
    a = solid(H, W, base)
    mul(a, 1 + 0.08 * noise(H, W, 10, s, 3) + grain(H, W, s + 1, 0.06))
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA'); dr = ImageDraw.Draw(im)
    r = np.random.default_rng(s + 2)
    for _ in range(int(W * H / (S * S) * 0.4) + 2):
        x0, y0 = r.integers(0, W), r.integers(0, H); L = r.integers(S // 2, S * 2)
        ang = r.normal(0, 0.4)
        dr.line([(x0, y0), (x0 + L * np.cos(ang), y0 + L * np.sin(ang))], fill=(150, 150, 150, 255), width=1)
    a = np.asarray(im, np.float32) / 255
    lerp_col(a, (100, 58, 30), np.clip(noise(H, W, 6, s + 3, 2) * 4 - 0.9, 0, 1) * 0.8)
    return bevel(a, max(2, S // 2), 0.6, 1.25)


def wood(face, W, H, box, S, base=(120, 98, 70), seed=0):
    s = seed or seed_of(box, face)
    w_, h_, d_ = box.size
    # grain runs along the box's longest axis
    longest = int(np.argmax([w_, h_, d_]))
    along_u = {('top', 0): True, ('bottom', 0): True, ('front', 0): True, ('back', 0): True,
               ('top', 2): False, ('bottom', 2): False, ('left', 2): True, ('right', 2): True,
               ('front', 1): False, ('back', 1): False, ('left', 1): False, ('right', 1): False}.get((face, longest), True)
    hh, ww = (H, W) if along_u else (W, H)
    y = np.arange(hh, dtype=np.float32)[:, None]
    warp = noise(hh, ww, 30, s, 2) * 12 + noise(hh, ww, 6, s + 1) * 2
    rings = np.sin((y + warp) / (0.9 + 0.3 * S / 4) * 1.3)
    g = 1 + 0.10 * rings + 0.10 * noise(hh, ww, 14, s + 2, 2) + grain(hh, ww, s + 3, 0.05)
    a = mul(solid(hh, ww, base), g)
    # weathered grey
    lerp_col(a, (128, 124, 116), np.clip(noise(hh, ww, 20, s + 4, 2) * 2 + 0.45, 0, 1) * 0.6)
    # knots
    r = np.random.default_rng(s + 5)
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA'); dr = ImageDraw.Draw(im)
    for _ in range(int(r.random() < ww / (60.0 * S))):
        cx, cy = r.integers(0, ww), r.integers(0, hh); rx = max(2, S // 3)
        for k in range(3, 0, -1):
            dr.ellipse([cx - rx * k * 1.6, cy - rx * k * 0.55, cx + rx * k * 1.6, cy + rx * k * 0.55], outline=(88, 66, 44, 255))
        dr.ellipse([cx - rx, cy - rx * 0.6, cx + rx, cy + rx * 0.6], fill=(72, 54, 36, 255))
    a = np.asarray(im, np.float32) / 255
    if not along_u:
        a = np.ascontiguousarray(np.transpose(a, (1, 0, 2)))
    a = bevel(a, max(2, S // 2), 0.62, 1.08)
    if face == 'top':
        a = frost_layer(a, S, s, 0.8)
    return a


def frost_layer(a, S, s, amt=1.0):
    H, W = a.shape[:2]
    d = edge_dist(H, W) / S
    rim = np.clip(1 - d / 1.5, 0, 1) * 0.5
    speck = (np.random.default_rng(s + 40).random((H, W)) > 0.82).astype(np.float32) * 0.5
    soft = np.clip(noise(H, W, 3 * S, s + 41, 2) * 2.5 + 0.1, 0, 1) * 0.45
    f = np.clip((rim + soft) * (0.6 + 0.4 * (noise(H, W, S, s + 42) + 0.5)) + speck * soft * 2, 0, 0.85) * amt
    return lerp_col(a, (226, 230, 236), f)


def webbing(face, W, H, box, S, base=(176, 142, 48), seed=0):
    """woven cargo strap; weave runs along the strap's long direction"""
    s = seed or seed_of(box, face)
    a = solid(H, W, base)
    vertical = H > W
    y = np.arange(H)[:, None]; x = np.arange(W)[None, :]
    t = (y if vertical else x).astype(np.float32); c = (x if vertical else y).astype(np.float32)
    weave = 0.92 + 0.10 * (np.sin(t * 2.2) * np.sin(c * 2.2) > 0)
    ribs = 1 + 0.07 * np.sin(c * 1.6)
    mul(a, weave * ribs * (1 + 0.06 * noise(H, W, 8, s, 2)))
    # stitched border lines
    L = W if vertical else H
    for k in ((1, L - 2) if L >= 5 else ()):
        if vertical:
            a[(y[:, 0] % 3) != 0, k, :3] *= 0.72
        else:
            a[k, (x[0] % 3) != 0, :3] *= 0.72
    lerp_col(a, (60, 52, 34), np.clip(noise(H, W, 10, s + 1, 2) * 3, 0, 1) * 0.5)
    if face == 'top':
        a = frost_layer(a, S, s, 0.6)
    return a


def rubber(face, W, H, box, S, base=(30, 31, 33), seed=0):
    s = seed or seed_of(box, face)
    a = mul(solid(H, W, base), 1 + 0.15 * noise(H, W, 5, s, 2) + grain(H, W, s, 0.08))
    return bevel(a, max(1, S // 3), 0.7, 1.5)


def flat(c):
    def f(face, W, H, box, S):
        return bevel(solid(H, W, c), max(1, S // 3), 0.75, 1.2)
    return f


# ---------------------------------------------------------------- decal helpers
def text_layer(W, H, text, font_px, font=FONT_STENCIL, color=(225, 225, 210), anchor=(0.5, 0.5), rough=0.0, seed=0, rot=0, spacing=0, max_w=None):
    im = Image.new('L', (W, H), 0)
    dr = ImageDraw.Draw(im)
    while True:
        f = ImageFont.truetype(font, font_px)
        bb = dr.multiline_textbbox((0, 0), text, font=f, align='center', spacing=spacing)
        if max_w is None or bb[2] - bb[0] <= max_w or font_px < 6:
            break
        font_px -= 1
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    x = anchor[0] * W - tw / 2 - bb[0]; y = anchor[1] * H - th / 2 - bb[1]
    dr.multiline_text((x, y), text, font=f, fill=255, align='center', spacing=spacing)
    if rot:
        im = im.rotate(rot, resample=Image.BICUBIC, center=(anchor[0] * W, anchor[1] * H))
    m = np.asarray(im, np.float32) / 255
    if rough:
        m = m * np.clip(1 - rough * (noise(H, W, 2, seed, 2) + 0.5) * 1.6 + 0.4, 0, 1)
        m *= np.random.default_rng(seed).random((H, W)) > rough * 0.25
    return m, color


def apply(a, mask, color, opacity=1.0):
    return lerp_col(a, color, mask * opacity)
