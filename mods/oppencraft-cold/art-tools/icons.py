import sys, math, numpy as np
from PIL import Image, ImageFilter
import spec, render3d as R
d = sys.argv[1]; out = sys.argv[2]
t1 = np.asarray(Image.open(d + '/winter_layer_1.png').convert('RGBA'), np.float32) / 255
t2 = np.asarray(Image.open(d + '/winter_layer_2.png').convert('RGBA'), np.float32) / 255
P = R.default_pose(0.0)
CH = {k: v for k, v in spec.OUTER_CHILDREN.items()}
sets = {
    'ushanka': (spec.OUTER, t1, ['head'], (0, -5, -1), 215, 0.3),
    'greatcoat': (spec.OUTER, t1, ['body', 'right_arm', 'left_arm', 'skirt_r', 'skirt_l'], (0, 10, 0), 200, 0.1),
    'wool_trousers': (spec.INNER, t2, ['body', 'right_leg', 'left_leg'], (0, 15, 0), 195, 0.05),
    'jackboots': (spec.OUTER, t1, ['right_leg', 'left_leg'], (0, 20, -0.5), 30, 0.3),
}
for name, (boxes, tex, names, center, yaw, pitch) in sets.items():
    bx = [b for b in boxes if b['part'] in names]
    PP = dict(P)
    PP['right_arm'] = R.T((-5, 2, 0)) @ R.R4(R.rot_zyx(0, 0, 0.1)); PP['left_arm'] = R.T((5, 2, 0)) @ R.R4(R.rot_zyx(0, 0, -0.1))
    if name == 'jackboots':
        PP['right_leg'] = R.T((-4.2, 12, 0)) @ R.R4(R.rot_zyx(0, 0.3, 0)); PP['left_leg'] = R.T((4.2, 12, 0)) @ R.R4(R.rot_zyx(0, -0.3, 0))
    q = R.model_quads(bx, CH if boxes is spec.OUTER else {}, spec.pack(boxes), tex, spec.TEX, PP)
    im = R.render(q, math.radians(yaw - 180), pitch, 24, (1400, 1400), center=center)
    big = R.downsample(im, 1); big = big.crop(big.getbbox())
    k = 58 / max(big.size)
    big = big.resize((max(1, round(big.width * k)), max(1, round(big.height * k))), Image.LANCZOS)
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); img.alpha_composite(big, ((64 - big.width) // 2, (64 - big.height) // 2))
    a = img.split()[3]; ol = a.filter(ImageFilter.MaxFilter(3))
    base = Image.new('RGBA', img.size, (12, 12, 12, 0)); base.putalpha(ol.point(lambda v: 220 if v > 40 else 0))
    base.alpha_composite(img)
    arr = np.asarray(base, np.float32); arr[..., :3] = np.clip(arr[..., :3] * 1.25 + 6, 0, 255)
    Image.fromarray(arr.astype(np.uint8)).save(out + '/' + name + '.png')
print('ok')
