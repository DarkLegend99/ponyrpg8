#!/usr/bin/env python3
"""Грубый предпросмотр .bbmodel (формат free, y вверх): python3 tools/preview_bb.py файл.bbmodel [выход.png]"""
import json, math, sys
from PIL import Image, ImageDraw

def rot(v, o, r):
    x, y, z = v[0] - o[0], v[1] - o[1], v[2] - o[2]
    rx, ry, rz = [math.radians(a) for a in r]
    c, s = math.cos(rx), math.sin(rx); y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(ry), math.sin(ry); x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rz), math.sin(rz); x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])

def collect(m):
    """Возвращает [(элемент, цепочка групп)] с учётом вложенности outliner."""
    els = {e['uuid']: e for e in m['elements']}
    groups = {g['uuid']: g for g in m.get('groups', [])}
    out = []
    def walk(node, chain):
        if isinstance(node, str):
            if node in els: out.append((els[node], chain))
            return
        g = groups.get(node.get('uuid'), node)
        for c in node.get('children', []):
            walk(c, chain + [g])
    for n in m['outliner']:
        walk(n, [])
    return out

def faces_of(e, chain):
    f, t = e['from'], e['to']; o = e.get('origin', [0, 0, 0]); r = e.get('rotation', [0, 0, 0])
    pts = {}
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                p = (f[0] + dx * (t[0] - f[0]), f[1] + dy * (t[1] - f[1]), f[2] + dz * (t[2] - f[2]))
                if any(r): p = rot(p, o, r)
                for g in reversed(chain):            # вложенные повороты групп (в покое обычно 0)
                    if any(g.get('rotation', [0, 0, 0])): p = rot(p, g['origin'], g['rotation'])
                pts[(dx, dy, dz)] = p
    q = [((0,0,0),(0,1,0),(0,1,1),(0,0,1),(-1,0,0)), ((1,0,0),(1,1,0),(1,1,1),(1,0,1),(1,0,0)),
         ((0,0,0),(1,0,0),(1,0,1),(0,0,1),(0,-1,0)), ((0,1,0),(1,1,0),(1,1,1),(0,1,1),(0,1,0)),
         ((0,0,0),(1,0,0),(1,1,0),(0,1,0),(0,0,-1)), ((0,0,1),(1,0,1),(1,1,1),(0,1,1),(0,0,1))]
    return [([pts[c] for c in qq[:4]], qq[4]) for qq in q]

def render(m, size=(560, 460), yaw=-35, pitch=20, scale=15, color=(205, 205, 210)):
    img = Image.new('RGB', size, (36, 38, 42)); d = ImageDraw.Draw(img)
    ya, pa = math.radians(yaw), math.radians(pitch)
    def proj(v):
        x, y, z = v
        x, z = x * math.cos(ya) + z * math.sin(ya), -x * math.sin(ya) + z * math.cos(ya)
        y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
        return (size[0] / 2 + x * scale, size[1] * 0.82 - y * scale, z)
    polys = []
    for e, chain in collect(m):
        for vs, n in faces_of(e, chain):
            pv = [proj(v) for v in vs]
            nx, ny, nz = n
            nx, nz = nx * math.cos(ya) + nz * math.sin(ya), -nx * math.sin(ya) + nz * math.cos(ya)
            light = 0.55 + 0.45 * max(0, (-nz * 0.5 + ny * 0.7 + nx * 0.2))
            polys.append((sum(p[2] for p in pv) / 4, [(p[0], p[1]) for p in pv], tuple(int(c * min(1, light)) for c in color)))
    for dep, pts, col in sorted(polys, key=lambda t: -t[0]):
        d.polygon(pts, fill=col, outline=(70, 70, 76))
    return img

if __name__ == '__main__':
    m = json.load(open(sys.argv[1], encoding='utf-8'))
    out = sys.argv[2] if len(sys.argv) > 2 else '/tmp/bb_preview.png'
    a = render(m, yaw=-35); b = render(m, yaw=145)
    sheet = Image.new('RGB', (a.width * 2, a.height)); sheet.paste(a, (0, 0)); sheet.paste(b, (a.width, 0))
    sheet.save(out); print('ok', out)
