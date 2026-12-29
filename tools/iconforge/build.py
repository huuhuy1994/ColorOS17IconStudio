"""Dựng toàn bộ gói icon: python3 build.py [danh sách khoá]"""
import sys, os, json, time
from concurrent.futures import ProcessPoolExecutor
import numpy as np, cv2
import forge as F
from catalog import FN
import market  # nạp thêm icon thị trường
from brands import BRANDS, brand_layers

HERE = os.path.dirname(os.path.abspath(__file__))


def make(key):
    if key in FN:
        label, cat, c1, c2, layers = FN[key]; kind, scale = "color", F.GLYPH
        if not layers: return None
    else:
        label, cat, c1, c2, kind, layers, scale = brand_layers(key)
    light = kind == "light"
    t = F.tile(c1, c2, light=light, dark=kind == "dark")
    try:
        g = F.glyph(layers, c1, c2, scale, light)
    except Exception as e:
        raise RuntimeError(key) from e
    full = F.finish(F.compose(t, g.copy(), c2, light), light)
    return key, full, g


def all_keys(): return list(FN) + list(BRANDS)


if __name__ == "__main__":
    keys = sys.argv[1:] or all_keys()
    W, s = 12, 150
    keys = [k for k in keys if k in BRANDS or FN[k][4]]
    rows = (len(keys) + W - 1) // W
    h, w = rows * (s + 16), W * s
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    bg = np.stack([70 + 70 * gx / w + 30 * gy / h, 120 + 40 * np.sin(gx / w * 3) , 190 - 60 * gx / w + 20 * gy / h], -1)
    labels = []
    with ProcessPoolExecutor(2) as ex:
        for i, (k, full, g) in enumerate(ex.map(make, keys, chunksize=4)):
            im = cv2.resize(full, (s - 10, s - 10), interpolation=cv2.INTER_AREA)
            y, x = (i // W) * (s + 16) + 4, (i % W) * s + 5
            bg[y:y + s - 10, x:x + s - 10] = bg[y:y + s - 10, x:x + s - 10] * (1 - im[..., 3:]) + im[..., :3] * 255
            labels.append((k[:18], x + 2, y + s + 2))
    out = bg[..., ::-1].clip(0, 255).astype(np.uint8).copy()
    for t, x, y in labels:
        cv2.putText(out, t, (x, y), cv2.FONT_HERSHEY_SIMPLEX, .36, (255, 255, 255), 1, cv2.LINE_AA)
    cv2.imwrite("/tmp/sheet.png", out)
