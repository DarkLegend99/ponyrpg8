#!/usr/bin/env python3
"""Запекает модели Blockbench (tools/source/models/pony_<раса>.bbmodel) в ресурсы мода:
   src/main/resources/assets/ponyrpg/models/<раса>.json  и  textures/entity/pony.png, pony_b.png
Формат JSON — в системе координат модели Minecraft (x_j = -x_bb, y_j = 24 - y_bb, z_j = z_bb, вращения (-rx, -ry, +rz)),
с иерархией групп, UV каждой грани и анимациями (каналы rot/pos/scl). Мод читает их в игре (client/BbModel.java).
Запуск из корня проекта:  python3 tools/bake_models.py"""
import base64, hashlib, json, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SRC = os.path.join(ROOT, 'tools/source/models')
RES = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg')
RACES = ['earth_pony', 'pegasus', 'unicorn', 'griffon', 'kirin', 'changeling']
GROUP_IDS = {'Body': 'body', 'Neck': 'neck', 'Head': 'head', 'SpellFX': 'spell_fx',
             'FrontLeftLeg': 'leg_fl', 'FrontRightLeg': 'leg_fr', 'BackLeftLeg': 'leg_bl', 'BackRightLeg': 'leg_br',
             'Tail': 'tail', 'WingLeft': 'wing_l', 'WingRight': 'wing_r'}
FACE_MAP = {'N': 'north', 'S': 'south', 'W': 'east', 'E': 'west', 'U': 'up', 'D': 'down'}   # грань Java <- грань bb
MODE = {'linear': 0, 'catmullrom': 1, 'step': 2}


def jpt(p):
    return [round(-p[0], 4), round(24 - p[1], 4), round(p[2], 4)]


def jrot(r):
    return [round(-r[0], 4) + 0.0, round(-r[1], 4) + 0.0, round(r[2], 4) + 0.0]


def num(v, default=0.0):
    try:
        return float(v)
    except (TypeError, ValueError):
        return default


def bake(race):
    m = json.load(open(os.path.join(SRC, 'pony_%s.bbmodel' % race), encoding='utf-8'))
    els = {e['uuid']: e for e in m['elements']}
    gsrc = {g['uuid']: g for g in m['groups']}
    groups, cubes, uuid2gid = [], [], {}

    def walk(node, parent):
        if isinstance(node, str):
            e = els[node]
            frm, to = list(e['from']), list(e['to'])
            inf = float(e.get('inflate', 0) or 0)
            frm = [v - inf for v in frm]
            to = [v + inf for v in to]
            origin = e.get('origin') or [(frm[0] + to[0]) / 2, (frm[1] + to[1]) / 2, (frm[2] + to[2]) / 2]
            cube = {'n': e['name'], 'g': parent, 'min': [round(-to[0], 4), round(24 - to[1], 4), round(frm[2], 4)],
                    'max': [round(-frm[0], 4), round(24 - frm[1], 4), round(to[2], 4)],
                    'o': jpt(origin), 'r': jrot(e.get('rotation') or [0, 0, 0]), 'uv': {}}
            for jd, bd in FACE_MAP.items():
                f = (e.get('faces') or {}).get(bd)
                if not f or f.get('texture') is None or f.get('uv') is None:
                    continue
                cube['uv'][jd] = [round(float(x), 3) for x in f['uv']] + [int(f.get('rotation') or 0)]
            cubes.append(cube)
            return
        g = gsrc.get(node.get('uuid'), node)
        gid = len(groups)
        name = 'root' if parent < 0 else GROUP_IDS.get(g['name'], g['name'].lower().replace(' ', '_'))
        groups.append({'name': name, 'parent': parent, 'o': jpt(g.get('origin', [0, 0, 0])), 'r': jrot(g.get('rotation') or [0, 0, 0])})
        uuid2gid[g['uuid']] = gid
        for c in node.get('children', []):
            walk(c, gid)

    for n in m['outliner']:
        walk(n, -1)

    anims = {}
    for a in m['animations']:
        gmap = {}
        for k, an in a['animators'].items():
            gid = uuid2gid.get(k)
            if gid is None:
                continue
            ch = {}
            for kf in sorted(an.get('keyframes', []), key=lambda q: float(q['time'])):
                c = kf['channel']
                dp = kf['data_points'][0]
                v = [num(dp.get('x')), num(dp.get('y')), num(dp.get('z'))]
                if c == 'rotation':
                    v, key = [-v[0] + 0.0, -v[1] + 0.0, v[2] + 0.0], 'rot'
                elif c == 'position':
                    v, key = [-v[0] + 0.0, -v[1] + 0.0, v[2] + 0.0], 'pos'
                elif c == 'scale':
                    key = 'scl'
                else:
                    continue
                ch.setdefault(key, []).append([round(float(kf['time']), 4)] + [round(x, 4) for x in v] + [MODE.get(kf.get('interpolation'), 0)])
            if ch:
                gmap[str(gid)] = ch
        anims[a['name'].lower()] = {'len': float(a['length']), 'loop': a.get('loop') in ('loop', True), 'ch': gmap}
    return {'name': race, 'tex': [m['resolution']['width'], m['resolution']['height']],
            'groups': groups, 'cubes': cubes, 'anims': anims}, m


def main():
    os.makedirs(os.path.join(RES, 'models'), exist_ok=True)
    os.makedirs(os.path.join(RES, 'textures/entity'), exist_ok=True)
    hashes, first = {}, None
    for race in RACES:
        out, m = bake(race)
        with open(os.path.join(RES, 'models', race + '.json'), 'w', encoding='utf-8') as f:
            json.dump(out, f, ensure_ascii=False, separators=(',', ':'))
        for i, t in enumerate(m['textures'][:2]):
            hashes.setdefault(i, set()).add(hashlib.md5(base64.b64decode(t['source'].split(',', 1)[1])).hexdigest())
        if race == 'earth_pony':
            first = m
        print('%-11s: групп %d, кубов %d, анимаций %d' % (race, len(out['groups']), len(out['cubes']), len(out['anims'])))
    for i, name in enumerate(('pony.png', 'pony_b.png')):
        with open(os.path.join(RES, 'textures/entity', name), 'wb') as f:
            f.write(base64.b64decode(first['textures'][i]['source'].split(',', 1)[1]))
        if len(hashes[i]) > 1:
            print('ВНИМАНИЕ: текстура %s различается между расами — взята из earth_pony' % name)
    print('OK')


if __name__ == '__main__':
    main()
