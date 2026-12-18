import numpy as np, math
from PIL import Image
import spec

def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx

def box_quads(pos, size, deform, uvo, tex_units, mirror=False):
    x, y, z = pos; w, h, d = size; g = deform
    x0, y0, z0, x1, y1, z1 = x - g, y - g, z - g, x + w + g, y + h + g, z + d + g
    F = spec.faces(uvo[0], uvo[1], w, h, d)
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
        if mirror:
            kk = {'left': 'right', 'right': 'left'}.get(k, k)
            u0, v0, u1, v1 = F[kk]; u0, u1 = u1, u0
        out.append((np.array(p00, float), np.array(p10, float), np.array(p01, float), np.array(n, float),
                    (u0 / tex_units, v0 / tex_units, u1 / tex_units, v1 / tex_units)))
    return out

def model_quads(boxes, children, uv, tex, tex_units, part_pose):
    quads = []
    for b in boxes:
        part = b['part']
        if part in children:
            parent, off, r = children[part]
            M = part_pose[parent] @ T(off) @ R4(rot_zyx(*r))
        else:
            M = part_pose[part]
        src = b['mirror_of'] or b['name']
        for p00, p10, p01, n, uvr in box_quads(b['pos'], b['size'], b['deform'], uv[src], tex_units, bool(b['mirror_of'])):
            quads.append((xf(M, p00), xf(M, p10), xf(M, p01), M[:3, :3] @ n, uvr, tex))
    return quads

def T(o):
    m = np.eye(4); m[:3, 3] = o; return m
def R4(r):
    m = np.eye(4); m[:3, :3] = r; return m
def xf(M, p):
    return (M @ np.append(p, 1))[:3]

def default_pose(arm_swing=0.0):
    P = {}
    for k, piv in spec.PIVOTS.items():
        P[k] = T(piv)
    P['right_arm'] = T(spec.PIVOTS['right_arm']) @ R4(rot_zyx(arm_swing, 0, 0.08))
    P['left_arm'] = T(spec.PIVOTS['left_arm']) @ R4(rot_zyx(-arm_swing, 0, -0.08))
    return P

def render(quads, yaw, pitch, scale, size, light=True, bg=(0, 0, 0, 0), center=(0, 12, 0), V=None):
    W, H = size
    img = np.zeros((H, W, 4), np.float32); img[...] = np.array(bg) / 255.0
    zb = np.full((H, W), 1e9)
    V = rot_zyx(pitch, yaw, 0) if V is None else V
    L = np.array([0.3, -0.85, -0.45]); L /= np.linalg.norm(L)
    for p00, p10, p01, n, uvr, tex in quads:
        A, Bp, C = [(V @ (p - np.array(center))) for p in (p00, p10, p01)]
        nn = V @ n
        if nn[2] > 1e-6:
            continue
        def scr(P): return np.array([W / 2 + P[0] * scale, H / 2 + P[1] * scale, P[2]])
        a, b, c = scr(A), scr(Bp), scr(C)
        e1, e2 = b - a, c - a
        d = scr(Bp + C - A)
        xs = [a[0], b[0], c[0], d[0]]; ys = [a[1], b[1], c[1], d[1]]
        xmin, xmax = max(0, int(min(xs))), min(W - 1, int(max(xs)) + 1)
        ymin, ymax = max(0, int(min(ys))), min(H - 1, int(max(ys)) + 1)
        if xmax <= xmin or ymax <= ymin: continue
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9: continue
        gx, gy = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
        px, py = gx - a[0], gy - a[1]
        s = (px * e2[1] - py * e2[0]) / det
        t = (e1[0] * py - e1[1] * px) / det
        m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not m.any(): continue
        z = a[2] + s * e1[2] + t * e2[2]
        u0, v0, u1, v1 = uvr
        th, tw = tex.shape[:2]
        tu = np.clip(((u0 + s * (u1 - u0)) * tw).astype(int), 0, tw - 1)
        tv = np.clip(((v0 + t * (v1 - v0)) * th).astype(int), 0, th - 1)
        cpx = tex[tv, tu]
        m &= cpx[..., 3] > 0.1
        yy, xx = gy.astype(int), gx.astype(int)
        m &= z < zb[yy, xx]
        if not m.any(): continue
        sh = 1.0
        if light:
            sh = 0.55 + 0.5 * max(0.0, float(-(nn @ L)))
            sh = min(1.08, sh)
        zb[yy[m], xx[m]] = z[m]
        img[yy[m], xx[m], :3] = cpx[m][:, :3] * sh
        img[yy[m], xx[m], 3] = 1
    return img

def base_body_tex():
    t = np.zeros((64, 64, 4), np.float32); t[..., 3] = 1; t[..., :3] = (0.42, 0.42, 0.44)
    return t

def base_quads(tex, P=None):
    P = P or default_pose()
    boxes = [spec.B('h', 'head', (-4, -8, -4), (8, 8, 8)), spec.B('b', 'body', (-4, 0, -2), (8, 12, 4)),
             spec.B('ra', 'right_arm', (-3, -2, -2), (4, 12, 4)), spec.B('la', 'left_arm', (-1, -2, -2), (4, 12, 4)),
             spec.B('rl', 'right_leg', (-2, 0, -2), (4, 12, 4)), spec.B('ll', 'left_leg', (-2, 0, -2), (4, 12, 4))]
    uv = {k['name']: (0, 0) for k in boxes}
    return model_quads(boxes, {}, uv, tex, 64, P)

def downsample(img, f):
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8), 'RGBA')
    return im.resize((im.width // f, im.height // f), Image.LANCZOS)
