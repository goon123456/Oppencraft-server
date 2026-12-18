import sys, math, numpy as np
from PIL import Image
import spec
S = 4
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], np.float32) / 16.0 - 0.47

def ramp(base, steps=(0.50, 0.66, 0.82, 1.0, 1.16, 1.32), cool=0.05):
    out = []
    n = len(steps)
    for i, k in enumerate(steps):
        t = (i - (n - 1) / 2) / n
        r, g, b = [c * k for c in base]
        out.append((min(255, r * (1 + cool * t * 2)), min(255, g), min(255, b * (1 - cool * t * 2))))
    return np.array(out, np.float32) / 255.0

COAT = ramp((98, 99, 92))
CROWN = ramp((104, 105, 101))
SHEEP = ramp((58, 55, 54), steps=(0.62, 0.82, 1.0, 1.22, 1.45, 1.7), cool=0.0)
OLIVE = ramp((104, 103, 72))
TROUSER = ramp((78, 80, 64))
LEATHER = ramp((104, 72, 48))
BRASS = ramp((160, 130, 70), steps=(0.45, 0.7, 1.0, 1.3, 1.6, 1.9))
BLACKL = ramp((42, 39, 37), steps=(0.5, 0.75, 1.0, 1.4, 1.9, 2.5), cool=0.02)
KIRZA = ramp((56, 54, 50), steps=(0.55, 0.78, 1.0, 1.25, 1.55, 1.9), cool=0.02)
SCARF = ramp((106, 106, 112), steps=(0.5, 0.72, 1.0, 1.3, 1.65, 2.0))
CRIMSON = np.array((140, 46, 44), np.float32) / 255
MUD = np.array((70, 58, 44), np.float32) / 255
FROST = np.array((214, 222, 228), np.float32) / 255

def grid(H, W):
    return np.mgrid[0:H, 0:W].astype(np.float32)

def snap(light, rmp):
    H, W = light.shape
    n = len(rmp)
    y, x = np.mgrid[0:H, 0:W]
    v = np.clip(light, 0, 1) * (n - 1)
    return paint_idx(np.round(v), rmp)

def paint_idx(idx, rmp):
    idx = np.clip(idx, 0, len(rmp) - 1).astype(int)
    a = np.zeros(idx.shape + (4,), np.float32)
    a[..., :3] = rmp[idx]
    a[..., 3] = 1
    return a

def tile(H, W, rows, brick=True, flip=True):
    t = np.array([[int(c) for c in r] for r in rows], np.float32)
    th, tw = t.shape
    out = np.zeros((H, W), np.float32)
    for y in range(H):
        ty = y // th
        off = (tw // 2) if (brick and ty % 2) else 0
        for x in range(W):
            tx = (x + off) // tw
            cx = (x + off) % tw
            if flip and (tx + ty) % 2:
                cx = tw - 1 - cx
            out[y, x] = t[y % th, cx]
    return out

CURL = ["2222322222",
        "2223432212",
        "2122322222",
        "2222222322",
        "2322212432",
        "3432222322",
        "2322122222"]
WEAVE = ["00000001",
         "00000010",
         "00200000",
         "00000000"]

def box_light(H, W, top=0.08, edge=0.10, bottom=0.10):
    y, x = grid(H, W)
    l = 0.58 + top * (1 - y / max(1, H - 1)) - bottom * (y / max(1, H - 1)) ** 2
    d = np.minimum(x, W - 1 - x)
    l -= edge * np.clip(1 - d / 3.0, 0, 1)
    return l

def round_light(H, W, amount=0.16):
    y, x = grid(H, W)
    u = (x + 0.5) / W
    return amount * (np.sin(u * math.pi) - 0.55)

def twill(H, W):
    y, x = grid(H, W)
    return np.where((x + y) % 4 == 0, -0.07, 0.0) + np.where((x * 3 + y) % 11 == 0, 0.06, 0.0)

def curls(H, W, ph=0.0):
    y, x = grid(H, W)
    a = np.sin(x * 1.25 + 2.2 * np.sin(y * 0.9 + ph)) * np.sin(y * 1.35 + 2.0 * np.sin(x * 0.8 + ph * 2))
    return 0.34 + 0.30 * a

def knit(H, W):
    y, x = grid(H, W)
    v = (y + np.abs((x % 4) - 1.5)) % 3
    return 0.42 + 0.16 * v - np.where(x % 4 == 0, 0.12, 0.0)

def pebble(H, W):
    y, x = grid(H, W)
    return np.where((x % 3 == 0) & (y % 3 == 0), 0.2, 0.0)

def px(a, x, y, c, alpha=1.0):
    H, W = a.shape[:2]
    if 0 <= x < W and 0 <= y < H:
        a[y, x, :3] = a[y, x, :3] * (1 - alpha) + np.asarray(c[:3]) * alpha
        a[y, x, 3] = 1

def hline(a, y, x0, x1, c, alpha=1.0):
    for x in range(x0, x1):
        px(a, x, y, c, alpha)

def vline(a, x, y0, y1, c, alpha=1.0):
    for y in range(y0, y1):
        px(a, x, y, c, alpha)

def dark(a, x0, y0, x1, y1, k):
    a[max(0, y0):y1, max(0, x0):x1, :3] *= k

def button(a, cx, cy):
    pat = [".ddd.",
           "dbhbd",
           "dbbbd",
           "dbbsd",
           ".ddd."]
    col = {'d': BRASS[0] * 0.7, 'b': BRASS[3], 'h': BRASS[5], 's': BRASS[1]}
    for j, row in enumerate(pat):
        for i, ch in enumerate(row):
            if ch != '.':
                px(a, cx - 2 + i, cy - 2 + j, col[ch])

def frost(a, seed, n, rows=None):
    H, W = a.shape[:2]
    rng = np.random.default_rng(seed)
    rows = rows or max(2, H // 5)
    for _ in range(n):
        x = int(rng.integers(0, W)); y = int(rng.integers(0, rows))
        px(a, x, y, FROST, 0.75)
        if rng.random() < 0.5:
            px(a, x + 1, y, FROST, 0.45)

def mud(a, seed, depth=7):
    H, W = a.shape[:2]
    rng = np.random.default_rng(seed)
    heights = [2, 2, 3, 4, 4, 3, 2, 2, 1, 2, 3, 5, 5, 4, 2, 1, 1, 2, 3, 3, 4, 2, 2, 1]
    o = int(rng.integers(0, len(heights)))
    for x in range(W):
        hh = min(depth, heights[(x + o) % len(heights)])
        for k in range(hh):
            px(a, x, H - 1 - k, MUD * (1.0 if k == hh - 1 else 0.78))

def wool(H, W, rmp=COAT, light=None, rnd=False):
    l = box_light(H, W) if light is None else light
    if rnd:
        l = l + round_light(H, W)
    n = len(rmp)
    idx = np.round(np.clip(l, 0, 1) * (n - 1))
    w = tile(H, W, WEAVE, brick=True, flip=False)
    idx = idx - (w == 1) + (w == 2)
    return paint_idx(idx, rmp)

def sheep(H, W, ph=0.0, lift=0.0):
    idx = tile(H, W, CURL)
    off = int(ph * 3) % 8
    idx = np.roll(idx, off, axis=1)
    if lift > 0.05:
        idx = idx + 1
    idx[0, :] += 1
    idx[-1, :] -= 1
    return paint_idx(idx, SHEEP)

def leather(H, W, rmp=BLACKL, creases=(), sheen=0.3):
    y, x = grid(H, W)
    l = 0.40 + 0.10 * (1 - y / max(1, H - 1)) + sheen * np.exp(-((y / max(1, H - 1) - 0.25) / 0.16) ** 2) * 0.5
    a = snap(l, rmp)
    for cy in creases:
        for xx in range(1, W - 1):
            yy = cy + (1 if W // 3 <= xx < 2 * W // 3 else 0)
            px(a, xx, yy, rmp[0]); px(a, xx, yy + 1, rmp[4], 0.6)
    return a

def clear(H, W):
    return np.zeros((H, W, 4), np.float32)

def star(a, cx, cy):
    pat = ["....b....",
           "...brb...",
           "bbbbrbbbb",
           ".brrrrrb.",
           "..brrrb..",
           "..brcrb..",
           ".brb.brb.",
           ".bb...bb."]
    for j, row in enumerate(pat):
        for i, ch in enumerate(row):
            if ch == 'b': px(a, cx - 4 + i, cy - 4 + j, BRASS[3] if j < 4 else BRASS[2])
            if ch == 'r': px(a, cx - 4 + i, cy - 4 + j, CRIMSON * (1.15 if j < 4 else 0.9))
            if ch == 'c': px(a, cx - 4 + i, cy - 4 + j, BRASS[1])

def face_tex(name, face, w, h, seed):
    W, H = w * S, h * S
    if name == 'crown':
        if face == 'bottom':
            return clear(H, W)
        a = wool(H, W, CROWN)
        if face == 'top':
            return a
        vline(a, W // 2, 0, H, CROWN[1]); vline(a, W // 2 + 1, 0, H, CROWN[4], 0.5)
        if face == 'front':
            a[S * 3:] = 0
        else:
            a[H - 5:] = sheep(5, W, seed)
            hline(a, H - 6, 0, W, CROWN[0])
        return a
    if name == 'cap':
        if face == 'bottom':
            return clear(H, W)
        a = wool(H, W, CROWN, light=np.full((H, W), 0.62 if face == 'top' else 0.52))
        if face == 'top':
            vline(a, W // 2, 0, H, CROWN[1]); hline(a, H // 2, 0, W, CROWN[1])
            for d in range(-1, 2):
                for e in range(-1, 2):
                    px(a, W // 2 + d, H // 2 + e, CROWN[0] if (d or e) else CROWN[2])
            frost(a, seed, 14, rows=H)
        return a
    if name == 'front_flap':
        a = sheep(H, W, 1.0, lift=0.04)
        if face == 'front':
            star(a, W // 2, H // 2 + 1)
        if face in ('front', 'top'):
            frost(a, seed, 7, rows=3)
        return a
    if name in ('ear', 'ear_tip', 'back_flap'):
        a = sheep(H, W, 2.0 + len(name))
        if name == 'ear_tip' and face in ('right',):
            vline(a, W // 2, 1, H, (0.03, 0.03, 0.03)); px(a, W // 2 + 1, H - 1, (0.03, 0.03, 0.03))
        if name == 'back_flap' and face == 'back':
            frost(a, seed, 4, rows=2)
        return a
    if name == 'scarf':
        if face in ('top', 'bottom'):
            return snap(np.full((H, W), 0.3), SCARF)
        a = snap(knit(H, W), SCARF)
        hline(a, H // 2, 0, W, SCARF[0])
        if face == 'front':
            frost(a, seed, 5, rows=3)
        return a
    if name == 'torso':
        if face == 'bottom':
            return snap(np.full((H, W), 0.2), COAT)
        if face == 'top':
            a = snap(knit(H, W) - 0.05, SCARF)
            a[:, :5] = sheep(H, 5, 3.0); a[:, -5:] = sheep(H, 5, 4.0)
            return a
        l = box_light(H, W, top=0.0, bottom=0.0, edge=0.12)
        l[:10] += 0.07
        a = wool(H, W, COAT, light=l)
        if face == 'front':
            a[:6] = sheep(6, W, 5.0)
        a[33:37] = snap(np.full((4, W), 0.5) + np.linspace(0.12, -0.1, 4)[:, None], LEATHER)
        hline(a, 32, 0, W, COAT[0]); hline(a, 37, 0, W, COAT[0])
        hline(a, 38, 0, W, COAT[1], 0.6)
        if face == 'front':
            vline(a, W // 2 + 10, 6, H, COAT[0]); vline(a, W // 2 + 11, 6, H, COAT[4], 0.5)
            for by in (16, 22, 28):
                button(a, W // 2 - 7, by); button(a, W // 2 + 7, by)
        if face == 'back':
            vline(a, W // 2, 0, H, COAT[1]); vline(a, W // 2 + 1, 0, H, COAT[4], 0.4)
            for k in range(4):
                px(a, 8 + k * 2, 20 + (k % 2), (0.05, 0.05, 0.05))
        return a
    if name.startswith('collar'):
        a = sheep(H, W, 6.0 + len(name), lift=0.03)
        if face in ('top', 'front', 'back'):
            frost(a, seed, 3 if name != 'collar_c' else 1, rows=2)
        return a
    if name == 'belt':
        y, x = grid(H, W)
        a = snap(0.52 + 0.14 * (1 - y / (H - 1)) - 0.16 * (y / (H - 1)), LEATHER)
        if face == 'front':
            for xx in range(W // 2 - 4, W // 2 + 4):
                for yy in range(H):
                    edge = xx in (W // 2 - 4, W // 2 + 3) or yy in (0, H - 1)
                    px(a, xx, yy, BRASS[1] if edge else BRASS[3])
            px(a, W // 2 - 1, 1, BRASS[5]); px(a, W // 2, 2, CRIMSON); px(a, W // 2 - 1, 2, CRIMSON)
            for hx in (W // 2 + 7, W // 2 + 10):
                px(a, hx, H // 2, LEATHER[0])
        return a
    if name == 'skirt':
        if face == 'bottom':
            return clear(H, W)
        if face == 'top':
            return snap(np.full((H, W), 0.35), COAT)
        y, x = grid(H, W)
        l = box_light(H, W, top=0.0, bottom=0.0, edge=0.0)
        l[H - 9:] -= 0.1
        l += 0.07 * np.sin(x / W * math.pi * (3 if face in ('front', 'back') else 2) + 0.6)
        a = wool(H, W, COAT, light=l)
        if face == 'left':
            dark(a, 0, 0, W, H, 0.6)
            return a
        if face == 'front':
            for by in (5, 13):
                button(a, 11, by)
            for k in range(11):
                px(a, 2 + k // 2, 9 + k, COAT[0]); px(a, 3 + k // 2, 9 + k, COAT[1]); px(a, 4 + k // 2, 9 + k, COAT[1], 0.6)
        if face == 'back':
            a[3:7, 0:12] = snap(np.full((4, 12), 0.66), COAT); hline(a, 2, 0, 12, COAT[0]); hline(a, 7, 0, 12, COAT[0])
            vline(a, 12, 2, 8, COAT[0])
            button(a, 9, 5)
        mud(a, seed, depth=8)
        for xx, n in ((3, 1), (4, 2), (9, 1), (15, 1), (16, 2), (17, 1)):
            if xx < W:
                a[H - n:, xx] = 0
        return a
    if name == 'sleeve':
        if face == 'bottom':
            return snap(np.full((H, W), 0.15), COAT)
        if face == 'top':
            a = wool(H, W, COAT, light=np.full((H, W), 0.68))
            frost(a, seed, 10, rows=H)
            return a
        l = np.full((H, W), 0.6, np.float32)
        if face == 'back':
            y, x = grid(H, W)
            l += 0.10 * np.exp(-(((y - H * 0.55) / 5.0) ** 2 + ((x - W / 2) / 7.0) ** 2))
        a = wool(H, W, COAT, light=l, rnd=True)
        hline(a, H - 5, 0, W, COAT[1])
        for xx in range(0, W, 3):
            px(a, xx, H - 1, COAT[0]); px(a, xx + 1, H - 1, COAT[5], 0.5)
        return a
    if name == 'board':
        a = snap(np.full((H, W), 0.55), OLIVE)
        if face == 'top':
            a[0, :, :3] = CRIMSON; a[-1, :, :3] = CRIMSON; a[:, 0, :3] = CRIMSON; a[:, -1, :3] = CRIMSON
            for d in range(2):
                for e in range(2):
                    px(a, W - 4 + d, H // 2 - 1 + e, BRASS[3 - d - e + 1])
        elif face != 'bottom':
            a[..., :3] = CRIMSON * 0.85
        return a
    if name == 'glove':
        a = leather(H, W, BLACKL, creases=(5,) if face in ('front', 'back') else ())
        if face not in ('top', 'bottom'):
            a[:2] = sheep(2, W, 9.0, lift=0.1)
            for xx in range(2, W - 1, 4):
                vline(a, xx, H - 5, H - 1, BLACKL[0])
            hline(a, H - 1, 0, W, BLACKL[3], 0.7)
        return a
    if name == 'shaft':
        if face == 'top':
            return snap(np.full((H, W), 0.2), KIRZA)
        if face == 'bottom':
            return clear(H, W)
        l = 0.46 + round_light(H, W, 0.22) + pebble(H, W)
        a = snap(l, KIRZA)
        hline(a, 0, 0, W, KIRZA[4]); hline(a, 1, 0, W, KIRZA[0])
        if face == 'back':
            vline(a, W // 2, 2, H, KIRZA[0])
        for cy in (H - 9, H - 6):
            for xx in range(2, W - 2):
                dip = 1 if W // 3 <= xx < 2 * W // 3 else 0
                px(a, xx, cy + dip, KIRZA[0]); px(a, xx, cy + 1 + dip, KIRZA[3])
        return a
    if name == 'foot':
        if face == 'bottom':
            a = snap(np.full((H, W), 0.25), KIRZA)
            for yy in range(2, H - 8, 3):
                hline(a, yy, 2, W - 2, KIRZA[0])
            a[H - 8:, 2:W - 2, :3] *= 0.7
            return a
        if face == 'top':
            a = leather(H, W, BLACKL, sheen=0.0)
            y, x = grid(H, W)
            toe = (y < 9)
            a[toe] = snap(0.5 - 0.02 * y + 0.0 * x, BLACKL)[toe]
            for sx, sy in ((5, 3), (6, 3), (11, 5), (12, 4), (8, 6)):
                px(a, sx, sy, (0.36, 0.33, 0.30), 0.8)
            hline(a, 9, 1, W - 1, BLACKL[0])
            return a
        a = leather(H, W, BLACKL, sheen=0.5)
        a[H - 3:] = snap(np.full((3, W), 0.3), KIRZA)
        hline(a, H - 4, 0, W, (0.03, 0.03, 0.03))
        for xx in range(0, W, 2):
            px(a, xx, H - 5, BLACKL[4], 0.8)
        if face == 'front':
            for sx, sy in ((4, 1), (5, 1), (9, 2), (14, 1), (13, 2)):
                px(a, sx, sy, (0.36, 0.33, 0.30), 0.8)
        rng = np.random.default_rng(seed)
        for xx in range(W):
            if rng.random() < 0.55:
                px(a, xx, H - 1 - int(rng.integers(0, 3)), MUD, 0.85)
        return a
    if name in ('waist', 'leg'):
        if face in ('top', 'bottom'):
            return clear(H, W)
        y, x = grid(H, W)
        l = box_light(H, W, top=0.04, bottom=0.0)
        if name == 'leg':
            l -= 0.10 * np.clip((y - H * 0.55) / (H * 0.45), 0, 1)
            if face == 'front':
                l += 0.13 * np.exp(-(((y - H * 0.42) / 4.0) ** 2 + ((x - W / 2) / 5.0) ** 2))
        a = wool(H, W, TROUSER, light=l)
        if name == 'leg' and face in ('front', 'back'):
            vline(a, W // 2, 0, H, TROUSER[5], 0.45)
        if name == 'waist' and face == 'front':
            vline(a, W // 2, 4, H, TROUSER[0])
            button(a, W // 2 + 3, 3)
        return a
    raise KeyError(name)

def paint(boxes, path):
    uv = spec.pack(boxes)
    tex = np.zeros((spec.TEX * S, spec.TEX * S, 4), np.float32)
    done = set()
    for i, b in enumerate(boxes):
        if b['mirror_of'] or b['name'] in done:
            continue
        done.add(b['name'])
        w, h, d = b['size']
        u, v = uv[b['name']]
        for k, (u0, v0, u1, v1) in spec.faces(u, v, w, h, d).items():
            ft = face_tex(b['name'], k, u1 - u0, v1 - v0, 100 + i * 7 + len(k))
            tex[v0 * S:v1 * S, u0 * S:u1 * S] = ft
    Image.fromarray((np.clip(tex, 0, 1) * 255).astype(np.uint8), 'RGBA').save(path)

if __name__ == '__main__':
    out = sys.argv[1]
    paint(spec.OUTER, out + '/winter_layer_1.png')
    paint(spec.INNER, out + '/winter_layer_2.png')
    print('ok')
