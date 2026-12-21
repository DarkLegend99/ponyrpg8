#!/usr/bin/env python3
"""Текстура магического выстрела: короткий белый луч (тонируется в цвет магии).
Запуск: python3 tools/make_magic_shot.py (нужен Pillow)."""
import math, os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg/textures/entity/magic_shot.png')
W, H = 64, 16
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()
for y in range(H):
    t = (y - (H - 1) / 2.0) / ((H - 1) / 2.0)
    core = math.exp(-(t / 0.32) ** 2)
    halo = math.exp(-(t / 0.85) ** 2) * 0.5
    for x in range(W):
        u = x / (W - 1.0)
        head = math.exp(-((u - 0.82) / 0.12) ** 2)                 # яркая головная часть
        body = (1.0 - u / 0.82) * 0.7 if u < 0.82 else max(0.0, 1.0 - (u - 0.82) / 0.18) * 0.6
        profile = max(head, body)
        a = min(1.0, (core + halo) * profile)
        v = int(255 * min(1.0, 0.7 + 0.3 * core))
        px[x, y] = (v, v, v, int(255 * a))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print('OK:', OUT)
