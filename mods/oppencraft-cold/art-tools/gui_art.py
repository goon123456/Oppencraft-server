import sys, math, numpy as np
from PIL import Image, ImageDraw, ImageFilter
out = sys.argv[1]
SS = 8

def canvas(w, h):
    im = Image.new('RGBA', (w * SS, h * SS), (0, 0, 0, 0)); return im, ImageDraw.Draw(im)

def down(im, w, h):
    return im.resize((w, h), Image.LANCZOS)

def R(*v): return [x * SS for x in v]

W, H = 40, 88
TX0, TX1, TY0, TY1 = 14, 26, 2, 72
BX, BY, BR = 20, 76, 10
im, d = canvas(W, H)
d.rounded_rectangle(R(TX0, TY0, TX1, TY1 + 2), radius=6 * SS, fill=(14, 20, 28, 210))
d.ellipse(R(BX - BR, BY - BR, BX + BR, BY + BR), fill=(14, 20, 28, 210))
back = down(im, W, H)
back.save(out + '/thermometer_back.png')
im, d = canvas(W, H)
d.rounded_rectangle(R(16.5, 5, 23.5, TY1 + 4), radius=3 * SS, fill=(255, 255, 255, 255))
d.ellipse(R(BX - 7.5, BY - 7.5, BX + 7.5, BY + 7.5), fill=(255, 255, 255, 255))
fill = np.asarray(down(im, W, H), np.float32) / 255
x = (np.arange(W)[None, :] - 16.5) / 7.0
shade = np.clip(0.62 + 0.55 * np.sin(np.clip(x, 0, 1) * np.pi) ** 0.6, 0, 1)
yy, xx = np.mgrid[0:H, 0:W]
bulb = ((xx - BX) ** 2 + (yy - BY) ** 2) < 8 ** 2
r2 = np.sqrt(((xx - BX + 2.5) ** 2 + (yy - BY + 2.5) ** 2)) / 8
bshade = np.clip(1.15 - 0.55 * r2, 0.55, 1.1)
s = np.where(bulb, bshade, shade)
fill[..., :3] *= s[..., None]
Image.fromarray((np.clip(fill, 0, 1) * 255).astype(np.uint8)).save(out + '/thermometer_fill.png')
im, d = canvas(W, H)
ol = (22, 22, 26, 255)
d.rounded_rectangle(R(TX0, TY0, TX1, TY1 + 2), radius=6 * SS, outline=ol, width=2 * SS)
d.ellipse(R(BX - BR, BY - BR, BX + BR, BY + BR), outline=ol, width=2 * SS)
d.rounded_rectangle(R(TX0 + 1, TY0 - 1, TX1 - 1, TY0 + 4), radius=2 * SS, fill=(150, 156, 160, 255), outline=ol, width=1 * SS)
d.rectangle(R(TX0 + 3, TY0, TX0 + 5, TY0 + 3), fill=(215, 220, 224, 255))
for i in range(14):
    yv = 6 + i * (66 - 6) / 13
    L = 6 if i % 2 == 0 else 3.5
    d.line(R(TX1 + 1.5, yv, TX1 + 1.5 + L, yv), fill=(230, 230, 230, 235), width=int(1.4 * SS))
    d.line(R(TX1 + 1.5, yv + 1, TX1 + 1.5 + L, yv + 1), fill=(20, 20, 24, 200), width=int(0.8 * SS))
d.rectangle(R(TX0 - 5, 55, TX0 - 2, 66), fill=(200, 40, 34, 255), outline=ol, width=SS // 2)
d.rectangle(R(TX0 - 5, 42, TX0 - 2, 55), fill=(70, 150, 230, 255), outline=ol, width=SS // 2)
d.rounded_rectangle(R(TX0 + 2.2, TY0 + 6, TX0 + 4.2, TY1 - 2), radius=1 * SS, fill=(255, 255, 255, 120))
d.ellipse(R(BX - 6.5, BY - 6.5, BX - 2.5, BY - 2.5), fill=(255, 255, 255, 150))
down(im, W, H).save(out + '/thermometer_front.png')

im, d = canvas(28, 36)
ol = (16, 40, 80, 255)
d.polygon([R(14, 2)[0:2], R(4.2, 21)[0:2], R(23.8, 21)[0:2]], fill=ol)
d.ellipse(R(3, 13, 25, 35), fill=ol)
d.polygon([R(14, 4.5)[0:2], R(6, 21)[0:2], R(22, 21)[0:2]], fill=(60, 140, 235, 255))
d.ellipse(R(5, 15, 23, 33), fill=(60, 140, 235, 255))
d.ellipse(R(8, 19, 13, 27), fill=(200, 235, 255, 230))
down(im, 28, 36).save(out + '/wet_drop.png')

def flame(d, cx, by, w, h, col):
    pts = []
    for k in range(120):
        t = k / 119
        y = by - h * t
        width = w * (math.sin(math.pi * min(1, t * 1.15)) ** 0.8) * (1 - t) ** 0.35
        pts.append(((cx + width / 2 + 3 * math.sin(t * 6)) * SS, y * SS))
    for k in range(119, -1, -1):
        t = k / 119
        y = by - h * t
        width = w * (math.sin(math.pi * min(1, t * 1.15)) ** 0.8) * (1 - t) ** 0.35
        pts.append(((cx - width / 2 + 2 * math.sin(t * 5 + 1)) * SS, y * SS))
    d.polygon(pts, fill=col)
im, d = canvas(72, 72)
flame(d, 36, 66, 46, 62, (150, 30, 10, 255))
flame(d, 36, 64, 40, 56, (230, 80, 20, 255))
flame(d, 36, 62, 28, 42, (250, 160, 40, 255))
flame(d, 36, 60, 16, 26, (255, 236, 150, 255))
ic = down(im, 72, 72)
glow = ic.split()[3].filter(ImageFilter.GaussianBlur(4))
base = Image.new('RGBA', (72, 72), (255, 120, 30, 0)); base.putalpha(glow.point(lambda v: int(v * 0.6)))
base.alpha_composite(ic)
base.save(out + '/warm.png')

im, d = canvas(64, 64)
p, pd = canvas(64, 64)
def zig(x0, x1, y, up):
    pts = []
    n = 9
    for i in range(n + 1):
        x = x0 + (x1 - x0) * i / n
        pts.append((x * SS, (y + (0 if i % 2 == 0 else (-2.2 if up else 2.2))) * SS))
    return pts
top = zig(12, 52, 14, True); bot = zig(12, 52, 50, False)
poly = top + list(reversed(bot))
pd.polygon(poly, fill=(226, 216, 190, 255), outline=(40, 32, 26, 255))
pd.line(poly + [poly[0]], fill=(40, 32, 26, 255), width=2 * SS)
pd.rectangle(R(13, 14, 51, 17), fill=(196, 184, 156, 255))
pd.rectangle(R(13, 47, 51, 50), fill=(196, 184, 156, 255))
pd.rectangle(R(13, 22, 51, 29), fill=(178, 34, 28, 255))
pd.rectangle(R(13, 28, 51, 29), fill=(120, 20, 16, 255))
flame(pd, 32, 45, 12, 14, (230, 90, 20, 255))
flame(pd, 32, 44, 6, 8, (255, 210, 90, 255))
for i, wdt in enumerate((14, 10)):
    pd.rectangle(R(32 - wdt / 2, 24 + i * 2.5, 32 + wdt / 2, 25 + i * 2.5), fill=(250, 236, 220, 255))
pouch = p.rotate(-14, resample=Image.BICUBIC, center=(32 * SS, 32 * SS))
ic = np.asarray(down(pouch, 64, 64), np.float32) / 255
yy, xx = np.mgrid[0:64, 0:64]
light = np.clip(1.12 - 0.35 * ((xx + yy) / 128) + 0.05 * np.sin(xx / 3.0), 0.7, 1.15)
ic[..., :3] *= light[..., None]
img = Image.fromarray((np.clip(ic, 0, 1) * 255).astype(np.uint8))
s, sd = canvas(64, 64)
for k, x0 in enumerate((24, 34, 44)):
    pts = [((x0 + 2.5 * math.sin(t / 3.0 + k)) * SS, (12 - t * 0.9) * SS) for t in range(0, 12)]
    sd.line(pts, fill=(255, 170, 80, 170), width=int(1.6 * SS))
sh = down(s, 64, 64)
sh.alpha_composite(img)
sh.save(out + '/hand_warmer.png')
print('ok')
