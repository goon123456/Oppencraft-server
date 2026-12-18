import sys, numpy as np, math
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, '/home/claude/radtools')
import spec, render3d as R
d = sys.argv[1]
t1 = np.asarray(Image.open(d + '/hazmat_layer_1.png').convert('RGBA'), np.float32) / 255
t2 = np.asarray(Image.open(d + '/hazmat_layer_2.png').convert('RGBA'), np.float32) / 255
P = R.default_pose(0.25)
q = R.base_quads(R.base_body_tex(), P)
q += R.model_quads(spec.OUTER, spec.OUTER_CHILDREN, spec.pack(spec.OUTER), t1, 64, P)
q += R.model_quads(spec.INNER, spec.INNER_CHILDREN, spec.pack(spec.INNER), t2, 64, P)
SS = 2
views = [(math.radians(200), -0.18, 'front'), (math.radians(20), -0.18, 'back'), (math.radians(250), -0.1, 'side')]
imgs = []
for yaw, pitch, lab in views:
    im = R.render(q, yaw, pitch, 13 * SS, (440 * SS, 600 * SS), bg=(58, 64, 72, 255), center=(0, 7, 0))
    imgs.append(R.downsample(im, SS))
out = Image.new('RGBA', (440 * 3, 600), (58, 64, 72, 255))
for i, im in enumerate(imgs): out.alpha_composite(im, (440 * i, 0))
out.save(sys.argv[2])
