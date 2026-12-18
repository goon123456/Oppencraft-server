import sys, json, math, numpy as np
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, '/home/claude/radtools')
from tex import *
PX = 8
TEX = 256
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
YEL = (226, 178, 36); DARK = (40, 40, 42)

def E(name, a, b):
    return dict(name=name, frm=a, to=b)

GEIGER = [
    E('case', (4, 1, 3), (12, 7, 13)),
    E('bezel', (5, 2.5, 2.5), (11, 6.5, 3)),
    E('knob', (5.5, 1.25, 2.25), (7, 2.25, 3)),
    E('switch', (9, 1.25, 2.4), (10.5, 2.25, 3)),
    E('post', (7.25, 7, 4.5), (8.75, 8.5, 5.5)),
    E('post', (7.25, 7, 10.5), (8.75, 8.5, 11.5)),
    E('grip', (7, 8.5, 3.5), (9, 10, 12.5)),
    E('probe', (12, 2, 4.5), (13.5, 3.5, 12)),
    E('probehead', (11.875, 1.75, 2.75), (13.625, 3.75, 4.5)),
    E('cable', (12.25, 2.25, 12), (13.25, 3.25, 14)),
    E('cable2', (9, 2.25, 13), (12.25, 3.25, 14)),
]
RADAWAY = [
    E('bag', (4, 2, 7), (12, 13, 9)),
    E('seal', (3.9, 12.6, 7.4), (12.1, 13.6, 8.6)),
    E('tab', (6.5, 13.6, 7.7), (9.5, 15.6, 8.3)),
    E('port', (7.25, 0.75, 7.4), (8.75, 2, 8.6)),
    E('tube', (7.6, -1.75, 7.7), (8.4, 0.75, 8.3)),
    E('edge', (3.7, 2, 7.5), (4, 12.6, 8.5)),
    E('edge', (12, 2, 7.5), (12.3, 12.6, 8.5)),
]

FACES = ['north', 'south', 'east', 'west', 'up', 'down']

def face_dims(e, f):
    (x0, y0, z0), (x1, y1, z1) = e['frm'], e['to']
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    return {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}[f]

def pack(elems):
    rects = {}; seen = {}
    items = []
    for i, e in enumerate(elems):
        for f in FACES:
            key = (e['name'], f)
            if key in seen: continue
            w, h = face_dims(e, f)
            pw, ph = max(1, math.ceil(w * PX)), max(1, math.ceil(h * PX))
            seen[key] = True; items.append((key, pw, ph))
    items.sort(key=lambda t: -t[2])
    x = y = rowh = 0
    for key, pw, ph in items:
        if x + pw > TEX: x = 0; y += rowh; rowh = 0
        rects[key] = (x, y, pw, ph); x += pw + 1; rowh = max(rowh, ph + 1)
    assert y + rowh <= TEX, 'texture full'
    return rects

def font(sz): return ImageFont.truetype(FONT, sz)

def paint_geiger(name, f, W, H, seed):
    if name == 'case':
        a = metal(H, W, YEL, seed, scratches=18)
        n = noise(H, W, 3, seed + 4)
        y = np.arange(H)[:, None]; x = np.arange(W)[None, :]
        de = np.minimum(np.minimum(y, H - 1 - y), np.minimum(x, W - 1 - x))
        chip = (de < 2) & (n > 0.2)
        a[chip, :3] = col((120, 118, 110)) * (1 + 0.2 * n[chip, None])
        if f == 'north':
            def g(d, im):
                for cx, cy in ((4, 4), (W - 5, 4), (4, H - 5), (W - 5, H - 5)):
                    d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(150, 150, 145, 255), outline=(60, 60, 55, 255))
                    d.line([(cx - 1, cy), (cx + 1, cy)], fill=(60, 60, 55, 255))
            a = draw(a, g)
        if f in ('east', 'west'):
            def g(d, im):
                d.rectangle([8, 10, W - 9, H - 10], fill=(30, 30, 30, 255))
                d.text((10, 12), 'CD V-700' if f == 'west' else 'RADIOLOGICAL', font=font(7), fill=(230, 225, 200, 255))
            a = draw(a, g)
            paste(a, trefoil(14, bg=(226, 178, 36)), W - 20, H - 18) if f == 'west' else None
        if f == 'south':
            a = draw(a, lambda d, im: (d.rectangle([W // 2 - 14, 10, W // 2 + 14, 30], fill=(205, 200, 185, 255), outline=(60, 60, 60, 255)),
                                       d.text((W // 2 - 12, 13), 'CIVIL\nDEFENSE', font=font(7), fill=(30, 30, 30, 255))))
        return edges(a, 3, 0.7)
    if name == 'bezel':
        a = metal(H, W, (50, 50, 50), seed, scratches=2)
        if f == 'north':
            def g(d, im):
                d.rectangle([0, 0, W - 1, H - 1], fill=(35, 35, 35, 255))
                d.rectangle([3, 3, W - 4, H - 4], fill=(236, 230, 205, 255))
                cx, cy, r = W / 2, H - 6, H - 11
                for a0, a1, c in ((-150, -110, (60, 160, 60)), (-110, -60, (230, 190, 30)), (-60, -30, (200, 40, 30))):
                    d.arc([cx - r, cy - r, cx + r, cy + r], a0, a1, fill=c + (255,), width=3)
                for k in range(11):
                    ang = math.radians(-150 + k * 12)
                    L = 4 if k % 5 == 0 else 2
                    d.line([(cx + (r - 4) * math.cos(ang), cy + (r - 4) * math.sin(ang)),
                            (cx + (r - 4 - L) * math.cos(ang), cy + (r - 4 - L) * math.sin(ang))], fill=(20, 20, 20, 255))
                ang = math.radians(-75)
                d.line([(cx, cy), (cx + (r - 2) * math.cos(ang), cy + (r - 2) * math.sin(ang))], fill=(170, 20, 20, 255), width=1)
                d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(20, 20, 20, 255))
                d.text((6, H - 12), 'mR/hr', font=font(6), fill=(40, 40, 40, 255))
            a = draw(a, g)
            y = np.arange(H)[:, None]; x = np.arange(W)[None, :]
            gl = np.exp(-(((x / W) + (y / H) * 0.7 - 0.45) / 0.06) ** 2) * 0.35
            a[3:H - 3, 3:W - 3, :3] += gl[3:H - 3, 3:W - 3, None]
        return a
    if name in ('knob', 'switch'):
        a = rubber(H, W, (25, 25, 25), seed)
        if f == 'north' and name == 'knob':
            a = draw(a, lambda d, im: d.line([(W // 2, 1), (W // 2, H // 2)], fill=(230, 230, 230, 255)))
        if name == 'switch':
            a = metal(H, W, (170, 170, 175), seed, scratches=0)
        return edges(a, 1)
    if name in ('post',):
        return edges(metal(H, W, (150, 150, 150), seed, scratches=1), 1)
    if name == 'grip':
        a = rubber(H, W, (32, 30, 28), seed)
        if f in ('up', 'east', 'west', 'down'):
            for i in range(0, W if f in ('up', 'down') else W, 3): pass
            if f in ('east', 'west'):
                a[:, ::4, :3] *= 0.6
            else:
                a[::4, :, :3] *= 0.6
        return edges(a, 1)
    if name == 'probe':
        a = metal(H, W, (175, 178, 182), seed, cyl=True, scratches=4)
        return edges(a, 1)
    if name == 'probehead':
        a = metal(H, W, (160, 162, 166), seed, cyl=True)
        if f == 'north':
            a = draw(a, lambda d, im: (d.ellipse([1, 1, W - 2, H - 2], fill=(25, 25, 25, 255)),
                                       d.ellipse([3, 3, W - 4, H - 4], fill=(70, 60, 50, 255))))
        return edges(a, 1)
    if name in ('cable', 'cable2'):
        a = rubber(H, W, (20, 20, 20), seed)
        return a
    raise KeyError(name)

def paint_radaway(name, f, W, H, seed):
    if name == 'bag':
        if f in ('north', 'south'):
            a = solid(H, W, (240, 128, 30))
            y = np.arange(H)[:, None] / (H - 1); x = np.arange(W)[None, :] / (W - 1)
            g = 0.75 + 0.45 * np.sin(x * np.pi) ** 0.6 - 0.15 * y
            a = shade(a, g + 0.04 * noise(H, W, 4, seed))
            a[: int(H * 0.12), :, :3] = a[: int(H * 0.12), :, :3] * 0.3 + col((235, 225, 215)) * 0.7
            a[int(H * 0.12), :, :3] *= 0.7
            gl = np.exp(-((x - 0.2) / 0.05) ** 2) * 0.5 + np.exp(-((x - 0.3) / 0.02) ** 2) * 0.35
            a[..., :3] += gl[..., None] * (1 - 0.6 * y)[..., None]
            def lab(d, im):
                lx0, ly0, lx1, ly1 = 5, int(H * 0.26), W - 9, int(H * 0.8)
                d.rectangle([lx0, ly0, lx1, ly1], fill=(245, 243, 236, 255), outline=(150, 150, 150, 255))
                d.rectangle([lx0, ly0, lx1, ly0 + 12], fill=(30, 90, 160, 255))
                d.text(((lx0 + lx1) / 2, ly0 + 6), 'RadAway', font=font(10), fill=(255, 255, 255, 255), anchor='mm')
                d.text(((lx0 + lx1) / 2, ly1 - 6), 'IV 1000 mL', font=font(7), fill=(40, 40, 40, 255), anchor='mm')
                for k in range(5):
                    yy = int(H * 0.15) + k * 6
                    d.line([(W - 6, yy), (W - 3, yy)], fill=(250, 250, 250, 255))
            a = draw(a, lab)
            paste(a, trefoil(17, bg=(245, 243, 236), fg=(200, 40, 30)), (5 + W - 9) // 2 - 8, int(H * 0.26) + 14)
            return edges(a, 2, 0.8)
        a = solid(H, W, (200, 95, 22)); a = shade(a, 0.8 + 0.1 * noise(H, W, 2, seed))
        return a
    if name in ('seal', 'edge'):
        a = solid(H, W, (232, 230, 224)); a = shade(a, 0.9 + 0.12 * noise(H, W, 2, seed))
        if name == 'seal' and f in ('north', 'south'):
            a[1::3, :, :3] *= 0.85
        return edges(a, 1, 0.85)
    if name == 'tab':
        a = solid(H, W, (232, 230, 224)); a = shade(a, 0.92 + 0.1 * noise(H, W, 2, seed))
        if f in ('north', 'south'):
            a = draw(a, lambda d, im: d.ellipse([W // 2 - 4, 3, W // 2 + 4, 10], fill=(0, 0, 0, 0), outline=(150, 150, 150, 255)))
        return a
    if name == 'port':
        a = solid(H, W, (90, 140, 200)); a = shade(a, 0.85 + 0.2 * noise(H, W, 2, seed))
        return edges(a, 1)
    if name == 'tube':
        a = solid(H, W, (215, 215, 210)); x = np.arange(W)[None, :] / max(W - 1, 1)
        return shade(a, 0.75 + 0.35 * np.sin(x * np.pi) + 0 * x)
    raise KeyError(name)

def build(elems, painter, ns_tex, out_png, display):
    rects = pack(elems)
    canvas = np.zeros((TEX, TEX, 4), np.float32)
    done = set()
    for i, e in enumerate(elems):
        for f in FACES:
            key = (e['name'], f)
            if key in done: continue
            done.add(key)
            x, y, pw, ph = rects[key]
            t = painter(e['name'], f, pw, ph, 100 + i * 13 + FACES.index(f))
            canvas[y:y + ph, x:x + pw] = np.clip(t, 0, 1)
    to_img(canvas).save(out_png)
    model = {'texture_size': [TEX // 16 * 1, TEX // 16 * 1], 'textures': {'0': ns_tex, 'particle': ns_tex}, 'elements': [], 'display': display}
    del model['texture_size']
    for e in elems:
        faces = {}
        for f in FACES:
            x, y, pw, ph = rects[(e['name'], f)]
            w, h = face_dims(e, f)
            faces[f] = {'uv': [round(x / 16, 4), round(y / 16, 4), round((x + w * PX) / 16, 4), round((y + h * PX) / 16, 4)], 'texture': '#0'}
        model['elements'].append({'name': e['name'], 'from': list(e['frm']), 'to': list(e['to']), 'faces': faces})
    return model, canvas, rects

DISPLAY_GEIGER = {
    'gui': {'rotation': [25, 200, 0], 'translation': [0, 0.5, 0], 'scale': [0.85, 0.85, 0.85]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.75, 0.75, 0.75]},
    'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1, 1, 1]},
    'thirdperson_righthand': {'rotation': [0, 180, 0], 'translation': [0, 1.5, -1], 'scale': [0.45, 0.45, 0.45]},
    'thirdperson_lefthand': {'rotation': [0, 180, 0], 'translation': [0, 1.5, -1], 'scale': [0.45, 0.45, 0.45]},
    'firstperson_righthand': {'rotation': [10, 120, 0], 'translation': [0, 5, 0], 'scale': [0.42, 0.42, 0.42]},
    'firstperson_lefthand': {'rotation': [10, -120, 0], 'translation': [0, 5, 0], 'scale': [0.42, 0.42, 0.42]},
}
DISPLAY_RADAWAY = {
    'gui': {'rotation': [10, 200, 0], 'translation': [0, 0, 0], 'scale': [0.95, 0.95, 0.95]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.8, 0.8, 0.8]},
    'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1, 1, 1]},
    'thirdperson_righthand': {'rotation': [0, 180, 0], 'translation': [0, 2, 0], 'scale': [0.45, 0.45, 0.45]},
    'thirdperson_lefthand': {'rotation': [0, 180, 0], 'translation': [0, 2, 0], 'scale': [0.45, 0.45, 0.45]},
    'firstperson_righthand': {'rotation': [0, 160, 10], 'translation': [1, 3, 0], 'scale': [0.45, 0.45, 0.45]},
    'firstperson_lefthand': {'rotation': [0, 200, -10], 'translation': [-1, 3, 0], 'scale': [0.45, 0.45, 0.45]},
}

def quads_from_model(model, canvas):
    import render3d as R
    q = []
    for el in model['elements']:
        (x0, y0, z0), (x1, y1, z1) = el['from'], el['to']
        def P(x, y, z): return np.array([x - 8, -(y - 8), -(z - 8)], float)
        corners = {
            'north': (P(x1, y1, z0), P(x0, y1, z0), P(x1, y0, z0), (0, 0, 1)),
            'south': (P(x0, y1, z1), P(x1, y1, z1), P(x0, y0, z1), (0, 0, -1)),
            'west': (P(x0, y1, z0), P(x0, y1, z1), P(x0, y0, z0), (-1, 0, 0)),
            'east': (P(x1, y1, z1), P(x1, y1, z0), P(x1, y0, z1), (1, 0, 0)),
            'up': (P(x0, y1, z0), P(x1, y1, z0), P(x0, y1, z1), (0, -1, 0)),
            'down': (P(x0, y0, z1), P(x1, y0, z1), P(x0, y0, z0), (0, 1, 0)),
        }
        for f, fd in el['faces'].items():
            p00, p10, p01, n = corners[f]
            u0, v0, u1, v1 = [c / 16 for c in fd['uv']]
            q.append((p00, p10, p01, np.array(n, float), (u0, v0, u1, v1), canvas))
    return q

if __name__ == '__main__':
    root = sys.argv[1]
    A = root + '/assets/oppencraft_radiation/'
    for elems, painter, name, disp in ((GEIGER, paint_geiger, 'geiger_counter', DISPLAY_GEIGER), (RADAWAY, paint_radaway, 'radaway', DISPLAY_RADAWAY)):
        model, canvas, rects = build(elems, painter, 'oppencraft_radiation:item/' + name + '_3d', A + 'textures/item/' + name + '_3d.png', disp)
        json.dump(model, open(A + 'models/item/' + name + '.json', 'w'), indent=1)
    print('ok')
