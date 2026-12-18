import sys, math, numpy as np
from PIL import Image
import spec, render3d as R
d = sys.argv[1]; out = sys.argv[2]; swing = float(sys.argv[3]) if len(sys.argv) > 3 else 0.0
t1 = np.asarray(Image.open(d + '/winter_layer_1.png').convert('RGBA'), np.float32) / 255
t2 = np.asarray(Image.open(d + '/winter_layer_2.png').convert('RGBA'), np.float32) / 255
skin = R.base_body_tex(); skin[..., :3] = (0.78, 0.62, 0.50)
P = R.default_pose(0.1 + swing)
P['right_leg'] = R.T(spec.PIVOTS['right_leg']) @ R.R4(R.rot_zyx(-swing, 0, 0))
P['left_leg'] = R.T(spec.PIVOTS['left_leg']) @ R.R4(R.rot_zyx(swing, 0, 0))
ch = {'skirt_r': ('body', (-1.9, 12, 0), (-swing, 0, 0)), 'skirt_l': ('body', (1.9, 12, 0), (swing, 0, 0))}
imgs = []
for yaw in (200, 135, 90, 20):
    q = R.base_quads(skin, P) + R.model_quads(spec.INNER, {}, spec.pack(spec.INNER), t2, spec.TEX, P) + \
        R.model_quads(spec.OUTER, ch, spec.pack(spec.OUTER), t1, spec.TEX, P)
    im = R.render(q, math.radians(yaw - 180), 0.22, 26, (900, 1100), bg=(196, 204, 212, 255), center=(0, 9, 0))
    imgs.append(R.downsample(im, 1))
W = sum(i.width for i in imgs); sheet = Image.new('RGBA', (W, imgs[0].height))
x = 0
for i in imgs: sheet.paste(i, (x, 0)); x += i.width
sheet.resize((sheet.width // 2, sheet.height // 2), Image.LANCZOS).save(out)
