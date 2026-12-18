PIVOTS = {'head': (0, 0, 0), 'hat': (0, 0, 0), 'body': (0, 0, 0), 'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0),
          'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}

def B(name, part, pos, size, deform=0.0, mirror_of=None, mat=None):
    return dict(name=name, part=part, pos=pos, size=size, deform=deform, mirror_of=mirror_of, mat=mat or name)

OUTER_CHILDREN = {
    'filter_r': ('head', (-2.6, -1.6, -5.6), (0.35, 0.55, 0.0)),
    'filter_l': ('head', (2.6, -1.6, -5.6), (0.35, -0.55, 0.0)),
    'tank':     ('body', (0.0, 0.0, 3.0), (0.0, 0.0, 0.0)),
}
OUTER = [
    B('hood', 'head', (-4, -8, -4), (8, 8, 8), 1.0),
    B('visor', 'head', (-3.5, -6.6, -5.6), (7, 4, 1), 0.0),
    B('snout', 'head', (-1.5, -2.8, -6.6), (3, 3, 2), 0.0),
    B('canister', 'filter_r', (-1.5, -1.5, -2.5), (3, 3, 3), 0.0),
    B('cap', 'filter_r', (-1, -1, -3.3), (2, 2, 1), 0.0),
    B('canister', 'filter_l', (-1.5, -1.5, -2.5), (3, 3, 3), 0.0, mirror_of='canister'),
    B('cap', 'filter_l', (-1, -1, -3.3), (2, 2, 1), 0.0, mirror_of='cap'),
    B('torso', 'body', (-4, 0, -2), (8, 12, 4), 1.01),
    B('belt', 'body', (-4, 9, -2), (8, 2, 4), 1.3),
    B('badge', 'body', (1.2, 1.4, -3.6), (2, 3, 1), 0.0),
    B('tank_body', 'tank', (-2, 1, 0), (4, 9, 3), 0.0),
    B('tank_cap', 'tank', (-1, -0.5, 0.5), (2, 2, 2), 0.0),
    B('sleeve', 'right_arm', (-3, -2, -2), (4, 12, 4), 1.0),
    B('cuff', 'right_arm', (-3, 6.5, -2), (4, 1, 4), 1.15),
    B('sleeve', 'left_arm', (-1, -2, -2), (4, 12, 4), 1.0, mirror_of='sleeve'),
    B('cuff', 'left_arm', (-1, 6.5, -2), (4, 1, 4), 1.15, mirror_of='cuff'),
    B('boot', 'right_leg', (-2, 6, -2), (4, 6, 4), 1.0),
    B('sole', 'right_leg', (-2, 11, -3), (4, 1, 5), 1.05),
    B('boot', 'left_leg', (-2, 6, -2), (4, 6, 4), 1.0, mirror_of='boot'),
    B('sole', 'left_leg', (-2, 11, -3), (4, 1, 5), 1.05, mirror_of='sole'),
]
INNER_CHILDREN = {}
INNER = [
    B('waist', 'body', (-4, 7, -2), (8, 5, 4), 0.5),
    B('leg', 'right_leg', (-2, 0, -2), (4, 12, 4), 0.5),
    B('knee', 'right_leg', (-2, 4, -3.1), (4, 3, 1), 0.0),
    B('pocket', 'right_leg', (-3.3, 1, -1.5), (1, 3, 3), 0.0),
    B('leg', 'left_leg', (-2, 0, -2), (4, 12, 4), 0.5, mirror_of='leg'),
    B('knee', 'left_leg', (-2, 4, -3.1), (4, 3, 1), 0.0, mirror_of='knee'),
    B('pocket', 'left_leg', (2.3, 1, -1.5), (1, 3, 3), 0.0, mirror_of='pocket'),
]

def pack(boxes, tex=64):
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
