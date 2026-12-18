import sys, os
from PIL import Image
VAN, PACK, BG, OUT = sys.argv[1:5]
S = 3
def tex(rel, vanilla=False):
    p = os.path.join(PACK, 'assets/minecraft', rel)
    if vanilla or not os.path.exists(p): p = os.path.join(VAN, rel)
    return Image.open(p).convert('RGBA')
FONT = tex('textures/font/ascii.png', True)
def glyph(c):
    o = ord(c); g = FONT.crop(((o % 16) * 8, (o // 16) * 8, (o % 16) * 8 + 8, (o // 16) * 8 + 8))
    if c == ' ': return g, 4
    bb = g.getbbox(); return g, (bb[2] if bb else 0) + 1
def text(img, x, y, s, col, shadow=False):
    def run(dx, dy, c):
        cx = x + dx
        for ch in s:
            g, w = glyph(ch)
            solid = Image.new('RGBA', g.size, c + (255,))
            img.paste(solid, (cx, y + dy), g); cx += w
    if shadow: run(1, 1, tuple(v // 4 for v in col))
    run(0, 0, col)
def twidth(s): return sum(glyph(c)[1] for c in s)
def item(name):
    for d in ('item', 'block'):
        p = os.path.join(VAN, f'textures/{d}/{name}.png')
        if os.path.exists(p): return Image.open(p).convert('RGBA').crop((0, 0, 16, 16))
    raise SystemExit(name)
def put(img, im, x, y): img.alpha_composite(im, (x, y))
def count(img, x, y, n):
    s = str(n); text(img, x + 17 - twidth(s), y + 9, s, (255, 255, 255), True)
def up(img): return img.resize((img.width * S, img.height * S), Image.NEAREST)

HOT = ['iron_sword', 'bow', 'bread', 'torch', 'spyglass', 'iron_pickaxe', 'cooked_beef', 'campfire', 'snowball']

def hud(vanilla, name):
    W, H = 427, 240
    img = Image.new('RGBA', (W, H)); bg = Image.open(BG).convert('RGBA').resize((W, H), Image.LANCZOS); img.alpha_composite(bg)
    x = W // 2 - 91; y = H - 22
    put(img, tex('textures/gui/sprites/hud/hotbar.png', vanilla), x, y)
    for i, n in enumerate(HOT): put(img, item(n), x + 3 + 20 * i, y + 3)
    count(img, x + 3 + 40, y + 3, 12); count(img, x + 3 + 60, y + 3, 32); count(img, x + 3 + 160, y + 3, 16)
    put(img, tex('textures/gui/sprites/hud/hotbar_selection.png', vanilla), x - 1 + 20 * 2, y - 1)
    put(img, tex('textures/gui/sprites/hud/hotbar_offhand_left.png', vanilla), x - 29, y - 1)
    put(img, item('shield' if False else 'map'), x - 26, y + 3)
    put(img, tex('textures/gui/sprites/hud/experience_bar_background.png', vanilla), x, y - 7)
    pr = tex('textures/gui/sprites/hud/experience_bar_progress.png', vanilla).crop((0, 0, 110, 5)); put(img, pr, x, y - 7)
    lv = '7'; tx = W // 2 - twidth(lv) // 2
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): text(img, tx + dx, y - 14 + dy, lv, (0, 0, 0))
    text(img, tx, y - 14, lv, (128, 255, 32))
    for i in range(10):
        put(img, tex('textures/gui/sprites/hud/heart/container.png', True), x + i * 8, y - 17)
        put(img, tex('textures/gui/sprites/hud/heart/full.png', True), x + i * 8, y - 17)
        put(img, tex('textures/gui/sprites/hud/food_empty.png', True), x + 182 - 9 - i * 8, y - 17)
        put(img, tex('textures/gui/sprites/hud/food_full.png', True), x + 182 - 9 - i * 8, y - 17)
    up(img).convert('RGB').save(os.path.join(OUT, name))

def inv(vanilla):
    img = Image.new('RGBA', (176 + 8, 166 + 8), (40, 40, 40, 255))
    put(img, tex('textures/gui/container/inventory.png', vanilla).crop((0, 0, 176, 166)), 4, 4)
    o = (4, 4)
    text(img, o[0] + 97, o[1] + 8, 'Crafting'[:0] or 'Crafting', (64, 64, 64))
    items = {(0, 0): 'snowball', (1, 0): 'oak_planks', (3, 1): 'coal', (5, 2): 'iron_ingot', (8, 2): 'leather'}
    for (cx, cy), n in items.items(): put(img, item(n), o[0] + 8 + cx * 18, o[1] + 84 + cy * 18)
    for i, n in enumerate(HOT): put(img, item(n), o[0] + 8 + i * 18, o[1] + 142)
    for i, n in enumerate(['iron_helmet', 'iron_chestplate', 'iron_leggings', 'iron_boots']): put(img, item(n), o[0] + 8, o[1] + 8 + i * 18)
    put(img, item('stick'), o[0] + 98, o[1] + 18); put(img, item('coal'), o[0] + 98, o[1] + 36)
    put(img, item('torch'), o[0] + 154, o[1] + 28); count(img, o[0] + 154, o[1] + 28, 4)
    return img

def chest(vanilla):
    rows = 3; g = tex('textures/gui/container/generic_54.png', vanilla)
    h = 17 + rows * 18; img = Image.new('RGBA', (176 + 8, h + 96 + 8), (40, 40, 40, 255))
    put(img, g.crop((0, 0, 176, h)), 4, 4); put(img, g.crop((0, 126, 176, 222)), 4, 4 + h)
    o = (4, 4)
    text(img, o[0] + 8, o[1] + 6, 'Bunker Locker', (64, 64, 64)); text(img, o[0] + 8, o[1] + h + 3, 'Inventory', (64, 64, 64))
    loot = {(0, 0): 'bread', (2, 0): 'iron_ingot', (4, 1): 'spyglass', (7, 1): 'arrow', (1, 2): 'leather', (6, 2): 'gunpowder'}
    for (cx, cy), n in loot.items(): put(img, item(n), o[0] + 8 + cx * 18, o[1] + 18 + cy * 18)
    for i, n in enumerate(HOT): put(img, item(n), o[0] + 8 + i * 18, o[1] + h + 72)
    return img

def menu(vanilla):
    W, H = 260, 140
    img = Image.new('RGBA', (W, H)); bg = Image.open(BG).convert('RGBA').resize((W, H), Image.LANCZOS)
    img.alpha_composite(bg); img.alpha_composite(Image.new('RGBA', (W, H), (16, 16, 16, 150)))
    text(img, W // 2 - twidth('Game Menu') // 2, 10, (255, 255, 255), True) if False else text(img, W // 2 - twidth('Game Menu') // 2, 10, 'Game Menu', (255, 255, 255), True)
    def btn(x, y, w, label, kind):
        sp = tex(f'textures/gui/sprites/widget/{kind}.png', vanilla)
        img.alpha_composite(sp.crop((0, 0, w - 3, 20)), (x, y)); img.alpha_composite(sp.crop((197, 0, 200, 20)), (x + w - 3, y))
        col = (160, 160, 160) if kind == 'button_disabled' else (255, 255, 255)
        text(img, x + w // 2 - twidth(label) // 2, y + 6, label, col, True)
    btn(30, 30, 200, 'Back to Game', 'button_highlighted')
    btn(30, 54, 98, 'Advancements', 'button'); btn(132, 54, 98, 'Statistics', 'button')
    btn(30, 78, 98, 'Options...', 'button'); btn(132, 78, 98, 'Open to LAN', 'button_disabled')
    btn(30, 102, 200, 'Save and Quit to Title', 'button')
    return img

def hud_img(vanilla):
    hud(vanilla, '_hud_tmp.png'); im = Image.open(os.path.join(OUT, '_hud_tmp.png')).convert('RGBA'); os.remove(os.path.join(OUT, '_hud_tmp.png'))
    return im.resize((im.width // S, im.height // S), Image.NEAREST)
if len(sys.argv) > 5:
    title = sys.argv[5]
    h = hud_img(False).crop((60, 150, 367, 240)); i = inv(False); c = chest(False); m = menu(False)
    W = max(h.width, i.width + c.width + 10, m.width) + 20
    H = 16 + h.height + 10 + max(i.height, c.height) + 10 + m.height + 10
    sheet = Image.new('RGBA', (W, H), (34, 34, 34, 255))
    text(sheet, 10, 4, title, (255, 255, 255), True)
    sheet.alpha_composite(h, ((W - h.width) // 2, 16)); y = 16 + h.height + 10
    sheet.alpha_composite(i, ((W - i.width - c.width - 10) // 2, y)); sheet.alpha_composite(c, ((W - i.width - c.width - 10) // 2 + i.width + 10, y))
    y += max(i.height, c.height) + 10; sheet.alpha_composite(m, ((W - m.width) // 2, y))
    up(sheet).convert('RGB').save(os.path.join(OUT, 'sheet.png')); sys.exit()
hud(True, 'compare-hud-vanilla.png'); hud(False, 'hud.png')
def pair(fn, name):
    a, b = fn(True), fn(False); gap = 10
    img = Image.new('RGBA', (a.width + b.width + gap, max(a.height, b.height)), (40, 40, 40, 255))
    img.alpha_composite(a, (0, 0)); img.alpha_composite(b, (a.width + gap, 0)); up(img).convert('RGB').save(os.path.join(OUT, name))
pair(inv, 'inventory-before-after.png'); pair(chest, 'chest-before-after.png'); pair(menu, 'menu-before-after.png')
