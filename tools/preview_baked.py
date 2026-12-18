#!/usr/bin/env python3
"""Текстурированный предпросмотр запечённых моделей (та же математика, что в client/BbModel.java), с z-буфером.
python3 tools/preview_baked.py [раса ...]  ->  /tmp/baked_preview.png"""
import json, math, os, sys, importlib.util
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
RES = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg')
spec = importlib.util.spec_from_file_location('variants', os.path.join(HERE, 'variants.py'))
var = importlib.util.module_from_spec(spec); spec.loader.exec_module(var)

CORN = {'N': [(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], 'S': [(1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1)],
        'W': [(0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1)], 'E': [(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)],
        'U': [(1, 0, 0), (0, 0, 0), (0, 0, 1), (1, 0, 1)], 'D': [(1, 1, 0), (0, 1, 0), (0, 1, 1), (1, 1, 1)]}
NORM = {'N': (0, 0, -1), 'S': (0, 0, 1), 'W': (-1, 0, 0), 'E': (1, 0, 0), 'U': (0, -1, 0), 'D': (0, 1, 0)}


def rotm(rx, ry, rz):
    cx, sx = math.cos(rx), math.sin(rx); cy, sy = math.cos(ry), math.sin(ry); cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def is_mane(n):
    return n.startswith(('mane_', 'forelock', 'tail_strand', 'kirin_mane', 'kirin_cheek', 'kirin_tail', 'tail0', 'tail1', 'tail2', 'tail3', 'tail4')) or n == 'tail_lion_tuft'


def tint(name, race, cfg):
    def c(h): return np.array([(h >> 16) & 255, (h >> 8) & 255, h & 255]) / 255.0
    if name.endswith('_hoof'): return c(cfg['coat']) * 0.55
    if is_mane(name): return c(cfg['mane'])
    if name.startswith('eye_') and name.endswith('iris'): return c(cfg['eyes'])
    if name.startswith(('horn', 'kirin_crest')): return c(cfg.get('horn', 0xF0E0A8))
    if name.startswith('wing_'): return c(cfg['coat']) if race == 'pegasus' else c(cfg['mane'])
    if name.startswith('bow_'): return c(cfg.get('accent', cfg['mane']))
    if name.startswith(('beak', 'hat', 'mark_', 'lash', 'eye_')) or '_talon_' in name: return np.array([1, 1, 1.0])
    return c(cfg['coat'])


def render(race, cfg, size=(520, 520), yaw=-35, pitch=18, scale=15.0, only=None, color_override=None):
    m = json.load(open(os.path.join(RES, 'models', race + '.json')))
    A = np.array(Image.open(os.path.join(RES, 'textures/entity/pony.png')).convert('RGBA'), dtype=np.float32)
    B = np.array(Image.open(os.path.join(RES, 'textures/entity/pony_b.png')).convert('RGBA'), dtype=np.float32)
    tw, th = m['tex']
    G = m['groups']
    gm = []
    for g in G:
        par = G[g['parent']] if g['parent'] >= 0 else None
        M = np.eye(4); M[:3, :3] = rotm(*[math.radians(v) for v in g['r']]); M[:3, 3] = np.array(g['o']) - (np.array(par['o']) if par else 0)
        gm.append((gm[g['parent']] if g['parent'] >= 0 else np.eye(4)) @ M)
    ya, pa = math.radians(yaw), math.radians(pitch)

    def proj(v):
        x, y, z = -v[0], -(v[1] - 24), v[2]
        x, z = x * math.cos(ya) + z * math.sin(ya), -x * math.sin(ya) + z * math.cos(ya)
        y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
        return np.array([size[0] / 2 + x * scale, size[1] * 0.82 - y * scale, z])

    img = np.full((size[1], size[0], 3), 255.0)
    zbuf = np.full((size[1], size[0]), 1e9)
    for c in m['cubes']:
        vis = (c['n'] in only) if only is not None else var.visible(c['n'], cfg)
        if not vis: continue
        G0 = G[c['g']]
        C = np.eye(4); C[:3, :3] = rotm(*[math.radians(v) for v in c['r']]); C[:3, 3] = np.array(c['o']) - np.array(G0['o'])
        M = gm[c['g']] @ C
        mn, mx, o = np.array(c['min']), np.array(c['max']), np.array(c['o'])
        col0 = tint(c['n'], race, cfg) if color_override is None else color_override(c['n'], tint(c['n'], race, cfg))
        for d, uvd in c['uv'].items():
            u1, v1, u2, v2, fr = uvd
            pts = [proj((M @ np.append(np.array([mx[0] if a else mn[0], mx[1] if b else mn[1], mx[2] if cc else mn[2]]) - o, 1))[:3]) for (a, b, cc) in CORN[d]]
            uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
            k = (fr // 90) % 4
            uvs = uvs[k:] + uvs[:k]
            n = M[:3, :3] @ np.array(NORM[d], dtype=float)
            nx, ny, nz = -n[0], -n[1], n[2]
            nx, nz = nx * math.cos(ya) + nz * math.sin(ya), -nx * math.sin(ya) + nz * math.cos(ya)
            col = col0 * min(1, 0.6 + 0.4 * max(0, (-nz * 0.5 + (-ny) * 0.7 + nx * 0.2)))
            for TEXT in ((A, B) if is_mane(c['n']) else (A,)):
                for tri in ((0, 1, 2), (0, 2, 3)):
                    P = np.array([pts[i][:3] for i in tri]); U = np.array([uvs[i] for i in tri])
                    x0, x1 = int(max(0, P[:, 0].min())), int(min(size[0] - 1, P[:, 0].max()) + 1)
                    y0, y1 = int(max(0, P[:, 1].min())), int(min(size[1] - 1, P[:, 1].max()) + 1)
                    if x1 <= x0 or y1 <= y0: continue
                    xs, ys = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
                    dd = (P[1, 1] - P[2, 1]) * (P[0, 0] - P[2, 0]) + (P[2, 0] - P[1, 0]) * (P[0, 1] - P[2, 1])
                    if abs(dd) < 1e-9: continue
                    w0 = ((P[1, 1] - P[2, 1]) * (xs - P[2, 0]) + (P[2, 0] - P[1, 0]) * (ys - P[2, 1])) / dd
                    w1 = ((P[2, 1] - P[0, 1]) * (xs - P[2, 0]) + (P[0, 0] - P[2, 0]) * (ys - P[2, 1])) / dd
                    w2 = 1 - w0 - w1
                    inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
                    if not inside.any(): continue
                    u = w0 * U[0, 0] + w1 * U[1, 0] + w2 * U[2, 0]; v = w0 * U[0, 1] + w1 * U[1, 1] + w2 * U[2, 1]
                    z = w0 * P[0, 2] + w1 * P[1, 2] + w2 * P[2, 2]
                    t = TEXT[np.clip(np.floor(v).astype(int), 0, th - 1), np.clip(np.floor(u).astype(int), 0, tw - 1)]
                    zr = zbuf[y0:y1, x0:x1]
                    ok = inside & (t[..., 3] > 25) & (z <= zr + 1e-4)
                    zr[ok] = z[ok]
                    img[y0:y1, x0:x1][ok] = t[..., :3][ok] / 255.0 * col * 255.0
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


CFG = {'earth_pony': dict(race='earth_pony', coat=0xD9A066, mane=0x5B3A29, eyes=0x3E7D32),
       'pegasus': dict(race='pegasus', coat=0x8EC5F0, mane=0x2D5DA8, eyes=0xC2185B),
       'unicorn': dict(race='unicorn', coat=0xC9A8E8, mane=0x5B3A8C, eyes=0x7E57C2, female=True),
       'griffon': dict(race='griffon', coat=0xC8A165, mane=0xF2F2F2, eyes=0xF2A900),
       'kirin': dict(race='kirin', coat=0x6C8FA3, mane=0xD9B88A, eyes=0x3AA8D8, horn=0xC93642, female=True),
       'changeling': dict(race='changeling', coat=0x1B1B22, mane=0x2FD5C8, eyes=0x4FD0FF)}

if __name__ == '__main__':
    races = sys.argv[1:] or ['earth_pony', 'kirin']
    ims = [render(r, CFG[r], yaw=y) for r in races for y in (-35, -140)]
    sheet = Image.new('RGB', (520 * 2, 520 * ((len(ims) + 1) // 2)), (255, 255, 255))
    for i, im in enumerate(ims): sheet.paste(im, ((i % 2) * 520, (i // 2) * 520))
    sheet.save('/tmp/baked_preview.png'); print('ok')
