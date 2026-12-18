#!/usr/bin/env python3
"""Готовит текстуры интерфейса из макетов в tools/source/ui/*.png:
  textures/gui/stats_<раса>.png   — фон таблицы характеристик (текст, шкалы и иконки стёрты)
  textures/gui/icon_<раса>_<хар>.png — круглые иконки (по 4 на расу)
  textures/gui/forms.png          — фон таблицы обликов чейнджлинга
Запуск из корня проекта: python3 tools/make_ui_assets.py  (нужны opencv-python, numpy, Pillow)."""
import os, sys
import cv2
import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SRC = os.path.join(ROOT, 'tools/source/ui')
OUT = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg/textures/gui')
OUT_W = 1120            # ширина итоговых фонов в пикселях
STATS = ['strength', 'agility', 'magic', 'charisma']

# --- Параметры макетов характеристик (координаты в пикселях исходной картинки) ---
# icon_cx, icon_r, icon_cy[4], title rect, rows x-range для стирания, row visual centers, bottom text rect
RACES = {
    'changeling': dict(cx=242, r=70, cy=[190, 333, 472, 612], title=(440, 28, 1190, 88), rx=(330, 1108),
                       vc=[190, 333, 472, 612], bottom=(150, 718, 1570, 885)),
    'pegasus':    dict(cx=181, r=75, cy=[187, 340, 484, 626], title=(480, 26, 1100, 80), rx=(262, 1096),
                       vc=[187, 340, 484, 626], bottom=(215, 735, 1500, 888)),
    'kirin':      dict(cx=185, r=68, cy=[194, 339, 483, 627], title=(515, 30, 1140, 88), rx=(268, 1054),
                       vc=[194, 339, 483, 627], bottom=(150, 740, 1520, 905)),
    'griffon':    dict(cx=181, r=78, cy=[181, 335, 490, 640], title=(470, 20, 1160, 80), rx=(285, 1104),
                       vc=[188, 338, 492, 642], bottom=(140, 742, 1530, 905)),
    'unicorn':    dict(cx=264, r=66, cy=[185, 323, 461, 598], title=(510, 30, 1150, 82), rx=(335, 1118),
                       vc=[183, 322, 460, 598], bottom=(195, 696, 1510, 862)),
    'earth_pony': dict(cx=254, r=72, cy=[183, 332, 475, 616], title=(440, 30, 1175, 90), rx=(338, 1096),
                       vc=[185, 330, 473, 616], bottom=(195, 712, 1450, 888)),
}
ROW_HALF = 65           # половина высоты стираемой зоны строки

# --- Параметры макета таблицы обликов ---
FORMS = dict(
    rects=[(555, 52, 1040, 112),         # заголовок
           (640, 116, 950, 152),         # «Открыто: …»
           (440, 172, 640, 218)] +       # «Поиск...»
          [(430, cy - 27, 1165, cy + 27) for cy in (277, 355, 432, 510, 587, 666, 746)] +
          [(410, 868, 478, 932), (524, 868, 590, 932),      # < >
           (690, 868, 910, 925), (1020, 872, 1175, 925)],   # Свой облик / Закрыть
    telea=[(1318, 893, 1430, 945)],                         # 1/11
)

def _median_color(img, rect):
    x0, y0, x1, y1 = [int(v) for v in rect]
    patch = img[max(0, y0):y1, max(0, x0):x1].reshape(-1, 3)
    return np.median(patch, axis=0)

def _vertical_profile(img, rect):
    """Для широких панелей: медиана по каждой строке (сохраняет вертикальный градиент)."""
    x0, y0, x1, y1 = [int(v) for v in rect]
    patch = img[max(0, y0):y1, max(0, x0):x1]
    prof = np.median(patch, axis=1)                         # (h, 3)
    k = 9
    prof = cv2.GaussianBlur(prof.reshape(-1, 1, 3).astype(np.float32), (1, 0), k).reshape(-1, 3)
    return prof

def inpaint(img, rects=(), circles=(), wide=(), telea=()):
    """rects — однотонная заливка медианой (строки); wide — вертикальный градиент (заголовок, нижняя панель);
    circles — Telea (иконки поверх строк)."""
    out = img.astype(np.float32).copy()
    soft = np.zeros(img.shape[:2], np.float32)
    for rect in rects:
        x0, y0, x1, y1 = [int(v) for v in rect]
        out[y0:y1, x0:x1] = _median_color(img, rect)
        soft[y0:y1, x0:x1] = 1.0
    for rect in wide:
        x0, y0, x1, y1 = [int(v) for v in rect]
        prof = _vertical_profile(img, rect)
        out[y0:y1, x0:x1] = prof[:, None, :]
        soft[y0:y1, x0:x1] = 1.0
    soft = cv2.GaussianBlur(soft, (0, 0), 1.6)[..., None]
    res = (img.astype(np.float32) * (1 - soft) + out * soft)
    res = np.clip(res, 0, 255).astype(np.uint8)
    if circles or telea:
        mask = np.zeros(img.shape[:2], np.uint8)
        for (cx, cy, r) in circles:
            cv2.circle(mask, (int(cx), int(cy)), int(r), 255, -1)
        for (x0, y0, x1, y1) in telea:
            cv2.rectangle(mask, (int(x0), int(y0)), (int(x1), int(y1)), 255, -1)
        res = cv2.inpaint(res, mask, 7, cv2.INPAINT_TELEA)
    return res

def save_resized(img, name):
    h, w = img.shape[:2]
    nh = int(round(h * OUT_W / w))
    res = cv2.resize(img, (OUT_W, nh), interpolation=cv2.INTER_AREA)
    path = os.path.join(OUT, name)
    cv2.imwrite(path, res)
    return OUT_W, nh

def circle_icon(img, cx, cy, r, name):
    pad = 3
    x0, y0 = int(cx - r - pad), int(cy - r - pad)
    size = int(2 * (r + pad))
    crop = img[y0:y0 + size, x0:x0 + size].copy()
    big = cv2.resize(crop, (512, 512), interpolation=cv2.INTER_CUBIC)
    mask = np.zeros((512, 512), np.uint8)
    cv2.circle(mask, (256, 256), int(256 * (r + 1.5) / (r + pad)), 255, -1)
    mask = cv2.GaussianBlur(mask, (0, 0), 3)
    rgba = cv2.cvtColor(big, cv2.COLOR_BGR2BGRA)
    rgba[..., 3] = mask
    rgba = cv2.resize(rgba, (128, 128), interpolation=cv2.INTER_AREA)
    cv2.imwrite(os.path.join(OUT, name), rgba)

def main(only=None):
    os.makedirs(OUT, exist_ok=True)
    sizes = {}
    for race, p in RACES.items():
        if only and race != only:
            continue
        img = cv2.imread(os.path.join(SRC, race + '.png'))
        assert img is not None, race
        for i, stat in enumerate(STATS):
            circle_icon(img, p['cx'], p['cy'][i], p['r'], 'icon_%s_%s.png' % (race, stat))
        rows = [(p['rx'][0], vc - ROW_HALF, p['rx'][1], vc + ROW_HALF) for vc in p['vc']]
        circles = [(p['cx'], cy, p['r'] + 7) for cy in p['cy']]
        clean = inpaint(img, rows, circles, wide=[p['title'], p['bottom']])
        sizes[race] = save_resized(clean, 'stats_%s.png' % race)
        print(race, 'ok', sizes[race])
    if not only or only == 'forms':
        img = cv2.imread(os.path.join(SRC, 'forms.png'))
        clean = inpaint(img, wide=FORMS['rects'], telea=FORMS['telea'])
        sizes['forms'] = save_resized(clean, 'forms.png')
        print('forms ok', sizes['forms'])
    return sizes

if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
