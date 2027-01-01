"""Bộ dựng icon kính ColorOS 17: nền phát sáng, biểu tượng hai lớp kính mờ, viền contour glow."""
import cv2, numpy as np, resvg_py, base64, os, functools
import logo

OUT = 288                    # kích thước xuất cho launcher
SS = 3                       # siêu lấy mẫu
S = OUT * SS
PAD = S * .03125             # khung icon giống hệt bản cũ (6/192) để launcher không lệch cỡ
EXP = 4.6                    # độ cong siêu elip liên tục G2
GLYPH = .66                  # tỉ lệ biểu tượng trên nền
GAP = 4.5                    # bề rộng khe hở quanh lớp nằm trên, theo lưới 100
FONT_DIRS = ["/usr/share/fonts", "/root/.fonts", "/usr/local/share/fonts"]


def hexc(h):
    h = h.lstrip("#")
    return np.float32([int(h[i:i + 2], 16) for i in (0, 2, 4)]) / 255


yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
_u = np.abs((xx + .5 - S / 2) / (S / 2 - PAD))
_v = np.abs((yy + .5 - S / 2) / (S / 2 - PAD))
_f = (_u ** EXP + _v ** EXP) ** (1 / EXP)
TILE = np.clip((1 - _f) * (S / 2 - PAD) + .5, 0, 1)
X = (xx - PAD) / (S - 2 * PAD)
Y = (yy - PAD) / (S - 2 * PAD)


def dil(a, px):
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * int(px) + 1,) * 2)
    return cv2.dilate(a, k)


def blur(a, s): return cv2.GaussianBlur(a, (0, 0), s)


def ero(a, px):
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * int(px) + 1,) * 2)
    return cv2.erode(a, k)


@functools.lru_cache(8)
def raster(svg, scale):
    side = (S - 2 * PAD) * scale
    off = (S - side) / 2
    doc = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{S}" height="{S}" viewBox="0 0 {S} {S}" color="#fff" fill="#fff">'
           f'<g transform="translate({off} {off}) scale({side/100})">{svg}</g></svg>')
    b = bytes(resvg_py.svg_to_bytes(svg_string=doc, font_dirs=[d for d in FONT_DIRS if os.path.isdir(d)]))
    im = cv2.imdecode(np.frombuffer(b, np.uint8), cv2.IMREAD_UNCHANGED)
    return im[..., 3].astype(np.float32) / 255


def over(dst, rgb, a):
    a = a[..., None]
    dst[..., :3] = dst[..., :3] * (1 - a) + rgb * a
    dst[..., 3:] = dst[..., 3:] * (1 - a) + a


def mix(a, b, t): return a * (1 - t) + b * t


def contour(mask, w, soft, hi=.95, lo=.10, end=.58):
    """Viền sáng: đậm ở góc trên trái, tắt dần rồi sáng lại ở góc dưới phải."""
    d = np.clip((X + Y) / 2, 0, 1)
    g = np.interp(d, [0, .30, .55, .78, 1], [hi, hi * .42, lo, lo * 1.8, end]).astype(np.float32)
    e = np.clip(mask - ero(mask, w), 0, 1)
    if soft: e = blur(e, soft) * mask
    return e * g


def tile(c1, c2, light=False, dark=False):
    out = np.zeros((S, S, 4), np.float32)
    a, b = hexc(c1), hexc(c2)
    sh = blur(TILE, S * .012)
    sh = np.roll(sh, int(S * .008), 0)
    over(out, b * (.55 if light else .3), sh * (.30 if not light else .34))
    t = np.clip(.16 * X + .84 * Y, 0, 1)
    t = (t * t * (3 - 2 * t))[..., None]
    base = a * (1 - t) + b * t
    # trường sáng: quầng trắng trên trái, sắc ấm dội lên từ đáy
    tl = np.clip(1 - np.hypot(X - .20, Y + .06) / .86, 0, 1) ** 1.7
    br = np.clip(1 - np.hypot(X - .74, Y - 1.10) / .74, 0, 1) ** 1.6
    bounce = np.clip(mix(a, np.float32([1, 1, 1]), .30) * 1.04, 0, 1)
    k = .34 if not dark else .20
    base = mix(base, np.float32([1, 1, 1]), (tl * (k if not light else .75))[..., None])
    base = mix(base, bounce, (br * (.50 if not dark else .22))[..., None])
    out[..., :3] = out[..., :3] * (1 - TILE[..., None]) + base * TILE[..., None]
    out[..., 3] = out[..., 3] * (1 - TILE) + TILE
    return out


def finish(out, light=False):
    # vệt sáng cong ở nửa trên rồi viền phát sáng
    glow = contour(TILE, S * .040, S * .017, .62, .08, .46)
    rim = contour(TILE, S * .0075, 0)
    if light:
        edge = np.clip(TILE - ero(TILE, S * .005), 0, 1)
        over(out, np.float32([.62, .69, .80]), edge * .42)
        over(out, np.float32([1, 1, 1]), rim * .8)
    else:
        over(out, np.float32([1, 1, 1]), glow * .62)
        over(out, np.float32([1, 1, 1]), rim)
    return out


def glyph(layers, c1, c2, scale=GLYPH, light=False):
    """layers: danh sách (kiểu, dữ liệu). P=kính đặc, S=kính mờ, K=khoét, C=khoét kèm khe hở quanh hình, A:#hex=màu, M=mặt nạ sẵn (rgb, mask), L=logo gốc (tên, màu) giữ đúng màu."""
    g = np.zeros((S, S, 4), np.float32)
    a, b = hexc(c1), hexc(c2)
    white = np.float32([1, 1, 1])
    for kind, data in layers:
        if kind == "L":
            side = int(round((S - 2 * PAD) * scale)) // 2 * 2
            o = (S - side) // 2
            rgb, m = logo.art(*data, side)
            over(g[o:o + side, o:o + side], rgb, m)
            continue
        if kind == "M":
            rgb, m = data
            side = int(round((S - 2 * PAD) * scale))
            m = cv2.resize(m, (side, side), interpolation=cv2.INTER_AREA)
            full = np.zeros((S, S), np.float32)
            o = (S - side) // 2
            full[o:o + side, o:o + side] = m
            m = full
        else:
            m = raster(data, scale)
        if m.max() <= .2: raise ValueError("lớp rỗng: " + str(data)[:80])
        ys = np.where(m.max(1) > .1)[0]
        ty = np.clip((yy - ys[0]) / max(1, ys[-1] - ys[0]), 0, 1)[..., None]
        if kind == "K":
            g *= (1 - m[..., None]); continue
        if kind == "C":  # đặt trước lớp S hoặc P nằm đè lên hình trắng, để hai hình không dính vào nhau
            g *= (1 - dil(m, GAP * (S - 2 * PAD) * scale / 100)[..., None]); continue
        if kind == "S":
            behind = blur(g, S * .020)
            g *= (1 - m[..., None])
            g += behind * m[..., None]
            col = mix(white, mix(a, white, .72), ty)
            al = (.60 - .24 * ty[..., 0]) * m
            over(g, col, al)
            over(g, white, contour(m, S * .0058, 0, .95, .34, .70))
            continue
        if kind == "P":
            col = mix(white, mix(white, mix(a, b, .4), .13), ty)
        elif kind == "M":
            base = np.float32(rgb) / 255
            col = mix(np.clip(base * 1.08 + .03, 0, 1), base * .95, ty)
        else:
            base = hexc(kind.split(":")[1])
            col = mix(mix(base, white, .16), base * .96, ty)
        over(g, col, m)
        if kind != "M":
            over(g, white, contour(m, S * .0045, S * .002, .55, .0, .10))
            low = np.clip(m - np.roll(m, -int(S * .006), 0), 0, 1)
            over(g, mix(b * .75, white, .18), blur(low, S * .002) * .16 * m)
    return g


def compose(t, g, c2, light=False):
    sh = np.roll(blur(g[..., 3], S * .020), int(S * .017), 0)
    over(t, hexc(c2) * (.42 if not light else .55), sh * (.40 if not light else .26) * TILE)
    al = g[..., 3:] * TILE[..., None]
    t[..., :3] = t[..., :3] * (1 - al) + g[..., :3] * TILE[..., None]
    return t


def export(img, path, q=92, size=OUT):
    """g/tile đang ở dạng màu nhân sẵn alpha: đưa về alpha thẳng rồi lưu WebP."""
    im = cv2.resize(img, (size, size), interpolation=cv2.INTER_AREA)
    a = im[..., 3:]
    rgb = np.where(a > 1e-4, im[..., :3] / np.maximum(a, 1e-4), 0).clip(0, 1)
    bgra = np.concatenate([rgb[..., ::-1], a.clip(0, 1)], -1)
    arr = (bgra * 255 + .5).astype(np.uint8)
    if path: cv2.imwrite(path, arr, [cv2.IMWRITE_WEBP_QUALITY, q])
    return arr
