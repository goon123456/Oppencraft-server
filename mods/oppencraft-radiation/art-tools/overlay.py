import sys, numpy as np
from PIL import Image, ImageDraw, ImageFilter
sys.path.insert(0, '/home/claude/radtools')
from tex import noise
W, H = 1024, 512
rng = np.random.default_rng(7)
m = Image.new('L', (W, H), 0); d = ImageDraw.Draw(m)
d.rounded_rectangle([70, 40, W - 70, H - 95], radius=150, fill=255)
d.polygon([(70, 260), (230, H - 30), (W - 230, H - 30), (W - 70, 260)], fill=255)
d.ellipse([W / 2 - 170, H - 120, W / 2 + 170, H + 160], fill=0)
m = m.filter(ImageFilter.GaussianBlur(10))
op = np.asarray(m, np.float32) / 255.0
rim = np.asarray(m.filter(ImageFilter.GaussianBlur(35)), np.float32) / 255.0
n = 0.5 + noise(H, W, 40, 3) * 0.6 + noise(H, W, 6, 4) * 0.25
rubber = np.stack([18 + 14 * n, 18 + 14 * n, 20 + 14 * n], -1)
edge = np.clip(rim - op, 0, 1)
glass_tint = np.array([40, 70, 72], np.float32)
out = np.zeros((H, W, 4), np.float32)
out[..., :3] = rubber + edge[..., None] * 60
out[..., 3] = 1 - op
y = np.arange(H)[:, None] / H; x = np.arange(W)[None, :] / W
vign = np.clip(((x - 0.5) ** 2 * 1.2 + (y - 0.45) ** 2 * 2.0) * 1.6, 0, 1)
smudge = np.clip(noise(H, W, 60, 11) * 2.2 - 0.25, 0, 1) * 0.10
fog = np.clip((y - 0.72) * 3.0, 0, 1) * (0.25 + 0.25 * noise(H, W, 25, 12) + 0.25)
glass_a = 0.06 + 0.35 * vign ** 1.6 + smudge + 0.22 * fog
inside = op[..., None]
col = glass_tint * (1 - fog[..., None]) + np.array([205, 215, 215]) * fog[..., None]
out[..., :3] = out[..., :3] * (1 - inside) + col * inside
out[..., 3] = out[..., 3] + op * np.clip(glass_a, 0, 0.75)
img = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8) if False else np.dstack([np.clip(out[..., :3], 0, 255), np.clip(out[..., 3:] * 255, 0, 255)]).astype(np.uint8), 'RGBA')
dr = ImageDraw.Draw(img)
for _ in range(14):
    x0, y0 = rng.integers(200, W - 200), rng.integers(80, H - 160)
    L = rng.integers(15, 70); ang = rng.uniform(-0.6, 0.6)
    dr.line([(x0, y0), (x0 + L * np.cos(ang), y0 + L * np.sin(ang))], fill=(230, 240, 240, 38), width=1)
refl = Image.new('RGBA', (W, H), (0, 0, 0, 0)); rd = ImageDraw.Draw(refl)
rd.arc([110, 60, 700, 520], 200, 245, fill=(235, 250, 250, 60), width=10)
rd.arc([140, 90, 690, 520], 205, 238, fill=(235, 250, 250, 35), width=4)
refl = refl.filter(ImageFilter.GaussianBlur(3))
img = Image.alpha_composite(img, refl)
img.save(sys.argv[1])
if len(sys.argv) > 2:
    bg = Image.open(sys.argv[2]).convert('RGBA').resize((W, H))
    Image.alpha_composite(bg, img).save(sys.argv[3])
