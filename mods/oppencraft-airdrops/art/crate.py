"""Airdrop supply crate: geometry + textures.  Ground is y=24 (model units, y down)."""
import numpy as np
from PIL import Image, ImageDraw
import boxmodel as bm
import paint as P

S = 6            # texels per model unit
TW, TH = 256, 256
FLIP = {}        # face -> True if decal must be mirrored (set after in-game check)

parts = [
    bm.Part('pallet'),
    bm.Part('body'),
    bm.Part('lid', pivot=(0, 4, 13.5)),
    bm.Part('straps'),
    bm.Part('lockbox'),
    bm.Part('light'),
    bm.Part('cargo'),
]

B = bm.Box
boxes = []
# ---- pallet
for x0 in (-13, -2, 9):
    boxes.append(B('pallet', (x0, 21, -14), (4, 3, 28), 'wood', name='skid%d' % x0))
for i, z0 in enumerate((-14, -8.25, -2.5, 3.25, 9)):
    boxes.append(B('pallet', (-14, 20, z0), (28, 1, 5), 'wood', name='deck%d' % i))
# ---- body
boxes.append(B('body', (-13, 4, -13), (26, 16, 26), 'olive', name='shell'))
for xs in (-13.5, 10.5):
    for zs in (-13.5, 10.5):
        boxes.append(B('body', (xs, 3, zs), (3, 17, 3), 'olive_dark', name='post%g_%g' % (xs, zs)))
boxes.append(B('body', (-13.4, 18, -13.4), (26.8, 2, 26.8), 'olive_dark', name='rim'))
boxes.append(B('body', (-13.3, 11, -13.3), (26.6, 1.2, 26.6), 'olive_dark', name='rib'))
for sx in (-1, 1):  # side handles (+-x)
    bx = -14.8 if sx < 0 else 13.8
    boxes.append(B('body', (bx, 8.5, -4), (1, 1, 8), 'steel', name='handle%d' % sx))
    for hz in (-4.6, 3.6):
        boxes.append(B('body', (-14.8 if sx < 0 else 13, 8.5, hz), (1.8, 1, 1), 'steel', name='hpost%d_%g' % (sx, hz)))
boxes.append(B('body', (-4, 8.5, 13.8), (8, 1, 1), 'steel', name='handleback'))
for hx in (-4.6, 3.6):
    boxes.append(B('body', (hx, 8.5, 13), (1, 1, 1.8), 'steel', name='hpostb%g' % hx))
for hx in (-9, -1.5, 6):  # back hinges
    boxes.append(B('body', (hx, 2.6, 13.3), (3, 2, 1.2), 'steel', name='hinge%g' % hx))
for lx in (-7.4, 5):  # front latches
    boxes.append(B('body', (lx, 2.4, -14.1), (2.4, 4.6, 1), 'steel', name='latch%g' % lx))
# ---- lid (relative to hinge pivot at (0,4,13.5))
boxes.append(B('lid', (-13.5, -2, -27), (27, 2, 27), 'olive', name='lid'))
boxes.append(B('lid', (-10, -2.3, -23.5), (20, 0.3, 20), 'vs17', name='panel'))
for rx in (-12.5, 11):
    for rz in (-26, -2.5):
        boxes.append(B('lid', (rx, -2.6, rz), (1.5, 0.6, 1.5), 'steel', name='ring%g_%g' % (rx, rz)))
# ---- straps (two each way), with ratchet buckles
for k, c in enumerate((-10.4, 8)):
    # along x
    boxes.append(B('straps', (-13.9, 1.3, c), (27.8, 0.4, 2.4), 'strap', name='sxt%d' % k))
    boxes.append(B('straps', (-13.9, 1.7, c), (0.4, 18.3, 2.4), 'strap', name='sxl%d' % k))
    boxes.append(B('straps', (13.5, 1.7, c), (0.4, 18.3, 2.4), 'strap', name='sxr%d' % k))
    boxes.append(B('straps', (13.9, 13, c - 0.3), (0.8, 3.2, 3.0), 'steel', name='bx%d' % k))
    # along z (sits slightly higher where they cross)
    boxes.append(B('straps', (c, 0.9, -14.3), (2.4, 0.4, 28.6), 'strap', name='szt%d' % k))
    boxes.append(B('straps', (c, 1.3, -14.3), (2.4, 18.7, 0.4), 'strap', name='szf%d' % k))
    boxes.append(B('straps', (c, 1.3, 13.9), (2.4, 18.7, 0.4), 'strap', name='szb%d' % k))
    boxes.append(B('straps', (c - 0.3, 13, 14.3), (3.0, 3.2, 0.8), 'steel', name='bz%d' % k))
# ---- cargo visible when the lid is open (sits in the shell's top, hidden by the closed lid)
boxes.append(B('cargo', (-11, 3.2, -11), (7, 1.0, 9), 'ammo', name='ammo1'))
boxes.append(B('cargo', (-11, 3.2, -1), (7, 1.0, 9), 'ammo', name='ammo2'))
boxes.append(B('cargo', (-2.5, 2.8, -11), (13, 1.4, 10), 'bundle', name='bundle'))
boxes.append(B('cargo', (-2.5, 3.0, 1), (6, 1.2, 9), 'medkit', name='medkit'))
boxes.append(B('cargo', (5, 3.1, 1), (6, 1.1, 9), 'ammo', name='ammo3'))
# ---- electronic lock box with antenna
boxes.append(B('lockbox', (-4, 4.6, -15), (8, 7.5, 2), 'lockbox', name='lockbox'))
boxes.append(B('lockbox', (-3.4, 12.1, -14.6), (6.8, 1, 1.4), 'steel', name='lockfoot'))
boxes.append(B('lockbox', (1.6, 3.4, -14.6), (1.4, 1.2, 1.4), 'rubber', name='antbase'))
boxes.append(B('lockbox', (2.0, -3.4, -14.2), (0.6, 6.8, 0.6), 'rubber', name='antenna'))
boxes.append(B('lockbox', (-4.6, 7, -14.4), (0.6, 6, 0.6), 'rubber', name='cable'))
boxes.append(B('light', (-3.3, 3.7, -14.3), (1.6, 0.9, 1.0), 'lens', name='lamp'))


# ---------------------------------------------------------------- materials
def olive(face, W, H, box):
    if box.name == 'shell' and face == 'top':   # inside of the crate (seen when the lid is open)
        a = P.solid(H, W, (34, 36, 28))
        P.mul(a, 1 + 0.1 * P.noise(H, W, 6, 3, 2) + 0.12 * (np.sin(np.arange(W)[None, :] / S * 2.5) > 0.6))
        return P.bevel(a, 2 * S, 0.5, 1.0)
    return P.painted_metal(face, W, H, box, S, base=(76, 84, 50))


def ammo(face, W, H, box):
    a = P.painted_metal(face, W, H, box, S, base=(70, 78, 44), frost=False, streaks=False, chips=0.6)
    a = P.bevel(a, S // 2, 0.6, 1.25)
    if face == 'top':
        m, c = P.text_layer(W, H, '7.62 MM', int(1.0 * S), color=(220, 200, 80), anchor=(0.5, 0.5), rough=0.2, seed=5, max_w=W - S, rot=90)
        P.apply(a, m, c, 0.9)
    return a


def bundle(face, W, H, box):
    a = P.solid(H, W, (120, 108, 78))
    P.mul(a, 1 + 0.12 * P.noise(H, W, 5, 8, 3) + P.grain(H, W, 9, 0.06))
    a = P.bevel(a, S, 0.65, 1.1)
    if face == 'top':
        for fx in (0.3, 0.7):
            x = int(fx * W); a[:, x - S // 2:x + S // 2, :3] = P.col((40, 40, 36))
    return a


def medkit(face, W, H, box):
    a = P.solid(H, W, (196, 196, 186))
    P.mul(a, 1 + 0.06 * P.noise(H, W, 6, 9, 2))
    a = P.bevel(a, S // 2, 0.6, 1.1)
    if face == 'top':
        cx, cy, r = W // 2, H // 2, int(1.6 * S)
        a[cy - r:cy + r, cx - r // 3:cx + r // 3, :3] = P.col((170, 30, 30))
        a[cy - r // 3:cy + r // 3, cx - r:cx + r, :3] = P.col((170, 30, 30))
    return a


def olive_dark(face, W, H, box):
    a = P.painted_metal(face, W, H, box, S, base=(62, 68, 42), chips=1.6, streaks=False)
    return P.bevel(a, S, 0.7, 1.18)


def steel(face, W, H, box):
    return P.bare_steel(face, W, H, box, S)


def wood(face, W, H, box):
    a = P.wood(face, W, H, box, S)
    if face == 'top' and box.name.startswith('deck'):  # nail heads over each skid
        a = P.draw_nails(a, S, box) if hasattr(P, 'draw_nails') else a
    return a


def strap(face, W, H, box):
    return P.webbing(face, W, H, box, S)


def vs17(face, W, H, box):
    a = P.solid(H, W, (232, 96, 30))
    P.mul(a, 1 + 0.08 * P.noise(H, W, 14, 77, 3) + P.grain(H, W, 3, 0.05))
    # stitched hem + grommets, faded, frosted
    a = P.bevel(a, S, 0.75, 1.0)
    P.lerp_col(a, (190, 150, 120), np.clip(P.noise(H, W, 30, 78, 2) * 2 + 0.2, 0, 1) * 0.35)
    im = P.Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA'); dr = ImageDraw.Draw(im)
    for gx in (S, W - 2 * S):
        for gy in (S, H - 2 * S):
            dr.ellipse([gx, gy, gx + S, gy + S], fill=(160, 160, 150, 255), outline=(60, 60, 60, 255))
    a = np.asarray(im, np.float32) / 255
    a = P.frost_layer(a, S, 79, 0.55)
    return a


def rubber(face, W, H, box):
    return P.rubber(face, W, H, box, S)


def lens(face, W, H, box):
    a = P.solid(H, W, (240, 240, 240))
    y = np.arange(H)[:, None] / max(1, H - 1)
    P.mul(a, 0.85 + 0.3 * np.exp(-((y - 0.3) / 0.25) ** 2) + 0 * y)
    return P.bevel(a, max(1, S // 3), 0.6, 1.0)


def lockbox(face, W, H, box):
    a = P.solid(H, W, (46, 48, 46))
    P.mul(a, 1 + 0.08 * P.noise(H, W, 8, 5, 3) + P.grain(H, W, 6, 0.05))
    a = P.bevel(a, S // 2, 0.55, 1.4)
    if face != 'front':
        return a
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA'); dr = ImageDraw.Draw(im)
    # hazard border
    bw = int(0.7 * S)
    stripe = Image.new('RGBA', (W, H), (0, 0, 0, 0)); sd = ImageDraw.Draw(stripe)
    for k in range(-H, W + H, 2 * S):
        sd.polygon([(k, 0), (k + S, 0), (k + S - H, H), (k - H, H)], fill=(20, 20, 20, 255))
    yel = Image.new('RGBA', (W, H), (214, 170, 40, 255)); yel.alpha_composite(stripe)
    mask = Image.new('L', (W, H), 0); md = ImageDraw.Draw(mask)
    md.rectangle([0, 0, W - 1, H - 1], fill=255); md.rectangle([bw, bw, W - 1 - bw, H - 1 - bw], fill=0)
    im.paste(yel, (0, 0), mask)
    # screen
    sx0, sy0, sx1, sy1 = int(1.2 * S), int(1.2 * S), W - int(1.2 * S), int(3.6 * S)
    dr.rectangle([sx0 - 2, sy0 - 2, sx1 + 2, sy1 + 2], fill=(18, 18, 18, 255))
    dr.rectangle([sx0, sy0, sx1, sy1], fill=(14, 34, 20, 255))
    for yy in range(sy0, sy1, 2):
        dr.line([(sx0, yy), (sx1, yy)], fill=(10, 26, 16, 255))
    f = P.ImageFont.truetype(P.FONT_MONO, int(1.1 * S))
    dr.text(((sx0 + sx1) / 2, (sy0 + sy1) / 2 - 0.45 * S), 'LOCKED', font=f, fill=(90, 220, 120, 255), anchor='mm')
    f2 = P.ImageFont.truetype(P.FONT_MONO, int(0.8 * S))
    dr.text(((sx0 + sx1) / 2, (sy0 + sy1) / 2 + 0.6 * S), '-- : --', font=f2, fill=(70, 180, 100, 255), anchor='mm')
    # keypad 3x4
    kx0, ky0 = int(2.0 * S), int(4.0 * S); kw = (W - 2 * kx0) / 3; kh = (H - ky0 - 1.0 * S) / 3
    for r in range(3):
        for c in range(3):
            x0 = kx0 + c * kw + 1; y0 = ky0 + r * kh + 1
            dr.rectangle([x0, y0, x0 + kw - 3, y0 + kh - 3], fill=(150, 150, 140, 255), outline=(25, 25, 25, 255))
            dr.line([(x0 + 1, y0 + 1), (x0 + kw - 4, y0 + 1)], fill=(200, 200, 190, 255))
    return np.asarray(im, np.float32) / 255


MATS = dict(ammo=ammo, bundle=bundle, medkit=medkit, olive=olive, olive_dark=olive_dark, steel=steel, wood=wood, strap=strap, vs17=vs17,
            rubber=rubber, lens=lens, lockbox=lockbox)


# ---------------------------------------------------------------- stencils (decals)
WHITE = (222, 222, 205)


def flipx(f):
    return f


def side_stencil(text_big, text_small, arrows=True):
    def deco(a, S_):
        H, W = a.shape[:2]
        # face is 26 x 16 units; rib at rows 7..8.2, keep text off it
        m, c = P.text_layer(W, H, text_big, int(4.2 * S_), color=WHITE, anchor=(0.5, 0.22), rough=0.35, seed=len(text_big), max_w=14.5 * S_)
        P.apply(a, m, c, 0.92)
        m, c = P.text_layer(W, H, text_small, int(1.25 * S_), color=WHITE, anchor=(0.5, 0.72), rough=0.3, seed=3, spacing=int(0.3 * S_), max_w=11 * S_)
        P.apply(a, m, c, 0.9)
        if arrows:
            im = Image.new('L', (W, H), 0); d = ImageDraw.Draw(im)
            for ax in (0.235, 0.765):
                cx = ax * W; cy = 0.72 * H; s = 0.9 * S_
                d.polygon([(cx, cy - 1.6 * s), (cx - s, cy - 0.4 * s), (cx - 0.35 * s, cy - 0.4 * s), (cx - 0.35 * s, cy + 1.3 * s),
                           (cx + 0.35 * s, cy + 1.3 * s), (cx + 0.35 * s, cy - 0.4 * s), (cx + s, cy - 0.4 * s)], fill=255)
            m = np.asarray(im, np.float32) / 255 * (np.random.default_rng(9).random((H, W)) > 0.12)
            P.apply(a, m, WHITE, 0.9)
        return a
    return deco


def front_stencil(a, S_):
    H, W = a.shape[:2]
    m, c = P.text_layer(W, H, 'SUPPLY DROP', int(2.2 * S_), color=WHITE, anchor=(0.5, 0.63), rough=0.35, seed=11, max_w=14.5 * S_)
    P.apply(a, m, c, 0.9)
    m, c = P.text_layer(W, H, 'LOT 47-B    410 KG\nNSN 8140-01-552-6127', int(0.95 * S_), color=WHITE, anchor=(0.5, 0.87), rough=0.25, seed=12, max_w=14 * S_, spacing=int(0.2 * S_))
    P.apply(a, m, c, 0.85)
    return a


def back_stencil(a, S_):
    H, W = a.shape[:2]
    m, c = P.text_layer(W, H, 'CAUTION', int(2.4 * S_), color=(220, 180, 50), anchor=(0.5, 0.2), rough=0.35, seed=21, max_w=14.5 * S_)
    P.apply(a, m, c, 0.9)
    m, c = P.text_layer(W, H, 'TAMPER-PROOF LOCK\nOPENS AUTOMATICALLY\nAFTER ACTIVATION', int(1.05 * S_), color=WHITE, anchor=(0.5, 0.75), rough=0.25, seed=22, spacing=int(0.25 * S_), max_w=14 * S_)
    P.apply(a, m, c, 0.88)
    return a


def lid_top(a, S_):
    H, W = a.shape[:2]
    m, c = P.text_layer(W, H, '▲ FRONT', int(1.3 * S_), color=WHITE, anchor=(0.5, 0.94), rough=0.3, seed=31)
    P.apply(a, m, c, 0.85)
    return a


for b in boxes:
    if b.name == 'shell':
        b.decals = {'front': front_stencil, 'back': back_stencil,
                    'left': side_stencil('SUPPLY', 'THIS SIDE UP\nDO NOT STACK'),
                    'right': side_stencil('SUPPLY', 'THIS SIDE UP\nDO NOT STACK')}
    if b.name == 'lid':
        b.decals = {'top': lid_top}


def build():
    uv = bm.pack(boxes, TW, TH)
    atlas = bm.paint_atlas(boxes, uv, TW, TH, S, MATS)
    return uv, atlas


if __name__ == '__main__':
    import sys, math
    uv, atlas = build()
    bm.to_img(atlas).save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/crate.png')
    q = bm.model_quads(parts, boxes, uv, TW, TH, atlas)
    views = []
    for yaw, pitch in ((0.6, 0.45), (2.5, 0.35), (-0.9, 0.8)):
        img = bm.render(q, yaw, pitch, 18, (900, 720), center=(0, 11, 0), bg=(150, 160, 170, 255))
        views.append(bm.to_img(img))
    q2 = bm.model_quads(parts, boxes, uv, TW, TH, atlas, overrides={'lid': (1.9, 0, 0)}, hidden=('straps',))
    views.append(bm.to_img(bm.render(q2, 0.5, 0.5, 18, (900, 720), center=(0, 6, 0), bg=(150, 160, 170, 255))))
    sheet = Image.new('RGBA', (1800, 1440))
    for i, v in enumerate(views):
        sheet.paste(v, ((i % 2) * 900, (i // 2) * 720))
    sheet.save('/tmp/crate_preview.png')
