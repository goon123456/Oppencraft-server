"""Organic skinned-mesh pipeline for the Oppencraft mutants.

A creature = skeleton (bones with rest origins) + smooth lofted tubes whose rings are bound to bones
(two-bone linear blend skinning, so joints bend without gaps) + a texture atlas painted in 3D rest space
(so there are no seams).  Units: 16 = 1 block.  x = creature's left, y = up (ground y=0), z = forward.
"""
import math
import numpy as np
from PIL import Image, ImageFilter


# ------------------------------------------------------------------ maths
def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Ry @ Rx @ Rz


def nrm(v):
    v = np.asarray(v, float); l = np.linalg.norm(v, axis=-1, keepdims=True)
    return v / np.maximum(l, 1e-9)


def _hash(ix, iy, iz, seed):
    h = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (seed * 2654435761)
    h = (h ^ (h >> 13)) * 1274126177
    return ((h ^ (h >> 16)) & 0xffff).astype(np.float32) / 65535.0


def vnoise(Pn, scale, seed=0):
    """3D value noise in -0.5..0.5; Pn (...,3); scale may be a 3-tuple for stretched noise"""
    p = Pn / np.asarray(scale, np.float32)
    i = np.floor(p).astype(np.int64); f = (p - i).astype(np.float32); f = f * f * (3 - 2 * f)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) * (f[..., 2] if dz else 1 - f[..., 2])
                out = out + w * _hash(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return out - 0.5


def fbm(Pn, scale, seed=0, oct=3):
    out = 0; amp = 1.0; tot = 0
    sc = np.asarray(scale, np.float32) * np.ones(3, np.float32)
    for o in range(oct):
        out = out + amp * vnoise(Pn, sc, seed + o * 17); tot += amp; amp *= 0.5; sc = sc / 2
    return out / tot


def catmull(K, sub):
    """resample key rows K (n,d) -> ((n-1)*sub+1, d), plus (segment index, t) per sample"""
    K = np.asarray(K, float); n = len(K); out = []; seg = []
    for i in range(n - 1):
        p0, p1, p2, p3 = K[max(i - 1, 0)], K[i], K[i + 1], K[min(i + 2, n - 1)]
        for s in range(sub):
            t = s / sub
            out.append(0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
            seg.append((i, t))
    out.append(K[-1]); seg.append((n - 2, 1.0))
    return np.array(out), seg


# ------------------------------------------------------------------ creature
class Creature:
    def __init__(self, name, ppu=10):
        self.name, self.ppu = name, ppu
        self.bones = {}      # name -> (parent, origin)
        self.order = []
        self.lofts = []      # dict(grid P, N, UVrect, tris, bones, weights, mat, emis)
        self.shaders = {}    # mat -> fn(P, N) -> rgb float (h,w,3) 0..1

    def bone(self, name, parent, origin):
        self.bones[name] = (parent, np.array(origin, float)); self.order.append(name); return name

    # ---- geometry
    def loft(self, stations, mat, ring=14, up=(0, 1, 0), sub=4, caps=(True, True), emis=0.0, expo=1.0, twosided=False):
        """stations: (x, y, z, a, b, bone) ; a = half-width sideways, b = half-height along `up`."""
        K = np.array([s[:5] for s in stations], float)
        R, seg = catmull(K, sub) if len(stations) > 2 and sub > 1 else (K, [(min(i, len(K) - 2), 0.0 if i < len(K) - 1 else 1.0) for i in range(len(K))])
        C = R[:, :3]; A = np.maximum(R[:, 3], 0.02); B = np.maximum(R[:, 4], 0.02)
        T = nrm(np.gradient(C, axis=0))
        upv = np.array(up, float)
        side = nrm(np.cross(upv[None], T)); u2 = nrm(np.cross(T, side))
        th = np.linspace(0, 2 * math.pi, ring + 1)
        ct, st = np.cos(th), np.sin(th)
        if expo != 1.0:
            ct = np.sign(ct) * np.abs(ct) ** expo; st = np.sign(st) * np.abs(st) ** expo
        P = C[:, None, :] + A[:, None, None] * ct[None, :, None] * side[:, None, :] + B[:, None, None] * st[None, :, None] * u2[:, None, :]
        # caps: extra collapsed ring pushed out along the tangent
        rows = [P]
        binfo = []
        for (i, t) in seg:
            b0, b1 = stations[i][5], stations[min(i + 1, len(stations) - 1)][5]
            w = 1 - (t * t * (3 - 2 * t))
            binfo.append((b0, b1, w))
        if caps[0]:
            tip = C[0] - T[0] * min(A[0], B[0]) * 0.45
            P = np.concatenate([np.repeat(tip[None, None], ring + 1, 1) * 0.6 + P[:1] * 0.4 - T[0] * min(A[0], B[0]) * 0.1, P], 0)
            P = np.concatenate([np.repeat(tip[None, None], ring + 1, 1), P], 0)
            binfo = [binfo[0], binfo[0]] + binfo
        if caps[1]:
            tip = C[-1] + T[-1] * min(A[-1], B[-1]) * 0.45
            P = np.concatenate([P, np.repeat(tip[None, None], ring + 1, 1) * 0.6 + P[-1:] * 0.4 + T[-1] * min(A[-1], B[-1]) * 0.1], 0)
            P = np.concatenate([P, np.repeat(tip[None, None], ring + 1, 1)], 0)
            binfo = binfo + [binfo[-1], binfo[-1]]
        nL = P.shape[0]
        # smooth normals from the grid (wrap around the ring)
        dU = np.gradient(P, axis=0)
        Pw = np.concatenate([P[:, -2:-1], P, P[:, 1:2]], 1)
        dV = (Pw[:, 2:] - Pw[:, :-2]) * 0.5
        N = nrm(np.cross(dV, dU))
        cen = P[:, :-1].mean(1, keepdims=True)
        flip = (N * (P - cen)).sum(-1, keepdims=True) < 0
        N = np.where(flip & (np.linalg.norm(P - cen, axis=-1, keepdims=True) > 1e-3), -N, N)
        N[0] = -nrm(T[0]) if caps[0] else N[0]
        N[-1] = nrm(T[-1]) if caps[1] else N[-1]
        length = np.linalg.norm(np.diff(P[:, 0], axis=0), axis=1).sum() + 1e-6
        circ = np.linalg.norm(np.diff(P, axis=1), axis=2).sum(1).max()
        self.lofts.append(dict(P=P, N=N, mat=mat, emis=emis, binfo=binfo, w=max(8, int(length * self.ppu)), h=max(8, int(circ * self.ppu * 0.8)), two=twosided))
        return self.lofts[-1]

    def ball(self, c, r, bone, mat, ring=10, emis=0.0, axis='z', n=6):
        c = np.array(c, float); r = np.array(r, float) * np.ones(3)
        st = []
        ax = 'xyz'.index(axis)
        for k in range(n + 1):
            a = -math.pi / 2 + math.pi * k / n
            p = c.copy(); p[ax] += r[ax] * math.sin(a); s = max(0.03, math.cos(a))
            o = [i for i in range(3) if i != ax]
            if axis == 'z': st.append((*p, r[0] * s, r[1] * s, bone))
            elif axis == 'y': st.append((*p, r[0] * s, r[2] * s, bone))
            else: st.append((*p, r[2] * s, r[1] * s, bone))
        up = (0, 1, 0) if axis != 'y' else (0, 0, 1)
        if axis == 'x': up = (0, 1, 0)
        return self.loft(st, mat, ring=ring, up=up, sub=1, caps=(False, False), emis=emis)

    def cone(self, base, tip, r, bone, mat, ring=6, up=(0, 1, 0), curve=(0, 0, 0)):
        base = np.array(base, float); tip = np.array(tip, float); cv = np.array(curve, float)
        st = []
        for k, t in enumerate((0, 0.35, 0.7, 1.0)):
            p = base + (tip - base) * t + cv * math.sin(math.pi * t)
            rr = r * (1 - t) ** 0.8 + 0.03
            st.append((*p, rr, rr, bone))
        d = nrm(tip - base)
        if abs(np.dot(d, up)) > 0.9: up = (0, 0, 1) if abs(d[2]) < 0.9 else (1, 0, 0)
        return self.loft(st, mat, ring=ring, up=up, sub=2, caps=(True, False))

    def box(self, c, size, bone, mat, rot_=(0, 0, 0), piv=None, emis=0.0):
        """Cube centred at c with the given size, optionally rotated (rest pose) about piv (default: its centre)."""
        c = np.array(c, float); h = np.array(size, float) / 2
        R = rot(*rot_); piv = c if piv is None else np.array(piv, float)
        def X(p): return piv + R @ (c + np.array(p) * h - piv)
        F = [((-1, 1, 1), (2, 0, 0), (0, -2, 0), (0, 0, 1)), ((1, 1, -1), (-2, 0, 0), (0, -2, 0), (0, 0, -1)),
             ((1, 1, 1), (0, 0, -2), (0, -2, 0), (1, 0, 0)), ((-1, 1, -1), (0, 0, 2), (0, -2, 0), (-1, 0, 0)),
             ((-1, 1, -1), (2, 0, 0), (0, 0, 2), (0, 1, 0)), ((-1, -1, 1), (2, 0, 0), (0, 0, -2), (0, -1, 0))]
        for o, U, V, n in F:
            o = np.array(o, float); U = np.array(U, float); V = np.array(V, float)
            P = np.array([[X(o), X(o + V)], [X(o + U), X(o + U + V)]])
            N = np.broadcast_to(R @ np.array(n, float), (2, 2, 3)).copy()
            w = max(1, int(round(np.linalg.norm(P[1, 0] - P[0, 0]) * self.ppu))); hh = max(1, int(round(np.linalg.norm(P[0, 1] - P[0, 0]) * self.ppu)))
            self.lofts.append(dict(P=P, N=N, mat=mat, emis=emis, binfo=[(bone, bone, 1.0)] * 2, w=w, h=hh, quad=True, face=n))

    # ---- atlas
    def build(self, size=1024):
        order = sorted(range(len(self.lofts)), key=lambda i: -self.lofts[i]['h'])
        x = y = rowh = 0; pad = 3
        for i in order:
            L = self.lofts[i]
            if x + L['w'] + pad > size: x = 0; y += rowh + pad; rowh = 0
            L['rect'] = (x + 1, y + 1, L['w'], L['h']); x += L['w'] + pad; rowh = max(rowh, L['h'])
        assert y + rowh < size, ('atlas full', y + rowh)
        atlas = np.zeros((size, size, 3), np.float32)
        emis = np.zeros((size, size), np.float32)
        Vs, Ns, UVs, B0, B1, Ws, Tr, Em = [], [], [], [], [], [], [], []
        names = self.order; base = 0
        for L in self.lofts:
            rx, ry, w, h = L['rect']; P, N = L['P'], L['N']; nL, nR = P.shape[:2]
            def up(G):
                return np.stack([np.asarray(Image.fromarray(G[..., k].T.astype(np.float32), 'F').resize((w, h), Image.BILINEAR)) for k in range(3)], -1)
            if L.get('quad'):
                sx = ((np.arange(w) + .5) / w)[None, :, None]; ty = ((np.arange(h) + .5) / h)[:, None, None]
                Pt = P[0, 0] + sx * (P[1, 0] - P[0, 0]) + ty * (P[0, 1] - P[0, 0]); Nt = np.broadcast_to(N[0, 0], Pt.shape).astype(np.float32)
                Pt = Pt.astype(np.float32)
                rgb = np.clip(self.shaders[L['mat']](Pt, Nt), 0, 1)
                if L['emis'] < 0.5 and w > 2 and h > 2:      # pixel-art edge shading: dark rim, lit top edge on side faces
                    rim = np.ones((h, w), np.float32); rim[0, :] = rim[-1, :] = 0.84; rim[:, 0] = rim[:, -1] = 0.84
                    if L['face'][1] == 0: rim[0, :] = 1.08; rim[-1, :] = 0.74
                    rgb = rgb * rim[..., None]
            else:
                Pt, Nt = up(P), nrm(up(N))
                rgb = np.clip(self.shaders[L['mat']](Pt, Nt), 0, 1)
            atlas[ry:ry + h, rx:rx + w] = rgb
            atlas[ry - 1, rx:rx + w] = rgb[0]; atlas[ry + h, rx:rx + w] = rgb[-1]
            atlas[ry - 1:ry + h + 1, rx - 1] = atlas[ry - 1:ry + h + 1, rx]; atlas[ry - 1:ry + h + 1, rx + w] = atlas[ry - 1:ry + h + 1, rx + w - 1]
            emis[ry - 1:ry + h + 1, rx - 1:rx + w + 1] = L['emis']
            ii, jj = np.meshgrid(np.arange(nL), np.arange(nR), indexing='ij')
            u = (rx + (ii / (nL - 1)) * (w - 1) + 0.5) / size; v = (ry + (jj / (nR - 1)) * (h - 1) + 0.5) / size
            if L.get('quad'):
                u = (rx + ii * w * 0.998 + 0.001 * w) / size; v = (ry + jj * h * 0.998 + 0.001 * h) / size
            Vs.append(P.reshape(-1, 3)); Ns.append(N.reshape(-1, 3)); UVs.append(np.stack([u, v], -1).reshape(-1, 2))
            b0 = np.array([names.index(b[0]) for b in L['binfo']]); b1 = np.array([names.index(b[1]) for b in L['binfo']]); ww = np.array([b[2] for b in L['binfo']])
            B0.append(np.repeat(b0, nR)); B1.append(np.repeat(b1, nR)); Ws.append(np.repeat(ww, nR))
            idx = (ii * nR + jj + base)
            a, b, c, d = idx[:-1, :-1], idx[1:, :-1], idx[1:, 1:], idx[:-1, 1:]
            Tr.append(np.stack([a, b, c], -1).reshape(-1, 3)); Tr.append(np.stack([a, c, d], -1).reshape(-1, 3))
            base += nL * nR
        self.V, self.N, self.UV = np.concatenate(Vs), np.concatenate(Ns), np.concatenate(UVs)
        self.B0, self.B1, self.W = np.concatenate(B0), np.concatenate(B1), np.concatenate(Ws)
        self.T = np.concatenate(Tr); self.atlas, self.emis = atlas, emis
        return self

    # ---- posing
    def skin(self, pose=None, root=None):
        pose = pose or {}
        world = {}; mats = []
        for name in self.order:
            parent, o = self.bones[name]
            R = rot(*pose.get(name, (0, 0, 0)))
            M = np.eye(4); M[:3, :3] = R
            po = self.bones[parent][1] if parent else np.zeros(3)
            M[:3, 3] = o - po
            if name in (root or {}): M[:3, 3] += np.array(root[name], float)
            world[name] = (world[parent] @ M) if parent else M
            inv = np.eye(4); inv[:3, 3] = -o
            mats.append(world[name] @ inv)
        mats = np.array(mats)
        Vh = np.concatenate([self.V, np.ones((len(self.V), 1))], 1)
        v0 = np.einsum('nij,nj->ni', mats[self.B0], Vh)[:, :3]; v1 = np.einsum('nij,nj->ni', mats[self.B1], Vh)[:, :3]
        n0 = np.einsum('nij,nj->ni', mats[self.B0][:, :3, :3], self.N); n1 = np.einsum('nij,nj->ni', mats[self.B1][:, :3, :3], self.N)
        w = self.W[:, None]
        return v0 * w + v1 * (1 - w), nrm(n0 * w + n1 * (1 - w))


# ------------------------------------------------------------------ preview renderer
def render(items, yaw=0.7, pitch=0.25, scale=30, size=(1000, 700), center=(0, 9, 0), ss=2, ground=True,
           sky=((118, 128, 140), (176, 184, 192)), snow=(214, 220, 226), sun=(-0.5, 0.75, 0.45), persp=260.0, sun_view=(-0.45, -0.75, -0.55)):
    """items: list of (creature, V, N) already posed (and translated). Returns PIL image."""
    W, H = size[0] * ss, size[1] * ss; sc = scale * ss
    Rv = rot(0, yaw, 0).T; Rp = rot(pitch, 0, 0)
    Vm = Rp @ Rv
    Vm = np.diag([1, -1, 1]) @ Vm           # screen y down
    c = np.array(center, float)
    Lw = nrm(np.array(sun, float))
    if sun_view is not None:
        Lw = nrm(np.linalg.inv(Vm) @ np.array(sun_view, float)); Lw[1] = max(Lw[1], 0.35); Lw = nrm(Lw)
    def proj(Pw):
        q = (Pw - c) @ Vm.T
        k = persp / (persp + q[..., 2])
        return np.stack([W / 2 + q[..., 0] * sc * k, H / 2 + q[..., 1] * sc * k, q[..., 2]], -1)
    # background: sky gradient + snowy ground with horizon haze
    yy = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
    img = (np.array(sky[0], np.float32) * (1 - yy) + np.array(sky[1], np.float32) * yy) / 255 * np.ones((1, W, 1), np.float32)
    zb = np.full((H, W), 1e9, np.float32)
    if ground:
        # ground plane y=0: for each pixel find the hit (approx via inverse ortho, ignoring perspective)
        gx, gy = np.meshgrid((np.arange(W) - W / 2) / sc, (np.arange(H) - H / 2) / sc)
        Vi = np.linalg.inv(Vm); d = Vi @ np.array([0, 0, 1.0]); o = np.stack([gx, gy, np.zeros_like(gx)], -1) @ Vi.T + c
        t = -o[..., 1] / d[1] if abs(d[1]) > 1e-6 else np.full(gx.shape, -1.0)
        hit = o + t[..., None] * d
        gm = (t > -400) & (t < 400)
        tex = 1 + 0.10 * fbm(hit.astype(np.float32), 9, 5, 3) + 0.05 * vnoise(hit.astype(np.float32), (1.2, 1.2, 1.2), 9)
        g = np.array(snow, np.float32) / 255 * tex[..., None]
        fade = np.clip((t - 40) / 160, 0, 1)[..., None]
        g = g * (1 - fade) + img * fade
        # shadows: project every creature's triangles along the sun onto y=0
        sh = Image.new('L', (W, H), 0)
        from PIL import ImageDraw
        dr = ImageDraw.Draw(sh)
        for cr, V, N in items:
            S = V - Lw[None] * (V[:, 1:2] / Lw[1]); S[:, 1] = 0
            ps = proj(S)[:, :2]
            for tri in cr.T[::1]:
                dr.polygon([tuple(ps[k]) for k in tri], fill=255)
        shm = np.asarray(sh.filter(ImageFilter.GaussianBlur(4 * ss)), np.float32) / 255
        g = g * (1 - 0.42 * shm[..., None]) + np.array([0.05, 0.07, 0.12], np.float32) * 0.42 * shm[..., None] * 0.6
        img = np.where(gm[..., None], g, img).astype(np.float32)
    for cr, V, N in items:
        ps = proj(V); ns = N
        tex = cr.atlas; em = cr.emis; ts = tex.shape[0]
        T = cr.T
        a, b, cc = ps[T[:, 0]], ps[T[:, 1]], ps[T[:, 2]]
        mn = np.floor(np.minimum(np.minimum(a, b), cc)[:, :2]).astype(int); mx = np.ceil(np.maximum(np.maximum(a, b), cc)[:, :2]).astype(int)
        det = (b[:, 0] - a[:, 0]) * (cc[:, 1] - a[:, 1]) - (b[:, 1] - a[:, 1]) * (cc[:, 0] - a[:, 0])
        for k in range(len(T)):
            if abs(det[k]) < 1e-6: continue
            x0, y0 = max(mn[k, 0], 0), max(mn[k, 1], 0); x1, y1 = min(mx[k, 0], W - 1), min(mx[k, 1], H - 1)
            if x1 < x0 or y1 < y0: continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            px, py = gx - a[k, 0], gy - a[k, 1]
            s = (px * (cc[k, 1] - a[k, 1]) - py * (cc[k, 0] - a[k, 0])) / det[k]
            t = ((b[k, 0] - a[k, 0]) * py - (b[k, 1] - a[k, 1]) * px) / det[k]
            m = (s >= -1e-4) & (t >= -1e-4) & (s + t <= 1.0001)
            if not m.any(): continue
            z = a[k, 2] + s * (b[k, 2] - a[k, 2]) + t * (cc[k, 2] - a[k, 2])
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            m &= z < sub
            if not m.any(): continue
            i0, i1, i2 = T[k]
            s_, t_ = s[m], t[m]; r_ = 1 - s_ - t_
            uv = cr.UV[i0] * r_[:, None] + cr.UV[i1] * s_[:, None] + cr.UV[i2] * t_[:, None]
            n = nrm(ns[i0] * r_[:, None] + ns[i1] * s_[:, None] + ns[i2] * t_[:, None])
            tu = np.clip((uv[:, 0] * ts).astype(int), 0, ts - 1); tv = np.clip((uv[:, 1] * ts).astype(int), 0, ts - 1)
            col = tex[tv, tu]; e = em[tv, tu][:, None]
            nv = n @ Vm.T
            n = np.where((nv[:, 2:3] > 0), -n, n)       # face the camera (thin parts)
            dif = np.clip(n @ Lw, 0, 1)
            hemi = 0.5 + 0.5 * n[:, 1]
            rim = np.clip(1 + (n @ Vm.T)[:, 2], 0, 1) ** 3
            lit = (0.46 + 0.20 * hemi)[:, None] * np.array([0.92, 0.96, 1.04]) + (0.56 * dif)[:, None] * np.array([1.04, 1.0, 0.94]) + 0.08 * rim[:, None]
            out = col * lit * (1 - e) + col * e * 1.25
            sub[m] = z[m]
            img[y0:y1 + 1, x0:x1 + 1][m] = out
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    return im.resize(size, Image.LANCZOS) if ss > 1 else im
