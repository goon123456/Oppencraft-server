import sys, math, numpy as np
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, '/home/claude/radtools')
import spec, render3d as R, preview_items as PI
res = sys.argv[1]; T = res + '/assets/oppencraft_radiation/textures/'
F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 26)
f2 = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 19)
BG = (46, 50, 56, 255)
t1 = np.asarray(Image.open(T + 'models/armor/hazmat_layer_1.png').convert('RGBA'), np.float32) / 255
t2 = np.asarray(Image.open(T + 'models/armor/hazmat_layer_2.png').convert('RGBA'), np.float32) / 255
skin = np.zeros((64, 64, 4), np.float32); skin[..., 3] = 1; skin[..., :3] = (0.5, 0.42, 0.36)
P = R.default_pose(0.22)
q = R.base_quads(skin, P)
q += R.model_quads(spec.OUTER, spec.OUTER_CHILDREN, spec.pack(spec.OUTER), t1, 64, P)
q += R.model_quads(spec.INNER, spec.INNER_CHILDREN, spec.pack(spec.INNER), t2, 64, P)
W, H = 1800, 1540
out = Image.new('RGBA', (W, H), BG); d = ImageDraw.Draw(out)
d.text((40, 25), 'Hazmat suit (3D model, in-game textures)', font=F, fill='white')
for i, (yaw, lab) in enumerate(((20, 'front'), (200, 'back'), (110, 'side'))):
    im = R.render(q, math.radians(yaw), -0.15, 34, (1000, 1300), center=(0, 7, 0))
    im = R.downsample(im, 2)
    out.alpha_composite(im, (40 + i * 520, 60))
    d.text((40 + i * 520 + 230, 700), lab, font=f2, fill=(200, 200, 200))
d.text((40, 760), 'Geiger counter and RadAway (3D item models)', font=F, fill='white')
for i, (n, rx, ry) in enumerate((('geiger_counter', 25, 200), ('geiger_counter', 20, 130), ('radaway', 10, 200), ('radaway', 15, 150))):
    out.alpha_composite(PI.render_item(n, rx, ry, px=330), (40 + i * 340, 800))
d.text((40, 1150), 'Inventory icons', font=F, fill='white')
names = ['hazmat_helmet', 'hazmat_suit', 'hazmat_pants', 'hazmat_boots']
for i, n in enumerate(names):
    x = 40 + i * 150; y = 1200
    d.rectangle([x, y, x + 136, y + 136], fill=(139, 139, 139), outline=(55, 55, 55), width=4)
    out.alpha_composite(Image.open(T + 'item/' + n + '.png').resize((128, 128), Image.NEAREST), (x + 4, y + 4))
for i, (n, rx, ry) in enumerate((('geiger_counter', 25, 200), ('radaway', 10, 200))):
    x = 40 + (4 + i) * 150; y = 1200
    d.rectangle([x, y, x + 136, y + 136], fill=(139, 139, 139), outline=(55, 55, 55), width=4)
    out.alpha_composite(PI.render_item(n, rx, ry, px=128, scale=128 / 16 * 0.85 * 0.98), (x + 4, y + 4))
d.text((960, 1150), 'Gas mask view (first person, over a test picture)', font=F, fill='white')
ov = Image.open(sys.argv[3]).convert('RGBA').resize((640, 320))
out.alpha_composite(ov, (960, 1195) if False else (960, 1190))
out = out.crop((0, 0, W, 1600)) if False else out
out.convert('RGB').save(sys.argv[2])
