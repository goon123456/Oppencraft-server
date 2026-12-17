"""The Two-Head: giant two-headed mutant bear (mini-boss)."""
import math
import numpy as np
import organic as og
from mats import *


def build():
    c = og.Creature('bear', ppu=4); B = c.bone
    B('hips', None, (0, 22, -13)); B('chest', 'hips', (0, 24, -2)); B('tail', 'hips', (0, 26, -18.5))
    B('neckL', 'chest', (4.8, 26, 11)); B('headL', 'neckL', (6, 27, 16)); B('jawL', 'headL', (6, 23.6, 19.5))
    B('neckR', 'chest', (-4.8, 25, 11)); B('headR', 'neckR', (-6.4, 24.4, 15.5)); B('jawR', 'headR', (-6.4, 21.4, 18.4))
    for s, sg in (('l', 1), ('r', -1)):
        B('f%s_u' % s, 'chest', (8.6 * sg, 27, 6)); B('f%s_l' % s, 'f%s_u' % s, (8.6 * sg, 15, 6.4)); B('f%s_p' % s, 'f%s_l' % s, (8.6 * sg, 4, 7))
        B('b%s_u' % s, 'hips', (7.6 * sg, 23, -13)); B('b%s_l' % s, 'b%s_u' % s, (7.6 * sg, 12, -13.4)); B('b%s_p' % s, 'b%s_l' % s, (7.6 * sg, 3.6, -13))
    T = (170, 142, 132); FC = (92, 70, 54)
    under = hide(T, 20, 0.02)
    c.shaders = dict(COMMON, skin=hide(T, 0, 0.0, fur=-0.02, furcol=FC), skinm=hide(T, 2, 0.1, fur=-0.1, furcol=FC), ribs=hide(T, 3, 0.03, ribs=True),
                     belly=hide((196, 170, 158), 4, -0.05), fur=fur(FC, 7, 0.2, under), fur2=fur((80, 60, 48), 9, 0.3, under), furd=fur((62, 48, 40), 11, 0.42, under),
                     head=hide((160, 134, 124), 13, 0.03, fur=0.0, furcol=FC), dead=hide((150, 150, 132), 15, 0.14, grime=False),
                     paw=hide((120, 100, 94), 17, 0.0, fur=-0.05, furcol=FC), nose=lambda P, N: full(P, c3(40, 32, 34)))
    b = c.box
    # ---- body
    b((0, 22, -13), (15, 15, 10.4), 'hips', 'fur'); b((0, 23, -4), (16.4, 16.4, 9.4), 'chest', 'ribs'); b((0, 24, 6), (18.4, 18.4, 12.4), 'chest', 'fur2')
    b((0, 34.6, 5), (12.4, 4.2, 10.4), 'chest', 'furd'); b((0, 37.4, 4.2), (7.4, 2.6, 6.4), 'chest', 'furd')
    b((0, 13.6, -3), (11, 3, 15), 'chest', 'belly'); b((0, 30.6, -13.4), (10, 2.4, 8), 'hips', 'skin')
    for sg in (1, -1):
        b((sg * 9.5, 30, 5.6), (1.6, 7, 9), 'chest', 'skinm', (0, 0, -0.1 * sg))                 # bare shoulder slabs
    # left flank ripped open: muscle and five ribs
    b((8.0, 22.6, -4.2), (0.9, 9, 7.6), 'chest', 'musclez')
    for k in range(5): b((8.6, 22.6, -7.2 + k * 1.55), (0.8, 9.6, 0.8), 'chest', 'bone', (-0.14, 0, 0))
    # bone spurs down the spine, big ones over the shoulders
    for k, (zz, yy, L) in enumerate(((7.5, 38, 4.4), (4, 39.6, 5.6), (0.5, 38.4, 4.6), (-3, 32.4, 3.4), (-6.5, 32.2, 3), (-10, 32.4, 3.2), (-13.5, 32.2, 2.6), (-16.5, 31, 2.2))):
        chain(c, [(0, yy - 1.4, zz), (0, yy + L * 0.55, zz - L * 0.5), (0, yy + L, zz - L * 1.1)], 1.9 if k < 3 else 1.5, 'chest' if zz > -8.5 else 'hips', 'bone', 0.7)
    for sg in (1, -1):
        chain(c, [(sg * 7, 34.4, 7.5), (sg * 10.4, 37.4, 6.4), (sg * 12, 41, 4.4)], 1.8, 'chest', 'bone', 0.8)
    # ---- growths
    b((-1, 30.4, 12.6), (4.4, 4.4, 4.4), 'chest', 'tumor', (0.3, 0.5, 0.2)); b((1.6, 33.6, 11.2), (3, 3, 3), 'chest', 'tumor', (0.5, 0.2, 0.4))
    b((-9.6, 27, 0.6), (3.6, 4.4, 4.4), 'chest', 'tumor', (0.2, 0.3, 0.5)); b((-10, 23, -2.6), (2.6, 2.6, 3), 'chest', 'tumor', (0.4, 0.4, 0.1))
    b((6.4, 30.6, -15.4), (3, 3, 3.4), 'hips', 'tumor', (0.3, 0.2, 0.4))
    sores(c, [(-0.4, 33, 14.2), (2.6, 35.4, 12), (-11.6, 28.6, 1.2), (-11.2, 23.6, -3), (7.8, 32.4, -15.6), (9.6, 18, 9.6), (-9.6, 16.4, 4), (9.3, 26, -9.5),
              (-7.8, 20, -15.5), (4, 36.5, -1.5), (-5, 37, 8.5), (8.2, 16.5, -12)], lambda p: 'chest' if p[2] > -8.5 else 'hips', 1.2)
    # ---- left head: the live one
    chain(c, [(4.6, 26, 10.6), (6, 26.8, 16.6)], (7.4, 8.4), 'neckL', 'fur2')
    H = 'headL'
    b((6, 27.2, 19.6), (8.8, 8.2, 7.6), H, 'head'); b((6, 31.2, 21.6), (9, 1.6, 3.4), H, 'fur2', (0.15, 0, 0)); b((6, 25.4, 25.6), (5.2, 4.6, 5.6), H, 'head')
    b((6, 27.9, 25.2), (3, 0.9, 4.8), H, 'skin'); b((6, 26.6, 28.6), (3, 2.2, 0.9), H, 'nose'); b((6, 23.0, 25.6), (4.6, 0.5, 5), H, 'gum')
    for sg in (1, -1):
        b((6 + sg * 4.25, 28.2, 22.2), (0.5, 1.8, 2.2), H, 'dark'); b((6 + sg * 4.4, 28.2, 22.3), (0.5, 1.0, 1.2), H, 'eye', emis=1.0)
        b((6 + sg * 3.8, 32.2, 17.6), (2.2, 2.4, 1), H, 'fur2' if sg == 1 else 'muscle', (-0.2, 0, -0.3 * sg))
        for k in range(3): b((6 + sg * 2.1, 22.3 - 0.2 * (k % 2), 23.9 + k * 1.2), (0.7, 1.3, 0.7), H, 'tooth')
        b((6 + sg * 2.0, 21.6, 27.6), (0.9, 2.8, 0.9), H, 'tooth', (0.1, 0, 0))
    b((6 + 4.4, 26.2, 20.6), (0.5, 0.8, 0.9), H, 'eye', emis=1.0)
    J = 'jawL'
    b((6, 21.6, 22.6), (5, 2, 9.4), J, 'head'); b((6, 22.8, 23.4), (3.6, 0.4, 7.4), J, 'gum'); b((6, 23.1, 24), (2.4, 0.5, 6), J, 'tongue')
    for sg in (1, -1):
        for k in range(3): b((6 + sg * 2.1, 23.4, 22.6 + k * 1.2), (0.6, 1.2, 0.6), J, 'tooth')
        b((6 + sg * 1.7, 24.0, 26.8), (0.9, 2.6, 0.9), J, 'tooth', (-0.1, 0, 0))
    # ---- right head: smaller, half rotted to the skull, jaw hanging
    chain(c, [(-4.6, 25, 10.6), (-6.4, 24.4, 15.6)], (6.2, 7), 'neckR', 'skinm')
    H = 'headR'
    b((-6.4, 24.6, 18.4), (7.2, 6.8, 6.4), H, 'dead'); b((-6.4, 23.0, 23.6), (4.4, 3.8, 5), H, 'dead'); b((-6.4, 24.0, 26.3), (2.6, 1.8, 0.8), H, 'nose')
    b((-9.75, 25, 18.6), (0.8, 6, 5.6), H, 'bone'); b((-8.4, 23.4, 23.6), (0.6, 3.2, 4.6), H, 'bone'); b((-6.4, 28.3, 18), (5, 0.8, 4.4), H, 'bone')
    b((-10.1, 25.8, 20.2), (0.5, 2.2, 2.4), H, 'dark')                                             # empty socket
    b((-2.95, 25.6, 20.4), (0.5, 1.6, 1.9), H, 'dark'); b((-2.8, 25.6, 20.5), (0.5, 0.9, 1.0), H, 'milky', emis=0.7)
    b((-3.6, 28.6, 16), (1.8, 2, 0.9), H, 'dead', (-0.2, 0, 0.4))
    for k in range(4): b((-8.4, 20.9, 21.6 + k * 1.15), (0.6, 1.2, 0.6), H, 'tooth')
    b((-4.6, 20.7, 25.4), (0.8, 2.2, 0.8), H, 'tooth'); b((-8.2, 20.7, 25.4), (0.8, 2.4, 0.8), H, 'tooth')
    J = 'jawR'
    b((-6.4, 20.0, 21.4), (4.2, 1.6, 8), J, 'dead'); b((-6.4, 20.9, 22), (3, 0.4, 6.4), J, 'gum'); b((-5.6, 20.9, 25.6), (1.8, 0.5, 5), J, 'tongue', (0.2, -0.15, 0))
    for sg in (1, -1):
        b((-6.4 + sg * 1.6, 21.8, 24.6), (0.8, 2, 0.8), J, 'tooth')
    # ---- legs
    for s, sg in (('l', 1), ('r', -1)):
        b((sg * 8.6, 22, 6), (6.2, 12.4, 8.4), 'f%s_u' % s, 'fur' if sg == 1 else 'skinm'); b((sg * 8.6, 9.2, 6.6), (5, 12.4, 5.8), 'f%s_l' % s, 'fur2')
        b((sg * 8.6, 15, 3.2), (1.6, 1.6, 2.6), 'f%s_u' % s, 'bone', (0.5, 0, 0))
        b((sg * 8.6, 1.7, 8.6), (6.2, 3.4, 8.4), 'f%s_p' % s, 'paw')
        b((sg * 7.6, 18, -13), (6.2, 12.4, 9.4), 'b%s_u' % s, 'fur2' if sg == 1 else 'fur'); b((sg * 7.6, 7.6, -13.6), (4.8, 9.4, 5.6), 'b%s_l' % s, 'skin')
        b((sg * 7.6, 1.6, -11.4), (5.6, 3.2, 9), 'b%s_p' % s, 'paw')
        for dx in (-2.1, -0.7, 0.7, 2.1):
            chain(c, [(sg * 8.6 + dx, 2.2, 12.4), (sg * 8.6 + dx * 1.1, 1.6, 14.6), (sg * 8.6 + dx * 1.15, 0.4, 16)], 1.1, 'f%s_p' % s, 'claw', 0.6)
            chain(c, [(sg * 7.6 + dx * 0.9, 1.8, -7.2), (sg * 7.6 + dx, 0.5, -5)], 1.0, 'b%s_p' % s, 'claw', 0.6)
    b((0, 25.6, -19.2), (3, 3, 2.4), 'tail', 'furd')
    return c.build(1024)


POSES = {
    'stand': {'neckL': (0.1, 0.3, 0), 'headL': (0.2, 0.15, 0), 'jawL': (0.3, 0, 0), 'neckR': (0.3, -0.1, 0), 'headR': (0.3, 0.2, 0.3), 'jawR': (0.55, 0, 0)},
    'side': {'neckL': (0.25, 0, 0), 'headL': (0.1, 0, 0), 'jawL': (0.75, 0, 0), 'neckR': (0.45, 0, 0), 'headR': (0.35, 0, 0.25), 'jawR': (0.6, 0, 0),
             'fl_u': (-0.25, 0, 0), 'fl_p': (0.25, 0, 0), 'fr_u': (0.2, 0, 0), 'fr_p': (-0.2, 0, 0), 'bl_u': (0.18, 0, 0), 'bl_p': (-0.18, 0, 0), 'br_u': (-0.18, 0, 0), 'br_p': (0.18, 0, 0)},
    'rear': {'hips': (-1.05, 0, 0), 'chest': (-0.1, 0, 0), 'bl_u': (1.0, 0, 0), 'br_u': (1.1, 0, 0), 'bl_l': (0.05, 0, 0),
             'neckL': (0.7, 0.2, 0), 'headL': (0.3, 0, 0), 'jawL': (0.9, 0, 0), 'neckR': (0.9, -0.2, 0), 'headR': (0.5, 0, 0.3), 'jawR': (0.7, 0, 0),
             'fl_u': (-0.55, 0, 0.4), 'fl_l': (-0.7, 0, 0), 'fl_p': (0.9, 0, 0), 'fr_u': (0.5, 0, -0.35), 'fr_l': (-1.1, 0, 0), 'fr_p': (0.9, 0, 0), 'bl_p': (0.05, 0, 0)},
}

if __name__ == '__main__':
    c = build(); print('boxes', len(c.lofts) // 6)
    S = 1.3   # in-game size multiplier
    def big():
        V, N = c.skin(POSES['stand']); return [(c, V * S, N)]
    sheet('THE TWO-HEAD  -  giant mutant bear (mini-boss)', c, POSES, [
        ('Standing', 'stand', -2.35, (0, 20, 4), 13.5, None, False), ('Side view, roaring', 'side', -1.571, (0, 20, 4), 13.5, None, False),
        ('Rearing up to swipe', 'rear', -2.2, (0, 30, -6), 9.5, {'hips': (0, 2, 0)}, False), ('Size next to a player', big, -2.3, (10, 24, 4), 9, None, True)],
        '/home/user/mutants/out/bear_sheet.jpg', dummy_at=(30, 0, 6))
