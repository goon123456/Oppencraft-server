TEX = 128
PIVOTS = {'head': (0, 0, 0), 'hat': (0, 0, 0), 'body': (0, 0, 0), 'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0),
          'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}

def B(name, part, pos, size, deform=0.0, mirror_of=None, mat=None):
    return dict(name=name, part=part, pos=pos, size=size, deform=deform, mirror_of=mirror_of, mat=mat or name)

OUTER_CHILDREN = {
    'skirt_r': ('body', (-1.9, 12.0, 0.0), (0.0, 0.0, 0.0)),
    'skirt_l': ('body', (1.9, 12.0, 0.0), (0.0, 0.0, 0.0)),
}
OUTER = [
    B('crown', 'head', (-4, -8.5, -4), (8, 7, 8), 0.9),
    B('cap', 'head', (-3.5, -10.2, -3.5), (7, 1, 7), 0.0),
    B('front_flap', 'head', (-4, -8.3, -5.4), (8, 3, 1), 0.3),
    B('ear', 'head', (-5.5, -6.3, -2.5), (1, 4, 8), 0.1),
    B('ear', 'head', (4.5, -6.3, -2.5), (1, 4, 8), 0.1, mirror_of='ear'),
    B('ear_tip', 'head', (-5.55, -2.2, -1.5), (1, 1, 3), 0.0),
    B('ear_tip', 'head', (4.55, -2.2, -1.5), (1, 1, 3), 0.0, mirror_of='ear_tip'),
    B('back_flap', 'head', (-4.5, -6.3, 4.6), (9, 4, 1), 0.1),
    B('scarf', 'head', (-4.5, -2.7, -4.5), (9, 2, 9), 0.0),
    B('torso', 'body', (-4, 0.0, -2), (8, 11, 4), 0.5),
    B('collar_a', 'body', (-3, -0.6, -4.6), (6, 2, 2), 0.0),
    B('collar_b', 'body', (-2, 1.4, -3.6), (4, 1, 1), 0.0),
    B('collar_c', 'body', (-1, 2.4, -3.6), (2, 1, 1), 0.0),
    B('belt', 'body', (-3, 8.9, -3.2), (6, 1, 1), 0.0),
    B('belt', 'body', (-3, 8.9, 2.2), (6, 1, 1), 0.0),
    B('skirt', 'skirt_r', (-2.7, -0.5, -3), (5, 9, 6), 0.0),
    B('skirt', 'skirt_l', (-2.3, -0.5, -3), (5, 9, 6), 0.0, mirror_of='skirt'),
    B('sleeve', 'right_arm', (-4, -2.3, -3), (6, 10, 6), 0.0),
    B('board', 'right_arm', (-3.9, -2.55, -1), (3, 1, 2), 0.0),
    B('glove', 'right_arm', (-3, 7, -2), (4, 3, 4), 0.7),
    B('sleeve', 'left_arm', (-2, -2.3, -3), (6, 10, 6), 0.0, mirror_of='sleeve'),
    B('board', 'left_arm', (0.9, -2.55, -1), (3, 1, 2), 0.0, mirror_of='board'),
    B('glove', 'left_arm', (-1, 7, -2), (4, 3, 4), 0.7, mirror_of='glove'),
    B('shaft', 'right_leg', (-2, 5, -2), (4, 7, 4), 0.4),
    B('foot', 'right_leg', (-2.8, 10.3, -4.3), (5, 2, 7), 0.0),
    B('shaft', 'left_leg', (-2, 5, -2), (4, 7, 4), 0.4, mirror_of='shaft'),
    B('foot', 'left_leg', (-2.2, 10.3, -4.3), (5, 2, 7), 0.0, mirror_of='foot'),
]
INNER_CHILDREN = {}
INNER = [
    B('waist', 'body', (-4, 7, -2), (8, 5, 4), 0.3),
    B('leg', 'right_leg', (-2, 0, -2), (4, 12, 4), 0.3),
    B('leg', 'left_leg', (-2, 0, -2), (4, 12, 4), 0.3, mirror_of='leg'),
]

def pack(boxes, tex=TEX):
    uniq = []
    for b in boxes:
        if b['mirror_of'] is None and b['name'] not in [u['name'] for u in uniq]:
            uniq.append(b)
    uniq.sort(key=lambda b: -(b['size'][2] + b['size'][1]))
    uv = {}; x = 0; y = 0; rowh = 0
    for b in uniq:
        w, h, d = b['size']
        iw, ih = 2 * d + 2 * w, d + h
        if x + iw > tex:
            x = 0; y += rowh; rowh = 0
        uv[b['name']] = (x, y)
        x += iw; rowh = max(rowh, ih)
    assert y + rowh <= tex, ('texture too small', y + rowh)
    return uv

def faces(u, v, w, h, d):
    return {
        'top':    (u + d, v, u + d + w, v + d),
        'bottom': (u + d + w, v, u + d + 2 * w, v + d),
        'right':  (u, v + d, u + d, v + d + h),
        'front':  (u + d, v + d, u + d + w, v + d + h),
        'left':   (u + d + w, v + d, u + 2 * d + w, v + d + h),
        'back':   (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }
