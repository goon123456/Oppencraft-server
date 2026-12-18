import numpy as np
from PIL import Image, ImageDraw, ImageFilter
RNG = np.random.default_rng(1945)

def noise(h, w, cell, seed=None, octaves=1):
    rng = np.random.default_rng(seed) if seed is not None else RNG
    out = np.zeros((h, w), np.float32); amp = 1.0; tot = 0
    for o in range(octaves):
        gh, gw = max(2, int(h / cell) + 2), max(2, int(w / cell) + 2)
        g = rng.random((gh, gw)).astype(np.float32)
        im = Image.fromarray((g * 255).astype(np.uint8)).resize((int(gw * cell), int(gh * cell)), Image.BICUBIC)
        a = np.asarray(im, np.float32)[:h, :w] / 255.0
        out += a * amp; tot += amp; amp *= 0.5; cell = max(1, cell / 2)
    return out / tot - 0.5

def col(c):
    return np.array(c, np.float32) / 255.0

def solid(h, w, c):
    a = np.zeros((h, w, 4), np.float32); a[..., :3] = col(c); a[..., 3] = 1; return a

def shade(a, m):
    a[..., :3] *= m[..., None]; return a

def edges(a, px=3, dark=0.78, light=1.10, top=True):
    h, w = a.shape[:2]
    y = np.arange(h)[:, None]; x = np.arange(w)[None, :]
    d = np.minimum(np.minimum(y, h - 1 - y), np.minimum(x, w - 1 - x)).astype(np.float32)
    m = 1 - (1 - dark) * np.clip(1 - d / px, 0, 1)
    if top:
        m = np.where(y < 2, m * light, m)
    a[..., :3] *= m[..., None]
    return a

def fabric(h, w, c, seed, folds=True, grime=0.0, vert=True):
    a = solid(h, w, c)
    n = 1 + 0.10 * noise(h, w, 6, seed) + 0.05 * noise(h, w, 2, seed + 1) + 0.03 * (np.random.default_rng(seed).random((h, w)) - 0.5)
    if folds:
        x = np.arange(w)[None, :]; y = np.arange(h)[:, None]
        wob = noise(h, w, 10, seed + 2) * 8
        f = np.sin((x + wob) / max(3.0, w / 3.3) * np.pi + seed) if vert else np.sin((y + wob) / 5.0 + seed)
        n = n + 0.06 * f
    if grime:
        y = np.arange(h)[:, None] / max(h - 1, 1)
        g = grime * np.clip(y ** 2 + 0.3 * noise(h, w, 5, seed + 3), 0, 1)
        n = n * (1 - 0.35 * g)
        a[..., 0] = a[..., 0] * (1 - 0.05 * g); a[..., 2] = a[..., 2] * (1 - 0.25 * g)
    return shade(a, n)

def rubber(h, w, c=(36, 36, 38), seed=0, sheen=True):
    a = solid(h, w, c)
    n = 1 + 0.12 * noise(h, w, 4, seed) + 0.06 * (np.random.default_rng(seed).random((h, w)) - 0.5)
    if sheen:
        y = np.arange(h)[:, None] / max(h - 1, 1)
        n = n + 0.45 * np.exp(-((y - 0.25) / 0.12) ** 2)
    return shade(a, n)

def metal(h, w, c, seed, scratches=12, cyl=False):
    a = solid(h, w, c)
    n = 1 + 0.07 * noise(h, w, 3, seed) + 0.05 * (np.random.default_rng(seed).random((h, w)) - 0.5)
    if cyl:
        x = (np.arange(w)[None, :] + 0.5) / w
        n = n * (0.72 + 0.45 * np.sin(x * np.pi) ** 0.7) + 0.25 * np.exp(-((x - 0.33) / 0.08) ** 2)
    a = shade(a, n)
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)); dr = ImageDraw.Draw(im)
    r = np.random.default_rng(seed + 9)
    for _ in range(scratches):
        x0, y0 = r.integers(0, w), r.integers(0, h); L = r.integers(2, 6)
        cc = tuple(int(v * 255 * 1.25) for v in np.clip(np.array(c, np.float32) / 255, 0, 0.8)); dr.line([(x0, y0), (x0 + L, y0 + r.integers(-1, 2))], fill=cc + (255,), width=1)
    return np.asarray(im, np.float32) / 255.0

def paste(dst, src, x, y):
    h, w = src.shape[:2]
    al = src[..., 3:4]
    dst[y:y + h, x:x + w, :3] = dst[y:y + h, x:x + w, :3] * (1 - al) + src[..., :3] * al
    dst[y:y + h, x:x + w, 3:4] = np.maximum(dst[y:y + h, x:x + w, 3:4], al)

def draw(a, fn):
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA')
    fn(ImageDraw.Draw(im), im)
    return np.asarray(im, np.float32) / 255.0

def trefoil(size, fg=(20, 20, 20), bg=(240, 200, 30), ss=4):
    S = size * ss
    im = Image.new('RGBA', (S, S), bg + (255,)); d = ImageDraw.Draw(im)
    c = S / 2; R = S * 0.46; r0 = S * 0.09
    for k in range(3):
        a0 = -90 + k * 120 - 30
        d.pieslice([c - R, c - R, c + R, c + R], a0, a0 + 60, fill=fg + (255,))
    d.ellipse([c - r0 * 1.9, c - r0 * 1.9, c + r0 * 1.9, c + r0 * 1.9], fill=bg + (255,))
    d.ellipse([c - r0, c - r0, c + r0, c + r0], fill=fg + (255,))
    return np.asarray(im.resize((size, size), Image.LANCZOS), np.float32) / 255.0

def to_img(a):
    return Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA')
