import sys, glob
from PIL import Image
pat, out, cols, w = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
fs = sorted(glob.glob(pat)); h = w * 9 // 16
rows = (len(fs) + cols - 1) // cols
sh = Image.new('RGB', (cols * w, rows * h))
for i, f in enumerate(fs):
    sh.paste(Image.open(f).convert('RGB').resize((w, h), Image.LANCZOS), ((i % cols) * w, (i // cols) * h))
sh.save(out, quality=88); print(len(fs), fs[:3])
