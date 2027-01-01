"""Logo hãng lấy nguyên từ tệp SVG trong thư mục logos/. Không dò nét, không vẽ lại.

Nguồn, giấy phép và quy định của từng hãng: logos/NGUON.md.
"""
import functools, os, re
import cv2, numpy as np, resvg_py

LOGOS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "logos")


def png(svg): return bytes(resvg_py.svg_to_bytes(svg_string=svg))


def draw(name, side, view=None):
    """Vẽ tệp SVG vào ô vuông side px; view là khung nhìn (x, y, cạnh), bỏ trống thì lấy khung gốc."""
    src = open(os.path.join(LOGOS, name + ".svg"), encoding="utf8").read()
    head = re.search(r"<svg\b[^>]*>", src).group()
    x, y, w, h = map(float, re.search(r'viewBox="([^"]+)"', head).group(1).split())
    if view is None: view = (x - (max(w, h) - w) / 2, y - (max(w, h) - h) / 2, max(w, h))
    root = re.sub(r'\s(?:width|height|style|viewBox)="[^"]*"', "", head)
    root = root[:-1] + f' width="{side}" height="{side}" viewBox="{view[0]} {view[1]} {view[2]} {view[2]}">'
    im = cv2.imdecode(np.frombuffer(png(src.replace(head, root)), np.uint8), cv2.IMREAD_UNCHANGED).astype(np.float32) / 255
    return im[..., [2, 1, 0]], im[..., 3], view


@functools.lru_cache(None)
def frame(name, n=1024):
    """Ô vuông nhỏ nhất ôm sát hình, canh giữa theo khung bao."""
    _, a, (x, y, s) = draw(name, n)
    ys, xs = np.where(a > .5)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    m, k = max(x1 - x0, y1 - y0), s / n
    return x + ((x0 + x1 - m) / 2) * k, y + ((y0 + y1 - m) / 2) * k, m * k


def art(name, tint, side):
    """Trả về (màu, độ phủ) ở đúng cỡ side; tint là màu chính hãng cho tệp một màu, None thì giữ màu trong tệp."""
    rgb, a, _ = draw(name, side, frame(name))
    if tint: rgb = np.broadcast_to(np.float32([int(tint[i:i + 2], 16) for i in (1, 3, 5)]) / 255, rgb.shape)
    return rgb, a
