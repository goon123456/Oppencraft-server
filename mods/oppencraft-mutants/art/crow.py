"""Carrion crow: oversized, half-bald mutant crow."""
import math
import numpy as np
import organic as og
from mats import *

Y = 20.0


def build():
    c = og.Creature('crow', ppu=8); B = c.bone
    B('body', None, (0, Y, 0)); B('head', 'body', (0, Y + 1.2, 3.2)); B('jaw', 'head', (0, Y + 1.5, 6.6)); B('tail', 'body', (0, Y + 0.4, -3))
    for s, sg in (('l', 1), ('r', -1)):
        B('w%s1' % s, 'body', (1.6 * sg, Y + 0.9, 0.6)); B('w%s2' % s, 'w%s1' % s, (6.6 * sg, Y + 0.9, 0.6)); B('leg%s' % s, 'body', (0.9 * sg, Y - 1.4, -0.6))
    c.shaders = dict(COMMON, fz=feather(0, 'z', 0.24), fz2=feather(2, 'z', 0.5), fx=feather(3, 'x', 0.3), fx2=feather(5, 'x', 0.45), fdark=feather(7, 'z', 0.6), fd2=feather(13, 'z', 0.75),
                     bare=hide((182, 120, 122), 9, 0.03, grime=False), beak=lambda P, N: full(P, c3(70, 64, 58)) * (1 + 0.5 * vnoise(P, (0.3, 0.3, 1.5), 151))[..., None],
                     beaktip=lambda P, N: full(P, c3(40, 36, 34)) * (1 + 0.4 * vnoise(P, (0.3, 0.3, 1.5), 152))[..., None],
                     legsk=hide((150, 130, 110), 11, -0.2, grime=False), redeye=lambda P, N: full(P, c3(255, 70, 50)))
    b = c.box
    # ---- body: deep chest tapering to the rump, hunched shoulders
    b((0, Y + 0.1, 1.6), (4.0, 3.8, 3.2), 'body', 'fz'); b((0, Y, -0.9), (3.6, 3.3, 2.6), 'body', 'fz'); b((0, Y + 0.1, -2.7), (2.7, 2.4, 1.8), 'body', 'fz')
    b((0, Y + 2.0, 0.9), (3.0, 0.9, 3.4), 'body', 'fz2'); b((0, Y + 1.75, -1.6), (2.3, 0.7, 2.4), 'body', 'fz')
    b((0, Y - 0.3, 3.3), (3.0, 2.9, 1.0), 'body', 'fz2')
    for sg in (1, -1):                                                             # shoulders
        b((sg * 2.0, Y + 1.0, 1.1), (1.0, 1.7, 2.6), 'body', 'fz2', (0, 0, -0.25 * sg))
    # ragged mantle feathers standing up along the back
    for k, (x, z, L, rx) in enumerate(((0.7, 1.8, 1.9, 0.55), (-0.8, 1.2, 2.2, 0.5), (0.2, 0.3, 2.4, 0.42), (-0.5, -0.8, 2.1, 0.36), (0.9, -1.2, 1.8, 0.4), (0, -2.2, 2.2, 0.28), (-1.0, -2.0, 1.6, 0.3))):
        b((x, Y + 2.3, z - L / 2), (0.8, 0.3, L), 'body', 'fd2' if k % 2 else 'fdark', (-rx, 0.15 * (x > 0) - 0.07, 0), piv=(x, Y + 2.3, z))
    # torn-open breast: muscle, keel bone and ribs
    b((0, Y - 1.9, 0.9), (2.4, 0.8, 4.0), 'body', 'musclez'); b((0, Y - 2.45, 1.0), (0.5, 0.8, 3.8), 'body', 'bone'); b((0, Y - 2.9, 2.2), (0.35, 0.5, 1.2), 'body', 'bone')
    for k in range(4):
        for sg in (1, -1): b((sg * 1.25, Y - 1.9, -0.6 + k * 1.0), (0.35, 1.5, 0.4), 'body', 'bone', (0.12, 0, 0.36 * sg))
    for sg, zs in ((1, (2.6, 0.2, -1.4)), (-1, (1.6, -0.6))):                       # shaggy flank feathers hanging over the wound
        for k, z in enumerate(zs): b((sg * 1.95, Y - 1.2, z), (0.35, 1.7 - 0.3 * k, 1.0), 'body', 'fdark', (0.2, 0, 0.12 * sg))
    b((-1.5, Y + 0.7, 2.7), (1.5, 1.5, 1.5), 'body', 'tumor', (0.3, 0.4, 0.2)); b((-2.0, Y + 0.1, 1.9), (0.9, 0.9, 0.9), 'body', 'tumor', (0.5, 0.2, 0.4))
    sores(c, [(-2.2, Y + 1.3, 2.4), (1.9, Y + 1.5, -1.4), (-0.5, Y + 2.3, -2.6), (1.3, Y - 1.5, 2.9)], lambda p: 'body', 0.5)
    # ---- neck: bare, wrinkled, with a feather ruff at the base
    chain(c, [(0, Y + 0.5, 3.0), (0, Y + 1.2, 4.2), (0, Y + 1.9, 5.0)], (1.7, 1.7), 'head', 'bare', th_end=(1.5, 1.5))
    b((0, Y + 0.95, 3.75), (2.0, 0.4, 0.5), 'head', 'bare', (-0.5, 0, 0))
    for k in range(8):
        a = k * math.pi / 4 + 0.2
        b((math.sin(a) * 1.35, Y + 0.45 + math.cos(a) * 1.35, 3.7), (0.8, 0.8, 1.5 + 0.5 * (k % 2)), 'body', 'fd2' if k % 3 else 'fz2', (-0.45 * math.cos(a), 0.45 * math.sin(a), a))
    # ---- head: narrow skull, heavy brow, cracked crown, long hooked beak
    b((0, Y + 2.1, 5.9), (2.3, 2.3, 2.7), 'head', 'fz'); b((0, Y + 2.3, 4.5), (1.9, 1.9, 0.9), 'head', 'fz2')
    b((0, Y + 3.35, 5.7), (1.5, 0.35, 2.0), 'head', 'bone'); b((0.5, Y + 3.5, 5.0), (0.5, 0.3, 0.9), 'head', 'bone', (0, 0.3, 0))
    for k, (x, L) in enumerate(((-0.6, 1.6), (0.1, 2.0), (0.7, 1.3))):               # ragged crest
        b((x, Y + 3.4, 4.6 - L / 2), (0.45, 0.3, L), 'head', 'fd2', (-0.5 - 0.1 * k, 0, 0), piv=(x, Y + 3.4, 4.6))
    for sg in (1, -1):
        b((sg * 1.05, Y + 2.95, 6.5), (0.5, 0.45, 1.5), 'head', 'fdark', (0.18, 0, 0))                         # brow
        b((sg * 1.18, Y + 2.45, 6.6), (0.25, 0.5, 0.6), 'head', 'redeye', emis=1.0)
        b((sg * 1.1, Y + 1.5, 6.6), (0.3, 0.7, 1.3), 'head', 'bare')                                          # bald cheek
    b((1.2, Y + 1.75, 5.6), (0.25, 0.4, 0.4), 'head', 'redeye', emis=1.0)            # one extra eye
    b((0, Y + 2.35, 8.1), (1.3, 1.15, 2.0), 'head', 'beak'); b((0, Y + 2.2, 9.7), (1.0, 0.95, 1.5), 'head', 'beak')
    b((0, Y + 1.95, 10.8), (0.7, 0.8, 0.9), 'head', 'beaktip', (0.35, 0, 0)); b((0, Y + 1.35, 11.1), (0.45, 0.8, 0.45), 'head', 'beaktip', (0.15, 0, 0))   # hook
    b((0, Y + 3.0, 7.9), (0.6, 0.35, 1.5), 'head', 'bone'); b((0.67, Y + 2.5, 8.2), (0.1, 0.3, 0.5), 'head', 'dark'); b((-0.67, Y + 2.5, 8.2), (0.1, 0.3, 0.5), 'head', 'dark')
    for k in range(3):
        for sg in (1, -1): b((sg * 0.5, Y + 1.6, 7.6 + k * 0.9), (0.2, 0.45, 0.25), 'head', 'tooth', (0, 0, 0.15 * sg))
    b((0, Y + 1.3, 7.9), (1.0, 0.5, 2.4), 'jaw', 'beak'); b((0, Y + 1.3, 9.5), (0.7, 0.4, 1.2), 'jaw', 'beaktip'); b((0, Y + 1.58, 7.8), (0.5, 0.15, 2.0), 'jaw', 'tongue')
    b((0, Y + 0.9, 7.0), (0.9, 0.6, 1.0), 'jaw', 'bare')                             # throat wattle
    for k in range(2):
        for sg in (1, -1): b((sg * 0.4, Y + 1.7, 8.2 + k * 0.8), (0.18, 0.35, 0.22), 'jaw', 'tooth')
    # ---- wings: arm, two layers of coverts, separate flight feathers (some lost, left arm bone bare)
    for s, sg in (('l', 1), ('r', -1)):
        w1, w2 = 'w%s1' % s, 'w%s2' % s
        bare_arm = sg == 1
        b((sg * 4.1, Y + 1.15, 2.2), (5.2, 0.95, 1.0), w1, 'bone' if bare_arm else 'fx2'); b((sg * 9.0, Y + 1.1, 1.9), (4.8, 0.8, 0.85), w2, 'bone' if bare_arm else 'fx2')
        b((sg * 6.6, Y + 1.15, 2.1), (1.1, 1.1, 1.2), w1, 'muscle' if bare_arm else 'fx')                       # elbow joint
        if bare_arm: b((sg * 3.0, Y + 1.2, 2.2), (2.2, 1.05, 1.1), w1, 'muscle')
        b((sg * 4.1, Y + 0.95, 0.75), (5.0, 0.55, 2.3), w1, 'fx'); b((sg * 9.0, Y + 0.92, 0.6), (4.8, 0.5, 2.0), w2, 'fx')   # coverts base
        for k in range(5):                                                         # upper coverts, overlapping scales
            L = (1.9, 2.2, 1.7, 2.1, 1.8)[k]
            b((sg * (2.2 + k * 1.05), Y + 1.3, 1.6 - L / 2), (0.95, 0.3, L), w1, 'fz2' if (k + sg) % 2 else 'fdark', (-0.1, 0.05 * sg, 0), piv=(sg * (2.2 + k * 1.05), Y + 1.3, 1.6))
        for k in range(4):
            L = (1.8, 1.5, 1.9, 1.4)[k]
            b((sg * (7.3 + k * 1.1), Y + 1.22, 1.4 - L / 2), (1.0, 0.28, L), w2, 'fdark' if (k + sg) % 2 else 'fz2', (-0.1, 0.07 * sg, 0), piv=(sg * (7.3 + k * 1.1), Y + 1.22, 1.4))
        for k, L in enumerate((3.6, 4.2, 4.6, 0, 4.4) if sg == 1 else (3.8, 4.4, 0, 4.7, 4.3)):     # secondaries
            if L: b((sg * (2.1 + k * 1.08), Y + 0.78 - 0.05 * (k % 2), -0.1 - L / 2), (1.0, 0.25, L), w1, 'fdark' if k % 2 else 'fd2', (0, 0.05 * sg * k, 0), piv=(sg * (2.1 + k * 1.08), Y + 0.78, -0.1))
        for k, L in enumerate((4.6, 4.2, 0, 4.4) if sg == 1 else (0, 4.6, 4.5, 4.0)):
            if L: b((sg * (7.3 + k * 1.1), Y + 0.76 - 0.05 * (k % 2), -0.2 - L / 2), (1.0, 0.25, L), w2, 'fd2' if k % 2 else 'fdark', (0, sg * (0.12 + 0.1 * k), 0), piv=(sg * (7.3 + k * 1.1), Y + 0.76, -0.2))
        for k, L in enumerate((5.0, 5.8, 5.6, 0, 4.4, 3.4) if sg == 1 else (4.8, 0, 5.8, 5.2, 4.6, 0)):   # primaries, fanned fingers
            if L:
                z0 = 1.9 - k * 0.6
                b((sg * (11.2 + L / 2), Y + 0.9 - 0.04 * k, z0), (L, 0.25, 0.7), w2, 'fx2' if k % 2 else 'fx', (0, sg * (0.02 - 0.2 * k), 0), piv=(sg * 11.2, Y + 0.9, z0))
                b((sg * (11.2 + L + 0.5), Y + 0.9 - 0.04 * k, z0), (1.0, 0.2, 0.45), w2, 'fx2', (0, sg * (0.02 - 0.2 * k), 0), piv=(sg * 11.2, Y + 0.9, z0))   # pointed tip
        if bare_arm: b((sg * 11.6, Y + 1.15, 1.9), (0.9, 0.5, 0.5), w2, 'claw', (0, 0.4, 0))       # wing claw
        # legs: feathered thigh, scaly shank, long talons
        lg = 'leg%s' % s
        b((sg * 0.9, Y - 1.9, -0.6), (1.1, 1.5, 1.2), lg, 'fdark'); b((sg * 0.9, Y - 3.0, -0.6), (0.5, 1.8, 0.5), lg, 'legsk')
        for dx in (-0.55, 0, 0.55):
            b((sg * 0.9 + dx, Y - 3.9, 0.1), (0.3, 0.3, 1.5), lg, 'legsk', (0.25, dx * 0.8, 0), piv=(sg * 0.9, Y - 3.8, -0.6))
            b((sg * 0.9 + dx, Y - 4.1, 1.1), (0.22, 0.3, 0.7), lg, 'claw', (0.75, dx * 0.8, 0), piv=(sg * 0.9, Y - 3.8, -0.6))
        b((sg * 0.9, Y - 3.95, -1.2), (0.3, 0.3, 1.0), lg, 'claw', (-0.3, 0, 0))
    # ---- tail: two-layer fan with gaps
    for dx, ry, L in ((-1.3, -0.42, 3.6), (-0.65, -0.2, 4.6), (0, 0, 5.0), (0.65, 0.2, 0), (1.3, 0.42, 3.8)):
        if L: b((dx, Y + 0.3, -3 - L / 2), (0.95, 0.25, L), 'tail', 'fdark', (0, ry, 0), piv=(dx, Y + 0.3, -3))
    for dx, ry, L in ((-0.9, -0.3, 2.6), (0, -0.05, 3.0), (0.8, 0.3, 2.4)):
        b((dx, Y + 0.6, -3 - L / 2), (0.95, 0.25, L), 'tail', 'fd2', (-0.08, ry, 0), piv=(dx, Y + 0.6, -3))
    b((0, Y + 0.4, -3.2), (2.0, 1.1, 1.0), 'tail', 'fz2')
    return c.build(1024)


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
