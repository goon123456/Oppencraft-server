import sys, os, json, shutil
from PIL import Image, ImageDraw

VAN, OUT, STYLE = sys.argv[1], sys.argv[2], sys.argv[3]
G = 'textures/gui'
CLS = {(0, 0, 0): 'out', (255, 255, 255): 'hi', (198, 198, 198): 'panel',
       (85, 85, 85): 'sh', (139, 139, 139): 'slot', (55, 55, 55): 'sdark'}
A = 255

PAL = {
    'rust': dict(out=(18, 16, 14), hi=(176, 170, 156), panel=(138, 134, 122), sh=(74, 66, 58),
                 slot=(92, 88, 80), sdark=(40, 36, 32), seam=(98, 94, 84), seam_hi=(160, 156, 142),
                 rust1=(116, 62, 34), rust2=(146, 84, 44), rust3=(168, 112, 64)),
    'frost': dict(out=(14, 18, 24), hi=(198, 212, 222), panel=(140, 150, 160), sh=(74, 84, 96),
                  slot=(96, 106, 118), sdark=(38, 44, 54), snow=(238, 243, 247), snow_sh=(198, 212, 226),
                  ice=(206, 228, 240), ice_sh=(150, 184, 206)),
    'crate': dict(out=(30, 21, 13), hi=(196, 160, 110), panel=(156, 120, 80), sh=(98, 70, 44),
                  slot=(92, 72, 50), sdark=(46, 33, 21), plank=[(156, 120, 80), (146, 111, 73), (162, 127, 86)],
                  seam=(102, 74, 46), grain=(136, 102, 66), steel=(86, 90, 88), steel_hi=(140, 146, 142),
                  steel_sh=(52, 55, 54)),
}
SNOWKEYS = dict(snow=(238, 243, 247), snow_sh=(198, 212, 226), ice=(206, 228, 240), ice_sh=(150, 184, 206))
STEEL = dict(steel=(86, 90, 92), steel_hi=(146, 152, 154), steel_sh=(50, 54, 56))
def wood(planks, hi, sh, slot, sdark, seam, grain, out):
    return dict(out=out, hi=hi, panel=planks[0], sh=sh, slot=slot, sdark=sdark, plank=planks, seam=seam, grain=grain, **STEEL, **SNOWKEYS)
PAL['frozen_crate'] = wood([(150, 118, 84), (140, 109, 77), (156, 124, 90)], (192, 162, 122), (94, 70, 48),
                           (88, 72, 56), (44, 34, 25), (98, 74, 50), (132, 102, 72), (28, 21, 15))
PAL['bleached_crate'] = wood([(148, 143, 132), (138, 133, 123), (154, 149, 138)], (194, 191, 180), (88, 83, 74),
                             (86, 83, 76), (40, 39, 35), (96, 91, 82), (128, 123, 113), (22, 21, 19))
PAL['green_crate'] = wood([(124, 134, 92), (116, 126, 86), (130, 140, 98)], (166, 176, 128), (70, 78, 50),
                          (74, 82, 56), (34, 38, 24), (78, 86, 54), (108, 118, 80), (20, 22, 14))
WOOD = STYLE.endswith('crate')
SNOW = STYLE in ('frost', 'frozen_crate', 'bleached_crate', 'green_crate')
BRACKETS = WOOD
PAL = PAL[STYLE]
def C(k): return PAL[k] + (A,)

def save(img, rel):
    p = os.path.join(OUT, 'assets/minecraft', rel)
    os.makedirs(os.path.dirname(p), exist_ok=True); img.save(p)

def copy_meta(rel):
    src = os.path.join(VAN, rel + '.mcmeta')
    if os.path.exists(src):
        dst = os.path.join(OUT, 'assets/minecraft', rel + '.mcmeta')
        os.makedirs(os.path.dirname(dst), exist_ok=True); shutil.copy(src, dst)

CRATE_JOINTS = [61, 140, 23, 101, 170, 47, 128, 82, 9, 150, 66, 115, 35, 160, 92, 18, 137, 74, 54, 120, 5, 98, 143, 30, 77, 166, 112, 40, 89, 131, 58, 15]
CRATE_GRAIN = [(14, 3, 9), (95, 4, 12), (40, 2, 7), (120, 4, 10), (70, 3, 8), (150, 2, 9), (25, 4, 11), (105, 3, 6),
               (55, 2, 10), (160, 4, 7), (8, 3, 12), (85, 4, 9), (130, 2, 8), (45, 3, 11), (115, 4, 7), (65, 2, 10)]
def panel_color(x, y):
    if STYLE == 'rust':
        return C('panel')
    if WOOD:
        row = y // 16; yy = y % 16
        if yy == 0: return C('seam')
        if x == CRATE_JOINTS[row % len(CRATE_JOINTS)]: return C('seam')
        gx, gy, gl = CRATE_GRAIN[row % len(CRATE_GRAIN)]
        if yy == gy * 3 and gx <= x < gx + gl * 2: return C('grain')
        gx2 = (gx + 88) % 170
        if yy == 15 - gy * 2 and gx2 <= x < gx2 + gl * 2: return C('grain')
        return PAL['plank'][row % 3] + (A,)
    return C('panel')

def restyle(im):
    im = im.convert('RGBA'); px = im.load(); n = 0
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            k = CLS.get((r, g, b)) if a else None
            if not k: continue
            n += 1
            px[x, y] = (panel_color(x, y)[:3] if k == 'panel' else PAL[k]) + (a,)
    return im, n

def is_panel(px, x, y, w, h):
    if not (0 <= x < w and 0 <= y < h): return False
    c = px[x, y]
    return c[3] == 255 and c[:3] not in (PAL['out'], PAL['slot'], PAL['sdark'], PAL['hi'], PAL['sh'])

def area_free(px, w, h, x, y, ww, hh):
    return all(is_panel(px, x + i, y + j, w, h) for i in range(ww) for j in range(hh))

def rivet(px, x, y, hi, mid, sh):
    px[x + 1, y] = hi; px[x, y + 1] = hi; px[x + 1, y + 1] = mid; px[x + 2, y + 1] = sh; px[x + 1, y + 2] = sh

def hazard(px, x0, x1, y0, rows=2, phase=0):
    yel, blk = (214, 168, 38, A), (24, 22, 18, A)
    for y in range(y0, y0 + rows):
        for x in range(x0, x1):
            px[x, y] = yel if ((x + y + phase) // 3) % 2 == 0 else blk

SNOW_PROFILE = [4, 4, 3, 3, 3, 2, 2, 2, 3, 3, 4, 4, 4, 3, 2, 2, 3, 3, 3, 4, 5, 4, 3, 3, 2, 2, 2, 3]
def snow_cap(px, x0, x1, y0, profile=SNOW_PROFILE, top_outline=True):
    for x in range(x0, x1):
        d = profile[(x - x0) % len(profile)]
        if top_outline: px[x, y0] = C('out')
        for y in range(y0 + (1 if top_outline else 0), y0 + d):
            px[x, y] = C('snow')
        px[x, y0 + d] = C('snow_sh')

def icicle(px, x, y, length):
    for i in range(length):
        px[x, y + i] = C('ice')
        if i < length - 2: px[x + 1, y + i] = C('ice_sh')
    px[x, y + length] = C('ice_sh')

def decorate(im, box, corners=(0, 1, 2, 3), icicles=()):
    px = im.load(); W, H = im.size; x0, y0, x1, y1 = box
    spots = [(x0 + 3, y0 + 3), (x1 - 7, y0 + 3), (x0 + 3, y1 - 7), (x1 - 7, y1 - 7)]
    if STYLE == 'rust':
        if 0 in corners: hazard(px, x0 + 3, x1 - 3, y0 + 1)
        pts = [spots[i] for i in corners]
        for n, (x, y) in enumerate(pts):
            if not area_free(px, W, H, x, y, 3, 3): continue
            rivet(px, x, y, C('seam_hi'), C('seam'), C('sh'))
            if True:
                run = [C('rust1'), C('rust2'), C('rust2'), C('rust3'), C('rust3')][: 3 + n % 3]
                for i, c in enumerate(run):
                    if is_panel(px, x + 1, y + 3 + i, W, H): px[x + 1, y + 3 + i] = c
        for bx, bl in ((x0 + 14, 9), (x0 + 61, 5), (x0 + 118, 12), (x1 - 30, 6)):
            for x in range(bx, min(bx + bl, x1 - 3)):
                if px[x, y1 - 2][:3] == PAL['sh']: px[x, y1 - 2] = C('rust1')
                if px[x, y1 - 3][:3] == PAL['sh']: px[x, y1 - 3] = C('rust1')
    if SNOW:
        if 0 in corners:
            snow_cap(px, x0 + 1, x1 - 1, y0)
            for ix, ln in icicles:
                if is_panel(px, ix, 6, W, H): icicle(px, x0 + ix, y0 + 5, ln)
        if 2 in corners:
            for i, l in enumerate((6, 5, 3, 2, 1)):
                for j in range(l):
                    for (x, y) in ((x0 + 3 + j, y1 - 4 - i), (x1 - 4 - j, y1 - 4 - i)):
                        if is_panel(px, x, y, W, H): px[x, y] = C('hi') if (i + j) % 3 else C('snow')
    if BRACKETS:
        for ci in corners:
            cx = x0 if ci in (0, 2) else x1 - 8; cy = y0 if ci in (0, 1) else y1 - 8
            fx = ci in (1, 3); fy = ci in (2, 3)
            for i in range(8):
                for t in range(3):
                    for (x, y) in ((i, t), (t, i)):
                        X = cx + (7 - x if fx else x); Y = cy + (7 - y if fy else y)
                        edge = (t == 0)
                        px[X, Y] = C('out') if edge else (C('steel_hi') if t == 1 else C('steel'))
            rx = cx + (4 if fx else 1); ry = cy + (4 if fy else 1)
            rivet(px, rx, ry, C('steel_hi'), C('steel'), C('steel_sh'))

PANELS = {'inventory.png': (176, 166), 'generic_54.png': (176, 222), 'crafting_table.png': (176, 166),
          'furnace.png': (176, 166), 'smoker.png': (176, 166), 'blast_furnace.png': (176, 166),
          'dispenser.png': (176, 166), 'hopper.png': (176, 133), 'shulker_box.png': (176, 166),
          'anvil.png': (176, 166), 'smithing.png': (176, 166), 'grindstone.png': (176, 166),
          'brewing_stand.png': (176, 166), 'enchanting_table.png': (176, 166), 'crafter.png': (176, 166),
          'stonecutter.png': (176, 166), 'loom.png': (176, 166), 'cartography_table.png': (176, 166),
          'horse.png': (176, 166), 'beacon.png': (230, 219), 'villager.png': (276, 166)}
ICICLES = {'inventory.png': [(150, 5), (156, 3), (166, 6)], 'generic_54.png': [(128, 4), (140, 6), (147, 3), (163, 5)]}
DEFAULT_ICICLES = [(140, 5), (152, 3), (165, 6)]

def do_tree(rel_dir):
    base = os.path.join(VAN, rel_dir)
    for root, _, files in os.walk(base):
        for f in files:
            if not f.endswith('.png'): continue
            rel = os.path.relpath(os.path.join(root, f), VAN)
            im, n = restyle(Image.open(os.path.join(root, f)))
            if n == 0: continue
            if root == base and f in PANELS:
                w, h = PANELS[f]; ic = ICICLES.get(f, DEFAULT_ICICLES)
                if f == 'generic_54.png':
                    decorate(im, (0, 0, w, 125), (0, 1), ic); decorate(im, (0, 125, w, h), (2, 3))
                else:
                    decorate(im, (0, 0, w, h), (0, 1, 2, 3), ic)
            save(im, rel); copy_meta(rel)

def slot_box(d, x, y, w, h, fill, sh, hi):
    d.rectangle([x, y, x + w - 1, y + h - 1], fill=fill)
    d.line([x, y, x + w - 2, y], fill=sh); d.line([x, y, x, y + h - 2], fill=sh)
    d.line([x + 1, y + h - 1, x + w - 1, y + h - 1], fill=hi); d.line([x + w - 1, y + 1, x + w - 1, y + h - 1], fill=hi)

HUD = {
    'rust': dict(frame=(78, 74, 66, A), frame_hi=(118, 112, 100, A), recess=(26, 24, 21, 210), rsh=(12, 11, 9, 230), rhi=(96, 90, 80, A)),
    'frost': dict(frame=(70, 80, 92, A), frame_hi=(112, 124, 138, A), recess=(22, 28, 36, 205), rsh=(10, 13, 18, 230), rhi=(92, 104, 118, A)),
    'crate': dict(frame=(120, 90, 58, A), frame_hi=(160, 124, 84, A), recess=(34, 25, 16, 215), rsh=(18, 12, 7, 235), rhi=(102, 76, 48, A)),
}
if WOOD:
    f = tuple((a + b) // 2 for a, b in zip(PAL['panel'], PAL['sh']))
    HUD = dict(frame=f + (A,), frame_hi=PAL['panel'] + (A,), recess=PAL['sdark'] + (215,),
               rsh=tuple(v // 2 for v in PAL['sdark']) + (235,), rhi=PAL['sh'] + (A,))
else:
    HUD = HUD[STYLE]

def hud_strip(w, h, slots):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, w - 1, h - 1], fill=HUD['frame'], outline=C('out'))
    d.line([1, 1, w - 2, 1], fill=HUD['frame_hi'])
    if WOOD:
        d.line([1, h // 2, w - 2, h // 2], fill=C('seam'))
    for x, y, s in slots:
        slot_box(d, x, y, s, s, HUD['recess'], HUD['rsh'], HUD['rhi'])
    px = im.load()
    if STYLE == 'rust':
        for x, y, s in slots:
            pass
        for i, (x, y, s) in enumerate(slots[:-1]):
            rx = x + s; px[rx, 1] = HUD['frame_hi']
        for bx, bl in ((9, 6), (57, 4), (103, 8), (150, 5)):
            for x in range(bx, min(bx + bl, w - 1)):
                if x < w - 1: px[x, h - 2] = C('rust1')
    if SNOW:
        snow_cap(px, 1, w - 1, 0, [2, 2, 1, 1, 2, 2, 2, 3, 2, 1, 1, 1, 2, 2, 3, 3, 2, 2, 1, 2], True)
        for x, y, s in slots:
            for xx in range(x, x + s): 
                if px[xx, y][:3] in (PAL['snow'], PAL['snow_sh']): pass
    if WOOD:
        for bx in (0, w - 4):
            for x in range(bx, bx + 4):
                for y in range(h):
                    px[x, y] = C('out') if x in (0, w - 1) or y in (0, h - 1) else (C('steel_hi') if x == bx + 1 else C('steel'))
    return im

def hotbar():
    save(hud_strip(182, 22, [(2 + 20 * i, 2, 18) for i in range(9)]), G + '/sprites/hud/hotbar.png')

def offhand(side):
    van = Image.open(os.path.join(VAN, G + f'/sprites/hud/hotbar_offhand_{side}.png')).convert('RGBA')
    x0, y0, x1, y1 = van.getbbox()
    strip = hud_strip(x1 - x0, y1 - y0, [(2, 2, x1 - x0 - 4)])
    im = Image.new('RGBA', van.size, (0, 0, 0, 0)); im.alpha_composite(strip, (x0, y0))
    save(im, G + f'/sprites/hud/hotbar_offhand_{side}.png')

def selection():
    im = Image.new('RGBA', (24, 23), (0, 0, 0, 0)); d = ImageDraw.Draw(im); px = im.load()
    d.rectangle([0, 0, 23, 22], outline=C('out'))
    if STYLE == 'rust':
        for y in range(1, 22):
            for x in range(1, 23):
                if x <= 2 or x >= 21 or y <= 2 or y >= 20:
                    px[x, y] = (214, 168, 38, A) if ((x + y) // 3) % 2 == 0 else (24, 22, 18, A)
        d.rectangle([3, 3, 20, 19], outline=(24, 22, 18, A))
    elif STYLE == 'frost':
        d.rectangle([1, 1, 22, 21], outline=C('snow')); d.rectangle([2, 2, 21, 20], outline=C('ice_sh'))
        d.rectangle([3, 3, 20, 19], outline=(232, 150, 60, A))
    else:
        d.rectangle([1, 1, 22, 21], outline=C('steel_hi')); d.rectangle([2, 2, 21, 20], outline=C('steel'))
        d.rectangle([3, 3, 20, 19], outline=C('out'))
        for x, y in ((1, 1), (21, 1), (1, 19), (21, 19)):
            px[x, y] = (232, 220, 200, A); px[x + 1, y + 1] = C('steel_sh')
    save(im, G + '/sprites/hud/hotbar_selection.png')

def xp_bars():
    bg = Image.new('RGBA', (182, 5), (0, 0, 0, 0)); d = ImageDraw.Draw(bg)
    d.rectangle([0, 0, 181, 4], fill=HUD['recess'][:3] + (230,), outline=C('out'))
    pr = Image.new('RGBA', (182, 5), (0, 0, 0, 0)); p = ImageDraw.Draw(pr)
    col = {'rust': ((150, 170, 60), (190, 206, 100), (106, 124, 40)),
           'frost': ((120, 190, 200), (180, 230, 236), (80, 140, 156)),
           'crate': ((150, 170, 60), (190, 206, 100), (106, 124, 40))}.get(STYLE, ((120, 190, 200), (180, 230, 236), (80, 140, 156)))
    p.rectangle([1, 1, 180, 3], fill=col[0]); p.line([1, 1, 180, 1], fill=col[1]); p.line([1, 3, 180, 3], fill=col[2])
    for x in range(21, 181, 20):
        d.line([x, 1, x, 3], fill=C('out')); p.line([x, 1, x, 3], fill=C('out'))
    save(bg, G + '/sprites/hud/experience_bar_background.png'); save(pr, G + '/sprites/hud/experience_bar_progress.png')

def button(name, state, w=200, h=20):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im); px = im.load()
    base = {'rust': ((86, 82, 74), (126, 120, 108), (54, 50, 44)),
            'frost': ((76, 86, 98), (120, 132, 146), (48, 56, 66)),
            'crate': ((128, 96, 62), (168, 132, 90), (86, 62, 38))}.get(STYLE)
    if base is None: base = (PAL['plank'][1], PAL['hi'], PAL['sh'])
    k = {'n': 0, 'h': 16, 'd': -30}[state]
    fill, hi, sh = [tuple(max(0, min(255, v + k)) for v in c) + (A,) for c in base]
    outline = C('out')
    if state == 'h': outline = {'rust': (214, 168, 38, A), 'frost': (232, 150, 60, A), 'crate': (200, 206, 200, A)}.get(STYLE, (232, 150, 60, A))
    d.rectangle([0, 0, w - 1, h - 1], fill=fill, outline=outline)
    d.line([1, 1, w - 2, 1], fill=hi); d.line([1, 1, 1, h - 2], fill=hi)
    d.line([1, h - 2, w - 2, h - 2], fill=sh); d.line([w - 2, 2, w - 2, h - 2], fill=sh)
    if WOOD and w >= 20:
        for bx in (1, w - 5):
            d.rectangle([bx, 1, bx + 3, h - 2], fill=C('steel')); d.line([bx, 1, bx, h - 2], fill=C('steel_hi'))
    if STYLE == 'rust' and w >= 20:
        for x in (3, w - 6):
            px[x + 1, 3] = hi; px[x, 4] = hi; px[x + 2, 4] = sh; px[x + 1, 5] = sh
        if state != 'd':
            for i, c in enumerate((C('rust1'), C('rust2'), C('rust3'))): px[4, 6 + i] = c
            for i, c in enumerate((C('rust1'), C('rust2'))): px[w - 5, 6 + i] = c
    if SNOW and w >= 20 and state != 'd':
        prof = [2, 2, 1, 1, 2, 3, 3, 2, 1, 1, 2, 2, 3, 2, 2, 1]
        for x in range(1, w - 1):
            dd = prof[x % len(prof)]
            for y in range(1, 1 + dd): px[x, y] = C('snow')
            px[x, 1 + dd] = C('snow_sh')
    save(im, G + f'/sprites/widget/{name}.png'); copy_meta(G + f'/sprites/widget/{name}.png')
    if w >= 20 and (WOOD or SNOW):
        meta = {'gui': {'scaling': {'type': 'nine_slice', 'width': w, 'height': h,
                                    'border': {'left': 6, 'right': 6, 'top': 5, 'bottom': 3}}}}
        json.dump(meta, open(os.path.join(OUT, 'assets/minecraft', G + f'/sprites/widget/{name}.png.mcmeta'), 'w'), indent=2)

def widgets():
    button('button', 'n'); button('button_highlighted', 'h'); button('button_disabled', 'd')
    for name, st in (('slider', 'n'), ('slider_highlighted', 'h')):
        im = Image.new('RGBA', (200, 20)); d = ImageDraw.Draw(im)
        ol = C('out') if st == 'n' else {'rust': (214, 168, 38, A), 'frost': (232, 150, 60, A), 'crate': (200, 206, 200, A)}.get(STYLE, (232, 150, 60, A))
        d.rectangle([0, 0, 199, 19], fill=HUD['recess'][:3] + (255,), outline=ol)
        save(im, G + f'/sprites/widget/{name}.png'); copy_meta(G + f'/sprites/widget/{name}.png')
    button('slider_handle', 'n', w=8); button('slider_handle_highlighted', 'h', w=8)

os.makedirs(OUT, exist_ok=True)
json.dump({'pack': {'pack_format': 34, 'description': f'§7Oppencraft UI §6({STYLE})'}}, open(os.path.join(OUT, 'pack.mcmeta'), 'w'), indent=2)
do_tree(G + '/container'); do_tree(G + '/sprites/container')
im, n = restyle(Image.open(os.path.join(VAN, G, 'recipe_book.png'))); save(im, G + '/recipe_book.png')
hotbar(); selection(); offhand('left'); offhand('right'); xp_bars(); widgets()
print('done', STYLE)
