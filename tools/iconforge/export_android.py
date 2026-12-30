"""Xuất toàn bộ tài nguyên Android từ bộ dựng icon. Chạy: python3 export_android.py"""
import os, re, json, sys, glob
from concurrent.futures import ProcessPoolExecutor
import numpy as np, cv2
import xml.sax.saxutils as sx
import forge as F
from shapes import *
from catalog import FN, SYS
import market  # nạp icon thị trường vào FN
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
    "email": ["com.android.email", "com.coloros.email"],
    "health": ["com.heytap.health", "com.heytap.health.international"],
    "fitness": ["com.google.android.apps.fitness"],
    "store": ["com.oppo.store", "com.heytap.store", "com.oneplus.store"],
    "security": ["com.coloros.securepay", "com.oplus.safecenter", "com.coloros.safecenter"],
    "lightning_ai": ["com.oplus.aiunit", "com.oplus.aiassistant"],
    "clock": ["com.oplus.alarmclock", "com.android.deskclock", "com.oneplus.deskclock"],
    "calculator": ["com.oneplus.calculator", "com.google.android.calculator", "com.android.calculator2"],
    "camera": ["com.oppo.camera", "com.android.camera", "com.android.camera2"], "gallery": ["com.oneplus.gallery", "com.oppo.gallery3d"],
    "weather": ["net.oneplus.weather", "com.coloros.weather.service"], "files": ["com.oneplus.filemanager"],
    "messages": ["com.oneplus.mms"],
    "recorder": ["com.oneplus.soundrecorder"], "browser": ["com.android.browser", "com.coloros.browser"],
    "android_files": ["com.google.android.documentsui"],
}

# Ứng dụng hệ thống của các hãng khác, để gói dùng được trên mọi máy Android
SYSTEM_PACKAGES = {k: v.split() for k, v in {
    "phone": "com.samsung.android.dialer com.android.dialer com.oneplus.dialer com.oplus.dialer com.motorola.dialer",
    "contacts": "com.samsung.android.app.contacts com.samsung.android.contacts com.oneplus.contacts com.huawei.contacts com.hihonor.contacts",
    "messages": "com.samsung.android.messaging com.android.mms com.transsion.smartmessage",
    "camera": "com.sec.android.app.camera com.huawei.camera com.hihonor.camera com.oplus.camera com.oneplus.camera com.asus.camera com.lge.camera com.nothing.camera com.motorola.camera3 com.motorola.camera5 com.transsion.camera",
    "gallery": "com.sec.android.gallery3d com.miui.gallery com.huawei.photos com.hihonor.photos com.android.gallery3d com.asus.gallery com.nothing.gallery com.motorola.cn.gallery",
    "clock": "com.sec.android.app.clockpackage com.huawei.deskclock com.hihonor.deskclock com.android.BBKClock com.transsion.deskclock com.asus.deskclock com.lge.clock com.miui.deskclock",
    "calculator": "com.sec.android.app.popupcalculator com.miui.calculator com.huawei.calculator com.hihonor.calculator com.vivo.calculator com.android.bbkcalculator com.transsion.calculator com.asus.calculator",
    "calendar": "com.samsung.android.calendar com.xiaomi.calendar com.huawei.calendar com.hihonor.calendar com.bbk.calendar com.transsion.calendar com.asus.calendar com.oneplus.calendar",
    "notes": "com.samsung.android.app.notes com.miui.notes com.huawei.notepad com.hihonor.notepad com.android.notes com.android.notepads com.transsion.notebook",
    "files": "com.sec.android.app.myfiles com.mi.android.globalFileexplorer com.android.fileexplorer com.huawei.filemanager com.hihonor.filemanager com.android.filemanager com.transsion.filemanagerx com.asus.filemanager",
    "weather": "com.sec.android.daemonapp com.miui.weather2 com.huawei.android.totemweather com.hihonor.android.totemweather com.transsion.weathers com.nothing.weather com.vivo.weather",
    "browser": "com.huawei.browser com.vivo.browser com.heytap.browser com.mi.globalbrowser",
    "recorder": "com.sec.android.app.voicenote com.android.soundrecorder com.huawei.soundrecorder com.hihonor.soundrecorder com.android.bbksoundrecorder com.nothing.soundrecorder com.motorola.audiorecorder",
    "music": "com.sec.android.app.music com.miui.player com.huawei.music com.hihonor.hnmusicplayer com.android.music com.android.bbkmusic",
    "video": "com.samsung.android.video com.miui.videoplayer com.miui.video com.android.VideoPlayer",
    "compass": "com.miui.compass com.huawei.compass com.hihonor.compass com.vivo.compass com.transsion.compass",
    "theme": "com.samsung.android.themestore com.miui.themestore com.android.thememanager com.huawei.android.thememanager",
    "appmarket": "com.sec.android.app.samsungapps com.xiaomi.market com.hihonor.appmarket com.vivo.appstore",
    "email": "com.samsung.android.email.provider com.huawei.email com.hihonor.email com.motorola.email",
    "flashlight": "com.asus.flashlight com.htc.flashlight com.odm.flashlight com.sprd.flashlight com.huawei.HwMultiScreenShot com.hihonor.HnMultiScreenShot",
    "phonemanager": "com.samsung.android.lool com.miui.securitycenter com.huawei.systemmanager com.hihonor.systemmanager com.iqoo.secure com.oplus.phonemanager",
}.items()}

# Trên máy, ứng dụng tải về mặc định dùng logo thật; giữ icon vẽ sẵn cho nhóm Hệ thống và các ứng dụng dưới đây:
# ứng dụng Google thay vai ứng dụng hệ thống, và ứng dụng của chủ dự án
KEEP_DRAWN = set("gg_phone gg_contacts gg_messages gg_clock gg_recorder gg_weather gg_files gcam photos_go "
                 "lightning_ai linguaflow linguaflow_kids soluna".split())


def uses_real_logo(key):
    return key in BRANDS or (FN[key][1] != SYS and key not in KEEP_DRAWN)


# Tên màn hình khởi động lấy từ các bảng appfilter công khai (Lawnicons, Arcticons, Delta)
# và danh sách người dùng gửi yêu cầu icon của chính các bộ đó. Không thêm tên tự đoán: sai tên thì icon không hiện.
KNOWN = json.load(open(os.path.join(HERE, "components.json"), encoding="utf8"))
# Tên màn hình lấy từ chính máy và mã nguồn của chủ dự án
OWN = [("com.example.coloros17dialer/com.example.coloros17dialer.LauncherSlateGlass", "dialer17"),
       ("com.example.coloros17dialer/com.example.coloros17dialer.LauncherEmeraldGlass", "dialer17"),
       ("com.example.coloros17dialer/com.example.coloros17dialer.LauncherCrystalGlass", "dialer17"),
       ("com.linguaflow.app/com.linguaflow.app.MainAliasFresh", "linguaflow_kids"),
       ("com.linguaflow.app/com.linguaflow.app.MainAliasCeramic", "linguaflow_kids"),
       ("com.linguaflow.app/com.linguaflow.app.MainAliasSlate", "linguaflow_kids"),
       ("com.soluna.weather/com.soluna.weather.LauncherDark", "soluna"),
       ("com.soluna.weather/com.soluna.weather.LauncherFrosted", "soluna"),
       ("com.google.android.apps.tachyon/com.google.android.apps.tachyon.MainActivity", "gg_meet"),
       ("vn.nct.flow/vn.nct.flow.AppIcon_astrolabe", "nct_flow"),
       ("ai.opencode.mobilecode/ai.opencode.app.MainActivity", "opencode"),
       ("com.twitter.android/com.x.android.main.MainActivity", "x_social"),
       ("com.ss.android.ugc.aweme/com.ss.android.ugc.aweme.splash.SplashActivity", "douyin"),
       ("com.gsm.customer/com.gsm.customer.launcher.Christmas", "green_sm")]

# Đè lên bảng cũ: hai khe SIM có số riêng
OVERRIDE = {"com.android.stk/com.android.stk.OplusStkLauncherActivity1": "sim_1",
            "com.android.stk/com.android.stk.OplusStkLauncherActivity2": "sim_2"}


def pick(comp, key):
    """Một số máy gộp Điện thoại và Danh bạ vào cùng một gói: chọn icon theo tên màn hình."""
    last = comp.split("/")[1].lower().rsplit(".", 1)[-1]
    if key in ("phone", "contacts"):
        if "dialtactscontacts" in last and not re.search(r"dialpad|recent", last): return "contacts"
        return "phone" if re.search(r"dial|call|phone", last) else "contacts" if re.search(r"people|contact", last) else key
    if key == "gallery" and "camera" in last: return "camera"
    return key


def mapping():
    src = os.path.join(HERE, "legacy", "appfilter.xml")
    comps = re.findall(r'component="ComponentInfo\{([^}]+)\}" drawable="ic_app_([a-z0-9_]+)"', open(src, encoding="utf8").read())
    seen, out = set(), []
    # ứng dụng Google có icon riêng, không dùng chung với ứng dụng hệ thống
    split = {p: k for k in ("gg_contacts", "gg_phone", "gg_messages", "gg_clock") for p in market.PK[k]}
    comps = [(comp, split.get(comp.split("/")[0], key)) for comp, key in comps]
    for comp, key in comps:
        if comp not in seen:
            seen.add(comp); out.append((comp, key))
    for comp, key in [("com.coloros.calendar/com.android.calendar.AllInOneActivity", "calendar"),
                      ("com.coloros.note/com.nearme.note.main.MainActivity", "notes"),
                      ("com.heytap.themestore/com.nearme.themespace.activities.ThemeActivity", "theme"),
                      ("com.google.android.calculator/com.android.calculator2.Calculator", "calculator"),
                      ("com.google.android.apps.fitness/com.google.android.apps.fitness.welcome.WelcomeActivity", "fitness")]:
        if comp not in seen: seen.add(comp); out.append((comp, key))
    for comp, key in OWN:
        if comp not in seen: seen.add(comp); out.append((comp, key))
    # mọi tên màn hình đã biết của các gói chỉ ứng với một icon (gồm cả icon mùa lễ, bản cũ, bản mới)
    owner = {}
    for comp, key in out: owner.setdefault(comp.split("/")[0], set()).add(key)
    for src in (EXTRA_PACKAGES, SYSTEM_PACKAGES, market.PK):
        for key, pkgs in src.items():
            for p in pkgs: owner.setdefault(p, set()).add(key)
    for p, ks in owner.items():
        if ks == {"phone", "contacts"}: ks = {"contacts"}
        if len(ks) != 1: continue
        for a in KNOWN.get(p, []):
            comp, key = f"{p}/{a}", next(iter(ks))
            if comp not in seen: seen.add(comp); out.append((comp, pick(comp, key)))
    return [(comp, OVERRIDE.get(comp, key)) for comp, key in out]


def packages_of(key):
    return EXTRA_PACKAGES.get(key, []) + SYSTEM_PACKAGES.get(key, []) + market.PK.get(key, [])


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
    D = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", "    <version>41</version>"]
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
        pk = sorted(set(bypkg.get(k, []) + packages_of(k)))
        cat.append(dict(k=k, n=label, c=ct, a=c1, b=c2, t=tone, real=uses_real_logo(k), pk=pk))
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
