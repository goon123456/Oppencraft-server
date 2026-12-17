"""Detailed round 3D flare pistol: builds the mesh (binary, read by FlareGunRenderer),
paints its texture atlas and renders preview pictures.

usage: python3 flaregun3d.py <resources dir> <preview dir>
Model units are pixels of a 16-unit item space: muzzle points +x, grip down at low x, centre z = 8.
"""
import math, struct, sys, os
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

RES = sys.argv[1] if len(sys.argv) > 1 else '/tmp/fg_res'
PREV = sys.argv[2] if len(sys.argv) > 2 else '/tmp/fg_prev'
ATLAS = 1024
REG = 256  # material regions on a 4x4 grid
MATS = {'orange': 0, 'barrel': 1, 'grip': 2, 'steel': 3, 'bore': 4, 'screw': 5, 'black': 6}

QUADS = []  # (mat, [(pos, uv, normal) x4])


def norm(v):
    v = np.asarray(v, float)
    l = np.linalg.norm(v)
    return v / l if l > 1e-9 else v


def emit(mat, verts):
    QUADS.append((mat, [(np.asarray(p, float), (float(u), float(v)), norm(n)) for p, (u, v), n in verts]))


def emit_tri(mat, a, b, c):
    emit(mat, [a, b, c, c])


# ------------------------------------------------------------------ 2D helpers
def chaikin(pts, iters=2, sharp=(), closed=True):
    """corner cutting; vertices listed in sharp stay sharp"""
    pts = [np.array(p, float) for p in pts]
    flags = [k in sharp for k in range(len(pts))]
    for _ in range(iters):
        n = len(pts)
        out, of = [], []
        for k in range(n):
            p = pts[k]
            if flags[k]:
                out.append(p); of.append(True)
            else:
                a, b = pts[k - 1], pts[(k + 1) % n]
                out.append(0.75 * p + 0.25 * a); of.append(False)
                out.append(0.75 * p + 0.25 * b); of.append(False)
        pts, flags = out, of
    return [tuple(p) for p in pts]


def seg_normals_2d(pts, closed, smooth_deg=40):
    """for each segment i (pts[i]->pts[i+1]) return the 2D normal at its start and end (right-hand side = outward for CCW)"""
    n = len(pts)
    m = n if closed else n - 1
    en = []
    for i in range(m):
        p, q = np.array(pts[i]), np.array(pts[(i + 1) % n])
        d = q - p
        en.append(norm([d[1], -d[0]]))
    cs = math.cos(math.radians(smooth_deg))
    res = []
    for i in range(m):
        ni = en[i]
        prev = en[(i - 1) % m] if (closed or i > 0) else None
        nxt = en[(i + 1) % m] if (closed or i < m - 1) else None
        s = norm(ni + prev) if prev is not None and np.dot(ni, prev) > cs else ni
        e = norm(ni + nxt) if nxt is not None and np.dot(ni, nxt) > cs else ni
        res.append((s, e))
    return res


def poly_area(pts):
    a = 0
    for i in range(len(pts)):
        x0, y0 = pts[i]; x1, y1 = pts[(i + 1) % len(pts)]
        a += x0 * y1 - x1 * y0
    return a / 2


def triangulate(pts):
    """ear clipping, pts CCW; returns index triples"""
    idx = list(range(len(pts)))
    P = [np.array(p, float) for p in pts]
    tris = []

    def inside(p, a, b, c):
        def s(p1, p2, p3):
            return (p1[0] - p3[0]) * (p2[1] - p3[1]) - (p2[0] - p3[0]) * (p1[1] - p3[1])
        d1, d2, d3 = s(p, a, b), s(p, b, c), s(p, c, a)
        return d1 >= -1e-9 and d2 >= -1e-9 and d3 >= -1e-9

    guard = 0
    while len(idx) > 3 and guard < 10000:
        guard += 1
        found = False
        for k in range(len(idx)):
            i0, i1, i2 = idx[k - 1], idx[k], idx[(k + 1) % len(idx)]
            a, b, c = P[i0], P[i1], P[i2]
            cr = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if cr <= 1e-9:
                continue
            if any(inside(P[j], a, b, c) for j in idx if j not in (i0, i1, i2)):
                continue
            tris.append((i0, i1, i2))
            idx.pop(k)
            found = True
            break
        if not found:
            break
    if len(idx) == 3:
        tris.append(tuple(idx))
    return tris


def inset(pts, d):
    """offset a CCW polygon inward by d (miter)"""
    n = len(pts)
    out = []
    for i in range(n):
        p = np.array(pts[i]); a = np.array(pts[i - 1]); b = np.array(pts[(i + 1) % n])
        n1 = norm([p[1] - a[1], -(p[0] - a[0])]); n2 = norm([b[1] - p[1], -(b[0] - p[0])])
        m = norm(n1 + n2)
        k = d / max(0.35, np.dot(m, n1))
        out.append(tuple(p - m * k))
    return out


# ------------------------------------------------------------------ primitives
def extrude(mat, pts, z0, z1, bevel=0.2, uv_scale=16, uvo=(0, 0), cap_mat=None):
    """prism of a CCW polygon in the xy plane between z0 and z1 with chamfered edges"""
    if poly_area(pts) < 0:
        pts = pts[::-1]
    cap_mat = cap_mat or mat
    ins = inset(pts, bevel)
    rings = [(ins, z0, -1), (pts, z0 + bevel, 0), (pts, z1 - bevel, 0), (ins, z1, 1)]
    sn = seg_normals_2d(pts, True)
    n = len(pts)
    # perimeter arc for u
    arc = [0.0]
    for i in range(n):
        arc.append(arc[-1] + np.linalg.norm(np.array(pts[(i + 1) % n]) - np.array(pts[i])))
    def uvs(i, z):
        return (uvo[0] + arc[i] * uv_scale * 0.6) % 250 + 3, uvo[1] + (z - z0 + 0.5) * uv_scale
    for r in range(3):
        (pa, za, ka), (pb, zb, kb) = rings[r], rings[r + 1]
        for i in range(n):
            j = (i + 1) % n
            s, e = sn[i]
            def nn(v2, k):
                return norm([v2[0], v2[1], 0]) if k == 0 else norm([v2[0], v2[1], 1.2 * k])
            emit(mat, [((pa[i][0], pa[i][1], za), uvs(i, za), nn(s, ka)),
                       ((pa[j][0], pa[j][1], za), uvs(i + 1, za), nn(e, ka)),
                       ((pb[j][0], pb[j][1], zb), uvs(i + 1, zb), nn(e, kb)),
                       ((pb[i][0], pb[i][1], zb), uvs(i, zb), nn(s, kb))])
    tris = triangulate(ins)
    for a, b, c in tris:
        def v(k, z, nz):
            return ((ins[k][0], ins[k][1], z), (ins[k][0] * uv_scale % 256, 256 - ins[k][1] * uv_scale % 256), (0, 0, nz))
        emit_tri(cap_mat, v(a, z1, 1), v(b, z1, 1), v(c, z1, 1))
        emit_tri(cap_mat, v(a, z0, -1), v(c, z0, -1), v(b, z0, -1))


def lathe(mat, profile, axis='x', centre=(10.9, 8.0), segs=32, smooth_deg=35, ustart=0, uscale=24, sharp=()):
    """surface of revolution. profile: list of (t, r) along the axis. Normals point to the right of the
    direction of travel in (t, r) space (outward when travelling +t)."""
    pts = [(t, r) for t, r in profile]
    m = len(pts) - 1
    # per segment 2D normal in (t, r) plane: travel d=(dt,dr) -> outward (-dr, dt)
    en = [norm([-(pts[i + 1][1] - pts[i][1]), pts[i + 1][0] - pts[i][0]]) for i in range(m)]
    cs = math.cos(math.radians(smooth_deg))
    def P(t, r, th):
        a, b = centre
        if axis == 'x':
            return (t, a - r * math.cos(th), b + r * math.sin(th))
        if axis == 'z':   # centre = (x, y); th=0 -> -y
            return (a - r * math.sin(th), b - r * math.cos(th), t)
        raise ValueError
    def N(nt, nr, th):
        if axis == 'x':
            return (nt, -nr * math.cos(th), nr * math.sin(th))
        return (-nr * math.sin(th), -nr * math.cos(th), nt)
    for i in range(m):
        if i in sharp:
            continue
        ni = en[i]
        s = norm(ni + en[i - 1]) if i > 0 and np.dot(ni, en[i - 1]) > cs else ni
        e = norm(ni + en[i + 1]) if i < m - 1 and np.dot(ni, en[i + 1]) > cs else ni
        (t0, r0), (t1, r1) = pts[i], pts[i + 1]
        for j in range(segs):
            a0, a1 = 2 * math.pi * j / segs, 2 * math.pi * (j + 1) / segs
            v0, v1 = j / segs * 250 + 3, (j + 1) / segs * 250 + 3
            u0, u1 = ustart + (t0 - pts[0][0]) * uscale, ustart + (t1 - pts[0][0]) * uscale
            u0, u1 = min(u0, 253), min(u1, 253)
            if axis == 'z':
                # discs/screws: planar uv so slots/marks can be painted
                def puv(t, r, th):
                    return 128 + r * math.sin(th) * 100, 128 - r * math.cos(th) * 100
                q = [(P(t0, r0, a0), puv(t0, r0, a0), N(s[0], s[1], a0)),
                     (P(t1, r1, a0), puv(t1, r1, a0), N(e[0], e[1], a0)),
                     (P(t1, r1, a1), puv(t1, r1, a1), N(e[0], e[1], a1)),
                     (P(t0, r0, a1), puv(t0, r0, a1), N(s[0], s[1], a1))]
            else:
                q = [(P(t0, r0, a0), (u0, v0), N(s[0], s[1], a0)),
                     (P(t1, r1, a0), (u1, v0), N(e[0], e[1], a0)),
                     (P(t1, r1, a1), (u1, v1), N(e[0], e[1], a1)),
                     (P(t0, r0, a1), (u0, v1), N(s[0], s[1], a1))]
            emit(mat, q)


def grid(mat, G, closed_j=True, cap0=False, cap1=False, uscale=(250, 250), cap_mat=None):
    """G[i][j] 3D points; quads between rows. Normals by central differences, oriented away from row centroid."""
    G = np.asarray(G, float)
    ni, nj = G.shape[:2]
    cent = G.mean(axis=1)
    # orientation check on the middle row
    i = ni // 2
    di = G[min(i + 1, ni - 1), 0] - G[max(i - 1, 0), 0]
    dj = G[i, 1] - G[i, nj - 1]
    if np.dot(np.cross(di, dj), G[i, 0] - cent[i]) < 0:
        G = G[:, ::-1]
    N = np.zeros_like(G)
    for a in range(ni):
        for b in range(nj):
            di = G[min(a + 1, ni - 1), b] - G[max(a - 1, 0), b]
            dj = G[a, (b + 1) % nj] - G[a, (b - 1) % nj]
            N[a, b] = norm(np.cross(di, dj))
    # arc-length u around, row v
    for a in range(ni - 1):
        for b in range(nj if closed_j else nj - 1):
            c = (b + 1) % nj
            u0, u1 = 3 + b / nj * uscale[0], 3 + (b + 1) / nj * uscale[0]
            v0, v1 = 3 + a / (ni - 1) * uscale[1], 3 + (a + 1) / (ni - 1) * uscale[1]
            emit(mat, [(G[a, b], (u0, v0), N[a, b]), (G[a + 1, b], (u0, v1), N[a + 1, b]),
                       (G[a + 1, c], (u1, v1), N[a + 1, c]), (G[a, c], (u1, v0), N[a, c])])
    cm = cap_mat or mat
    for k, on, sign in ((0, cap0, -1), (ni - 1, cap1, 1)):
        if not on:
            continue
        ring = G[k]; c = ring.mean(axis=0)
        d = norm(G[min(k + 1, ni - 1)].mean(0) - G[max(k - 1, 0)].mean(0)) * sign
        for b in range(nj):
            p, q = ring[b], ring[(b + 1) % nj]
            uv = lambda pt: (128 + (pt - c)[0] * 40, 128 + (pt - c)[2] * 40)
            if np.dot(np.cross(q - p, c - p), d) > 0:
                emit_tri(cm, (p, uv(p), d), (q, uv(q), d), (c, uv(c), d))
            else:
                emit_tri(cm, (q, uv(q), d), (p, uv(p), d), (c, uv(c), d))


def sweep(mat, path, radius, segs=12, close=False):
    path = [np.array(p, float) for p in path]
    rows = []
    up = np.array([0, 0, 1.0])
    for i, p in enumerate(path):
        if close:
            m = len(path) - 1
            t = norm(path[(i + 1) % m] - path[(i - 1) % m])
        else:
            t = norm(path[min(i + 1, len(path) - 1)] - path[max(i - 1, 0)])
        s1 = norm(np.cross(t, up)); s2 = norm(np.cross(t, s1))
        r = radius(i / (len(path) - 1)) if callable(radius) else radius
        rows.append([p + r * (math.cos(2 * math.pi * j / segs) * s1 + math.sin(2 * math.pi * j / segs) * s2) for j in range(segs)])
    grid(mat, rows, cap0=not close, cap1=not close)


def catmull(pts, n=6):
    P = [np.array(p, float) for p in pts]
    P = [P[0]] + P + [P[-1]]
    out = []
    for i in range(1, len(P) - 2):
        for k in range(n):
            t = k / n
            p0, p1, p2, p3 = P[i - 1], P[i], P[i + 1], P[i + 2]
            out.append(0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
    out.append(P[-2])
    return out


# ------------------------------------------------------------------ the gun
CY, CZ = 10.9, 8.0          # barrel axis
X0 = 5.3                    # breech face

# barrel: reinforcing band, slim tube, muzzle ring, chamfered crown and a deep bore
barrel = [(X0, 1.98), (6.35, 1.98), (6.5, 1.86), (6.62, 1.74), (9.9, 1.71), (13.35, 1.68), (13.42, 1.82), (13.55, 1.93),
          (14.45, 1.93), (14.62, 1.82), (14.68, 1.6), (14.66, 1.36), (14.5, 1.29)]
lathe('barrel', barrel, centre=(CY, CZ), segs=40, ustart=4, uscale=24, smooth_deg=32)
# bore colour inside (re-emit bore part dark, slightly inset so it wins)
lathe('bore', [(14.5, 1.29), (11.2, 1.29), (11.15, 0.0)], centre=(CY, CZ), segs=40, ustart=4, uscale=24)
# top rib with sights
extrude('orange', [(6.6, 12.45), (13.4, 12.42), (13.4, 12.78), (6.6, 12.82)], CZ - 0.32, CZ + 0.32, bevel=0.1, uvo=(10, 40))
extrude('steel', [(13.75, 12.7), (14.35, 12.7), (14.35, 13.0), (14.0, 13.3), (13.85, 13.3)], CZ - 0.12, CZ + 0.12, bevel=0.04)
# barrel hinge lug underneath
extrude('orange', chaikin([(5.3, 9.3), (5.3, 8.3), (6.2, 8.0), (6.8, 8.35), (6.95, 9.3)], 2, sharp=(0, 4)), CZ - 0.95, CZ + 0.95, bevel=0.12, uvo=(60, 20))

# frame: standing breech, hammer housing, beavertail, trigger area
frame = [(7.05, 7.75), (7.05, 8.85), (5.25, 8.85), (5.25, 12.55), (4.9, 12.72), (4.3, 12.78), (3.45, 12.68),
         (2.75, 12.4), (2.2, 11.8), (1.45, 11.0), (1.0, 10.3), (0.9, 9.7), (1.1, 9.1), (2.6, 8.85), (4.2, 8.55), (4.75, 7.75)]
frame = chaikin(frame, 2, sharp=(2, 3))
extrude('orange', frame, 6.75, 9.25, bevel=0.28, uvo=(0, 0))
# round breech shield the barrel closes against (wider than the frame, like a real 26 mm pistol)
lathe('orange', [(4.55, 0.0), (4.55, 1.7), (4.6, 2.05), (4.72, 2.17), (5.2, 2.17), (5.3, 2.08), (5.33, 1.98)], centre=(CY, CZ), segs=40, ustart=10, uscale=30)
# thin steel gap line between shield and barrel
lathe('steel', [(5.33, 2.0), (5.36, 2.0)], centre=(CY, CZ), segs=40)

# hinge pin with domed heads
lathe('steel', [(6.56, 0.0), (6.58, 0.26), (6.64, 0.36), (6.74, 0.38), (9.26, 0.38), (9.36, 0.36), (9.42, 0.26), (9.44, 0.0)],
      axis='z', centre=(6.1, 8.3), segs=20)

# hammer with a chequered spur, on its pin
hammer = chaikin([(3.55, 11.6), (3.6, 12.4), (3.2, 12.95), (2.55, 13.3), (1.85, 13.8), (1.4, 13.75), (1.45, 13.45),
                  (2.0, 13.0), (2.45, 12.4), (2.55, 11.6)], 2, sharp=(0, 9))
extrude('steel', hammer, CZ - 0.42, CZ + 0.42, bevel=0.1, uvo=(120, 30))
lathe('steel', [(6.62, 0.0), (6.64, 0.22), (6.7, 0.3), (9.3, 0.3), (9.36, 0.22), (9.38, 0.0)], axis='z', centre=(3.0, 12.0), segs=16)

# barrel release lever on the left side: lies flat on the frame behind the breech shield
extrude('steel', chaikin([(2.75, 10.55), (4.05, 10.45), (4.3, 10.7), (4.05, 10.98), (2.8, 10.95), (2.6, 10.75)], 2), 6.56, 6.8, bevel=0.06)
lathe('steel', [(6.5, 0.0), (6.52, 0.16), (6.57, 0.22), (6.8, 0.22)], axis='z', centre=(3.95, 10.72), segs=14)

# grip: lofted rounded section raked back, palm swell and finger ridges, chequered panels
T, B = np.array([3.05, 9.7]), np.array([1.55, 1.95])
rows = []
NI = 22
for i in range(NI + 1):
    f = i / NI                      # 0 top -> 1 bottom
    c = T + (B - T) * f
    a = 1.72 + 0.16 * math.sin(math.pi * min(1, f * 1.25)) + 0.12 * f      # half depth along x
    w = 1.12 + 0.18 * math.sin(math.pi * min(1, f * 1.1)) + 0.06 * f       # half width along z
    ring = []
    NJ = 28
    for j in range(NJ):
        th = 2 * math.pi * j / NJ
        cx, sz = math.cos(th), math.sin(th)
        ex = 2 / 2.6
        x = a * math.copysign(abs(cx) ** ex, cx)
        z = w * math.copysign(abs(sz) ** ex, sz)
        if cx > 0.2 and 0.18 < f < 0.85:   # finger ridges on the front strap
            x += 0.13 * cx * max(0, math.cos((f - 0.18) / 0.67 * 3 * 2 * math.pi)) ** 2
        ring.append((c[0] + x, c[1], CZ + z))
    rows.append(ring)
grid('grip', rows, cap0=True, cap1=False, uscale=(250, 250), cap_mat='black')
# butt cap
bc = rows[-1]
cap_rows = []
for k, (dy, s) in enumerate(((0.0, 1.03), (-0.22, 1.06), (-0.45, 1.04), (-0.58, 0.9))):
    cen = np.mean(np.array(bc), axis=0)
    cap_rows.append([(cen[0] + (p[0] - cen[0]) * s, p[1] + dy, cen[2] + (p[2] - cen[2]) * s) for p in bc])
grid('orange', cap_rows, cap0=False, cap1=True, uscale=(250, 40))
# lanyard loop on the butt
loop = [(0.75 + 0.5 * math.cos(2 * math.pi * k / 18), 0.98 + 0.5 * math.sin(2 * math.pi * k / 18), CZ) for k in range(19)]
sweep('steel', loop, 0.11, segs=8, close=True)

# trigger guard: round bar swept from the frame round to the grip
guard = [(p[0], p[1], CZ) for p in catmull([(6.75, 7.95), (6.82, 7.2), (6.45, 6.5), (5.65, 6.2), (4.75, 6.28), (4.2, 6.75), (4.05, 7.35)], 5)]
sweep('orange', guard, lambda f: 0.3 + 0.06 * (1 - 4 * (f - 0.5) ** 2), segs=12)

# curved trigger blade
tf = catmull([(5.5, 8.3), (5.45, 7.8), (5.42, 7.3), (5.2, 6.85), (4.85, 6.6)], 4)
tb = catmull([(4.72, 6.75), (4.95, 7.05), (5.0, 7.45), (4.95, 7.8), (4.95, 8.3)], 4)
extrude('steel', [tuple(p) for p in tf] + [tuple(p) for p in tb], CZ - 0.26, CZ + 0.26, bevel=0.07)

# screws: grip panel screw and two frame screws on both sides
def screw(x, y, zsurf, side, r=0.34):
    if side > 0:
        prof = [(zsurf - 0.05, r), (zsurf + 0.08, r * 0.95), (zsurf + 0.14, r * 0.7), (zsurf + 0.17, 0.0)]
    else:
        prof = [(zsurf - 0.17, 0.0), (zsurf - 0.14, r * 0.7), (zsurf - 0.08, r * 0.95), (zsurf + 0.05, r)]
    lathe('screw', prof, axis='z', centre=(x, y), segs=16)

gy = 5.4; gf = (gy - T[1]) / (B[1] - T[1]); gx = T[0] + (B[0] - T[0]) * gf
gw = 1.12 + 0.18 * math.sin(math.pi * min(1, gf * 1.1)) + 0.06 * gf
screw(gx, gy, CZ + gw, 1); screw(gx, gy, CZ - gw, -1)
for (sx, sy) in ((3.95, 11.75), (2.2, 10.2)):
    screw(sx, sy, 9.25, 1, 0.26); screw(sx, sy, 6.75, -1, 0.26)


# ------------------------------------------------------------------ texture atlas
def region(m):
    i = MATS[m]
    return (i % 4) * REG, (i // 4) * REG


def noise(shape, scale, seed):
    rng = np.random.default_rng(seed)
    h, w = shape
    sm = rng.random((h // scale + 2, w // scale + 2))
    img = Image.fromarray((sm * 255).astype(np.uint8)).resize((w + 2 * scale, h + 2 * scale), Image.BICUBIC)
    a = np.asarray(img, float)[scale:scale + h, scale:scale + w] / 255
    return a


def paint():
    atlas = np.zeros((ATLAS, ATLAS, 3), float)
    rng = np.random.default_rng(7)
    S = REG

    def base(col, seed, mott=0.10, fine=0.05):
        n = noise((S, S), 32, seed) - 0.5
        f = rng.random((S, S)) - 0.5
        t = np.ones((S, S, 3)) * np.array(col, float)
        t *= (1 + mott * n)[..., None] * (1 + fine * f)[..., None]
        return t

    def wear(t, seed, metal=(120, 118, 112), n_scr=40, chips=25):
        im = Image.fromarray(np.clip(t, 0, 255).astype(np.uint8))
        d = ImageDraw.Draw(im)
        r = np.random.default_rng(seed)
        for _ in range(n_scr):
            x, y = r.random(2) * S
            a = r.random() * math.pi
            l = 4 + r.random() * 18
            c = tuple(int(v * (0.85 + r.random() * 0.3)) for v in metal)
            d.line([(x, y), (x + math.cos(a) * l, y + math.sin(a) * l)], fill=c, width=1)
        for _ in range(chips):
            x, y = r.random(2) * S
            rr = 1 + r.random() * 2.5
            d.ellipse([x - rr, y - rr * 0.7, x + rr, y + rr * 0.7], fill=tuple(int(v * 0.8) for v in metal))
        return np.asarray(im, float)

    def grime(t, seed, amt=0.25):
        g = noise((S, S), 20, seed)
        g = np.clip((g - 0.55) * 3, 0, 1)
        return t * (1 - amt * g)[..., None]

    ORANGE = (214, 92, 26)
    o = grime(wear(base(ORANGE, 1), 11), 21)
    ox, oy = region('orange'); atlas[oy:oy + S, ox:ox + S] = o

    b = grime(wear(base(ORANGE, 2, 0.08), 12, n_scr=30, chips=12), 22, 0.18)
    im = Image.fromarray(np.clip(b, 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    try:
        font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 15)
        font2 = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 12)
    except OSError:
        font = font2 = ImageFont.load_default()
    # u runs along the barrel (x), v around: v=64 is the right side (+z), v=192 the left side (-z)
    def text_at(txt, u, v, f, flip):
        tw = d.textbbox((0, 0), txt, font=f)
        w, h = tw[2] - tw[0], tw[3] - tw[1]
        t = Image.new('L', (w + 4, h + 6), 0)
        ImageDraw.Draw(t).text((2 - tw[0], 2 - tw[1]), txt, font=f, fill=255)
        t = t.transpose(Image.FLIP_TOP_BOTTOM if flip else Image.FLIP_LEFT_RIGHT)
        mask = t
        dark = Image.new('RGB', t.size, (58, 26, 10))
        im.paste(dark, (int(u - w / 2), int(v - h / 2)), mask)
    text_at('SIGNAL 26 mm', 4 + (10.0 - X0) * 24, 64, font, True)
    text_at('OPPENCRAFT  SPSh', 4 + (10.0 - X0) * 24, 192, font2, False)
    b = np.asarray(im, float)
    bx, by = region('barrel'); atlas[by:by + S, bx:bx + S] = b

    # grip: dark bakelite with diamond chequering, smooth border
    g = base((40, 33, 29), 3, 0.15, 0.08)
    yy, xx = np.mgrid[0:S, 0:S]
    p = 7.0
    l1 = np.abs(((xx + yy) % p) - p / 2) / (p / 2)
    l2 = np.abs(((xx - yy) % p) - p / 2) / (p / 2)
    groove = np.minimum(l1, l2)
    shade = np.where(groove < 0.28, 0.55, 1.0 + 0.25 * (groove - 0.28))
    # highlight on the upper-left of each diamond
    hl = ((xx + yy) % p) / p
    shade = shade * (0.92 + 0.16 * hl)
    border = (yy < 18) | (yy > S - 14)
    shade = np.where(border, 1.0, shade)
    g = g * shade[..., None]
    gx_, gy_ = region('grip'); atlas[gy_:gy_ + S, gx_:gx_ + S] = g

    st = grime(wear(base((74, 76, 80), 4, 0.12, 0.08), 14, metal=(150, 150, 152), n_scr=60, chips=0), 24, 0.3)
    # fine serration stripes in the middle band (hammer spur grip)
    st[:, :, :] *= (1 - 0.18 * (((xx // 3) % 2) * ((yy > 100) & (yy < 160))))[..., None]
    sx, sy = region('steel'); atlas[sy:sy + S, sx:sx + S] = st

    bo = base((26, 22, 20), 5, 0.3, 0.1)
    bx2, by2 = region('bore'); atlas[by2:by2 + S, bx2:bx2 + S] = bo

    sc = base((96, 98, 100), 6, 0.1, 0.06)
    dist = np.hypot(xx - 128, yy - 128)
    sc *= (1 - 0.25 * np.clip((dist - 20) / 15, 0, 1))[..., None]
    slot = (np.abs(yy - 128) < 4) & (np.abs(xx - 128) < 30)
    sc[slot] = (30, 30, 32)
    sx2, sy2 = region('screw'); atlas[sy2:sy2 + S, sx2:sx2 + S] = sc

    bk = base((34, 34, 36), 8, 0.1, 0.06)
    kx, ky = region('black'); atlas[ky:ky + S, kx:kx + S] = bk
    return np.clip(atlas, 0, 255).astype(np.uint8)


# ------------------------------------------------------------------ export
def export(atlas):
    os.makedirs(os.path.join(RES, 'assets/oppencraft_airdrops/textures/item'), exist_ok=True)
    os.makedirs(os.path.join(RES, 'assets/oppencraft_airdrops/models/mesh'), exist_ok=True)
    Image.fromarray(atlas).save(os.path.join(RES, 'assets/oppencraft_airdrops/textures/item/flare_gun_3d.png'))
    with open(os.path.join(RES, 'assets/oppencraft_airdrops/models/mesh/flare_gun.bin'), 'wb') as f:
        f.write(struct.pack('>i', len(QUADS) * 4))
        for mat, vs in QUADS:
            ox, oy = region(mat)
            for p, (u, v), n in vs:
                uu = (ox + min(max(u, 0.5), REG - 0.5)) / ATLAS
                vv = (oy + min(max(v, 0.5), REG - 0.5)) / ATLAS
                f.write(struct.pack('>8f', p[0] / 16, p[1] / 16, p[2] / 16, uu, vv, n[0], n[1], n[2]))


# ------------------------------------------------------------------ preview (z-buffer software renderer)
def render(atlas, yaw, pitch, size=(900, 560), scale=40, name='p', bg=(150, 160, 170)):
    W, H = size
    img = np.zeros((H, W, 3), float) + np.array(bg)
    zb = np.full((H, W), -1e9)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rx = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]])
    R = Rx @ Ry
    L1 = norm([0.2, 1.0, -0.7]); L2 = norm([-0.2, 1.0, 0.7])
    centre = np.array([7.5, 7.5, 8.0])
    for mat, vs in QUADS:
        ox, oy = region(mat)
        P = [R @ (p - centre) for p, _, _ in vs]
        Nn = [n for _, _, n in vs]
        UV = [(ox + u, oy + v) for _, (u, v), _ in vs]
        S2 = [(W / 2 + q[0] * scale, H / 2 - q[1] * scale, q[2]) for q in P]
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = (S2[k] for k in tri)
            area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if area >= -1e-6:      # screen y is flipped, so CCW-front shows as negative area
                continue
            x0, x1 = int(max(0, min(a[0], b[0], c[0]))), int(min(W - 1, max(a[0], b[0], c[0]) + 1))
            y0, y1 = int(max(0, min(a[1], b[1], c[1]))), int(min(H - 1, max(a[1], b[1], c[1]) + 1))
            if x1 < x0 or y1 < y0:
                continue
            yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + 0.5
            w0 = ((b[0] - xx) * (c[1] - yy) - (b[1] - yy) * (c[0] - xx)) / area
            w1 = ((c[0] - xx) * (a[1] - yy) - (c[1] - yy) * (a[0] - xx)) / area
            w2 = 1 - w0 - w1
            m = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not m.any():
                continue
            z = w0 * a[2] + w1 * b[2] + w2 * c[2]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            m &= z > sub
            if not m.any():
                continue
            u = w0 * UV[tri[0]][0] + w1 * UV[tri[1]][0] + w2 * UV[tri[2]][0]
            v = w0 * UV[tri[0]][1] + w1 * UV[tri[1]][1] + w2 * UV[tri[2]][1]
            n = (w0[..., None] * Nn[tri[0]] + w1[..., None] * Nn[tri[1]] + w2[..., None] * Nn[tri[2]])
            n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
            lit = 0.4 + 0.6 * (np.clip(n @ L1, 0, 1) + np.clip(n @ L2, 0, 1)) * 0.6
            # model space lights: rotate normals? (lights fixed to the model like the game's item lighting)
            col = atlas[np.clip(v.astype(int), 0, ATLAS - 1), np.clip(u.astype(int), 0, ATLAS - 1)] * lit[..., None]
            sub[m] = z[m]
            img[y0:y1 + 1, x0:x1 + 1][m] = col[m]
    os.makedirs(PREV, exist_ok=True)
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(os.path.join(PREV, name + '.png'))


if __name__ == '__main__':
    atlas = paint()
    export(atlas)
    print('quads', len(QUADS))
    if '--preview' in sys.argv:
        render(atlas, 0, 0, name='side_right')
        render(atlas, 180, 0, name='side_left')
        render(atlas, -35, 20, name='three_quarter')
        render(atlas, 60, 15, name='front_quarter')
        render(atlas, 0, 90, name='top')
        render(atlas, 0, -90, name='bottom')
        render(atlas, 90, 0, name='back')
        render(atlas, -90, 0, name='front')
        render(atlas, 150, 25, name='left_back_quarter')
        render(atlas, 215, -25, name='left_low')
        render(atlas, 35, -30, name='right_low')
        render(atlas, 120, 35, name='rear_high')
