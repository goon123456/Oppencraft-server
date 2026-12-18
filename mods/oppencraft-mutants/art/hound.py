import math
import numpy as np
import organic as og
from organic import fbm, vnoise

c3 = lambda *c: np.array(c, np.float32) / 255
mix = lambda a, b, t: a * (1 - t[..., None]) + b * t[..., None]
sstep = lambda e0, e1, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - e0) / (e1 - e0), 0, 1))


def skin_shader(seed=0, fur_amt=0.0):
    def f(P, N):
        x, y, z = P[..., 0], P[..., 1], P[..., 2]; ny = N[..., 1]
        base = np.ones(P.shape, np.float32) * c3(164, 138, 130)
        base = mix(base, c3(188, 164, 156) * np.ones_like(base), sstep(0.0, 0.9, -ny) * 0.8)
        base = mix(base, c3(126, 108, 106) * np.ones_like(base), sstep(0.2, 1.0, ny) * 0.6)
        base *= (1 + 0.30 * fbm(P, 5.0, seed + 1, 3) + 0.08 * vnoise(P, 0.45, seed + 2))[..., None]
        wr = np.abs(fbm(P, (1.2, 3.0, 3.0), seed + 3, 2))
        base *= (1 - 0.25 * np.clip(1 - wr * 16, 0, 1))[..., None]
        ribm = sstep(-4.5, -2, z) * (1 - sstep(6.0, 8.5, z)) * sstep(0.45, 0.8, np.abs(N[..., 0])) * sstep(8.5, 10.5, y) * (1 - sstep(15.0, 16.5, y))
        rib = np.sin((z + 0.35 * (y - 12)) * 2 * math.pi / 1.75)
        base *= (1 + ribm * (0.34 * rib - 0.10))[..., None]
        vn = np.abs(fbm(P, 3.2, seed + 5, 2))
        base = mix(base, c3(92, 70, 110) * np.ones_like(base), np.clip(1 - vn * 30, 0, 1) * 0.55 * sstep(-0.2, 0.5, -ny + 0.3))
        n = fbm(P, 1.7, seed + 7, 3) + 0.35 * fbm(P, 6.0, seed + 6, 2)
        m = np.clip((n - 0.17) * 30, 0, 1); rim = np.clip((n - 0.125) * 30, 0, 1) - m
        base = mix(base, c3(70, 42, 40) * np.ones_like(base), rim * 0.8)
        raw = c3(128, 46, 44) * (1 + 0.9 * vnoise(P, 0.35, seed + 8) + 0.4 * vnoise(P, 0.9, seed + 18))[..., None]
        base = mix(base, raw, m * 0.95)
        base = mix(base, c3(190, 96, 80) * np.ones_like(base), np.clip((n - 0.25) * 30, 0, 1) * 0.45)
        fm = fbm(P, 3.4, seed + 11, 3) + 0.30 * ny + fur_amt - 0.17 + 0.25 * sstep(8, 12, z) * sstep(13, 15, y)
        fm = np.clip(fm * 9, 0, 1) * (1 - m)
        st_side = vnoise(P, (0.28, 3.0, 0.5), seed + 12); st_top = vnoise(P, (0.28, 0.5, 3.0), seed + 13)
        st = st_side * (1 - np.abs(ny)) + st_top * np.abs(ny)
        st2 = vnoise(P, (0.16, 1.6, 0.3), seed + 15) * (1 - np.abs(ny)) + vnoise(P, (0.16, 0.3, 1.6), seed + 16) * np.abs(ny)
        fur = c3(74, 68, 68) * (1 + 1.9 * st + 1.2 * st2 + 0.3 * fbm(P, 2.0, seed + 14, 2))[..., None]
        base = mix(base, fur, np.clip(fm * (0.8 + 1.6 * st), 0, 1))
        base = mix(base, c3(74, 66, 66) * np.ones_like(base), (1 - sstep(0.5, 4.5, y)) * 0.6)
        mz = sstep(19.5, 22.5, z) * sstep(12, 14, y)
        base = mix(base, c3(96, 34, 34) * np.ones_like(base), mz * (0.45 + 0.5 * np.clip(fbm(P, 1.2, seed + 20, 2) * 4 + .5, 0, 1)))
        mouth = sstep(16.5, 17.5, z) * sstep(0.35, 0.7, -ny) * sstep(13.5, 14.2, y) * (1 - sstep(15.3, 15.6, y))
        base = mix(base, c3(84, 24, 30) * np.ones_like(base), mouth)
        base *= (0.78 + 0.22 * sstep(-1.0, 0.3, ny))[..., None]
        return base
    return f


def jaw_shader(P, N):
    b = skin_shader(3)(P, N)
    top = sstep(0.3, 0.7, N[..., 1])
    tongue = c3(150, 62, 70) * (1 + 0.5 * fbm(P, 0.8, 4, 2))[..., None]
    return mix(b, tongue, top * sstep(15.5, 16.5, P[..., 2]))


def bone_shader(P, N):
    b = np.ones(P.shape, np.float32) * c3(222, 212, 184)
    b *= (1 + 0.25 * fbm(P, 1.2, 31, 3))[..., None]
    cr = np.abs(fbm(P, 0.9, 33, 2))
    return mix(b, c3(120, 96, 70) * np.ones_like(b), np.clip(1 - cr * 26, 0, 1) * 0.6) * (0.8 + 0.2 * sstep(-1, .3, N[..., 1]))[..., None]


def tooth_shader(P, N):
    b = np.ones(P.shape, np.float32) * c3(232, 222, 190)
    return b * (1 + 0.3 * fbm(P, 0.6, 41, 2))[..., None]


def tumor_shader(P, N):
    b = np.ones(P.shape, np.float32) * c3(168, 92, 104)
    b *= (1 + 0.35 * fbm(P, 1.4, 51, 3))[..., None]
    vn = np.abs(fbm(P, 1.6, 53, 2))
    b = mix(b, c3(84, 40, 96) * np.ones_like(b), np.clip(1 - vn * 22, 0, 1) * 0.8)
    b = mix(b, c3(236, 200, 170) * np.ones_like(b), np.clip(fbm(P, 0.9, 55, 2) * 6 - 0.9, 0, 1) * 0.7)
    return b * (0.75 + 0.25 * sstep(-1, .4, N[..., 1]))[..., None]


def eye_shader(P, N):
    return np.ones(P.shape, np.float32) * c3(206, 255, 120)


def dark_shader(P, N):
    return np.ones(P.shape, np.float32) * c3(34, 28, 30) * (1 + 0.4 * fbm(P, 0.8, 61, 2))[..., None]


TORSO = [(0, 12.3, -10.6, 1.5, 1.7, 'hips'), (0, 12.9, -8.2, 2.8, 3.2, 'hips'), (0, 13.0, -5.8, 2.9, 3.4, 'hips'),
         (0, 13.5, -2.2, 2.0, 2.5, 'spine'), (0, 12.7, 1.8, 3.2, 4.1, 'chest'), (0, 12.1, 5.6, 3.5, 4.8, 'chest'),
         (0, 13.0, 8.8, 2.9, 4.0, 'chest'), (0, 14.3, 11.4, 2.1, 2.7, 'neck'), (0, 15.6, 13.4, 2.2, 2.4, 'head'),
         (0, 16.2, 15.4, 2.7, 2.5, 'head'), (0, 16.05, 17.3, 2.3, 1.9, 'head'), (0, 15.7, 19.0, 1.5, 1.1, 'head'),
         (0, 15.55, 21.8, 1.25, 0.9, 'head'), (0, 15.4, 23.1, 0.85, 0.65, 'head')]


def top_y(z):
    zs = [s[2] for s in TORSO]; return float(np.interp(z, zs, [s[1] + s[4] for s in TORSO]))


def build():
    c = og.Creature('hound', ppu=20)
    B = c.bone
    B('hips', None, (0, 13, -6)); B('spine', 'hips', (0, 13.2, -3.5)); B('chest', 'spine', (0, 13, 0)); B('neck', 'chest', (0, 13.6, 9.5))
    B('head', 'neck', (0, 15.4, 13)); B('jaw', 'head', (0, 14.7, 15.6))
    B('tail0', 'hips', (0, 12.6, -10)); B('tail1', 'tail0', (0, 11.6, -12.6)); B('tail2', 'tail1', (0, 10, -15))
    for s, sg in (('l', 1), ('r', -1)):
        B('f%s_u' % s, 'chest', (3.0 * sg, 11.2, 7)); B('f%s_l' % s, 'f%s_u' % s, (3.2 * sg, 6.4, 6.0)); B('f%s_p' % s, 'f%s_l' % s, (3.1 * sg, 1.7, 6.9))
        B('b%s_u' % s, 'hips', (2.7 * sg, 11.8, -7)); B('b%s_l' % s, 'b%s_u' % s, (3.0 * sg, 7.0, -4.8)); B('b%s_f' % s, 'b%s_l' % s, (2.9 * sg, 4.2, -8.6))
    c.shaders = dict(skin=skin_shader(0), leg=skin_shader(9, -0.1), jaw=jaw_shader, bone=bone_shader, tooth=tooth_shader, tumor=tumor_shader,
                     eye=eye_shader, dark=dark_shader, tail=skin_shader(5, 0.15))
    c.loft(TORSO, 'skin', ring=18, sub=5)
    c.loft([(0, 14.2, 15.0, 1.7, 0.75, 'jaw'), (0, 14.0, 17.5, 1.6, 0.7, 'jaw'), (0, 13.95, 20, 1.15, 0.55, 'jaw'), (0, 14.0, 22.4, 0.85, 0.45, 'jaw')], 'jaw', ring=12, sub=3)
    for sg in (1, -1):
        for k, zz in enumerate(np.arange(18.6, 22.2, 0.8)):
            w = float(np.interp(zz, [18.5, 22.5], [1.25, 0.95]))
            c.cone((sg * w * 0.85, 15.0 - 0.02 * k, zz), (sg * w * 0.85, 14.25 - (0.15 if k % 2 else 0), zz + 0.1), 0.26, 'head', 'tooth', ring=5)
        c.cone((sg * 0.85, 14.95, 22.3), (sg * 0.9, 13.2, 22.7), 0.36, 'head', 'tooth', ring=6, curve=(0, 0, 0.25))
        for k, zz in enumerate(np.arange(18.2, 21.6, 0.95)):
            w = float(np.interp(zz, [18, 22], [1.2, 0.8]))
            c.cone((sg * w * 0.8, 14.35, zz), (sg * w * 0.8, 15.0 + (0.12 if k % 2 else 0), zz), 0.22, 'jaw', 'tooth', ring=5)
        c.cone((sg * 0.62, 14.35, 21.9), (sg * 0.66, 15.5, 21.8), 0.3, 'jaw', 'tooth', ring=6)
        c.ball((sg * 1.95, 16.6, 17.2), (0.5, 0.5, 0.62), 'head', 'eye', emis=1.0, ring=8)
        c.loft([(sg * 1.3, 17.35, 16.2, 0.9, 0.45, 'head'), (sg * 1.9, 17.3, 17.2, 0.85, 0.42, 'head'), (sg * 1.75, 16.9, 18.4, 0.6, 0.3, 'head')], 'skin', ring=8, sub=3)
    c.ball((-2.25, 15.5, 15.9), (0.3, 0.36, 0.4), 'head', 'eye', emis=1.0, ring=8)
    c.ball((-2.05, 15.05, 17.0), (0.22, 0.26, 0.3), 'head', 'eye', emis=1.0, ring=8)
    c.ball((0, 15.55, 23.3), (0.7, 0.55, 0.6), 'head', 'dark', ring=8)
    c.loft([(-1.5, 17.4, 15.4, 1.1, 0.4, 'head'), (-2.2, 18.9, 14.2, 1.15, 0.22, 'head'), (-2.7, 20.0, 12.6, 0.7, 0.14, 'head'), (-2.9, 20.5, 11.6, 0.2, 0.1, 'head')], 'skin', ring=8, up=(0, 0, 1), sub=3)
    c.loft([(1.5, 17.4, 15.4, 1.1, 0.4, 'head'), (2.0, 18.4, 14.6, 1.0, 0.25, 'head'), (2.1, 18.9, 14.2, 0.75, 0.2, 'head')], 'skin', ring=8, up=(0, 0, 1), sub=2)
    for zz in np.arange(-7.5, 9.5, 1.9):
        ty = top_y(zz)
        c.cone((0, ty - 0.5, zz - 0.1), (0, ty + 1.0 + 0.5 * math.sin(zz * 1.7), zz - 0.7), 0.55, 'spine' if -4 < zz < 0 else ('hips' if zz <= -4 else 'chest'), 'bone', ring=6)
    c.ball((2.3, 16.0, 6.4), (2.0, 1.8, 2.3), 'chest', 'tumor', ring=12, n=8)
    c.ball((3.3, 14.6, 8.4), (1.2, 1.2, 1.3), 'chest', 'tumor', ring=10)
    c.ball((1.2, 16.9, 3.9), (1.0, 0.9, 1.1), 'chest', 'tumor', ring=10)
    c.ball((-2.6, 14.3, -6.6), (1.1, 1.2, 1.4), 'hips', 'tumor', ring=10)
    c.loft([(0, 12.6, -9.8, 1.0, 1.0, 'hips'), (0, 12.0, -11.8, 0.8, 0.8, 'tail0'), (0, 10.8, -14.0, 0.62, 0.62, 'tail1'),
            (0, 9.3, -16.0, 0.48, 0.48, 'tail2'), (0, 8.0, -17.4, 0.38, 0.38, 'tail2')], 'tail', ring=8, sub=4)
    for k in range(3):
        c.ball((0, 7.75 - k * 0.5, -17.6 - k * 0.42), (0.36 - k * .05, 0.4 - k * .05, 0.42 - k * .05), 'tail2', 'bone', ring=6, n=4)
    for s, sg in (('l', 1), ('r', -1)):
        u, l, p = 'f%s_u' % s, 'f%s_l' % s, 'f%s_p' % s
        c.loft([(2.6 * sg, 13.2, 7.0, 1.3, 2.3, 'chest'), (3.0 * sg, 11.0, 7.0, 1.45, 2.2, u), (3.15 * sg, 8.2, 6.4, 1.2, 1.65, u),
                (3.2 * sg, 6.4, 6.0, 1.05, 1.3, u), (3.2 * sg, 5.2, 6.2, 0.85, 1.0, l), (3.15 * sg, 3.2, 6.6, 0.72, 0.82, l),
                (3.1 * sg, 1.8, 6.9, 0.78, 0.85, l), (3.1 * sg, 0.9, 7.2, 0.9, 1.0, p)], 'leg', ring=10, up=(0, 0, 1), sub=3)
        c.ball((3.1 * sg, 0.72, 8.0), (1.15, 0.72, 1.6), p, 'leg', ring=10)
        for dx in (-0.7, 0, 0.7):
            c.cone((3.1 * sg + dx, 0.8, 9.2), (3.1 * sg + dx * 1.3, 0.15, 10.5), 0.3, p, 'dark', ring=5, curve=(0, 0.3, 0))
        u, l, p = 'b%s_u' % s, 'b%s_l' % s, 'b%s_f' % s
        c.loft([(2.3 * sg, 13.6, -7.2, 1.3, 2.6, 'hips'), (2.7 * sg, 11.6, -6.8, 1.6, 2.9, u), (2.95 * sg, 9.0, -5.6, 1.4, 2.2, u),
                (3.0 * sg, 7.0, -4.9, 1.1, 1.5, u), (3.0 * sg, 5.6, -6.4, 0.85, 1.05, l), (2.9 * sg, 4.2, -8.5, 0.8, 0.95, l),
                (2.9 * sg, 2.6, -8.3, 0.68, 0.75, p), (2.9 * sg, 0.9, -7.7, 0.85, 0.95, p)], 'leg', ring=10, up=(0, 0, 1), sub=3)
        c.ball((2.9 * sg, 0.72, -6.9), (1.1, 0.72, 1.55), p, 'leg', ring=10)
        for dx in (-0.7, 0, 0.7):
            c.cone((2.9 * sg + dx, 0.8, -5.8), (2.9 * sg + dx * 1.3, 0.15, -4.6), 0.28, p, 'dark', ring=5, curve=(0, 0.3, 0))
    return c.build(2048)


POSES = {
    'stand': {'neck': (0.25, 0, 0), 'head': (0.1, 0.25, 0), 'jaw': (0.28, 0, 0), 'tail0': (0.1, 0.2, 0)},
    'snarl': {'hips': (0.06, 0, 0), 'chest': (0.12, 0, 0), 'neck': (0.3, 0.2, 0), 'head': (-0.25, 0.25, 0.1), 'jaw': (0.75, 0, 0),
              'fl_u': (-0.25, 0, 0), 'fl_l': (0.2, 0, 0), 'fr_u': (0.2, 0, 0), 'fr_l': (-0.1, 0, 0), 'tail0': (-0.5, 0, 0), 'tail1': (-0.3, 0, 0)},
    'lunge': {'hips': (-0.2, 0, 0), 'spine': (0.08, 0, 0), 'chest': (0.1, 0, 0), 'neck': (0.05, 0, 0), 'head': (-0.1, 0, 0), 'jaw': (0.9, 0, 0),
              'fl_u': (-1.0, 0, 0), 'fl_l': (0.5, 0, 0), 'fl_p': (0.6, 0, 0), 'fr_u': (-0.75, 0, 0), 'fr_l': (0.3, 0, 0), 'fr_p': (0.5, 0, 0),
              'bl_u': (0.85, 0, 0), 'bl_l': (-0.3, 0, 0), 'bl_f': (0.55, 0, 0), 'br_u': (0.6, 0, 0), 'br_l': (-0.15, 0, 0), 'br_f': (0.5, 0, 0),
              'tail0': (-0.5, 0, 0), 'tail1': (-0.3, 0, 0), 'tail2': (-0.2, 0, 0)},
}

if __name__ == '__main__':
    from PIL import Image, ImageDraw, ImageFont
    c = build(); print('verts', len(c.V), 'tris', len(c.T))
    Image.fromarray((c.atlas * 255).astype(np.uint8)).save('/home/user/mutants/out/hound_atlas.png')
    F = lambda n: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', n)
    panels = [('Prowling', 'stand', -2.3, (0, 10, 2), 25, None), ('From the side', 'snarl', -1.571, (0, 10, 3), 24, None),
              ('Lunging at you', 'lunge', -2.1, (0, 14, 3), 23, {'hips': (0, 5, 0)}), ('Coming at you', 'snarl', -2.9, (0, 10, 4), 27, None)]
    sheet = Image.new('RGB', (2000, 1480), (24, 26, 30))
    d = ImageDraw.Draw(sheet)
    d.text((30, 18), 'ASH HOUND  -  design 1', font=F(44), fill=(235, 235, 225))
    for i, (label, pose, yaw, cen, sc, root) in enumerate(panels):
        V, N = c.skin(POSES[pose], root=root)
        im = og.render([(c, V, N)], yaw=yaw, pitch=0.2, scale=sc, size=(990, 690), center=cen, ss=2)
        x, y = 5 + (i % 2) * 1000, 85 + (i // 2) * 700
        sheet.paste(im, (x, y)); d.text((x + 18, y + 12), label, font=F(28), fill=(30, 34, 40))
    sheet.save('/home/user/mutants/out/hound_sheet.jpg', quality=90)
