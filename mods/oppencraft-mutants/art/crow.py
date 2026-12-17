"""Carrion crow: oversized, half-bald mutant crow."""
import math
import numpy as np
import organic as og
from mats import *

Y = 20.0


def build():
    c = og.Creature('crow', ppu=6); B = c.bone
    B('body', None, (0, Y, 0)); B('head', 'body', (0, Y + 1.2, 3.2)); B('jaw', 'head', (0, Y + 1.5, 6.6)); B('tail', 'body', (0, Y + 0.4, -3))
    for s, sg in (('l', 1), ('r', -1)):
        B('w%s1' % s, 'body', (1.6 * sg, Y + 0.9, 0.6)); B('w%s2' % s, 'w%s1' % s, (6.6 * sg, Y + 0.9, 0.6)); B('leg%s' % s, 'body', (0.9 * sg, Y - 1.4, -0.6))
    c.shaders = dict(COMMON, fz=feather(0, 'z', 0.22), fx=feather(3, 'x', 0.3), fx2=feather(5, 'x', 0.45), fdark=feather(7, 'z', 0.6),
                     bare=hide((182, 120, 122), 9, 0.03, grime=False), beak=lambda P, N: full(P, c3(70, 64, 58)) * (1 + 0.5 * vnoise(P, (0.3, 0.3, 1.5), 151))[..., None],
                     legsk=hide((150, 130, 110), 11, -0.2, grime=False), redeye=lambda P, N: full(P, c3(255, 70, 50)))
    b = c.box
    b((0, Y, 0), (3.6, 3.4, 6), 'body', 'fz'); b((0, Y + 1.9, -0.4), (2.6, 0.8, 4.2), 'body', 'fz'); b((0, Y - 0.2, 3.2), (2.8, 2.8, 1.6), 'body', 'fz')
    b((0, Y - 1.8, 0.8), (2.0, 0.8, 3.6), 'body', 'musclez')                       # open breast, keel and ribs showing
    b((0, Y - 2.3, 0.9), (0.5, 0.7, 3.4), 'body', 'bone')
    for k in range(3):
        for sg in (1, -1): b((sg * 1.1, Y - 1.9, -0.3 + k * 1.1), (0.4, 1.3, 0.4), 'body', 'bone', (0, 0, 0.3 * sg))
    # bare vulture neck, head, long cracked beak
    chain(c, [(0, Y + 0.6, 3.2), (0, Y + 1.5, 4.6)], (1.9, 1.9), 'head', 'bare')
    b((0, Y + 2.0, 5.6), (2.7, 2.7, 2.9), 'head', 'fz'); b((0, Y + 3.45, 5.5), (1.7, 0.35, 2.0), 'head', 'bone')
    b((0, Y + 1.9, 8.5), (1.2, 1.2, 3.2), 'head', 'beak'); b((0, Y + 1.25, 9.9), (0.8, 1.0, 0.7), 'head', 'beak')
    b((0, Y + 2.65, 7.6), (0.8, 0.4, 1.4), 'head', 'bone')
    for sg in (1, -1):
        b((sg * 1.4, Y + 2.4, 6.3), (0.3, 0.8, 0.8), 'head', 'redeye', emis=1.0)
    b((1.4, Y + 1.5, 5.3), (0.3, 0.5, 0.5), 'head', 'redeye', emis=1.0); b((1.4, Y + 2.9, 5.0), (0.3, 0.4, 0.4), 'head', 'redeye', emis=1.0)
    b((0, Y + 1.15, 8.0), (0.9, 0.5, 2.6), 'jaw', 'beak'); b((0, Y + 1.42, 7.8), (0.5, 0.15, 1.8), 'jaw', 'tongue')
    b((-1.2, Y + 0.9, 1.6), (1.4, 1.4, 1.5), 'body', 'tumor', (0.3, 0.4, 0.2))
    sores(c, [(-1.9, Y + 1.2, 1.4), (1.6, Y + 1.6, -1.6), (-0.6, Y + 2.4, -2.2)], lambda p: 'body', 0.5)
    # ragged wings: arm bone exposed on the left, feathers missing
    for s, sg in (('l', 1), ('r', -1)):
        w1, w2 = 'w%s1' % s, 'w%s2' % s
        b((sg * 4.1, Y + 0.9, 0.4), (5, 0.6, 4.4), w1, 'fx'); b((sg * 9.0, Y + 0.9, 0.2), (4.8, 0.5, 3.8), w2, 'fx')
        b((sg * 4.1, Y + 1.25, 2.3), (5, 0.7, 0.8), w1, 'bone' if sg == 1 else 'fx2'); b((sg * 9.0, Y + 1.2, 1.9), (4.8, 0.6, 0.7), w2, 'bone' if sg == 1 else 'fx2')
        for k, L in enumerate((2.6, 3.0, 0, 2.2) if sg == 1 else (2.8, 0, 2.6, 2.4)):          # trailing feathers (gaps = lost)
            if L: b((sg * (2.4 + k * 1.25), Y + 0.8, -1.8 - L / 2), (1.05, 0.3, L), w1, 'fdark', (0, 0.06 * sg * k, 0))
        for k, L in enumerate((2.6, 0, 2.2, 1.8) if sg == 1 else (0, 2.6, 2.4, 0)):
            if L: b((sg * (7.4 + k * 1.2), Y + 0.8, -1.7 - L / 2), (1.0, 0.3, L), w2, 'fdark', (0, 0.1 * sg * k, 0))
        for k, L in enumerate((4.2, 4.8, 4.4, 3.4, 0) if sg == 1 else (4.0, 0, 4.6, 3.6, 2.4)):  # finger feathers
            if L: b((sg * (11.4 + L / 2), Y + 0.9, 1.7 - k * 0.95), (L, 0.3, 0.75), w2, 'fx2', (0, sg * (0.1 - 0.16 * k), 0), piv=(sg * 11.4, Y + 0.9, 1.7 - k * 0.95))
        b((sg * 0.9, Y - 2.6, -0.6), (0.5, 2.4, 0.5), 'leg%s' % s, 'legsk')
        for dx in (-0.5, 0, 0.5): b((sg * 0.9 + dx, Y - 3.9, 0.0), (0.3, 0.3, 1.5), 'leg%s' % s, 'claw', (0.3, dx * 0.8, 0), piv=(sg * 0.9, Y - 3.8, -0.6))
        b((sg * 0.9, Y - 3.9, -1.1), (0.3, 0.3, 1.0), 'leg%s' % s, 'claw')
    for dx, ry, L in ((-1.0, -0.25, 3.6), (0, 0, 4.4), (1.0, 0.25, 0), (0.5, 0.12, 3.0)):
        if L: b((dx, Y + 0.3, -3 - L / 2), (1.0, 0.3, L), 'tail', 'fdark', (0, ry, 0), piv=(dx, Y + 0.3, -3))
    return c.build(512)


def wings(a1, a2, sweep=0.0):
    return {'wl1': (0, sweep, a1), 'wl2': (0, sweep * 0.6, a2), 'wr1': (0, -sweep, -a1), 'wr2': (0, -sweep * 0.6, -a2)}


POSES = {
    'glide': dict(wings(0.18, -0.1), head=(0.15, 0.2, 0), legl=(1.2, 0, 0), legr=(1.2, 0, 0)),
    'up': dict(wings(0.75, 0.35), head=(0.1, 0, 0), legl=(1.2, 0, 0), legr=(1.2, 0, 0), tail=(-0.2, 0, 0)),
    'down': dict(wings(-0.5, -0.45), head=(-0.1, 0, 0), legl=(1.2, 0, 0), legr=(1.2, 0, 0), tail=(0.2, 0, 0)),
    'dive': dict(wings(0.5, 0.15, 0.7), body=(0.6, 0, 0), head=(-0.3, 0, 0), jaw=(0.5, 0, 0), legl=(-0.9, 0, 0), legr=(-0.7, 0, 0)),
}

if __name__ == '__main__':
    c = build(); print('boxes', len(c.lofts) // 6)
    S = 1.5   # in-game size multiplier
    def flock():
        out = []
        for pose, off in (('up', (-26, 34, -6)), ('glide', (-4, 12, 26)), ('dive', (24, 30, 6))):
            V, N = c.skin(POSES[pose]); out.append((c, (V - [0, Y, 0]) * S + np.array(off, float), N))
        return out
    sheet('CARRION CROW  -  dives in flocks', c, POSES, [
        ('Gliding, seen from above', 'glide', -2.5, (0, 20, 2), 36, None, False), ('Wings up, seen from below', 'up', -2.5, (0, 23, 2), 36, None, False),
        ('Diving at you', 'dive', -2.2, (0, 19, 2), 38, None, False), ('A flock around a player', flock, -2.3, (0, 22, 6), 11, None, True)],
        '/home/user/mutants/out/crow_sheet.jpg', dummy_at=(0, 0, 4), pitches=(0.55, -0.35, 0.15, 0.15))
