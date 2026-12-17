"""Ash hound, blocky version: hairless, front-heavy mutant wolf (Fallout-style creature design, original)."""
import math
import numpy as np
import organic as og
from organic import fbm, vnoise

c3 = lambda *c: np.array(c, np.float32) / 255
mix = lambda a, b, t: a * (1 - t[..., None]) + b * t[..., None]
sstep = lambda e0, e1, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - e0) / (e1 - e0), 0, 1))
full = lambda P, c: np.ones(P.shape, np.float32) * c


def muscle_col(P, seed=0, axis=1):
    """exposed muscle: dark red with pale fibres running along `axis`"""
    sc = [0.55, 0.55, 0.55]; sc[axis] = 5.0
    fib = vnoise(P, tuple(sc), seed + 1)
    b = full(P, c3(132, 40, 40)) * (1 + 0.5 * fbm(P, 2.0, seed + 2, 2))[..., None]
    b = mix(b, full(P, c3(196, 92, 80)), np.clip(fib * 5 + 0.1, 0, 1) * 0.75)
    b = mix(b, full(P, c3(84, 22, 30)), np.clip(-fib * 6 - 0.6, 0, 1) * 0.8)
    return b


def skin(seed=0, muscle=0.0, fur=-1.0, ribs=False, tint=(204, 180, 158), fib_axis=1):
    def f(P, N):
        x, y, z = P[..., 0], P[..., 1], P[..., 2]; ny = N[..., 1]
        b = full(P, c3(*tint))
        b = mix(b, full(P, c3(224, 208, 188)), sstep(0.2, 0.9, -ny) * 0.7)
        b = mix(b, full(P, c3(170, 150, 136)), sstep(0.3, 1.0, ny) * 0.6)
        b *= (1 + 0.20 * fbm(P, 4.0, seed + 1, 3) + 0.07 * vnoise(P, 0.3, seed + 2))[..., None]
        # liver spots and old scars
        sp = fbm(P, 1.3, seed + 3, 2)
        b = mix(b, full(P, c3(150, 120, 100)), np.clip((sp - 0.2) * 14, 0, 1) * 0.65)
        sc = np.abs(fbm(P, (4.0, 1.4, 4.0), seed + 4, 2))
        b = mix(b, full(P, c3(246, 224, 214)), np.clip(1 - sc * 40, 0, 1) * 0.5)
        # folds
        wr = np.abs(fbm(P, (1.0, 3.5, 3.5), seed + 5, 2))
        b *= (1 - 0.16 * np.clip(1 - wr * 14, 0, 1))[..., None]
        # veins
        vn = np.abs(fbm(P, 3.0, seed + 6, 2))
        b = mix(b, full(P, c3(132, 110, 160)), np.clip(1 - vn * 34, 0, 1) * 0.5)
        if ribs:
            rib = np.sin((z + 0.3 * (y - 13)) * 2 * math.pi / 1.5) * sstep(0.5, 0.9, np.abs(N[..., 0]))
            b *= (1 + 0.30 * rib - 0.06)[..., None]
        # skin torn away showing muscle
        n = fbm(P, 2.4, seed + 8, 3) + muscle
        m = np.clip((n - 0.25) * 30, 0, 1); rim = np.clip((n - 0.20) * 30, 0, 1) - m
        b = mix(b, full(P, c3(120, 64, 62)), rim * 0.9)
        b = mix(b, muscle_col(P, seed + 9, fib_axis), m)
        # mangy fur
        if fur > -1:
            fm = np.clip((fbm(P, 3.0, seed + 11, 3) + fur + 0.25 * ny) * 10, 0, 1) * (1 - m)
            st = vnoise(P, (0.3, 2.2, 0.3), seed + 12) * (1 - np.abs(ny)) + vnoise(P, (0.3, 0.3, 2.2), seed + 13) * np.abs(ny)
            fc = full(P, c3(62, 56, 56)) * (1 + 1.8 * st)[..., None]
            b = mix(b, fc, fm)
        b = mix(b, full(P, c3(120, 100, 96)), (1 - sstep(0.3, 3.0, y)) * 0.5)      # grime on the feet
        return b
    return f


def fur_sh(P, N):
    ny = N[..., 1]
    st = vnoise(P, (0.3, 2.2, 0.3), 71) * (1 - np.abs(ny)) + vnoise(P, (0.3, 0.3, 2.2), 72) * np.abs(ny)
    b = full(P, c3(92, 80, 74)) * (1 + 1.6 * st + 0.4 * fbm(P, 2.5, 73, 2))[..., None]
    bald = np.clip((fbm(P, 2.2, 74, 3) - 0.12) * 14, 0, 1)
    return mix(b, skin(7)(P, N), bald)


def bone_sh(P, N):
    b = full(P, c3(226, 216, 186)) * (1 + 0.28 * fbm(P, 1.0, 31, 3))[..., None]
    cr = np.abs(fbm(P, 0.9, 33, 2))
    b = mix(b, full(P, c3(128, 100, 72)), np.clip(1 - cr * 24, 0, 1) * 0.7)
    return mix(b, full(P, c3(120, 40, 40)), np.clip((fbm(P, 1.5, 35, 2) - 0.15) * 10, 0, 1) * 0.6)   # dried blood


def tooth_sh(P, N):
    b = full(P, c3(250, 244, 220)) * (1 + 0.15 * fbm(P, 0.7, 41, 2))[..., None]
    return mix(b, full(P, c3(200, 160, 100)), (np.clip(fbm(P, 0.8, 43, 2) * 5 - 0.6, 0, 1)) * 0.5)


def tumor_sh(P, N):
    b = full(P, c3(172, 96, 108)) * (1 + 0.4 * fbm(P, 1.6, 51, 3))[..., None]
    vn = np.abs(fbm(P, 1.8, 53, 2))
    b = mix(b, full(P, c3(86, 44, 104)), np.clip(1 - vn * 20, 0, 1) * 0.85)
    return mix(b, full(P, c3(240, 206, 168)), np.clip(fbm(P, 0.8, 55, 2) * 7 - 1.3, 0, 1))


def gum_sh(P, N):
    return full(P, c3(120, 40, 50)) * (1 + 0.5 * fbm(P, 0.9, 81, 2))[..., None]


def tongue_sh(P, N):
    return full(P, c3(168, 74, 86)) * (1 + 0.4 * fbm(P, 0.8, 83, 2))[..., None]


def glow_sh(P, N):
    return full(P, c3(150, 255, 96)) * (1 + 0.5 * fbm(P, 0.6, 85, 2))[..., None]


def eye_sh(P, N):
    return full(P, c3(232, 255, 120))


def dark_sh(P, N):
    return full(P, c3(36, 28, 30)) * (1 + 0.4 * fbm(P, 0.8, 61, 2))[..., None]


def claw_sh(P, N):
    return full(P, c3(54, 46, 42)) * (1 + 0.5 * fbm(P, 0.7, 63, 2))[..., None]


def build(ppu=4):
    c = og.Creature('hound', ppu=ppu)
    B = c.bone
    B('hips', None, (0, 13.5, -6)); B('spine', 'hips', (0, 13.8, -3)); B('chest', 'spine', (0, 13.5, 0)); B('neck', 'chest', (0, 14.5, 8.5))
    B('head', 'neck', (0, 16.5, 12.5)); B('jaw', 'head', (0, 15.0, 13.8))
    B('tail0', 'hips', (0, 14.5, -10)); B('tail1', 'tail0', (0, 12.6, -13)); B('tail2', 'tail1', (0, 10.2, -15.4))
    for s, sg in (('l', 1), ('r', -1)):
        B('f%s_u' % s, 'chest', (4.4 * sg, 13.5, 6.3)); B('f%s_l' % s, 'f%s_u' % s, (4.4 * sg, 6.6, 5.4)); B('f%s_p' % s, 'f%s_l' % s, (4.4 * sg, 1.6, 6.9))
        B('b%s_u' % s, 'hips', (3.9 * sg, 13.2, -6.6)); B('b%s_l' % s, 'b%s_u' % s, (3.9 * sg, 8.2, -5.0)); B('b%s_f' % s, 'b%s_l' % s, (3.9 * sg, 4.9, -9.6))
    c.shaders = dict(skin=skin(0, 0.0), skinm=skin(2, 0.07), ribs=skin(3, -0.02, ribs=True), belly=skin(4, -0.1, tint=(214, 198, 178)),
                     leg=skin(5, 0.0), legm=skin(6, 0.10), fur=fur_sh, head=skin(8, 0.02), muscle=lambda P, N: muscle_col(P, 90, 1),
                     musclez=lambda P, N: muscle_col(P, 91, 2), bone=bone_sh, tooth=tooth_sh, tumor=tumor_sh, gum=gum_sh, tongue=tongue_sh,
                     glow=glow_sh, eye=eye_sh, dark=dark_sh, claw=claw_sh, tail=skin(10, -0.1, fur=-0.1))
    b = c.box
    # ---------------- torso: deep chest, starved waist, narrow hips
    b((0, 13.6, 3.8), (9, 9.4, 9), 'chest', 'skinm', (-0.06, 0, 0))                # ribcage
    b((0, 9.0, 5.6), (5, 2, 5), 'chest', 'belly', (-0.1, 0, 0))                    # sternum keel
    b((0, 18.2, 5.2), (6.4, 2.6, 7), 'chest', 'fur', (-0.16, 0, 0))                # mangy shoulder hump
    b((0, 19.6, 6.4), (3.6, 1.6, 4), 'chest', 'fur', (-0.2, 0, 0))
    b((0, 14.4, -2.6), (6.2, 6.4, 5), 'spine', 'ribs')                             # tucked waist, ribs showing
    b((0, 13.4, -7.6), (7.4, 7.4, 6.4), 'hips', 'skin', (0.1, 0, 0))               # hips
    b((0, 16.9, -7.2), (4, 1.2, 5), 'hips', 'skinm', (0.1, 0, 0))
    for sg in (1, -1):
        for k in range(4):                                                         # ribs standing proud of the flank
            b((sg * 3.3, 13.9 - 0.15 * k, -4.4 + k * 1.25), (0.7, 5.2, 0.6), 'spine', 'bone' if (sg == 1 and k in (1, 2)) else 'ribs', (-0.2, 0, 0))
        b((sg * 3.9, 15.8, -8.2), (0.9, 1.6, 2.6), 'hips', 'skin', (0.3, 0, 0))    # hip bones
    b((2.0, 12.6, -2.6), (2.6, 3.6, 3.6), 'spine', 'musclez')                      # torn flank (left), muscle + bare ribs
    # spine: bare vertebrae breaking through
    for k, zz in enumerate(np.arange(-10.2, 2.5, 1.9)):
        yy = 17.3 if zz < -4.5 else (17.9 if zz < -0.5 else 18.9 + 0.12 * zz)
        b((0, yy + 0.25 * (k % 2), zz), (1.3, 1.5, 1.2), 'hips' if zz < -4.5 else ('spine' if zz < -0.5 else 'chest'), 'bone', (0.785, 0, 0))
    # ---------------- neck + head
    b((0, 15.4, 10.2), (6, 6.6, 6), 'neck', 'skinm', (-0.45, 0, 0))
    b((0, 12.6, 11.2), (3.4, 2.2, 4.6), 'neck', 'belly', (-0.5, 0, 0))             # loose throat skin
    b((0, 19.0, 9.6), (3.2, 1.6, 4.4), 'neck', 'fur', (-0.5, 0, 0))                # mane scrap
    b((0, 17.2, 15.4), (6.4, 5.6, 6), 'head', 'head')                                  # skull
    b((0, 19.7, 17.0), (6.8, 1.3, 3), 'head', 'skin', (0.12, 0, 0))                # heavy brow
    b((0, 20.4, 14.4), (3, 1, 4), 'head', 'bone')                                  # bare skull cap
    b((0, 16.9, 20.9), (4.2, 3.2, 5.6), 'head', 'head')                              # muzzle
    b((0, 18.5, 20.2), (2.6, 0.8, 4.4), 'head', 'skin', (0.1, 0, 0))               # nose bridge
    b((0, 18.0, 23.7), (1.9, 1.1, 0.8), 'head', 'dark')                              # nose
    b((0, 15.1, 20.7), (4.2, 0.6, 4.6), 'head', 'gum')                             # upper gums / palate
    for sg in (1, -1):
        b((sg * 3.3, 15.7, 15.0), (0.8, 2.6, 3.4), 'head', 'muscle' if sg == -1 else 'head')               # bare jaw muscle
        b((sg * 3.05, 17.9, 17.4), (0.5, 1.7, 2.1), 'head', 'dark')                # eye socket
        b((sg * 3.15, 17.85, 17.5), (0.5, 0.9, 1.1), 'head', 'eye', emis=1.0)        # eye
        for k in range(4):                                                         # upper teeth
            b((sg * 1.95, 14.45 - 0.2 * (k % 2), 18.9 + k * 1.05), (0.6, 1.1 + 0.3 * (k % 2), 0.6), 'head', 'tooth')
        b((sg * 1.85, 13.9, 22.75), (0.8, 2.4, 0.8), 'head', 'tooth', (0.12, 0, 0))    # canine
    for xx in (-0.8, 0, 0.8):
        b((xx, 14.55, 23.0), (0.55, 0.9, 0.5), 'head', 'tooth')
    b((2.7, 21.0, 13.6), (1.8, 3, 0.8), 'head', 'skin', (-0.35, 0, -0.3))          # whole ear
    b((2.7, 20.9, 13.9), (1.0, 2, 0.5), 'head', 'gum', (-0.35, 0, -0.3))
    b((-2.7, 20.2, 13.6), (1.8, 1.4, 0.8), 'head', 'muscle', (-0.35, 0, 0.3))      # torn ear stump
    b((-3.1, 16.2, 16.0), (0.5, 0.7, 0.8), 'head', 'eye', emis=1.0)                # extra eyes on the right cheek
    b((-2.05, 16.6, 19.6), (0.4, 0.6, 0.7), 'head', 'eye', emis=1.0)
    # lower jaw (hinged), heavy underbite
    b((0, 13.4, 17.8), (4.8, 1.6, 8.4), 'jaw', 'head')
    b((0, 13.7, 22.7), (3.8, 2.2, 1.6), 'jaw', 'skinm')
    b((0, 14.3, 18.6), (3.2, 0.4, 7), 'jaw', 'gum')
    b((0, 14.6, 19.4), (2.2, 0.5, 5.6), 'jaw', 'tongue', (-0.04, 0, 0))
    for sg in (1, -1):
        for k in range(4):
            b((sg * 1.95, 14.85 + 0.15 * (k % 2), 18.4 + k * 1.05), (0.55, 1.0 + 0.3 * (k % 2), 0.55), 'jaw', 'tooth')
        b((sg * 1.55, 15.5, 23.0), (0.8, 2.4, 0.8), 'jaw', 'tooth', (-0.1, 0, 0))  # lower tusk-fangs
    # ---------------- growths and glowing sores
    b((3.6, 17.6, 2.6), (3.6, 3.4, 3.6), 'chest', 'tumor', (0.4, 0.5, 0.2))
    b((4.8, 15.6, 0.4), (2.4, 2.4, 2.4), 'chest', 'tumor', (0.2, 0.3, 0.5))
    b((2.2, 19.4, 0.8), (1.8, 1.8, 1.8), 'chest', 'tumor', (0.6, 0.2, 0.3))
    b((-3.4, 16.4, -9.2), (2.2, 2.2, 2.4), 'hips', 'tumor', (0.3, 0.4, 0.2))
    for p in ((4.9, 18.6, 3.4), (5.7, 16.2, 1.0), (3.0, 20.3, 1.4), (-4.7, 12.5, 5.0), (-4.7, 14.3, 2.2), (-3.9, 14.0, -9.0), (4.7, 11.0, 1.5), (-3.3, 13.0, -2.5), (0.9, 20.6, 16.0)):
        b(p, (0.9, 0.9, 0.9), 'chest' if p[2] > -0.5 and p[2] < 12 else ('head' if p[2] > 12 else ('spine' if p[2] > -4.5 else 'hips')), 'glow', (0.3, 0.3, 0.3), emis=1.0)
    # ---------------- tail: skin, then bare vertebrae
    b((0, 13.8, -11.4), (2.2, 2.2, 4.4), 'tail0', 'tail', (-0.55, 0, 0))
    b((0, 11.5, -14.1), (1.7, 1.7, 4), 'tail1', 'tail', (-0.8, 0, 0))
    b((0, 8.9, -16.1), (1.3, 1.3, 3.4), 'tail2', 'skinm', (-1.05, 0, 0))
    for k in range(3):
        b((0, 6.8 - k * 1.05, -17.0 - k * 0.42), (0.9 - k * 0.1, 0.9, 0.9 - k * 0.1), 'tail2', 'bone', (-1.2, 0, 0))
    # ---------------- legs
    for s, sg in (('l', 1), ('r', -1)):
        u, l, p = 'f%s_u' % s, 'f%s_l' % s, 'f%s_p' % s
        b((sg * 4.9, 13.6, 6.2), (3, 7, 5.4), u, 'legm' if sg == 1 else 'leg', (0.08, 0, -0.06 * sg))      # shoulder
        b((sg * 4.5, 8.6, 5.9), (2.6, 5.4, 3.4), u, 'leg', (0.22, 0, 0))                                 # upper arm
        b((sg * 4.5, 6.6, 4.0), (0.9, 0.9, 1.8), u, 'bone', (0.4, 0, 0))                                 # elbow spur
        b((sg * 4.5, 4.0, 6.2), (2.1, 5.6, 2.3), l, 'leg' if sg == 1 else 'legm', (-0.2, 0, 0))            # forearm
        b((sg * 4.5, 0.95, 7.7), (3.2, 1.9, 3.6), p, 'leg')                                              # paw
        for dx in (-1.1, 0, 1.1):
            b((sg * 4.5 + dx, 0.75, 9.9), (0.9, 1.3, 1.4), p, 'leg')
            b((sg * 4.5 + dx, 0.45, 11.0), (0.5, 0.7, 1.2), p, 'claw', (0.25, 0, 0))
        u, l, p = 'b%s_u' % s, 'b%s_l' % s, 'b%s_f' % s
        b((sg * 4.0, 11.4, -6.6), (3, 7.6, 5.6), u, 'leg' if sg == 1 else 'legm', (-0.3, 0, 0))           # thigh
        b((sg * 4.0, 6.6, -7.2), (2.2, 5.8, 2.8), l, 'leg', (0.85, 0, 0))                                # shank
        b((sg * 4.0, 4.9, -10.4), (0.9, 0.9, 1.6), l, 'bone', (0.5, 0, 0))                               # hock spur
        b((sg * 4.0, 2.8, -9.2), (1.8, 5, 2), p, 'leg', (-0.22, 0, 0))                                   # hock to foot
        b((sg * 4.0, 0.9, -8.0), (2.8, 1.8, 3.4), p, 'leg')
        for dx in (-0.95, 0, 0.95):
            b((sg * 4.0 + dx, 0.7, -5.9), (0.8, 1.2, 1.3), p, 'leg')
            b((sg * 4.0 + dx, 0.45, -4.9), (0.45, 0.65, 1.1), p, 'claw', (0.25, 0, 0))
    return c.build(512)


POSES = {
    'stand': {'neck': (0.2, 0, 0), 'head': (0.08, 0.3, 0), 'jaw': (0.3, 0, 0), 'tail0': (0.15, 0.15, 0)},
    'snarl': {'chest': (0.1, 0, 0), 'neck': (0.28, 0.15, 0), 'head': (-0.2, 0.25, 0.08), 'jaw': (0.7, 0, 0),
              'fl_u': (-0.25, 0, 0), 'fl_l': (0.2, 0, 0), 'fr_u': (0.2, 0, 0), 'fr_l': (-0.1, 0, 0), 'tail0': (-0.4, 0, 0), 'tail1': (-0.3, 0, 0)},
    'lunge': {'hips': (-0.2, 0, 0), 'spine': (0.08, 0, 0), 'chest': (0.1, 0, 0), 'neck': (0.05, 0, 0), 'head': (-0.1, 0, 0), 'jaw': (0.9, 0, 0),
              'fl_u': (-1.0, 0, 0), 'fl_l': (0.5, 0, 0), 'fl_p': (0.6, 0, 0), 'fr_u': (-0.75, 0, 0), 'fr_l': (0.3, 0, 0), 'fr_p': (0.5, 0, 0),
              'bl_u': (0.85, 0, 0), 'bl_l': (-0.3, 0, 0), 'bl_f': (0.55, 0, 0), 'br_u': (0.6, 0, 0), 'br_l': (-0.15, 0, 0), 'br_f': (0.5, 0, 0),
              'tail0': (-0.5, 0, 0), 'tail1': (-0.3, 0, 0), 'tail2': (-0.2, 0, 0)},
}

def player_dummy():
    """grey player-sized figure for scale (1.8 blocks tall)"""
    c = og.Creature('dummy', ppu=2); c.bone('root', None, (0, 0, 0))
    c.shaders = dict(g=lambda P, N: full(P, c3(96, 104, 116)), g2=lambda P, N: full(P, c3(120, 128, 140)))
    for sg in (1, -1):
        c.box((sg * 2, 6, 0), (4, 12, 4), 'root', 'g'); c.box((sg * 6, 18, 0), (4, 12, 4), 'root', 'g')
    c.box((0, 18, 0), (8, 12, 4), 'root', 'g2'); c.box((0, 28, 0), (8, 8, 8), 'root', 'g')
    return c.build(256)


if __name__ == '__main__':
    import sys
    from PIL import Image, ImageDraw, ImageFont
    c = build(); print('boxes', len(c.lofts) // 6)
    Image.fromarray((c.atlas * 255).astype(np.uint8)).save('/home/user/mutants/out/houndb_atlas.png')
    if len(sys.argv) > 1:
        V, N = c.skin(POSES[sys.argv[1]])
        og.render([(c, V, N)], yaw=float(sys.argv[2]), pitch=0.2, scale=25, size=(1000, 700), center=(0, 10.5, 3), ss=2).save('/home/user/mutants/out/houndb_%s.jpg' % sys.argv[1], quality=90)
        sys.exit()
    F = lambda n: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', n)
    d0 = player_dummy(); Vd, Nd = d0.skin(); Vd = Vd + np.array([15, 0, -4.0])
    panels = [('Prowling', 'stand', -2.3, (0, 10.5, 3), 25, None, False), ('Side view, snarling', 'snarl', -1.571, (0, 10.5, 5), 22, None, False),
              ('Lunging at you', 'lunge', -2.1, (0, 14, 3), 22, {'hips': (0, 5, 0)}, False), ('Size next to a player', 'stand', -2.2, (6, 15, 2), 16, None, True)]
    sheet = Image.new('RGB', (2000, 1480), (24, 26, 30))
    d = ImageDraw.Draw(sheet)
    d.text((30, 18), 'ASH HOUND  -  blocky design', font=F(44), fill=(235, 235, 225))
    for i, (label, pose, yaw, cen, sc, root, dummy) in enumerate(panels):
        V, N = c.skin(POSES[pose], root=root)
        items = [(c, V, N)] + ([(d0, Vd, Nd)] if dummy else [])
        im = og.render(items, yaw=yaw, pitch=0.2, scale=sc, size=(990, 690), center=cen, ss=2)
        x, y = 5 + (i % 2) * 1000, 85 + (i // 2) * 700
        sheet.paste(im, (x, y)); d.text((x + 18, y + 12), label, font=F(28), fill=(30, 34, 40))
    sheet.save('/home/user/mutants/out/houndb_sheet.jpg', quality=90)
