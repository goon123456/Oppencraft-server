"""Tusker: armoured mutant boar."""
import math, sys
import numpy as np
import organic as og
from mats import *


def build():
    c = og.Creature('tusker', ppu=4); B = c.bone
    B('body', None, (0, 13, 0)); B('head', 'body', (0, 13, 8.5)); B('jaw', 'head', (0, 9.2, 10.5)); B('tail', 'body', (0, 15.5, -13.5))
    for s, sg in (('l', 1), ('r', -1)):
        B('f%s_u' % s, 'body', (4.6 * sg, 10.5, 5)); B('f%s_l' % s, 'f%s_u' % s, (4.6 * sg, 5.4, 5))
        B('b%s_u' % s, 'body', (4.2 * sg, 11, -9.5)); B('b%s_l' % s, 'b%s_u' % s, (4.2 * sg, 5.6, -9))
    T = (126, 108, 100)
    c.shaders = dict(COMMON, skin=hide(T, 0, 0.0), skinm=hide(T, 2, 0.08), ribs=hide(T, 3, 0.0, ribs=True), belly=hide((168, 144, 132), 4, -0.1),
                     leg=hide((112, 96, 90), 5, 0.02), fur=fur((48, 40, 38), 7, 0.1, hide(T, 8)), head=hide((134, 112, 104), 9, 0.03),
                     snout=hide((176, 124, 122), 10, -0.05, grime=False), bristle=fur((34, 30, 30), 12, 0.6))
    b = c.box
    # body: huge shoulders, sloping back
    b((0, 13.6, 3.5), (12, 12.4, 10), 'body', 'skinm')
    b((0, 20.6, 3.2), (9, 2.6, 8), 'body', 'fur'); b((0, 22.4, 2.6), (5.4, 1.6, 5), 'body', 'fur')
    b((0, 12.8, -4.6), (10.6, 10.4, 7), 'body', 'ribs', (0.05, 0, 0))
    b((0, 12.0, -10.6), (9.6, 9.2, 6), 'body', 'skin', (0.1, 0, 0))
    b((0, 6.9, -1.5), (7.4, 2, 10), 'body', 'belly')
    # bone armour plates grown through the hide
    for sg in (1, -1):
        b((sg * 6.5, 15.2, 4.2), (1.3, 8.4, 8.4), 'body', 'bone', (0, 0, -0.08 * sg))
        b((sg * 6.9, 16.4, 4.6), (0.9, 4.4, 5), 'body', 'bone', (0, 0, -0.08 * sg))
        b((sg * 5.8, 14.0, -3.6), (1.1, 6.2, 5.6), 'body', 'bone', (0.05, 0, -0.06 * sg))
        if sg == 1: b((sg * 5.2, 13.2, -9.8), (1.1, 5, 4.4), 'body', 'bone', (0.1, 0, 0))
        chain(c, [(sg * 6.6, 19, 2.5), (sg * 8.4, 21.5, 1.0), (sg * 8.8, 24, -1.0)], 1.5, 'body', 'bone', 0.7)       # shoulder spurs
    # torn right hip: muscle and ribs
    b((-5.0, 12.4, -9.6), (0.6, 5.4, 4.6), 'body', 'musclez')
    for k in range(3): b((-5.4, 12.4, -11.0 + k * 1.4), (0.6, 5, 0.6), 'body', 'bone', (-0.15, 0, 0))
    # bristle ridge
    for k, zz in enumerate(np.arange(7.5, -13, -1.7)):
        yy = 23.2 if zz > -0.5 else 18.6 + 0.12 * zz
        if zz > 6.5: yy = 21.5
        b((0, yy + 0.8 + 0.5 * (k % 2), zz), (0.9, 3.2 + (k % 3) * 0.6, 0.9), 'body', 'bristle', (-0.5, 0, 0))
    # head (built level; the poses tilt it down)
    b((0, 13.2, 11.6), (9.4, 9.6, 7), 'head', 'head')
    b((0, 18.5, 11.8), (7.6, 1.5, 6.6), 'head', 'bone')                         # skull plate
    b((0, 19.5, 10.4), (4, 1, 3), 'head', 'bone')
    b((0, 11.6, 17.6), (5.8, 5.4, 6.6), 'head', 'head')
    b((0, 14.7, 17.2), (3.6, 1, 5.6), 'head', 'bone')                           # bony snout ridge
    b((0, 11.4, 21.3), (6.4, 5, 1.3), 'head', 'snout')                          # nose disc
    for sg in (1, -1):
        b((sg * 1.4, 11.6, 22.0), (1.1, 1.6, 0.3), 'head', 'dark')
        b((sg * 4.75, 15.0, 13.6), (0.5, 1.6, 2), 'head', 'dark'); b((sg * 4.9, 15.0, 13.7), (0.5, 0.9, 1.1), 'head', 'eye', emis=1.0)
        b((sg * 4.3, 18.2, 12.6), (1.4, 1, 3), 'head', 'skin', (0.2, 0, 0))     # brow
        b((sg * 3.05, 8.4, 19.2), (0.7, 1.2, 3.6), 'head', 'tooth')
    b((-4.9, 12.6, 12.4), (0.5, 0.8, 0.9), 'head', 'eye', emis=1.0); b((-3.1, 13.4, 17.6), (0.4, 0.7, 0.8), 'head', 'eye', emis=1.0)
    b((4.6, 19.4, 8.8), (1, 3.4, 2.6), 'head', 'skin', (-0.3, 0, -0.5)); b((-4.6, 18.4, 8.8), (1, 1.6, 2.4), 'head', 'muscle', (-0.3, 0, 0.5))
    # great tusks (right one snapped), plus a small second pair
    chain(c, [(3, 9.6, 18.6), (5.6, 9.4, 20.4), (7.2, 11.6, 22.2), (7.6, 15.2, 22.8), (6.6, 18.6, 21.8)], 1.9, 'head', 'tooth', 0.8)
    chain(c, [(-3, 9.6, 18.6), (-5.6, 9.4, 20.4), (-7.2, 11.6, 22.2), (-7.5, 13.8, 22.7)], 1.9, 'head', 'tooth', 1.5)
    # jaw
    b((0, 8.0, 15.6), (5.2, 1.8, 9), 'jaw', 'head'); b((0, 8.9, 16.6), (3.8, 0.4, 7), 'jaw', 'gum')
    for sg in (1, -1):
        chain(c, [(sg * 2.4, 8.6, 19), (sg * 3.8, 10, 20.6), (sg * 4.0, 12.6, 21.0)], 1.0, 'jaw', 'tooth', 0.5)
        for k in range(3): b((sg * 2.2, 9.3, 14.4 + k * 1.3), (0.6, 0.9, 0.7), 'jaw', 'tooth')
    # growths
    b((4.9, 18.8, -2.8), (3.4, 3.2, 3.6), 'body', 'tumor', (0.3, 0.5, 0.2)); b((5.6, 16.4, -5.6), (2.2, 2.2, 2.4), 'body', 'tumor', (0.5, 0.2, 0.3))
    b((-2.6, 18.6, -8.6), (2.4, 2, 2.6), 'body', 'tumor', (0.2, 0.4, 0.5))
    sores(c, [(6.3, 19.6, -2.2), (6.6, 16.8, -5), (-3.2, 19.6, -8), (-6.2, 10.4, 1.5), (6.2, 9.6, -2.5), (-5.6, 14.2, -6.4), (3.4, 17.0, 16.4), (-5.5, 9.5, -12)], lambda p: 'head' if p[2] > 9 else 'body')
    chain(c, [(0, 15.5, -13.2), (0, 14.5, -15.4), (0.6, 12, -16.4), (0.2, 9.6, -16.0)], 1.1, 'tail', 'skin', 0.6); b((0.2, 8.2, -15.9), (1.3, 2.2, 1.3), 'tail', 'bristle')
    # legs with cloven hooves
    for s, sg in (('l', 1), ('r', -1)):
        b((sg * 4.7, 8.6, 5), (3.8, 6.4, 4.8), 'f%s_u' % s, 'leg'); b((sg * 4.7, 3.6, 5.2), (2.6, 4.4, 3), 'f%s_l' % s, 'leg')
        b((sg * 4.3, 9.0, -9.6), (3.8, 7, 5.4), 'b%s_u' % s, 'leg', (-0.15, 0, 0)); b((sg * 4.3, 3.7, -9.0), (2.4, 4.8, 2.8), 'b%s_l' % s, 'leg', (0.1, 0, 0))
        for dx in (-0.75, 0.75):
            b((sg * 4.7 + dx, 0.9, 6.0), (1.25, 1.8, 3), 'f%s_l' % s, 'hoof'); b((sg * 4.3 + dx, 0.9, -8.2), (1.15, 1.8, 2.8), 'b%s_l' % s, 'hoof')
    return c.build(1024)


POSES = {
    'stand': {'head': (0.28, 0.25, 0), 'jaw': (0.12, 0, 0)},
    'side': {'head': (0.3, 0, 0), 'jaw': (0.25, 0, 0), 'fl_u': (-0.2, 0, 0), 'fr_u': (0.15, 0, 0), 'bl_u': (0.15, 0, 0), 'br_u': (-0.15, 0, 0)},
    'charge': {'body': (0.14, 0, 0), 'head': (0.5, 0, 0), 'jaw': (0.3, 0, 0), 'fl_u': (-0.9, 0, 0), 'fl_l': (0.5, 0, 0), 'fr_u': (0.5, 0, 0), 'fr_l': (0.6, 0, 0),
               'bl_u': (0.8, 0, 0), 'bl_l': (0.2, 0, 0), 'br_u': (-0.5, 0, 0), 'br_l': (0.7, 0, 0), 'tail': (-1.2, 0, 0)},
}

if __name__ == '__main__':
    c = build(); print('boxes', len(c.lofts) // 6)
    sheet('TUSKER  -  armoured mutant boar', c, POSES, [
        ('Standing', 'stand', -2.3, (0, 12.5, 3), 23, None, False), ('Side view', 'side', -1.571, (0, 12.5, 4), 22, None, False),
        ('Charging', 'charge', -2.0, (0, 12.5, 4), 23, {'body': (0, 1.5, 0)}, False), ('Size next to a player', 'stand', -2.2, (6, 15, 2), 16, None, True)],
        '/home/user/mutants/out/tusker_sheet.jpg', dummy_at=(17, 0, -4))
