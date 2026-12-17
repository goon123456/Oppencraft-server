"""Box-model art pipeline for Oppencraft Airdrops.

A model is a list of parts (pivot + rotation) holding boxes.  Every box gets its own
UV island (Minecraft "box UV" layout) on one atlas.  Each face is painted by a material
function that knows the face's real size, so textures are high resolution and seamless.
Outputs: atlas PNG + Java LayerDefinition source.  Model units: y points DOWN (Minecraft).
"""
import math
import numpy as np
from PIL import Image


class Box:
    def __init__(self, part, pos, size, mat, name=None, deform=0.0, decals=None):
        self.part, self.pos, self.size, self.mat = part, pos, size, mat
        self.name, self.deform = name, deform
        self.decals = decals or {}   # face -> callable(img_rgba_float, S) drawing on that face


class Part:
    def __init__(self, name, parent='root', pivot=(0, 0, 0), rot=(0, 0, 0)):
        self.name, self.parent, self.pivot, self.rot = name, parent, pivot, rot


def island(size):
    w, h, d = size
    return math.ceil(2 * d + 2 * w), math.ceil(d + h)


def pack(boxes, tw, th):
    order = sorted(range(len(boxes)), key=lambda i: -island(boxes[i].size)[1])
    uv = [None] * len(boxes); x = y = rowh = 0
    for i in order:
        iw, ih = island(boxes[i].size)
        iw += 1; ih += 1  # 1 unit gutter
        if x + iw > tw:
            x = 0; y += rowh; rowh = 0
        uv[i] = (x, y); x += iw; rowh = max(rowh, ih)
    assert y + rowh <= th, ('atlas too small', y + rowh, th)
    return uv


def faces(u, v, w, h, d):
    return {
        'top': (u + d, v, u + d + w, v + d),
        'bottom': (u + d + w, v, u + d + 2 * w, v + d),
        'right': (u, v + d, u + d, v + d + h),            # -x side ("west")
        'front': (u + d, v + d, u + d + w, v + d + h),    # -z side ("north")
        'left': (u + d + w, v + d, u + 2 * d + w, v + d + h),   # +x side
        'back': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),  # +z side
    }


def paint_atlas(boxes, uv, tw, th, S, materials):
    """materials: name -> fn(face, W, H, box) returning float RGBA array (H,W,4)"""
    atlas = np.zeros((th * S, tw * S, 4), np.float32)
    for b, (u, v) in zip(boxes, uv):
        w, h, d = b.size
        for face, (u0, v0, u1, v1) in faces(u, v, w, h, d).items():
            X0, Y0 = int(round(u0 * S)), int(round(v0 * S))
            X1, Y1 = int(round(u1 * S)), int(round(v1 * S))
            W, H = X1 - X0, Y1 - Y0
            if W <= 0 or H <= 0:
                continue
            img = materials[b.mat](face, W, H, b)
            if face in b.decals:
                img = b.decals[face](img, S)
            atlas[Y0:Y1, X0:X1] = img[:H, :W]
    return atlas


def fmt(x):
    return repr(float(round(x, 4))) + 'F'


def java_layer(method, parts, boxes, uv, tw, th):
    L = ['    public static LayerDefinition %s() {' % method,
         '        MeshDefinition mesh = new MeshDefinition();',
         '        PartDefinition root = mesh.getRoot();']
    for p in parts:
        s = 'CubeListBuilder.create()'
        for b, (u, v) in zip(boxes, uv):
            if b.part != p.name:
                continue
            s += '\n                .texOffs(%d, %d).addBox(%s, %s, %s, %s, %s, %s, new CubeDeformation(%s))' % (
                u, v, fmt(b.pos[0]), fmt(b.pos[1]), fmt(b.pos[2]), fmt(b.size[0]), fmt(b.size[1]), fmt(b.size[2]), fmt(b.deform))
        var = 'p_' + p.name
        L.append('        PartDefinition %s = %s.addOrReplaceChild("%s", %s,\n                PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s));' % (
            var, 'root' if p.parent == 'root' else 'p_' + p.parent, p.name, s,
            fmt(p.pivot[0]), fmt(p.pivot[1]), fmt(p.pivot[2]), fmt(p.rot[0]), fmt(p.rot[1]), fmt(p.rot[2])))
    L.append('        return LayerDefinition.create(mesh, %d, %d);' % (tw, th))
    L.append('    }')
    return '\n'.join(L)


# ------------------------------------------------------------------ preview renderer
def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def M4(R=None, t=(0, 0, 0)):
    m = np.eye(4)
    if R is not None: m[:3, :3] = R
    m[:3, 3] = t
    return m


def part_matrices(parts, overrides=None):
    overrides = overrides or {}
    P = {'root': np.eye(4)}
    for p in parts:
        rot = overrides.get(p.name, p.rot)
        P[p.name] = P[p.parent] @ M4(rot_zyx(*rot), p.pivot)
    return P


def box_quads(b, u, v, tw, th, M):
    x, y, z = b.pos; w, h, d = b.size; g = b.deform
    x0, y0, z0, x1, y1, z1 = x - g, y - g, z - g, x + w + g, y + h + g, z + d + g
    F = faces(u, v, w, h, d)
    q = {
        'front': ((x0, y0, z0), (x1, y0, z0), (x0, y1, z0), (0, 0, -1)),
        'back': ((x1, y0, z1), (x0, y0, z1), (x1, y1, z1), (0, 0, 1)),
        'right': ((x0, y0, z1), (x0, y0, z0), (x0, y1, z1), (-1, 0, 0)),
        'left': ((x1, y0, z0), (x1, y0, z1), (x1, y1, z0), (1, 0, 0)),
        'top': ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0), (0, -1, 0)),
        'bottom': ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1), (0, 1, 0)),
    }
    out = []
    for k, (p00, p10, p01, n) in q.items():
        u0, v0, u1, v1 = F[k]
        X = lambda p: (M @ np.append(np.array(p, float), 1))[:3]
        out.append((X(p00), X(p10), X(p01), M[:3, :3] @ np.array(n, float), (u0 / tw, v0 / th, u1 / tw, v1 / th)))
    return out


def model_quads(parts, boxes, uv, tw, th, tex, overrides=None, hidden=()):
    P = part_matrices(parts, overrides)
    Q = []
    for b, (u, v) in zip(boxes, uv):
        if b.part in hidden:
            continue
        for q in box_quads(b, u, v, tw, th, P[b.part]):
            Q.append(q + (tex,))
    return Q


def render(quads, yaw, pitch, scale, size, center, bg=(0, 0, 0, 0), sun=(0.35, -0.85, -0.4), amb=0.5):
    W, H = size
    img = np.zeros((H, W, 4), np.float32); img[...] = np.array(bg, np.float32) / 255.0
    zb = np.full((H, W), 1e9)
    V = rot_zyx(pitch, yaw, 0)
    L = np.array(sun, float); L /= np.linalg.norm(L)
    c = np.array(center, float)
    for p00, p10, p01, n, uvr, tex in quads:
        A, B, C = [V @ (p - c) for p in (p00, p10, p01)]
        nn = V @ n
        if nn[2] > 1e-6:
            continue
        scr = lambda P: np.array([W / 2 + P[0] * scale, H / 2 + P[1] * scale, P[2]])
        a, b, cc = scr(A), scr(B), scr(C)
        e1, e2 = b - a, cc - a
        d = scr(B + C - A)
        xs = [a[0], b[0], cc[0], d[0]]; ys = [a[1], b[1], cc[1], d[1]]
        xmin, xmax = max(0, int(min(xs))), min(W - 1, int(max(xs)) + 1)
        ymin, ymax = max(0, int(min(ys))), min(H - 1, int(max(ys)) + 1)
        if xmax <= xmin or ymax <= ymin:
            continue
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        gx, gy = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
        px, py = gx - a[0], gy - a[1]
        s = (px * e2[1] - py * e2[0]) / det
        t = (e1[0] * py - e1[1] * px) / det
        m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not m.any():
            continue
        z = a[2] + s * e1[2] + t * e2[2]
        u0, v0, u1, v1 = uvr
        th_, tw_ = tex.shape[:2]
        tu = np.clip(((u0 + s * (u1 - u0)) * tw_).astype(int), 0, tw_ - 1)
        tv = np.clip(((v0 + t * (v1 - v0)) * th_).astype(int), 0, th_ - 1)
        cpx = tex[tv, tu]
        m &= cpx[..., 3] > 0.1
        yy, xx = gy.astype(int), gx.astype(int)
        m &= z < zb[yy, xx]
        if not m.any():
            continue
        sh = min(1.1, amb + 0.6 * max(0.0, float(-(nn @ L))))
        zb[yy[m], xx[m]] = z[m]
        img[yy[m], xx[m], :3] = cpx[m][:, :3] * sh
        img[yy[m], xx[m], 3] = 1
    return img


def to_img(a):
    return Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), 'RGBA')
