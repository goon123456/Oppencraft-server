import sys, math, numpy as np
from PIL import Image, ImageFilter
sys.path.insert(0, '/home/claude/radtools')
import spec, render3d as R
d = sys.argv[1]; out = sys.argv[2]
t1 = np.asarray(Image.open(d + '/hazmat_layer_1.png').convert('RGBA'), np.float32) / 255
t2 = np.asarray(Image.open(d + '/hazmat_layer_2.png').convert('RGBA'), np.float32) / 255
P = R.default_pose(0.0)
def parts(boxes, names):
    return [b for b in boxes if b['part'] in names]
sets = {
    'hazmat_helmet': (spec.OUTER, t1, ['head', 'filter_r', 'filter_l'], (0, -4, -1), 2.3, 215, -0.3),
    'hazmat_suit': (spec.OUTER, t1, ['body', 'tank', 'right_arm', 'left_arm'], (0, 6, 0), 1.55, 200, -0.2),
    'hazmat_pants': (spec.INNER, t2, ['body', 'right_leg', 'left_leg'], (0, 15, 0), 1.6, 200, -0.2),
    'hazmat_boots': (spec.OUTER, t1, ['right_leg', 'left_leg'], (0, 21, -0.5), 2.6, 200, -0.3),
}
for name, (boxes, tex, names, center, sc, yaw, pitch) in sets.items():
    bx = parts(boxes, names)
    ch = {k: v for k, v in (spec.OUTER_CHILDREN if boxes is spec.OUTER else spec.INNER_CHILDREN).items()}
    PP = dict(P)
    PP['right_arm'] = R.T((-5.5, 2, 0)) @ R.R4(R.rot_zyx(0, 0, 0.35)); PP['left_arm'] = R.T((5.5, 2, 0)) @ R.R4(R.rot_zyx(0, 0, -0.35))
    PP['right_leg'] = R.T((-2.6, 12, 0)) @ R.R4(R.rot_zyx(0, 0, 0.08)); PP['left_leg'] = R.T((2.6, 12, 0)) @ R.R4(R.rot_zyx(0, 0, -0.08))
    if name == 'hazmat_boots':
        PP['right_leg'] = R.T((-4.5, 12, 0)) @ R.R4(R.rot_zyx(0, 0.35, 0)); PP['left_leg'] = R.T((4.5, 12, 0)) @ R.R4(R.rot_zyx(0, -0.35, 0))
    q = R.model_quads(bx, ch, spec.pack(boxes), tex, 64, PP)
    im = R.render(q, math.radians(yaw - 180), -pitch, 24, (1200, 1200), center=center)
    big = R.downsample(im, 1)
    bb = big.getbbox(); big = big.crop(bb)
    k = 58 / max(big.size)
    big = big.resize((max(1, round(big.width * k)), max(1, round(big.height * k))), Image.LANCZOS)
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); img.alpha_composite(big, ((64 - big.width) // 2, (64 - big.height) // 2))
    a = img.split()[3]
    ol = a.filter(ImageFilter.MaxFilter(3))
    base = Image.new('RGBA', img.size, (20, 18, 14, 0)); base.putalpha(ol.point(lambda v: 200 if v > 40 else 0))
    base.alpha_composite(img)
    base.save(out + '/' + name + '.png')
print('ok')
