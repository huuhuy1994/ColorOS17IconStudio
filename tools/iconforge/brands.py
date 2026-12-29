"""Icon thương hiệu, ba nguồn nét:

- "logo": tệp SVG gốc trong logos/ (xem logos/NGUON.md), giữ đúng màu chính hãng.
- "draw": hình chức năng tự vẽ trong DRAWN, không mang dấu hiệu nào của hãng, dùng khi hãng cấm dùng logo hoặc chưa có tệp logo.
- các kiểu còn lại: nét có sẵn của bản v3.5 trong repo, chỉ đổi nền kính và làm mịn viền.
"""
import functools
import legacy_extract as X
from catalog import GG, AI, SOC, FIN, SHOP, UTIL, FUN, CART
from forge import GLYPH
from motifs import *

# khoá: (nhãn, nhóm, màu trên, màu dưới, nền, cách tách, tham số, tỉ lệ); với "logo", tham số là màu chính hãng cho tệp một màu
W1, W2 = "#FFFFFF", "#E3EAF5"
D1, D2 = "#465066", "#10141E"
BRANDS = {
    "facebook": ("Facebook", SOC, "#5FA8FF", "#0F5FE6", "color", "inner", 1.0, .60),
    "messenger": ("Messenger", SOC, W1, W2, "light", "logo", "#0866FF", .62),
    "zalo": ("Zalo", SOC, "#4F9BFF", "#0A56E8", "color", "inner", .55, .66),
    "telegram": ("Telegram", SOC, "#6CCBFA", "#1787D8", "color", "inner", 1.0, .54),
    "tiktok": ("TikTok", SOC, D1, D2, "dark", "logo", None, .60),
    "pinterest": ("Pinterest", SOC, "#FF6B78", "#C70A2B", "color", "inner", .8, .50),
    "zoom": ("Zoom", SOC, "#6FB2FF", "#1B63F0", "color", "inner", .55, .68),
    "gmail": ("Gmail", GG, W1, W2, "light", "logo", None, .64),
    "chrome": ("Chrome", GG, W1, W2, "light", "cut", 5, .64),
    "google_g": ("Google", GG, W1, W2, "light", "cut", 4, .58),
    "google_one": ("Google One", GG, W1, W2, "light", "cut", 3, .58),
    "google_photos": ("Google Photos", GG, W1, W2, "light", "logo", None, .62),
    "maps": ("Google Maps", GG, W1, W2, "light", "logo", None, .64),
    "playstore": ("Google Play", GG, W1, W2, "light", "cut", 4, .58),
    "drive": ("Google Drive", GG, W1, W2, "light", "cut", 3, .62),
    "gemini": ("Gemini", AI, W1, W2, "light", "logo", None, .66),
    "youtube": ("YouTube", FUN, W1, W2, "light", "logo", "#FF0033", .66),
    "yt_studio": ("YouTube Studio", FUN, "#FF7C86", "#C9133A", "color", "inner", .9, .60),
    "spotify": ("Spotify", FUN, "#53E08A", "#0E9E4A", "color", "inner", 1.0, .62),
    "github": ("GitHub", UTIL, D1, D2, "dark", "logo", "#FFFFFF", .62),
    "chatgpt": ("ChatGPT", AI, D1, D2, "dark", "logo", "#FFFFFF", .64),
    "claude": ("Claude", AI, "#EDA184", "#C55A36", "color", "mono", 1.1, .64),
    "grok": ("Grok", AI, D1, D2, "dark", "mono", 1.1, .60),
    "perplexity": ("Perplexity", AI, D1, D2, "dark", "logo", "#FFFFFF", .64),
    "deepseek": ("DeepSeek", AI, W1, W2, "light", "logo", None, .68),
    "poe": ("Poe", AI, "#B48BFF", "#6231DC", "color", "inner", .6, .62),
    "photoshop": ("Photoshop", AI, "#3E9BE8", "#0B2E5C", "color", "draw", None, GLYPH),
    "lightroom": ("Lightroom", AI, "#4CD4D2", "#08657E", "color", "draw", None, GLYPH),
    "ps_express": ("Photoshop Express", AI, "#66C2FC", "#1268D6", "color", "draw", None, GLYPH),
    "adobe_express": ("Adobe Express", AI, "#C68BFF", "#4A1C9E", "color", "draw", None, GLYPH),
    "shopee": ("Shopee", SHOP, "#FF9A72", "#EB4321", "color", "logo", "#FFFFFF", .62),
    "lazada": ("Lazada", SHOP, "#FF8FB0", "#4A2BD8", "color", "draw", None, GLYPH),
    "grab": ("Grab", SHOP, "#52DC8E", "#07964A", "color", "inner", .55, .70),
    "momo": ("MoMo", FIN, "#E57ABF", "#A5106E", "color", "inner", .55, .50),
    "vcb": ("Vietcombank", FIN, "#6FDA8C", "#0A7A40", "color", "mono", 1.1, .56),
    "mbbank": ("MB Bank", FIN, "#6A9DFF", "#1436A6", "color", "draw", None, GLYPH),
}

_SHEET = lambda y: f'<g transform="translate(50 {y}) scale(.92 .552) rotate(45) translate(-50 -50)">{r(14, 14, 72, 72, 10)}</g>'
_COIN, _SALE = c(83, 63, 16), c(77, 25, 20)
DRAWN = {
    # các lớp ảnh xếp chồng
    "photoshop": [("P", _SHEET(72)), ("C", _SHEET(52)), ("S", _SHEET(52)), ("C", _SHEET(30)), ("P", _SHEET(30))],
    # mặt trời nửa sáng nửa mờ trên thanh kéo độ sáng
    "lightroom": [("P", "".join(rot(45 * i, l("M50 9V3", 7.5), 50, 37) for i in range(8)) + p("M50 18A19 19 0 0 0 50 56Z", 2)),
                  ("S", p("M50 18A19 19 0 0 1 50 56Z", 2)), ("P", l("M10 88H90", 7.5)), ("K", c(66, 88, 12)), ("P", c(66, 88, 8.5))],
    # khung cắt ảnh và tia chớp: sửa nhanh
    "ps_express": [("S", r(27, 27, 46, 46, 4)), ("P", l("M27 5V73H95M5 27H73V95", 9.5)), ("P", bolt(50, 50, .42))],
    # thước và bút chì bắt chéo
    "adobe_express": [("P", rot(45, r(38, -2, 24, 104, 6))), ("K", rot(45, l("M38 14H48M38 28H44M38 72H44M38 86H48", 4.5))),
                      ("C", rot(-45, r(41, 2, 18, 62, 4) + p("M41 72H59L50 92Z", 2))), ("S", rot(-45, r(40.5, -2, 19, 72, 5))),
                      ("A:#FFD24A", rot(-45, p("M41 74H59L50 96Z", 3)))],
    # điện thoại có xe hàng và nhãn giảm giá
    "lazada": [("P", r(11, 4, 60, 92, 15)), ("K", at(CART, 41, 62, .50) + l("M32 15H44", 4.5)), ("C", _SALE), ("S", _SALE),
               ("P", l("M70 32L84 18", 4.5) + c(70.5, 19.5, 3.8) + c(83.5, 30.5, 3.8))],
    # két sắt và đồng xu
    "mbbank": [("P", SAFE), ("K", c(45, 46, 26)), ("S", c(45, 46, 22)),
               ("P", c(45, 46, 6.5) + "".join(rot(45 + 90 * i, l("M45 46V33", 5) + c(45, 31.5, 4.2), 45, 46) for i in range(4))),
               ("C", _COIN), ("A:#FFD24A", _COIN), ("K", l("M83 56V70", 4.5))],
}


CUT = {"chrome": 2.6, "google_g": 1.5, "playstore": 1.1}  # độ mượt riêng

# hình khối: dò biên thành đường cong; còn lại (chữ, nét mảnh) giữ cách làm mượt cũ
TRACED = set("spotify telegram chrome drive claude playstore grok google_g google_one pinterest vcb yt_studio".split())
MEDIAN = {"chrome": 7, "drive": 5, "spotify": 5, "telegram": 5}


@functools.lru_cache(4)
def brand_layers(key):
    label, cat, c1, c2, kind, how, arg, scale = BRANDS[key]
    if how == "logo": return label, cat, c1, c2, kind, [("L", (key, arg))], scale
    if how == "draw": return label, cat, c1, c2, kind, DRAWN[key], scale
    X.SMOOTH[0] = arg if how != "cut" else CUT.get(key, 1.2)
    X.TRACE[0] = key in TRACED
    X.MEDIAN[0] = MEDIAN.get(key, 0)
    white = (255, 255, 255)
    if how == "cut":
        u, regs = X.regions(key, arg)
        regs = sorted(regs, key=lambda t: -t[1].sum())
        layers = [("M", (rgb, m)) for rgb, m in regs]
    elif how == "mono":
        u, _ = X.regions(key, 1); layers = [("M", (white, u))]
    else:
        _, w, _ = X.inner_white(key)
        layers = [("M", (white, X.crop_norm([w])[0]))]
    return label, cat, c1, c2, kind, layers, scale
