import sys, numpy as np
from PIL import Image, ImageDraw
import spec
from tex import *
S = 4
YEL = (228, 184, 38); BLK = (34, 34, 36); OLIVE = (92, 100, 62); TAPE = (118, 120, 118); SILVER = (196, 200, 204)

def band(a, y0, y1, c=(190, 196, 200), refl=True):
    h, w = a.shape[:2]; y0 = int(y0); y1 = int(y1)
    b = metal(y1 - y0, w, c, 77, scratches=0)
    if refl:
        b[..., :3] *= (1 + 0.25 * np.sin(np.arange(w)[None, :] / 3.0))[..., None]
    b[0, :, :3] *= 0.6; b[-1, :, :3] *= 0.6
    a[y0:y1] = b
    return a

def seam(a, x=None, y=None, c=(0.55,)):
    h, w = a.shape[:2]
    if x is not None:
        a[:, x, :3] *= 0.55; a[:, x + 1, :3] *= 1.12
        a[::3, x - 1, :3] *= 0.75
    if y is not None:
        a[y, :, :3] *= 0.55; a[y + 1, :, :3] *= 1.12
        a[y - 1, ::3, :3] *= 0.75
    return a

def face_tex(name, face, w, h, seed):
    W, H = w * S, h * S
    if name == 'hood':
        if face == 'bottom':
            return rubber(H, W, seed=seed, sheen=False)
        a = fabric(H, W, YEL, seed, folds=face != 'top')
        if face == 'front':
            a = draw(a, lambda d, im: d.rounded_rectangle([1, 2, W - 2, H - 5], radius=8, fill=BLK + (255,)))
            a[2:H - 4, 1:W - 1] = np.where(a[2:H - 4, 1:W - 1, :3].sum(-1, keepdims=True) < 0.4,
                                         rubber(H - 6, W - 2, seed=seed + 5), a[2:H - 4, 1:W - 1])
        if face in ('left', 'right'):
            a = seam(a, x=W // 2)
            a = draw(a, lambda d, im: (d.rectangle([W // 2 - 2, H - 7, W // 2 + 2, H - 3], fill=(40, 40, 40, 255)),
                                       d.line([(W // 2, H - 3), (W // 2 + 1, H)], fill=(220, 220, 210, 255))))
        if face == 'top':
            a = seam(a, x=W // 2)
        if face == 'back':
            a = seam(a, x=W // 2)
            a = band(a, H - 6, H - 3)
        return edges(a)
    if name == 'visor':
        if face != 'front':
            return rubber(H, W, seed=seed)
        a = solid(H, W, (30, 62, 70))
        y = np.arange(H)[:, None] / (H - 1); x = np.arange(W)[None, :] / (W - 1)
        g = 0.65 + 0.9 * (1 - y) ** 1.5
        a = shade(a, g + 0.05 * noise(H, W, 3, seed))
        streak = np.exp(-(((x * 0.9 + y * 0.6) - 0.35) / 0.06) ** 2) * 0.9 + np.exp(-(((x * 0.9 + y * 0.6) - 0.52) / 0.025) ** 2) * 0.6
        a[..., :3] = a[..., :3] + streak[..., None] * np.array([0.75, 0.9, 0.95])
        a[:2] = rubber(2, W, seed=1)[:]; a[-2:] = rubber(2, W, seed=2); a[:, :2] = rubber(H, 2, seed=3); a[:, -2:] = rubber(H, 2, seed=4)
        return a
    if name == 'snout':
        a = rubber(H, W, seed=seed)
        if face == 'front':
            def f(d, im):
                d.ellipse([1, 1, W - 2, H - 2], fill=(70, 72, 74, 255), outline=(20, 20, 20, 255))
                for i in range(3, W - 3, 2):
                    for j in range(3, H - 3, 2):
                        if (i - W / 2) ** 2 + (j - H / 2) ** 2 < (W / 2 - 3) ** 2:
                            d.point((i, j), fill=(12, 12, 12, 255))
            a = draw(a, f)
        return edges(a)
    if name == 'canister':
        a = metal(H, W, OLIVE, seed, scratches=4)
        if face not in ('front', 'back'):
            for yy in range(2, H, 3): a[yy, :, :3] *= 0.7; a[yy - 1, :, :3] *= 1.15
        if face == 'back':
            a = draw(a, lambda d, im: d.ellipse([2, 2, W - 3, H - 3], outline=(40, 44, 28, 255), width=1))
        return edges(a, 2)
    if name == 'cap':
        a = metal(H, W, (60, 64, 44), seed, scratches=0)
        if face == 'front':
            a = metal(H, W, (120, 122, 118), seed, scratches=0)
            def f(d, im):
                for i in range(1, W - 1, 2):
                    for j in range(1, H - 1, 2): d.point((i, j), fill=(20, 20, 20, 255))
            a = draw(a, f)
        return edges(a, 1)
    if name == 'torso':
        if face in ('top', 'bottom'):
            return edges(fabric(H, W, YEL, seed, folds=False))
        a = fabric(H, W, YEL, seed, grime=0.5)
        if face in ('front', 'back'):
            for sx in (W * 0.22, W * 0.78):
                sx = int(sx)
                a[:, sx - 3:sx + 3] = rubber(H, 6, (28, 28, 30), seed + sx, sheen=False)
                a[:, sx - 3, :3] *= 0.6; a[:, sx + 2, :3] *= 0.6
        if face == 'front':
            cx = W // 2
            a[:, cx - 2:cx + 2, :3] *= 0.82
            a[:, cx, :3] = col((60, 60, 60)); a[::2, cx + 1, :3] = col((150, 150, 150))
            tre = trefoil(10)
            paste(a, tre, int(W * 0.22) - 13, 6) if False else paste(a, tre, 4, 5)
            a = band(a, int(H * 0.55), int(H * 0.55) + 3)
        if face == 'back':
            a = band(a, int(H * 0.55), int(H * 0.55) + 3)
        if face in ('left', 'right'):
            a = band(a, int(H * 0.55), int(H * 0.55) + 3)
            a = seam(a, x=W // 2)
        return edges(a)
    if name == 'belt':
        a = rubber(H, W, (30, 30, 28), seed, sheen=False)
        for yy in (1, H - 2): a[yy, :, :3] = col((70, 70, 66))
        if face == 'front':
            cx = W // 2
            a = draw(a, lambda d, im: (d.rectangle([cx - 5, 0, cx + 5, H - 1], fill=(175, 178, 182, 255), outline=(60, 60, 60, 255)),
                                       d.rectangle([cx - 3, 2, cx + 3, H - 3], fill=(40, 40, 40, 255))))
        return edges(a, 1)
    if name == 'badge':
        a = metal(H, W, (150, 152, 150), seed, scratches=0)
        if face == 'front':
            a = solid(H, W, (235, 235, 228))
            a[0, :, :3] *= 0.6; a[-1, :, :3] *= 0.6; a[:, 0, :3] *= 0.6; a[:, -1, :3] *= 0.6
            paste(a, trefoil(6), 1, 1)
            a[8:11, 2:6, :3] = col((70, 120, 160))
        return a
    if name == 'tank_body':
        a = metal(H, W, OLIVE, seed, cyl=face in ('front', 'back', 'left', 'right'))
        if face in ('top', 'bottom'):
            return edges(metal(H, W, OLIVE, seed), 2)
        hb = np.zeros((4, W, 4), np.float32); hb[..., 3] = 1
        xs = np.arange(W)
        for j in range(4):
            stripe = ((xs + j) // 3) % 2 == 0
            hb[j, :, :3] = np.where(stripe[:, None], col((235, 190, 30)), col((25, 25, 25)))
        a[3:7] = a[3:7] * 0.2 + hb * 0.8
        for yy in (int(H * 0.45), int(H * 0.8)):
            a[yy:yy + 3] = rubber(3, W, (28, 28, 30), seed + yy, sheen=False)
        if face == 'back':
            paste(a, trefoil(8, bg=(225, 225, 220)), (W - 8) // 2, int(H * 0.55) + 2)
        return edges(a, 2)
    if name == 'tank_cap':
        a = metal(H, W, SILVER, seed, scratches=2, cyl=True)
        if face == 'top':
            a = draw(a, lambda d, im: d.ellipse([1, 1, W - 2, H - 2], fill=(150, 30, 25, 255), outline=(60, 10, 10, 255)))
        return edges(a, 1)
    if name == 'sleeve':
        if face == 'top':
            return edges(fabric(H, W, YEL, seed, folds=False))
        if face == 'bottom':
            return rubber(H, W, seed=seed)
        a = fabric(H, W, YEL, seed, grime=0.3)
        a = band(a, int(H * 0.18), int(H * 0.18) + 3)
        for k, yy in enumerate((int(H * 0.47),)):
            a[yy, :, :3] *= 0.7; a[yy + 1, :, :3] *= 1.08
        g0 = int(H * 0.8)
        a[g0:] = rubber(H - g0, W, (40, 42, 40), seed + 3)
        return edges(a)
    if name == 'cuff':
        a = metal(H, W, TAPE, seed, scratches=0)
        a[..., :3] *= (1 + 0.12 * noise(H, W, 2, seed))[..., None]
        return edges(a, 1)
    if name == 'boot':
        if face == 'top':
            return rubber(H, W, (20, 20, 20), seed, sheen=False)
        a = rubber(H, W, (58, 58, 56), seed)
        a[:4] = metal(4, W, TAPE, seed, scratches=0)
        a[3, :, :3] *= 0.6
        ys = int(H * 0.55)
        a[ys:ys + 3] = fabric(3, W, YEL, seed, folds=False)
        a[ys - 1, :, :3] *= 0.5; a[ys + 3, :, :3] *= 0.5
        return edges(a, 2)
    if name == 'sole':
        a = rubber(H, W, (30, 30, 30), seed, sheen=False)
        if face == 'bottom':
            for i in range(0, H, 3): a[i, :, :3] = col((50, 50, 50))
        elif face != 'top':
            a[:, ::3, :3] *= 1.6
        return a
    if name == 'waist':
        a = fabric(H, W, YEL, seed, folds=face not in ('top', 'bottom'))
        if face == 'front':
            cx = W // 2; a[:, cx - 1:cx + 1, :3] *= 0.7
        return edges(a)
    if name == 'leg':
        if face in ('top', 'bottom'):
            return edges(fabric(H, W, YEL, seed, folds=False))
        a = fabric(H, W, YEL, seed, grime=0.9)
        a = band(a, int(H * 0.72), int(H * 0.72) + 3)
        if face in ('left', 'right'):
            a = seam(a, x=W // 2)
        return edges(a)
    if name == 'knee':
        a = rubber(H, W, (40, 40, 40), seed)
        if face == 'front':
            for yy in range(3, H - 2, 3): a[yy, 2:-2, :3] *= 0.5
        return edges(a, 2)
    if name == 'pocket':
        a = fabric(H, W, (214, 168, 30), seed, folds=False)
        if face in ('right', 'left'):
            a[:H // 3, :, :3] *= 0.85; a[H // 3, :, :3] *= 0.55
            a[H // 3 - 2:H // 3, W // 2 - 2:W // 2 + 2, :3] = col((40, 40, 40))
        return edges(a, 2)
    raise KeyError(name)

def paint(boxes, tex_units=64, seed0=10):
    uv = spec.pack(boxes, tex_units)
    canvas = np.zeros((tex_units * S, tex_units * S, 4), np.float32)
    done = set()
    for i, b in enumerate(boxes):
        if b['mirror_of'] or b['name'] in done: continue
        done.add(b['name'])
        w, h, d = b['size']
        for k, (u0, v0, u1, v1) in spec.faces(*uv[b['name']], w, h, d).items():
            fw, fh = u1 - u0, v1 - v0
            if fw == 0 or fh == 0: continue
            t = face_tex(b['name'], k, fw, fh, seed0 + i * 7 + len(k))
            canvas[v0 * S:v1 * S, u0 * S:u1 * S] = np.clip(t, 0, 1)
    return canvas, uv

if __name__ == '__main__':
    out = sys.argv[1]
    for boxes, fn in ((spec.OUTER, 'hazmat_layer_1.png'), (spec.INNER, 'hazmat_layer_2.png')):
        c, uv = paint(boxes)
        to_img(c).save(out + '/' + fn)
    print('ok')
