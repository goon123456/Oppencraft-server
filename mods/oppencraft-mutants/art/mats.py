"""Shared materials + helpers for the blocky mutants."""
import math
import numpy as np
import organic as og
from organic import fbm, vnoise
from hound_b import c3, mix, sstep, full, muscle_col, bone_sh, tooth_sh, tumor_sh, gum_sh, tongue_sh, glow_sh, eye_sh, dark_sh, claw_sh, player_dummy


def hide(tint, seed=0, muscle=0.0, fur=None, furcol=(62, 56, 56), ribs=False, grime=True):
    t = np.array(tint, np.float32)
    def f(P, N):
        y, z = P[..., 1], P[..., 2]; ny = N[..., 1]
        b = full(P, t / 255)
        b = mix(b, full(P, np.clip(t * 1.12 + 6, 0, 255) / 255), sstep(0.2, 0.9, -ny) * 0.7)
        b = mix(b, full(P, t * 0.82 / 255), sstep(0.3, 1.0, ny) * 0.6)
        b *= (1 + 0.20 * fbm(P, 4.0, seed + 1, 3) + 0.07 * vnoise(P, 0.3, seed + 2))[..., None]
        b = mix(b, full(P, t * 0.72 / 255), np.clip((fbm(P, 1.3, seed + 3, 2) - 0.2) * 14, 0, 1) * 0.65)
        sc = np.abs(fbm(P, (4.0, 1.4, 4.0), seed + 4, 2))
        b = mix(b, full(P, np.clip(t * 1.2 + 14, 0, 255) / 255), np.clip(1 - sc * 40, 0, 1) * 0.5)
        wr = np.abs(fbm(P, (1.0, 3.5, 3.5), seed + 5, 2))
        b *= (1 - 0.16 * np.clip(1 - wr * 14, 0, 1))[..., None]
        vn = np.abs(fbm(P, 3.0, seed + 6, 2))
        b = mix(b, full(P, c3(120, 100, 150)), np.clip(1 - vn * 34, 0, 1) * 0.4)
        if ribs:
            rib = np.sin((z + 0.3 * y) * 2 * math.pi / 1.7) * sstep(0.5, 0.9, np.abs(N[..., 0]))
            b *= (1 + 0.28 * rib - 0.06)[..., None]
        n = fbm(P, 2.4, seed + 8, 3) + muscle
        m = np.clip((n - 0.25) * 30, 0, 1); rim = np.clip((n - 0.20) * 30, 0, 1) - m
        b = mix(b, full(P, c3(110, 60, 58)), rim * 0.9)
        b = mix(b, muscle_col(P, seed + 9, 1), m)
        if fur is not None:
            fm = np.clip((fbm(P, 3.0, seed + 11, 3) + fur + 0.25 * ny) * 10, 0, 1) * (1 - m)
            st = vnoise(P, (0.3, 2.2, 0.3), seed + 12) * (1 - np.abs(ny)) + vnoise(P, (0.3, 0.3, 2.2), seed + 13) * np.abs(ny)
            b = mix(b, full(P, c3(*furcol)) * (1 + 1.7 * st + 0.3 * fbm(P, 2.0, seed + 14, 2))[..., None], fm)
        if grime:
            b = mix(b, full(P, t * 0.6 / 255), (1 - sstep(0.3, 3.0, y)) * 0.5)
        return b
    return f


def fur(col, seed=0, bald=0.14, under=None, axis='y'):
    under = under or hide((190, 160, 146), seed + 40)
    def f(P, N):
        ny = N[..., 1]
        if axis == 'x':
            st = vnoise(P, (2.4, 0.3, 0.3), seed + 1)
        elif axis == 'z':
            st = vnoise(P, (0.3, 0.3, 2.4), seed + 1)
        else:
            st = vnoise(P, (0.3, 2.2, 0.3), seed + 1) * (1 - np.abs(ny)) + vnoise(P, (0.3, 0.3, 2.2), seed + 2) * np.abs(ny)
        b = full(P, c3(*col)) * (1 + 1.6 * st + 0.4 * fbm(P, 2.5, seed + 3, 2))[..., None]
        b *= (0.85 + 0.3 * sstep(-0.5, 1, ny))[..., None]
        bl = np.clip((fbm(P, 2.2, seed + 4, 3) - bald) * 14, 0, 1)
        return mix(b, under(P, N), bl)
    return f


def feather(seed=0, axis='z', bald=0.2):
    sk = hide((176, 120, 120), seed + 30, muscle=0.02, grime=False)
    def f(P, N):
        sc = {'z': (0.35, 0.35, 2.0), 'x': (2.0, 0.35, 0.35)}[axis]
        st = vnoise(P, sc, seed + 1)
        b = full(P, c3(30, 30, 38)) * (1 + 1.5 * st)[..., None]
        b = mix(b, full(P, c3(50, 66, 110)), np.clip(fbm(P, 1.6, seed + 2, 2) * 6, 0, 1) * 0.35)     # oily sheen
        b = mix(b, full(P, c3(120, 118, 112)), np.clip(fbm(P, 0.9, seed + 5, 2) * 8 - 1.6, 0, 1) * 0.6)  # ash dust
        bl = np.clip((fbm(P, 1.6, seed + 4, 3) - bald) * 16, 0, 1)
        return mix(b, sk(P, N), bl)
    return f


def horn_sh(P, N):
    b = full(P, c3(196, 178, 142)) * (1 + 0.3 * fbm(P, 1.0, 131, 3))[..., None]
    gr = vnoise(P, (0.4, 2.5, 0.4), 133)
    b *= (1 + 0.35 * gr)[..., None]
    return mix(b, full(P, c3(96, 70, 50)), np.clip((fbm(P, 1.8, 135, 2) - 0.1) * 8, 0, 1) * 0.6)


def hoof_sh(P, N):
    return full(P, c3(44, 38, 36)) * (1 + 0.5 * vnoise(P, (0.4, 1.6, 0.4), 141))[..., None]


def milky_sh(P, N):
    return full(P, c3(214, 232, 226))


COMMON = dict(bone=bone_sh, tooth=tooth_sh, tumor=tumor_sh, gum=gum_sh, tongue=tongue_sh, glow=glow_sh, eye=eye_sh, dark=dark_sh, claw=claw_sh,
              horn=horn_sh, hoof=hoof_sh, milky=milky_sh, muscle=lambda P, N: muscle_col(P, 90, 1), musclez=lambda P, N: muscle_col(P, 91, 2))


def chain(c, pts, th, bone, mat, th_end=None, emis=0.0, over=0.35):
    """row of cubes following a path; th = thickness or (w, h); tapers to th_end"""
    pts = [np.array(p, float) for p in pts]
    th = np.array(th, float) * np.ones(2); te = th if th_end is None else np.array(th_end, float) * np.ones(2)
    n = len(pts) - 1
    for i in range(n):
        d = pts[i + 1] - pts[i]; L = np.linalg.norm(d)
        t = th + (te - th) * (i / max(1, n - 1)) if n > 1 else th
        c.box((pts[i] + pts[i + 1]) / 2, (t[0], t[1], L + over * t.min()), bone, mat,
              (-math.asin(d[1] / L), math.atan2(d[0], d[2]), 0), emis=emis)


def sores(c, pts, bone_of, size=0.9):
    for i, p in enumerate(pts):
        c.box(p, (size, size, size), bone_of(p), 'glow', (0.3 + i, 0.3 * i, 0.3), emis=1.0)


def sheet(title, c, poses, panels, path, dummy_at=(15, 0, -4), pitch=0.2, pitches=None):
    """panels: (label, pose, yaw, center, scale, root offset, with player)"""
    from PIL import Image, ImageDraw, ImageFont
    F = lambda n: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', n)
    d0 = player_dummy(); Vd, Nd = d0.skin(); Vd = Vd + np.array(dummy_at, float)
    im0 = Image.new('RGB', (2000, 1480), (24, 26, 30)); d = ImageDraw.Draw(im0)
    d.text((30, 18), title, font=F(44), fill=(235, 235, 225))
    for i, (label, pose, yaw, cen, sc, root, dummy) in enumerate(panels):
        if callable(pose):
            items = pose()
        else:
            V, N = c.skin(poses[pose], root=root); items = [(c, V, N)]
        if dummy: items = items + [(d0, Vd, Nd)]
        im = og.render(items, yaw=yaw, pitch=(pitches[i] if pitches else pitch), scale=sc, size=(990, 690), center=cen, ss=2)
        x, y = 5 + (i % 2) * 1000, 85 + (i // 2) * 700
        im0.paste(im, (x, y)); d.text((x + 18, y + 12), label, font=F(28), fill=(30, 34, 40))
    im0.save(path, quality=90)
