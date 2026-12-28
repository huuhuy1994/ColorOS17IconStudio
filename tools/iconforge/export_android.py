"""Xuất toàn bộ tài nguyên Android từ bộ dựng icon. Chạy: python3 export_android.py"""
import os, re, json, sys, glob
from concurrent.futures import ProcessPoolExecutor
import numpy as np, cv2
import xml.sax.saxutils as sx
import forge as F
from shapes import *
from catalog import FN
from brands import BRANDS
from build import make

HERE = os.path.dirname(os.path.abspath(__file__))
MAIN = os.path.join(HERE, "../../app/src/main")
OUT = os.path.join(MAIN, "res/drawable-nodpi")
HEAD_RED = "#FF5A50"


def calendar_layers(day):
    if day == 0:  # ảnh tĩnh: lưới ngày, không in số để không bao giờ sai ngày
        dots = [(23 + c_ * 18, 45.5 + r_ * 16.5, c_, r_) for r_ in range(3) for c_ in range(4)]
        return [("A:" + HEAD_RED, r(0, 0, 100, 29)), ("P", c(33, 15, 4.6) + c(67, 15, 4.6)),
                ("A:#8494AD", "".join(c(x, y, 4) for x, y, a, b in dots if (a, b) != (2, 1))), ("A:" + HEAD_RED, c(59, 62, 6.4))]
    return [("A:" + HEAD_RED, r(0, 0, 100, 29)),
            ("P", c(33, 15, 4.6) + c(67, 15, 4.6)),
            ("A:#1E2A3D", txt(str(day), 47, 50, 80, 700, -1.5))]


def make_calendar(day):
    t = F.tile("#FFFFFF", "#E3EAF5", light=True)
    g = F.glyph(calendar_layers(day), "#FFFFFF", "#E3EAF5", 1.0, True)
    t = F.compose(t, g, "#C6D2E4", True)
    full = F.finish(t, True)
    if day == 0: F.export(full, os.path.join(OUT, "ic_app_google_calendar.webp"))
    else: F.export(full, os.path.join(OUT, f"ic_calendar_{day}.webp"), 90, 240)
    return day


def one(key):
    res = make(key)
    if res is None: return key
    _, full, g = res
    F.export(full, os.path.join(OUT, f"ic_app_{key}.webp"))
    F.export(g, os.path.join(OUT, f"gl_{key}.webp"), 86)
    return key


def fallback_layers():
    """iconback/iconmask/iconupon cho ứng dụng chưa có trong gói: giữ logo thật, thêm khung kính."""
    F.export(F.tile("#FFFFFF", "#DDE6F3", light=True), os.path.join(OUT, "iconback.webp"))
    m = np.zeros((F.S, F.S, 4), np.float32); m[..., 3] = 1 - F.TILE
    F.export(m, os.path.join(OUT, "iconmask.webp"), 100)
    u = np.zeros((F.S, F.S, 4), np.float32)
    tl = np.clip(1 - np.hypot(F.X - .20, F.Y + .06) / .86, 0, 1) ** 1.7
    F.over(u, np.float32([1, 1, 1]), tl * .16 * F.TILE)
    F.over(u, np.float32([1, 1, 1]), F.contour(F.TILE, F.S * .040, F.S * .017, .62, .08, .46) * .55)
    F.over(u, np.float32([1, 1, 1]), F.contour(F.TILE, F.S * .0075, 0))
    F.export(u, os.path.join(OUT, "iconupon.webp"), 96)


# Gói -> icon cho máy có tên Activity khác bản đã ghi nhận
EXTRA_PACKAGES = {
    "calendar": ["com.coloros.calendar", "com.oplus.calendar", "com.android.calendar"],
    "notes": ["com.coloros.note", "com.nearme.note", "com.oneplus.note"],
    "music": ["com.heytap.music", "com.oppo.music", "com.allsaints.music", "com.nearme.music"],
    "video": ["com.coloros.video", "com.heytap.yoli", "com.oplus.video"],
    "compass": ["com.coloros.compass2", "com.coloros.compass", "net.oneplus.compass"],
    "theme": ["com.heytap.themestore", "com.nearme.themestore", "com.oplus.themestore"],
    "radio": ["com.caf.fmradio", "com.android.fmradio", "com.coloros.fmradio"],
    "email": ["com.android.email", "com.coloros.email", "com.microsoft.office.outlook"],
    "health": ["com.heytap.health", "com.heytap.health.international", "com.google.android.apps.healthdata"],
    "fitness": ["com.google.android.apps.fitness"],
    "store": ["com.oppo.store", "com.heytap.store", "com.oneplus.store"],
    "security": ["com.coloros.securepay", "com.oplus.safecenter", "com.coloros.safecenter"],
    "lightning_ai": ["com.oplus.aiunit", "com.microsoft.copilot"],
    "clock": ["com.oplus.alarmclock", "com.google.android.deskclock", "com.android.deskclock", "com.oneplus.deskclock"],
    "calculator": ["com.oneplus.calculator", "com.google.android.calculator", "com.android.calculator2"],
    "camera": ["com.oppo.camera", "com.android.camera", "com.android.camera2"], "gallery": ["com.oneplus.gallery", "com.oppo.gallery3d"],
    "weather": ["net.oneplus.weather", "com.coloros.weather.service"], "files": ["com.oneplus.filemanager"],
    "messages": ["com.google.android.apps.messaging", "com.oneplus.mms"],
    "recorder": ["com.oneplus.soundrecorder"], "browser": ["com.android.browser", "com.coloros.browser"],
    "android_files": ["com.google.android.documentsui", "com.google.android.apps.nbu.files"],
    "oplus_docs": ["com.google.android.apps.docs.editors.docs"], "sotay_ai": ["com.google.android.keep"],
}


def mapping():
    src = os.path.join(HERE, "legacy", "appfilter.xml")
    comps = re.findall(r'component="ComponentInfo\{([^}]+)\}" drawable="ic_app_([a-z0-9_]+)"', open(src, encoding="utf8").read())
    seen, out = set(), []
    for comp, key in comps:
        if comp not in seen:
            seen.add(comp); out.append((comp, key))
    for comp, key in [("com.coloros.calendar/com.android.calendar.AllInOneActivity", "calendar"),
                      ("com.coloros.note/com.nearme.note.main.MainActivity", "notes"),
                      ("com.heytap.themestore/com.nearme.themespace.activities.ThemeActivity", "theme"),
                      ("com.google.android.deskclock/com.android.deskclock.DeskClock", "clock"),
                      ("com.google.android.calculator/com.android.calculator2.Calculator", "calculator"),
                      ("com.google.android.apps.messaging/com.google.android.apps.messaging.ui.ConversationListActivity", "messages"),
                      ("com.google.android.apps.fitness/com.google.android.apps.fitness.welcome.WelcomeActivity", "fitness")]:
        if comp not in seen: seen.add(comp); out.append((comp, key))
    return out


def write_xml():
    maps = mapping()
    keys = list(FN) + list(BRANDS)
    assert not [k for _, k in maps if k not in keys], [k for _, k in maps if k not in keys]
    L = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>",
         "    <!-- Sinh tự động bởi tools/iconforge/export_android.py. Đừng sửa tay. -->",
         '    <iconback img1="iconback" />', '    <iconmask img1="iconmask" />', '    <iconupon img1="iconupon" />',
         '    <scale factor="1.0" />', ""]
    for comp, k in maps:
        L.append(f'    <item component="ComponentInfo{{{sx.escape(comp)}}}" drawable="ic_app_{k}" />')
    for comp in ("com.google.android.calendar/com.android.calendar.AllInOneActivity", "com.coloros.calendar/com.android.calendar.AllInOneActivity"):
        L.append(f'    <calendar component="ComponentInfo{{{comp}}}" prefix="ic_calendar_" />')
    L.append("</resources>\n")
    af = "\n".join(L)
    cats = {}
    info = {k: (v[0], v[1]) for k, v in FN.items()} | {k: (v[0], v[1]) for k, v in BRANDS.items()}
    for k in keys: cats.setdefault(info[k][1], []).append(k)
    D = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", "    <version>40</version>"]
    for cat, ks in cats.items():
        D.append(f'    <category title="{sx.escape(cat)}" />')
        D += [f'    <item drawable="ic_app_{k}" />' for k in ks]
    D.append("</resources>\n")
    dr = "\n".join(D)
    for d in ("assets", "res/xml"):
        open(os.path.join(MAIN, d, "appfilter.xml"), "w", encoding="utf8").write(af)
        open(os.path.join(MAIN, d, "drawable.xml"), "w", encoding="utf8").write(dr)
    A = ['<?xml version="1.0" encoding="utf-8"?>',
         '<resources xmlns:tools="http://schemas.android.com/tools" tools:ignore="MissingTranslation">',
         '    <string-array name="icon_pack" translatable="false">']
    A += [f"        <item>ic_app_{k}</item>" for k in keys] + ["    </string-array>", "</resources>\n"]
    open(os.path.join(MAIN, "res/values/icon_pack.xml"), "w", encoding="utf8").write("\n".join(A))
    bypkg = {}
    for comp, k in maps: bypkg.setdefault(k, []).append(comp.split("/")[0])
    cat = []
    for k in keys:
        if k in FN: label, ct, c1, c2, _ = FN[k]; tone = "light" if k == "google_calendar" else "color"
        else: label, ct, c1, c2, tone = BRANDS[k][:5]
        pk = sorted(set(bypkg.get(k, []) + EXTRA_PACKAGES.get(k, [])))
        cat.append(dict(k=k, n=label, c=ct, a=c1, b=c2, t=tone, brand=k in BRANDS, pk=pk))
    json.dump(cat, open(os.path.join(MAIN, "assets/catalog.json"), "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    return len(maps), len(keys)


def launcher_icon():
    """Icon của chính ứng dụng: lớp trước cho adaptive icon và ảnh cho Android cũ."""
    label, ct, c1, c2, layers = FN["slate_studio"]
    g = F.glyph(layers, c1, c2, .47)
    sh = np.roll(F.blur(g[..., 3], F.S * .014), int(F.S * .012), 0)
    base = np.zeros_like(g); F.over(base, F.hexc(c2) * .4, sh * .35)
    base = base * (1 - g[..., 3:]) + g
    F.export(base, os.path.join(OUT, "ic_launcher_fg.webp"), 95, 432)
    _, full, _ = make("slate_studio")
    for d, s in dict(mdpi=48, hdpi=72, xhdpi=96, xxhdpi=144, xxxhdpi=192).items():
        for f in glob.glob(os.path.join(MAIN, f"res/mipmap-{d}/*")): os.remove(f)
        for n in ("ic_launcher", "ic_launcher_round"):
            F.export(full, os.path.join(MAIN, f"res/mipmap-{d}/{n}.webp"), 95, s)


if __name__ == "__main__":
    for f in glob.glob(os.path.join(OUT, "*.webp")): os.remove(f)
    with ProcessPoolExecutor(2) as ex:
        n = len(list(ex.map(one, [k for k in list(FN) + list(BRANDS)], chunksize=4)))
        list(ex.map(make_calendar, range(0, 32), chunksize=4))
    fallback_layers(); launcher_icon()
    print("icons", n, "map/keys", write_xml())
