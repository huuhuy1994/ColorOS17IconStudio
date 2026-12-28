"""Tách nét biểu tượng từ bộ icon v3.5 có sẵn trong repo (192px, răng cưa) thành lớp màu phẳng, viền mịn.

Không vẽ lại logo nào: mọi nét đều lấy từ chính ảnh cũ của dự án.
"""
import cv2, numpy as np, os

HERE = os.path.dirname(os.path.abspath(__file__))
LEGACY = os.path.join(HERE, "legacy")
UP = 1024  # độ phân giải mặt nạ tách ra


def load(name):
    im = cv2.imread(os.path.join(LEGACY, f"ic_app_{name}.webp"), cv2.IMREAD_UNCHANGED).astype(np.float32)
    return cv2.cvtColor(im, cv2.COLOR_BGRA2RGBA)


def background(im):
    """Khớp đa thức bậc 3 cho nền kính tối, bỏ qua vùng biểu tượng và bóng đổ."""
    h, w = im.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    x, y = (xx - w / 2) / (w / 2), (yy - h / 2) / (h / 2)
    basis = np.stack([np.ones_like(x), x, y, x * x, y * y, x * y, y ** 3, x * x * y], -1)
    r = np.maximum(abs(x), abs(y))
    ok = (r > .62) & (r < .80) & (np.hypot(x, y) < 1.02)
    out = np.zeros((h, w, 3), np.float32)
    for c in range(3):
        coef, *_ = np.linalg.lstsq(basis[ok], im[..., c][ok], rcond=None)
        out[..., c] = basis @ coef
    return out


SMOOTH = [1.0]  # độ mượt đường viền, tính theo pixel ảnh gốc


def smooth_up(mask, sharp=2.6):
    """Phóng to mặt nạ rồi làm nét lại: hết răng cưa, giữ góc."""
    m = cv2.GaussianBlur(mask.astype(np.float32), (0, 0), .62)
    big = cv2.resize(m, (UP, UP), interpolation=cv2.INTER_CUBIC)
    big = cv2.GaussianBlur(big, (0, 0), SMOOTH[0] * UP / 192)
    k = UP / 192 / sharp
    return np.clip((big - .5) * k * 2.2 + .5, 0, 1)


def crop_norm(masks, pad=0):
    """Cắt theo khung bao chung rồi đưa về ô vuông 0..1 (trả về danh sách mặt nạ cùng khung)."""
    union = np.max(np.stack(masks), 0)
    ys, xs = np.where(union > .5)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    s = max(x1 - x0, y1 - y0) + pad * 2
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    M = np.float32([[UP / s, 0, UP / 2 - cx * UP / s], [0, UP / s, UP / 2 - cy * UP / s]])
    return [cv2.warpAffine(m, M, (UP, UP), flags=cv2.INTER_CUBIC).clip(0, 1) for m in masks]


def solid_mask(im):
    bg = background(im)
    d = im[..., :3] - bg
    lum = d @ np.float32([.299, .587, .114])
    sat = im[..., :3].max(-1) - im[..., :3].min(-1)
    bsat = bg.max(-1) - bg.min(-1)
    m = ((np.abs(d).max(-1) > 34) & ((lum > 6) | (sat - bsat > 34))).astype(np.uint8)
    h, w = m.shape
    yy, xx = np.mgrid[0:h, 0:w]
    m[(np.maximum(abs(xx - w / 2), abs(yy - h / 2)) > w * .345)] = 0
    n, lab, st, _ = cv2.connectedComponentsWithStats(m, connectivity=8)
    for i in range(1, n):
        if st[i, 4] < 14:
            m[lab == i] = 0
    return m.astype(np.float32)


def regions(name, k):
    """Trả về [(rgb, mask)] theo k màu phẳng, cùng khung chuẩn hoá."""
    im = load(name)
    m = solid_mask(im)
    px = im[..., :3][m > 0]
    # gom cụm theo sắc độ, giảm ảnh hưởng của vát sáng/tối
    lab = cv2.cvtColor((px[None] / 255).astype(np.float32), cv2.COLOR_RGB2LAB)[0]
    feat = lab * np.float32([.45, 1, 1])
    cv2.setRNGSeed(7)
    _, lb, _ = cv2.kmeans(feat, k, None, (3, 60, .1), 8, cv2.KMEANS_PP_CENTERS)
    lbl = np.full(m.shape, -1, np.int32)
    lbl[m > 0] = lb[:, 0]
    # lọc đa số 3x3 để bỏ nhiễu ở mép giữa hai màu
    votes = np.stack([cv2.blur((lbl == i).astype(np.float32), (3, 3)) for i in range(k)])
    lbl = np.where(m > 0, votes.argmax(0), -1)
    out, masks = [], [smooth_up(m)]
    for i in range(k):
        reg = lbl == i
        if reg.sum() < 12:
            continue
        core = cv2.erode(reg.astype(np.uint8), np.ones((3, 3), np.uint8)) > 0
        src = im[..., :3][core if core.sum() > 20 else reg]
        out.append((np.median(src, 0), reg.sum()))
        masks.append(smooth_up(reg.astype(np.float32)))
    masks = crop_norm(masks)
    return masks[0], [(c, mk) for (c, _), mk in zip(out, masks[1:])]


def inner_white(name, thr=.5):
    """Phần nét trắng nằm trong huy hiệu màu; trả về (huy hiệu, nét trắng, màu huy hiệu)."""
    im = load(name)
    m = solid_mask(im)
    rgb = im[..., :3]
    mn = rgb.min(-1)
    sat = rgb.max(-1) - mn
    ref = np.median(rgb[(m > 0) & (sat > np.percentile(sat[m > 0], 55))], 0)
    axis = np.float32([250, 250, 250]) - ref
    t = ((rgb - ref) @ axis / (axis @ axis)).clip(0, 1) * m
    big = smooth_up(m)
    tt = cv2.resize(t, (UP, UP), interpolation=cv2.INTER_CUBIC)
    tt = cv2.GaussianBlur(tt, (0, 0), UP / 192 * .5)
    white = np.clip((tt - thr) * 4.2 + .5, 0, 1)
    return big, white * big, ref
