"""Textures for the parachute canopy, cargo plane, flare gun, flare and red smoke particles."""
import os, sys, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import paint as P

OUT = sys.argv[1] if len(sys.argv) > 1 else '/tmp/tex'
os.makedirs(OUT, exist_ok=True)


def save(a, name):
    p = os.path.join(OUT, name); os.makedirs(os.path.dirname(p), exist_ok=True)
    P.Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA').save(p)


# ------------------------------------------------------------------ parachute canopy
def canopy():
    """512 x 512.  u: two gores side by side (0-0.5 olive, 0.5-1 sand), v: apex (0) -> skirt (1).
    The last 32 rows are a strip used for suspension lines and risers."""
    W, H = 512, 512
    a = np.zeros((H, W, 4), np.float32); a[..., 3] = 1
    GH = 480
    for g, base in ((0, (92, 98, 66)), (1, (150, 140, 104))):
        x0 = g * 256
        p = P.solid(GH, 256, base)
        y = np.arange(GH)[:, None] / GH; x = np.arange(256)[None, :] / 256
        # fabric: fine rip-stop grid + soft folds radiating from apex
        rip = 1 - 0.05 * (((np.arange(GH)[:, None] % 10) == 0) | ((np.arange(256)[None, :] % 10) == 0))
        folds = 1 + 0.07 * np.sin(x * math.pi * 6 + P.noise(GH, 256, 40, 3 + g, 2) * 4) * (0.3 + y)
        P.mul(p, rip * folds * (1 + 0.05 * P.noise(GH, 256, 16, 5 + g, 3) + P.grain(GH, 256, 7 + g, 0.04)))
        # sun-bleached near apex, dirtier near the skirt
        P.lerp_col(p, (170, 166, 140), np.clip(0.35 - y, 0, 1) * 0.5 * np.ones_like(x))
        P.lerp_col(p, (58, 54, 40), np.clip(y - 0.8, 0, 1) * 1.6 * np.ones_like(x) * (0.6 + 0.4 * (P.noise(GH, 256, 12, 9, 2) + 0.5)))
        # horizontal reinforcement bands
        for vb in (0.05, 0.33, 0.66, 0.97):
            r0 = int(vb * GH)
            p[max(0, r0 - 4):r0 + 4, :, :3] *= 0.82
            p[max(0, r0 - 4), :, :3] *= 0.7; p[min(GH - 1, r0 + 4), :, :3] *= 0.7
        # radial seam tapes on both gore edges, with stitching
        for xe in (0, 255):
            sl = slice(0, 10) if xe == 0 else slice(246, 256)
            p[:, sl, :3] = p[:, sl, :3] * 0.6 + P.col((70, 70, 56)) * 0.4
            st = 4 if xe == 0 else 251
            p[(np.arange(GH) % 6) < 3, st, :3] *= 0.55
        # frost dusting on the upper side
        P.lerp_col(p, (228, 232, 236), np.clip(P.noise(GH, 256, 8, 11 + g, 3) * 3 - 0.6, 0, 1) * 0.4)
        a[:GH, x0:x0 + 256] = p
    # ---- strip for lines: dark nylon cord (rows 480-495) and olive riser webbing (rows 496-511)
    cord = P.solid(16, W, (54, 52, 44)); P.mul(cord, 1 + 0.25 * np.sin(np.arange(W)[None, :] * 1.3) * 0.5 + P.grain(16, W, 3, 0.1))
    a[480:496] = cord
    riser = P.webbing('front', W, 16, type('b', (), {'name': 'riser', 'mat': 'w', 'pos': 0, 'size': (1, 1, 1)})(), 4, base=(78, 82, 56))
    a[496:512] = riser
    save(a, 'textures/entity/parachute.png')


# ------------------------------------------------------------------ cargo plane
def plane():
    """1024 x 1024 atlas.  Regions (u0,v0,u1,v1 in pixels):
       fuselage  0,0     - 1024,512  : u along the length (nose at u=0), v around the body (v=0 top spine)
       wing      0,512   - 1024,704  : u along the span, v along the chord (leading edge v=512)
       tail      0,704   - 512,896   : fin + stabiliser
       engine    512,704 - 1024,832  : nacelle wrap
       prop      512,832 - 768,1024  : propeller disc (blurred blades), alpha
       detail    768,832 - 1024,1024 : dark (intakes, exhausts, gear)"""
    A = np.zeros((1024, 1024, 4), np.float32)
    grey = (104, 110, 104)

    def skin(H, W, seed, base=grey):
        s = P.solid(H, W, base)
        P.mul(s, 1 + 0.05 * P.noise(H, W, 30, seed, 3) + P.grain(H, W, seed, 0.03))
        # panel lines
        for k in range(0, W, 48):
            s[:, k, :3] *= 0.72
        for k in range(0, H, 40):
            s[k, :, :3] *= 0.78
        # rivet rows
        for k in range(0, W, 48):
            s[(np.arange(H) % 6) == 0, (k + 4) % W, :3] *= 0.85
        # exhaust / oil streaks
        P.lerp_col(s, (60, 60, 56), np.clip(P.noise(H, W, 20, seed + 3, 2) * 3 - 0.5, 0, 1) * 0.4)
        return s
    # fuselage
    f = skin(512, 1024, 21)
    v = np.arange(512)[:, None] / 512
    # lighter belly
    P.lerp_col(f, (140, 146, 142), np.clip((np.abs(v - 0.5) < 0.18) * 1.0, 0, 1) * np.ones((1, 1024)) * 0.5)
    im = Image.fromarray((np.clip(f, 0, 1) * 255).astype(np.uint8), 'RGBA'); d = ImageDraw.Draw(im)
    # cockpit glazing (near nose, upper sides): v 0.06-0.2 and 0.8-0.94 around, u 40-120
    for vc in (0.17, 0.83):
        for i in range(5):
            x0 = 36 + i * 17; y0 = int((vc - 0.05) * 512)
            d.polygon([(x0, y0), (x0 + 14, y0), (x0 + 12, y0 + 22), (x0 - 2, y0 + 22)], fill=(26, 34, 40, 255), outline=(60, 60, 60, 255))
            d.line([(x0 + 2, y0 + 3), (x0 + 9, y0 + 3)], fill=(110, 130, 140, 255), width=2)
    # crew door + small round windows along the side
    for vc in (0.25, 0.75):
        for i in range(8):
            cx = 200 + i * 70; cy = int(vc * 512)
            d.ellipse([cx - 6, cy - 6, cx + 6, cy + 6], fill=(24, 30, 36, 255), outline=(70, 70, 70, 255))
        d.rectangle([150, int(vc * 512) - 18, 172, int(vc * 512) + 26], outline=(60, 62, 60, 255), width=2)
    # national-neutral markings: big stencil number and "AIR SUPPLY"
    f2 = ImageFont.truetype(P.FONT_STENCIL, 40)
    for vc, flip in ((0.3, False), (0.7, True)):
        t = Image.new('RGBA', (360, 60), (0, 0, 0, 0)); td = ImageDraw.Draw(t)
        td.text((180, 30), 'AIR SUPPLY  27', font=f2, fill=(40, 42, 40, 255), anchor='mm')
        if flip:
            t = t.transpose(Image.FLIP_LEFT_RIGHT)
        im.alpha_composite(t, (620, int(vc * 512) - 30))
    # nose radome darker, tail ramp hinge lines
    d.rectangle([0, 0, 24, 511], fill=(74, 76, 74, 255))
    d.line([(860, 300), (860, 511)], fill=(50, 50, 50, 255), width=3)
    A[0:512] = np.asarray(im, np.float32) / 255
    # wing
    w = skin(192, 1024, 31)
    y = np.arange(192)[:, None] / 192
    P.mul(w, 1 + 0.15 * np.exp(-((y - 0.05) / 0.05) ** 2))   # leading edge highlight
    w[150:154, :, :3] *= 0.6   # flap line
    for k in (120, 380, 644, 904):  # walkway / de-icing boots near nacelles
        w[0:22, k - 40:k + 40, :3] = P.col((50, 50, 52))
    A[512:704] = w
    # tail
    t = skin(192, 512, 41)
    ti = Image.fromarray((np.clip(t, 0, 1) * 255).astype(np.uint8), 'RGBA'); td = ImageDraw.Draw(ti)
    td.text((128, 96), '27', font=ImageFont.truetype(P.FONT_STENCIL, 64), fill=(44, 46, 44, 255), anchor='mm')
    td.rectangle([0, 0, 511, 14], fill=(70, 72, 70, 255))
    A[704:896, 0:512] = np.asarray(ti, np.float32) / 255
    # engine nacelle
    e = skin(128, 512, 51, (96, 100, 96))
    e[:, 0:30, :3] = P.col((40, 40, 40))  # intake lip
    e[:, 480:512, :3] = P.col((34, 30, 28))  # exhaust soot
    P.lerp_col(e, (30, 28, 26), np.clip((np.arange(512)[None, :] - 380) / 100, 0, 1) * np.ones((128, 1)) * 0.6)
    A[704:832, 512:1024] = e
    # propeller disc: 4 blurred blades
    S = 192
    pd = np.zeros((S, 256, 4), np.float32)
    yy, xx = np.mgrid[0:S, 0:256]
    cx, cy = 128, 96; r = np.hypot(xx - cx, yy - cy) / 92; ang = np.arctan2(yy - cy, xx - cx)
    blades = (np.cos(ang * 4) * 0.5 + 0.5) ** 6
    alpha = np.clip(blades * 0.55 + 0.12, 0, 1) * (r < 1) * (r > 0.12)
    tip = (r > 0.9) & (r < 1)
    pd[..., :3] = 0.12; pd[tip, 0] = 0.75; pd[tip, 1] = 0.65; pd[tip, 2] = 0.15
    pd[..., 3] = alpha + tip * 0.2
    hub = r <= 0.14; pd[hub, :3] = 0.25; pd[hub, 3] = 1
    A[832:1024, 512:768] = pd
    dk = P.solid(192, 256, (30, 30, 32)); P.mul(dk, 1 + P.grain(192, 256, 4, 0.1))
    A[832:1024, 768:1024] = dk
    save(A, 'textures/entity/cargo_plane.png')


# ------------------------------------------------------------------ flare gun item (64x64, used with a 16-unit model)
def flare_gun():
    S = 4
    W = H = 64
    a = np.zeros((H, W, 4), np.float32)
    # region map (pixels): orange body 0-32 x 0-32, black grip 32-64 x 0-32, barrel bore 0-16 x 32-48,
    # metal 16-32 x 32-48, label 32-64 x 32-48, cartridge 0-32 x 48-64
    org = P.solid(32, 32, (226, 104, 28))
    P.mul(org, 1 + 0.06 * P.noise(32, 32, 6, 1, 2) + P.grain(32, 32, 2, 0.05))
    P.lerp_col(org, (140, 60, 20), np.clip(P.noise(32, 32, 4, 3, 2) * 3 - 0.5, 0, 1) * 0.5)  # scuffs
    org[0:2, :, :3] *= 1.15
    a[0:32, 0:32] = org
    grip = P.solid(32, 32, (36, 36, 38))
    yy, xx = np.mgrid[0:32, 0:32]
    P.mul(grip, 1 + 0.25 * (((xx + yy) % 3 == 0) | ((xx - yy) % 3 == 0)) * 0.4 + P.grain(32, 32, 4, 0.08))
    a[0:32, 32:64] = grip
    bore = P.solid(16, 16, (16, 14, 12))
    r = np.hypot(*np.mgrid[-7.5:8.5, -7.5:8.5]) / 8
    P.mul(bore, 0.5 + 0.8 * r)
    a[32:48, 0:16] = bore
    met = P.solid(16, 16, (120, 122, 124)); P.mul(met, 1 + 0.12 * P.noise(16, 16, 3, 5) + P.grain(16, 16, 5, 0.1)); a[32:48, 16:32] = met
    lab = P.solid(16, 32, (226, 104, 28))
    li = Image.fromarray((np.clip(lab, 0, 1) * 255).astype(np.uint8), 'RGBA'); ld = ImageDraw.Draw(li)
    ld.rectangle([1, 3, 30, 12], fill=(235, 226, 200, 255))
    ld.text((16, 8), 'SIGNAL', font=ImageFont.truetype(P.FONT_STENCIL, 7), fill=(30, 30, 30, 255), anchor='mm')
    a[32:48, 32:64] = np.asarray(li, np.float32) / 255
    cart = P.solid(16, 32, (186, 30, 26)); P.mul(cart, 1 + 0.1 * P.noise(16, 32, 4, 6))
    cart[:, 0:6, :3] = P.col((196, 160, 70))  # brass rim
    a[48:64, 0:32] = cart
    a[48:64, 32:64] = P.solid(16, 32, (250, 80, 60))  # glow (unused in model, for icon)
    save(a, 'textures/item/flare_gun.png')


# ------------------------------------------------------------------ flare glow + smoke sprites
def flare_glow():
    S = 64
    yy, xx = np.mgrid[0:S, 0:S]
    r = np.hypot(xx - 31.5, yy - 31.5) / 32
    a = np.zeros((S, S, 4), np.float32)
    core = np.clip(1 - r / 0.25, 0, 1)
    halo = np.clip(1 - r, 0, 1) ** 2.2
    a[..., 0] = 1.0; a[..., 1] = 0.35 + 0.65 * core; a[..., 2] = 0.25 + 0.75 * core
    a[..., 3] = np.clip(halo + core, 0, 1)
    save(a, 'textures/entity/flare_glow.png')


def smoke():
    """8 frames of soft, lumpy smoke puffs, white (tinted red in game)."""
    S = 128
    for i in range(8):
        rng = np.random.default_rng(100 + i)
        yy, xx = np.mgrid[0:S, 0:S]
        m = np.zeros((S, S), np.float32)
        for _ in range(9):
            cx, cy = rng.normal(64, 13, 2); rr = rng.uniform(18, 32)
            m = np.maximum(m, np.clip(1 - np.hypot(xx - cx, yy - cy) / rr, 0, 1) ** 1.2)
        n = P.noise(S, S, 12, 200 + i, 4)
        m = np.clip(m * (0.75 + n * 1.4), 0, 1)
        m = np.asarray(Image.fromarray((m * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3)), np.float32) / 255
        a = np.zeros((S, S, 4), np.float32)
        shade = 0.78 + 0.22 * np.clip(1 - (yy / S), 0, 1) + 0.12 * n
        a[..., 0] = shade; a[..., 1] = shade; a[..., 2] = shade
        a[..., 3] = m * 0.9
        save(a, 'textures/particle/red_smoke_%d.png' % i)


import sys as _s
for fn in (_s.argv[2].split(',') if len(_s.argv) > 2 else ['canopy', 'plane', 'flare_gun', 'flare_glow', 'smoke']): globals()[fn]()
print('ok')
