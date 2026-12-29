"""Icon thương hiệu, hai nguồn nét:

- "logo": tệp SVG gốc trong logos/ (xem logos/NGUON.md), giữ đúng màu chính hãng.
- các kiểu còn lại: nét có sẵn của bản v3.5 trong repo, chỉ đổi nền kính và làm mịn viền.
"""
import functools
import legacy_extract as X
from catalog import GG, AI, SOC, FIN, SHOP, UTIL, FUN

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
    "photoshop": ("Photoshop", AI, "#3E9BE8", "#0B2E5C", "color", "innerdark", .6, .46),
    "lightroom": ("Lightroom", AI, "#4DB6E8", "#0A3A5C", "color", "mono", .8, .62),
    "ps_express": ("Photoshop Express", AI, "#4AA8F0", "#143A80", "color", "mono", .7, .62),
    "adobe_express": ("Adobe Express", AI, "#C68BFF", "#4A1C9E", "color", "mono", .7, .62),
    "shopee": ("Shopee", SHOP, "#FF9A72", "#EB4321", "color", "logo", "#FFFFFF", .62),
    "lazada": ("Lazada", SHOP, "#FF8FB0", "#4A2BD8", "color", "invert", .7, .66),
    "grab": ("Grab", SHOP, "#52DC8E", "#07964A", "color", "inner", .55, .70),
    "momo": ("MoMo", FIN, "#E57ABF", "#A5106E", "color", "inner", .55, .50),
    "vcb": ("Vietcombank", FIN, "#6FDA8C", "#0A7A40", "color", "mono", 1.1, .56),
    "mbbank": ("MB Bank", FIN, W1, W2, "light", "cut", 2, .58),
}


CUT = {"chrome": 2.6, "google_g": 1.5, "mbbank": .9, "playstore": 1.1}  # độ mượt riêng

# hình khối: dò biên thành đường cong; còn lại (chữ, nét mảnh) giữ cách làm mượt cũ
TRACED = set("spotify telegram chrome drive claude playstore grok google_g google_one pinterest vcb yt_studio mbbank photoshop lightroom ps_express adobe_express".split())
MEDIAN = {"chrome": 7, "drive": 5, "spotify": 5, "telegram": 5}


@functools.lru_cache(4)
def brand_layers(key):
    label, cat, c1, c2, kind, how, arg, scale = BRANDS[key]
    if how == "logo": return label, cat, c1, c2, kind, [("L", (key, arg))], scale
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
    elif how == "innerdark":
        _, regs = X.regions(key, 2)
        t = min(regs, key=lambda t: t[1].sum()); layers = [("M", (white, X.crop_norm([t[1]])[0]))]
    else:
        b, w, _ = X.inner_white(key, body_trace=how == "invert")
        if how == "invert": w = w * X.cv2.erode(b, X.np.ones((31, 31), X.np.uint8))  # bỏ vệt sáng sát mép
        layers = ([("M", (white, X.crop_norm([w])[0]))] if how == "inner"
                  else [("M", (white, X.crop_norm([b * (1 - w), b])[0]))])
    return label, cat, c1, c2, kind, layers, scale
