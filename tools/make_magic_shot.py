#!/usr/bin/env python3
"""Текстура магического выстрела: белый светящийся шар с лучами (тонируется в цвет магии при рендере).
Запуск из корня проекта: python3 tools/make_magic_shot.py (нужен Pillow)."""
import math, os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg/textures/entity/magic_shot.png')
S = 64
C = (S - 1) / 2.0

img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
px = img.load()
for y in range(S):
    for x in range(S):
        dx, dy = x - C, y - C
        d = math.hypot(dx, dy)
        core = max(0.0, 1.0 - d / 10.0) ** 1.5                    # яркое ядро
        halo = max(0.0, 1.0 - d / 26.0) ** 2.2 * 0.55             # мягкий ореол
        ang = math.atan2(dy, dx)
        rays = abs(math.cos(2 * ang)) ** 6 * max(0.0, 1.0 - d / 30.0) ** 1.8 * 0.5  # 4 луча
        a = min(1.0, core + halo + rays)
        v = int(255 * min(1.0, 0.75 + 0.25 * (core + rays)))      # центр белый, края чуть темнее
        px[x, y] = (v, v, v, int(255 * a))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print('OK:', OUT)
