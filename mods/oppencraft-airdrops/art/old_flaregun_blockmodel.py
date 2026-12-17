import json, sys
# texture regions (in 0-16 uv units of the 64px texture)
ORG = [0, 0, 8, 8]; GRIP = [8, 0, 16, 8]; BORE = [0, 8, 4, 12]; MET = [4, 8, 8, 12]; LABEL = [8, 8, 16, 12]; CART = [0, 12, 8, 16]
def el(frm, to, faces, rot=None, name=''):
    e = {'name': name, 'from': frm, 'to': to, 'faces': {}}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        e['faces'][f] = {'uv': faces.get(f, faces.get('all')), 'texture': '#0'}
    if rot: e['rotation'] = rot
    return e
E = []
# barrel: fat signal barrel pointing +x (muzzle at x=15)
E.append(el([5, 9, 6.5], [14.5, 12.5, 9.5], {'all': ORG}, name='barrel'))
E.append(el([7.5, 9.6, 9.5], [12.5, 12.0, 9.56], {'all': LABEL}, name='label_r'))
E.append(el([7.5, 9.6, 6.44], [12.5, 12.0, 6.5], {'all': LABEL}, name='label_l'))
E.append(el([14.25, 8.75, 6.25], [15.25, 12.75, 9.75], {'all': ORG, 'east': BORE}, name='muzzle'))
E.append(el([4.75, 12.4, 7.5], [13.5, 13.0, 8.5], {'all': ORG}, name='rib'))
# breech block + hinge
E.append(el([2.5, 8.25, 6.75], [5.5, 12.75, 9.25], {'all': ORG}, name='breech'))
E.append(el([4.6, 8.0, 6.6], [5.4, 8.8, 9.4], {'all': MET}, name='hinge'))
# hammer
E.append(el([1.6, 11.5, 7.5], [2.8, 13.6, 8.5], {'all': GRIP}, rot={'angle': -22.5, 'axis': 'z', 'origin': [2.5, 12, 8]}, name='hammer'))
# grip, raked back
E.append(el([1.2, 2.0, 6.9], [4.6, 9.0, 9.1], {'all': GRIP}, rot={'angle': -22.5, 'axis': 'z', 'origin': [3, 8.5, 8]}, name='grip'))
E.append(el([0.9, 1.4, 6.7], [4.9, 2.4, 9.3], {'all': ORG}, rot={'angle': -22.5, 'axis': 'z', 'origin': [3, 8.5, 8]}, name='butt'))
# trigger guard + trigger
E.append(el([4.4, 6.4, 7.6], [8.6, 7.0, 8.4], {'all': ORG}, name='guard_bottom'))
E.append(el([8.0, 6.4, 7.6], [8.6, 8.6, 8.4], {'all': ORG}, name='guard_front'))
E.append(el([5.6, 7.0, 7.75], [6.2, 8.4, 8.25], {'all': MET}, rot={'angle': 22.5, 'axis': 'z', 'origin': [5.9, 8.4, 8]}, name='trigger'))
# lanyard ring on butt
E.append(el([0.6, 1.0, 7.75], [1.6, 2.0, 8.25], {'all': MET}, name='ring'))
model = {
    'credit': 'Oppencraft', 'texture_size': [64, 64],
    'textures': {'0': 'oppencraft_airdrops:item/flare_gun', 'particle': 'oppencraft_airdrops:item/flare_gun'},
    'elements': E,
    'display': {
        'thirdperson_righthand': {'rotation': [0, 90, 0], 'translation': [0, 3.0, 1.0], 'scale': [0.7, 0.7, 0.7]},
        'thirdperson_lefthand': {'rotation': [0, -90, 0], 'translation': [0, 3.0, 1.0], 'scale': [0.7, 0.7, 0.7]},
        'firstperson_righthand': {'rotation': [0, 92, 0], 'translation': [-1.0, 4.0, 1.0], 'scale': [0.55, 0.55, 0.55]},
        'firstperson_lefthand': {'rotation': [0, -88, 0], 'translation': [-1.0, 4.0, 1.0], 'scale': [0.55, 0.55, 0.55]},
        'ground': {'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
        'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
        'fixed': {'rotation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
        'head': {'rotation': [0, 0, 0], 'translation': [0, 13, 7]},
    },
}
json.dump(model, open(sys.argv[1], 'w'), indent=1)
