import sys, json, math
from PIL import Image, ImageDraw, ImageFont
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
N = 9
def dial(frac, W=48, H=32, SS=4):
    S = SS
    im = Image.new('RGBA', (W * S, H * S), (35, 35, 35, 255)); d = ImageDraw.Draw(im)
    d.rectangle([3 * S, 3 * S, (W - 3) * S - 1, (H - 3) * S - 1], fill=(236, 230, 205, 255))
    cx, cy, r = W / 2 * S, (H - 6) * S, (H - 11) * S
    for a0, a1, c in ((-150, -110, (60, 160, 60)), (-110, -60, (230, 190, 30)), (-60, -30, (200, 40, 30))):
        d.arc([cx - r, cy - r, cx + r, cy + r], a0, a1, fill=c + (255,), width=3 * S)
    for k in range(11):
        ang = math.radians(-150 + k * 12); L = (4 if k % 5 == 0 else 2) * S
        d.line([(cx + (r - 4 * S) * math.cos(ang), cy + (r - 4 * S) * math.sin(ang)),
                (cx + (r - 4 * S - L) * math.cos(ang), cy + (r - 4 * S - L) * math.sin(ang))], fill=(20, 20, 20, 255), width=S)
    d.text(((W - 21) * S, (H - 10) * S), 'mR/hr', font=ImageFont.truetype(FONT, 5 * S), fill=(40, 40, 40, 255))
    ang = math.radians(-147 + frac * 114)
    L = r - 2 * S
    d.line([(cx, cy), (cx + L * math.cos(ang), cy + L * math.sin(ang))], fill=(175, 20, 20, 255), width=int(1.3 * S))
    d.ellipse([cx - 2 * S, cy - 2 * S, cx + 2 * S, cy + 2 * S], fill=(20, 20, 20, 255))
    im = im.resize((W, H), Image.LANCZOS)
    px = im.load()
    for y in range(3, H - 3):
        for x in range(3, W - 3):
            g = math.exp(-(((x / W) + (y / H) * 0.7 - 0.45) / 0.06) ** 2) * 0.35
            r_, g_, b_, a_ = px[x, y]
            px[x, y] = (min(255, int(r_ + 255 * g)), min(255, int(g_ + 255 * g)), min(255, int(b_ + 255 * g)), 255)
    return im

root = sys.argv[1]
A = root + '/assets/oppencraft_radiation/'
for k in range(N):
    dial(k / (N - 1)).save(A + 'textures/item/geiger_dial_%d.png' % k)
m = json.load(open(A + 'models/item/geiger_counter.json'))
m['textures']['1'] = 'oppencraft_radiation:item/geiger_dial_0'
for el in m['elements']:
    if el['name'] == 'bezel':
        el['faces']['north'] = {'uv': [0, 0, 16, 16], 'texture': '#1'}
m['overrides'] = [{'predicate': {'oppencraft_radiation:needle': round((k - 0.5) / (N - 1), 4)},
                   'model': 'oppencraft_radiation:item/geiger_counter_n%d' % k} for k in range(1, N)]
json.dump(m, open(A + 'models/item/geiger_counter.json', 'w'), indent=1)
for k in range(1, N):
    json.dump({'parent': 'oppencraft_radiation:item/geiger_counter',
               'textures': {'1': 'oppencraft_radiation:item/geiger_dial_%d' % k}},
              open(A + 'models/item/geiger_counter_n%d.json' % k, 'w'), indent=1)
sheet = Image.new('RGBA', (N * 100, 70), (50, 50, 50, 255))
for k in range(N): sheet.alpha_composite(dial(k / (N - 1)).resize((96, 64), Image.NEAREST), (k * 100 + 2, 3))
sheet.save('/tmp/dials.png')
print('ok')
