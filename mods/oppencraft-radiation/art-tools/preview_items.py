import sys, json, math, numpy as np
from PIL import Image
sys.path.insert(0, '/home/claude/radtools')
import render3d as R, items as I
root = sys.argv[1]; A = root + '/assets/oppencraft_radiation/'
def view(rx, ry):
    return R.rot_zyx(math.radians(rx), 0, 0) @ R.rot_zyx(0, -math.radians(ry), 0)
def render_item(name, rx, ry, px=400, scale=None):
    model = json.load(open(A + 'models/item/' + name + '.json'))
    canvas = np.asarray(Image.open(A + 'textures/item/' + name + '_3d.png').convert('RGBA'), np.float32) / 255
    q = I.quads_from_model(model, canvas)
    SS = 2
    im = R.render(q, 0, 0, (scale or px / 18) * SS, (px * SS, px * SS), center=(0, 0, 0), V=view(rx, ry))
    return R.downsample(im, SS)
if __name__ == '__main__':
    out = Image.new('RGBA', (1600, 400), (58, 64, 72, 255))
    for i, (n, rx, ry) in enumerate((('geiger_counter', 25, 200), ('geiger_counter', 20, 130), ('radaway', 10, 200), ('radaway', 15, 20))):
        out.alpha_composite(render_item(n, rx, ry), (i * 400, 0))
    out.save(sys.argv[2])
