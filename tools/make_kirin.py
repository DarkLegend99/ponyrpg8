#!/usr/bin/env python3
"""Добавляет кирину (tools/source/models/pony_kirin.bbmodel) рог-гребень, гриву и хвост «пламенем» (по референсу):
  * kirin_crest_*   — красный гребень из двух изогнутых лезвий, уходящих вверх и назад
  * kirin_cheek_*, kirin_mane_*  — длинная пышная грива: щёки, бока шеи, длинные пряди до груди, хохол на шее
  * kirin_tail_flame_* — хвост-«лев»: тонкая верёвка и большая волнистая кисть, загибающаяся вверх
Скрипт идемпотентен (сначала удаляет прежние kirin_*). Координаты — Blockbench (y вверх, перед -z)."""
import copy, json, math, os, uuid

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
PATH = os.path.join(ROOT, 'tools/source/models/pony_kirin.bbmodel')


def uid():
    return str(uuid.uuid4())


def main():
    m = json.load(open(PATH, encoding='utf-8'))
    old = {e['uuid'] for e in m['elements'] if e['name'].startswith('kirin_')}
    m['elements'] = [e for e in m['elements'] if e['uuid'] not in old]

    def clean(node):
        node['children'] = [c for c in node.get('children', []) if not (isinstance(c, str) and c in old)]
        for c in node['children']:
            if isinstance(c, dict):
                clean(c)
    for n in m['outliner']:
        clean(n)
    els = {e['name']: e for e in m['elements']}
    groups = {g['name']: g for g in m['groups']}

    def group_node(name):
        want = groups[name]['uuid']
        found = []

        def walk(n):
            if n.get('uuid') == want:
                found.append(n)
            for c in n.get('children', []):
                if isinstance(c, dict):
                    walk(c)
        for n in m['outliner']:
            walk(n)
        return found[0]

    def add(name, group, frm, to, rot=None, origin=None, tpl='mane_back'):
        t = copy.deepcopy(els[tpl])
        e = {'name': name, 'box_uv': False, 'render_order': 'default', 'locked': False, 'export': True, 'scope': 0,
             'allow_mirror_modeling': False, 'from': [round(v, 3) for v in frm], 'to': [round(v, 3) for v in to],
             'autouv': 0, 'color': t.get('color', 0),
             'origin': [round(v, 3) for v in (origin or [(frm[0] + to[0]) / 2, frm[1], (frm[2] + to[2]) / 2])],
             'rotation': list(rot or [0, 0, 0]), 'faces': copy.deepcopy(t['faces']), 'type': 'cube', 'uuid': uid()}
        m['elements'].append(e)
        group_node(group)['children'].append(e['uuid'])

    # гребень: две стопки сужающихся блоков, уходящих вверх и назад
    for side, sx in (('r', 1), ('l', -1)):
        px, py, pz = 0.95 * sx, 18.3, -4.9
        for i, (L, th, w) in enumerate([(2.1, 8, 1.4), (2.0, 32, 1.15), (1.8, 60, 0.95), (1.5, 85, 0.75)]):
            add('kirin_crest_%s%d' % (side, i + 1), 'Head', (px - w / 2, py, pz - w / 2), (px + w / 2, py + L, pz + w / 2),
                rot=[th, 0, -7 * sx], origin=[px, py, pz], tpl='horn_tip')
            a = math.radians(th)
            py, pz = py + L * math.cos(a), pz + L * math.sin(a)
    # грива
    for side, sx in (('l', -1), ('r', 1)):
        add('kirin_cheek_' + side, 'Head', (2.5 if sx > 0 else -3.7, 13.0, -5.9), (3.7 if sx > 0 else -2.5, 17.0, -2.6),
            rot=[0, 0, -9 * sx], origin=[3.1 * sx, 13.0, -4.2])
        add('kirin_mane_side_' + side, 'Neck', (1.9 if sx > 0 else -3.2, 6.8, -3.4), (3.2 if sx > 0 else -1.9, 15.6, 0.7),
            rot=[-6, 0, -11 * sx], origin=[2.4 * sx, 15.0, -1.5])
        add('kirin_mane_long_' + side, 'Neck', (1.7 if sx > 0 else -3.0, 3.4, -3.8), (3.0 if sx > 0 else -1.7, 10.0, -0.8),
            rot=[-4, 0, -6 * sx], origin=[2.3 * sx, 10.0, -2.3])
    add('kirin_mane_chest', 'Neck', (-2.0, 5.4, -5.7), (2.0, 9.6, -3.7), rot=[-8, 0, 0], origin=[0, 9.6, -4.7])
    add('kirin_mane_top', 'Neck', (-2.4, 12.6, -2.4), (2.4, 19.2, -0.2), rot=[-12, 0, 0], origin=[0, 13.0, -1.5])
    # хвост: кисть-«пламя»
    add('kirin_tail_flame_1', 'Tail', (-1.6, 0.9, 5.6), (1.6, 4.6, 8.6), rot=[-15, 0, 0], origin=[0, 3.0, 5.8])
    add('kirin_tail_flame_2', 'Tail', (-1.9, 2.6, 7.9), (1.9, 7.0, 10.3), rot=[-38, 0, 0], origin=[0, 3.0, 8.0])
    add('kirin_tail_flame_3', 'Tail', (-1.5, 5.4, 9.8), (1.5, 9.8, 11.8), rot=[-58, 0, 0], origin=[0, 5.5, 9.9])
    add('kirin_tail_flame_4', 'Tail', (-3.5, 1.2, 6.6), (-1.5, 5.8, 8.8), rot=[-10, 0, 18], origin=[-1.6, 1.4, 7.0])
    add('kirin_tail_flame_5', 'Tail', (1.5, 1.2, 6.6), (3.5, 5.8, 8.8), rot=[-10, 0, -18], origin=[1.6, 1.4, 7.0])
    add('kirin_tail_flame_6', 'Tail', (-1.2, 6.8, 7.4), (1.2, 10.4, 9.0), rot=[-25, 0, 0], origin=[0, 7.0, 7.6])
    with open(PATH, 'w', encoding='utf-8') as f:
        json.dump(m, f, ensure_ascii=False, indent=1)
    print('OK: kirin_* частей: %d' % sum(1 for e in m['elements'] if e['name'].startswith('kirin_')))


if __name__ == '__main__':
    main()
