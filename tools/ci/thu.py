"""Chạy thử bản sửa ba lỗi trên máy ảo: chụp bản 45 trước, cài bản mới đè lên, chụp lại đúng các chỗ đó rồi thử tìm icon, logo hỏng và gói cho cả máy."""
import re, subprocess, sys, time, os, json, glob, traceback
import xml.etree.ElementTree as ET
from PIL import Image

APKS, STUBS, OUT, API = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4])
PKG = "com.example.coloros17icon.obsidian"
MAIN = f"{PKG}/com.example.coloros17icon.ui.MainActivity"
PREFS = f"/data/data/{PKG}/shared_prefs/coloros17_icon_prefs_stable.xml"
log = open(f"{OUT}/thu.log", "w")
problems, passed = [], []
seen_anr = set()
T0 = time.time()


def say(*a):
    print(f"[{time.time() - T0:5.0f}s]", *a, flush=True); print(f"[{time.time() - T0:5.0f}s]", *a, file=log, flush=True)


def bad(t): problems.append(t); say("LỖI:", t)
def ok(t): passed.append(t); say("ĐẠT:", t)
def check(cond, t, extra=""): (ok if cond else bad)(t + (f" ({extra})" if extra and not cond else ""))


def sh(cmd, timeout=90):
    for i in range(3):
        try:
            r = subprocess.run(["adb"] + (["shell", cmd] if isinstance(cmd, str) else cmd), capture_output=True, timeout=timeout)
            return (r.stdout + r.stderr).decode("utf8", "replace")
        except subprocess.TimeoutExpired:
            say("MÁY ẢO không trả lời lần", i + 1, ":", cmd); subprocess.run(["adb", "reconnect"], capture_output=True); time.sleep(8)
    problems.append(f"máy ảo không trả lời lệnh {cmd}"); return ""


def shot(name, wait=1.0, full=False):
    time.sleep(wait)
    try:
        raw = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
        open("/tmp/s.png", "wb").write(raw); im = Image.open("/tmp/s.png").convert("RGB")
        if full: im.save(f"{OUT}/{name}.jpg", quality=92)
        else: im.resize((im.width * 2 // 3, im.height * 2 // 3), Image.LANCZOS).save(f"{OUT}/{name}.jpg", quality=86)
    except Exception as e:
        say("không chụp được", name, repr(e))


def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml")
        x = subprocess.run(["adb", "exec-out", "cat", "/sdcard/u.xml"], capture_output=True, timeout=60).stdout.decode("utf8", "replace")
        sh("rm -f /sdcard/u.xml")
        try: return list(ET.fromstring(x[x.index("<?xml"):]).iter("node"))
        except Exception: time.sleep(1)
    return []


def box(n): return list(map(int, re.findall(r"-?\d+", n.get("bounds"))))
def center(n): a = box(n); return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
def rid(n): return n.get("resource-id", "").split("/")[-1]


H = 2280


def seen(n):
    """Nhìn thấy thật: không nằm sau thanh thẻ ở đáy hay ngoài màn hình."""
    b = box(n); y = (b[1] + b[3]) // 2; return b[3] > b[1] and b[2] > b[0] and H * .03 < y < H * .97 and (y < H * .845 or rid(n).startswith("tab_") or b[1] > H * .9)


def find(text, exact=False, ns=None, everywhere=False):
    for n in ns or nodes():
        if not everywhere and not seen(n): continue
        for v in (n.get("text", ""), n.get("content-desc", "")):
            if v and (v == text if exact else text.lower() in v.lower()): return n
    return None


def by_id(i, ns=None): return next((n for n in ns or nodes() if rid(n) == i), None)


def press(n, wait=1.2, long=False):
    x, y = center(n); sh(f"input swipe {x} {y} {x} {y} 900" if long else f"input tap {x} {y}"); time.sleep(wait)


def tap(text, exact=False, long=False, need=True, wait=1.2, scrolls=0, everywhere=False):
    for i in range(scrolls + 1):
        n = find(text, exact, everywhere=everywhere)
        if n is not None: break
        if i < scrolls: swipe(700)
    if n is None:
        if need: bad(f"không thấy '{text}'"); shot("thieu_" + re.sub(r"\W+", "_", text)[:30], 0)
        return False
    press(n, wait, long); return True


def swipe(dy, ms=500, y=1650): sh(f"input swipe 540 {y} 540 {y - dy} {ms}"); time.sleep(1)
def top(): [swipe(-1300, 150, 700) for _ in range(6)]


def tab(name, wait=3):
    n = by_id("tab_" + name)
    if n is None: bad("không thấy thẻ " + name); return
    press(n, wait)


def start(extra="", wait=6): r = sh(f"am start -S -W -n {MAIN} {extra}"); time.sleep(wait); return r


def health(where):
    c = sh(["logcat", "-d", "-b", "crash"])
    if "coloros17icon" in c:
        bad("ỨNG DỤNG VĂNG ở " + where); say(c[-5000:]); sh(["logcat", "-c", "-b", "crash"])
    for ln in sh(["logcat", "-d", "-b", "events", "-s", "am_anr:*"]).splitlines():
        if "am_anr" in ln and ln not in seen_anr:
            seen_anr.add(ln); (bad if "coloros17icon" in ln else say)(("ỨNG DỤNG TREO ở " if "coloros17icon" in ln else "treo của phần khác trên máy ảo: ") + where + " " + ln[-200:])


def prefs():
    x = sh(f"cat {PREFS}")
    try: return {e.get("name"): (e.text if e.tag == "string" else e.get("value") if e.tag != "set" else sorted(s.text for s in e)) for e in ET.fromstring(x[x.index("<?xml"):])}
    except Exception as e: say("không đọc được cấu hình:", x[:300]); return {}


def ver(): return re.findall(r"versionName=(\S+)", sh(f"dumpsys package {PKG}"))[:1]


def section(f):
    say("=====", f.__name__)
    try: f()
    except Exception: bad("kịch bản dừng ở " + f.__name__); say(traceback.format_exc())
    health(f.__name__)


# ---------------------------------------------------------------- cài đè

def len_tu_35():
    say(sh(["install", f"{APKS}/v35.apk"], 300).strip()); start(wait=9); shot("a1_ban35_mac_dinh"); health("bản 3.5")
    say("bản cũ", ver()); sh(f"am force-stop {PKG}")
    ov = {"com.android.chrome": {"scale": 80, "label": "Trinh duyet cua toi", "emoji": ""}, "com.android.settings": {"scale": 64, "label": "", "emoji": "S"}}
    prof = [{"id": "custom_1700000000000", "name": "Ho so cu 3.5", "presetId": "slate_glass_mono", "opacity": 70, "blur": 30, "glow": 60, "corner": 10, "scale": 70, "angle": 45, "shadow": 40, "prism": 5, "shape": "SQUIRCLE", "glyph": "ORIGINAL_BRAND"}]
    want = {"active_preset_id": "full_bleed_gloss", "corner_dp": 9, "panel_opacity_pct": 77, "light_angle_deg": 45, "glyph_scale_pct": 72, "shadow_depth_pct": 33, "app_ui_theme_mode": 1,
            "export_resolution_px": 1024, "custom_accent_hex": "#12AB89", "use_custom_accent": True, "per_app_overrides_json": json.dumps(ov), "custom_profiles_json": json.dumps(prof),
            "glass_folder_packages": "com.android.chrome,com.android.settings"}
    r = ET.Element("map")
    for k, v in want.items():
        if isinstance(v, bool): ET.SubElement(r, "boolean", name=k, value=str(v).lower())
        elif isinstance(v, int): ET.SubElement(r, "int", name=k, value=str(v))
        else: ET.SubElement(r, "string", name=k).text = v
    open("/tmp/p.xml", "w").write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n" + ET.tostring(r, encoding="unicode"))
    uid = sh(f"stat -c %u /data/data/{PKG}").strip(); sh(["push", "/tmp/p.xml", "/data/local/tmp/p.xml"])
    sh(f"mkdir -p /data/data/{PKG}/shared_prefs; cp /data/local/tmp/p.xml {PREFS}; chown -R {uid}:{uid} /data/data/{PKG}/shared_prefs; chmod 660 {PREFS}; restorecon -R /data/data/{PKG}")
    start(wait=9); shot("a2_ban35_da_chinh"); health("bản 3.5 đã chỉnh"); sh(f"am force-stop {PKG}"); before = prefs()
    say(sh(["install", "-r", f"{APKS}/moi.apk"], 300).strip()); say("bản mới", ver()); check(ver() and ver()[0].endswith(".45"), "Cài bản 45 đè lên bản 3.5.1", str(ver()))
    say(start(wait=9)); shot("a3_len_45_tu_35"); health("lên 45 từ 3.5"); after = prefs()
    so_sanh(before, after, "3.5.1", want)
    tab("more")
    for _ in range(2): swipe(1100)
    check(find("Ho so cu 3.5") is not None, "Hồ sơ lưu từ bản 3.5.1 còn hiện trong Tiện ích"); shot("a4_ho_so_cu")
    start("--es extra_open_package com.android.chrome", 5); shot("a5_chrome_ten_rieng")
    sh(f"am force-stop {PKG}"); say(sh(["uninstall", PKG]).strip())


def so_sanh(before, after, name, want):
    lost = {k: (before.get(k), after.get(k)) for k in want if before.get(k) != after.get(k)}
    say("cấu hình trước:", {k: before.get(k) for k in want}); say("cấu hình sau:", {k: after.get(k) for k in want})
    say("khoá khác nhau:", {k: (before.get(k), after.get(k)) for k in set(before) | set(after) if before.get(k) != after.get(k) and k != "known_packages"})
    check(before and after and not lost, f"Giữ nguyên {len(want)} thiết lập khi lên từ bản {name}", str(lost))


def len_tu_v4():
    say(sh(["install", f"{APKS}/v4.apk"], 300).strip()); start(wait=9); say("bản cũ", ver())
    tab("studio", 4); tap("Kính trong", wait=3); tap("Slate Glass · Trắng tinh", need=False, wait=3); shot("b1_ban40_chon_kieu")
    start("--es extra_open_package com.android.chrome", 4)
    for _ in range(2): swipe(1200)
    tap("Icon vẽ sẵn", True, need=False, scrolls=3, wait=2); shot("b2_ban40_rieng_chrome")
    tab("more"); tap("Lưu kiểu hiện tại", scrolls=3, wait=2); sh("input text 'Ho%sso%s4.0'"); time.sleep(1); tap("Lưu", True, wait=2)
    tap("1024 px", True, need=False, scrolls=2)
    health("bản 4.0"); time.sleep(2); sh("input keyevent 3"); time.sleep(2); sh(f"am force-stop {PKG}"); before = prefs()
    say(sh(["install", "-r", f"{APKS}/moi.apk"], 300).strip()); check(ver() and ver()[0].endswith(".45"), "Cài bản 45 đè lên bản 4.0", str(ver()))
    say(start(wait=9)); shot("b3_len_45_tu_40"); health("lên 45 từ 4.0"); after = prefs()
    keys = [k for k in before if k not in ("known_packages",)]
    so_sanh(before, after, "4.0", keys)
    tab("studio", 4); shot("b4_kieu_con_giu")
    sh(f"am force-stop {PKG}"); say(sh(f"pm clear {PKG}").strip())


# ---------------------------------------------------------------- xem icon trong ứng dụng

CAT = json.load(open("app/src/main/assets/catalog.json"))
ALL = [e["n"] for e in CAT]


def walk(prefix, limit=60):
    """Cuộn hết lưới, ghi tên và vị trí từng icon để đối chiếu với tệp ảnh gốc."""
    pages, got, still, last = [], [], 0, None
    for i in range(limit):
        ns = nodes(); items, ic = [], None
        for n in ns:
            if rid(n) == "icon": ic = box(n)
            elif rid(n) == "name": items.append((n.get("text", ""), ic, box(n)))
        shot(f"{prefix}_{i:02d}", .2, full=True); pages.append(items); got += [t for t, _, _ in items]
        key = [t for t, _, _ in items]
        still = still + 1 if key == last else 0; last = key
        if still >= 1: break
        swipe(1250, 1100, 1900)
    json.dump(pages, open(f"{OUT}/{prefix}.json", "w"), ensure_ascii=False)
    return got


def danh_sach_616():
    start(wait=7); shot("c0_trang_dau")
    n = by_id("coverage"); say("dòng tóm tắt:", n.get("text") if n is not None else None)
    swipe(900); got = walk("cat")
    miss = [x for x in ALL if x not in got]; extra = sorted(set(got) - set(ALL))
    check(not miss and not extra, f"Danh sách hiện đủ {len(ALL)} icon, đúng tên", f"thiếu {miss[:12]} thừa {extra[:12]}")
    check("H&M" in got and not any("amp;" in x for x in got), "Tên H&M hiện đúng")
    say("bộ nhớ sau khi cuộn hết:", sh(f"dumpsys meminfo {PKG} | grep TOTAL | head -2").strip()); top()


def tim_va_bang_icon():
    """Tìm icon rồi mở bảng; ghi cả lúc bàn phím còn mở vì nó có thể che kết quả."""
    for q, name in (("H&M", "H&M"), ("figma", "Figma")):
        start(wait=6); press(by_id("search"), 1.5); sh(f"input text '{q}'"); time.sleep(2); ns = nodes(); shot(f"c1_tim_{q[0]}")
        hit = next((x for x in ns if rid(x) == "name" and x.get("text") == name), None); say("vị trí kết quả khi bàn phím mở:", box(hit) if hit is not None else None, "| bàn phím:", re.findall(r"mInputShown=\S+", sh("dumpsys input_method"))[:1], re.findall(r"touchableRegion=\S+|contentTopInsets=\S+", sh("dumpsys input_method"))[:2])
        sh("input keyevent 4"); time.sleep(2); shot(f"c2_an_ban_phim_{q[0]}"); hit = next((x for x in nodes() if rid(x) == "name" and x.get("text") == name), None); check(hit is not None, f"Thấy kết quả {name} sau khi ẩn bàn phím"); press(hit, 3) if hit is not None else None
        shot(f"c3_bang_{q[0]}"); check(find("Gán cho một ứng dụng", everywhere=True) is not None, f"Mở được bảng của icon {name}")
        sh("input keyevent 4"); time.sleep(1)


# ---------------------------------------------------------------- logo thật

THU = [("com.google.android.youtube", "youtube"), ("com.android.chrome", "chrome"), ("com.google.android.apps.maps", "maps"), ("com.google.android.gm", "gmail"), ("com.google.android.apps.photos", "photos"),
       ("vn.com.techcombank.bb.app", "tcb"), ("com.hm.goe", "hm"), ("com.mojang.minecraftpe", "mc"), ("com.figma.mirror", "figma"), ("com.zing.zalo", "zalo"), ("com.shopee.vn", "shopee_trong_suot"),
       ("com.VCB", "vcb_mot_mau"), ("com.lazada.android", "lazada_khong_icon"), ("com.ss.android.ugc.trill", "tiktok_hong_xml"), ("com.mservice.momotransfer", "momo_hong_anh"), ("vn.thu.la", "app_la"), ("vn.thu.lahong", "app_la_hong_anh")]


def grid(name):
    pages = []
    for i in range(12):
        ns = nodes(); cur = []; ic = None
        for n in ns:
            if rid(n) == "icon": ic = box(n)
            elif rid(n) == "name": cur.append((n.get("text", ""), ic))
        shot(f"{name}_{i}", .3, full=True)
        if pages and [t for t, _ in cur] == [t for t, _ in pages[-1]]: os.remove(f"{OUT}/{name}_{i}.jpg"); break
        pages.append(cur); swipe(1250, 1100, 1900)
    json.dump(pages, open(f"{OUT}/{name}.json", "w"), ensure_ascii=False); top(); return [t for p in pages for t, _ in p]


def logo_that():
    for f in sorted(glob.glob(f"{STUBS}/*.apk")):
        r = sh(["install", f], 120).strip()
        if "Success" not in r: say("ứng dụng giả không cài được:", f, r)
    say("ứng dụng có biểu tượng trên máy:", sh("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep /").split())
    start(wait=8); tab("apps", 6); got = grid("d1_ung_dung"); say("ứng dụng hiện trong danh sách:", got); health("danh sách ứng dụng")
    check(sum(x.startswith("Thu ") for x in got) >= 12, "Đủ 12 ứng dụng giả trong danh sách, app không văng khi logo hỏng", str([x for x in got if x.startswith("Thu ")]))
    for pkg, n in THU:
        if f"package:{pkg}" not in sh(f"pm list packages {pkg}").split(): say("máy ảo không có", pkg); continue
        start(f"--es extra_open_package {pkg}", 4); shot("d2_" + n, .2); health("mở " + pkg)
    tab("more"); swipe(900)
    if tap("Dùng logo thật cho ứng dụng tải về", scrolls=2, wait=3):
        shot("d3_tat_logo_that"); tab("apps", 5); grid("d4_tat_logo"); tab("more"); top(); swipe(900); tap("Dùng logo thật cho ứng dụng tải về", scrolls=2, wait=2)
        check(prefs().get("real_logos_for_brands") == "true", "Bật tắt logo thật được")
    tab("pack")


def goi_ca_may():
    sh(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow"); start(wait=6); top()
    tap("Tạo gói icon cho cả máy", wait=2); t = time.time(); shot("e1_dang_dung", 0)
    while time.time() - t < 120 and "PackageInstallerActivity" not in sh("dumpsys activity activities | grep -m4 -i ResumedActivity"): time.sleep(1)
    say("hộp thoại cài sau", round(time.time() - t), "giây"); shot("e2_hop_thoai_cai", 2)
    (tap("Install", True, need=False, wait=12, everywhere=True) or tap("INSTALL", True, wait=12, everywhere=True)); tap("DONE", True, need=False, everywhere=True); shot("e3_ap_dung")
    path = sh("pm path com.example.coloros17icon.pack").strip(); check(path.startswith("package:"), "Tạo và cài được gói cho cả máy", path)
    if path.startswith("package:"): sh(["pull", path.split("package:")[1].splitlines()[0], f"{OUT}/pack.apk"])
    say(sh(["logcat", "-d", "-s", "IconStudio:*"])[-1500:]); start(wait=5); shot("e4_sau_khi_cai")
    check(find("Cập nhật gói icon của máy") is not None, "Nút đổi thành Cập nhật gói icon của máy")


def sau_kieu():
    """Danh sách ứng dụng thật của máy ở cả sáu kiểu kính, để tìm logo mất hình khi đổi sang một màu."""
    sh(f"am force-stop {PKG}"); x = sh(f"cat {PREFS}"); uid = sh(f"stat -c %u /data/data/{PKG}").strip()
    for i, p in enumerate(("Clear Glass", "Slate Glass · Khớp", "Slate Glass · Trắng", "Nguyên bản phủ kính", "Theo hình nền")):
        start("--es extra_open_package com.android.settings", 5); y = None
        n = find("Clear Glass"); y = center(n)[1]
        for _ in range(6):
            n = find(p)
            if n is not None and box(n)[2] - box(n)[0] > 200: break
            sh(f"input swipe 800 {y} 420 {y} 500"); time.sleep(1)
        if n is None: bad("không thấy kiểu " + p); continue
        press(n, 3); tab("apps", 6); shot(f"i{i}_a", full=True); swipe(1250, 1100, 1900); shot(f"i{i}_b", full=True); health("kiểu " + p)
    start("--es extra_open_package com.android.settings", 5); tap("Fluid Glass", wait=3)


# ---------------------------------------------------------------- các màn còn lại

def studio():
    start("--es extra_open_package com.android.settings", 5); shot("f1_studio")
    for p, f in (("Clear Glass", "f2_kinh_trong"), ("Slate Glass · Khớp", "f3_slate"), ("Fluid Glass", "f4_fluid")): tap(p, wait=3); shot(f)
    tap("So sánh", wait=4); shot("f5_so_sanh"); tap("Xem một icon", need=False); swipe(1100); shot("f6_tinh_chinh"); swipe(1300); shot("f7_rieng_tung_app"); swipe(1500); shot("f8_cuoi_trang")
    if tap("Lưu icon vào", scrolls=2, wait=3): (tap("ALLOW", True, need=False, wait=4, everywhere=True) or tap("Allow", True, need=False, wait=3, everywhere=True))
    time.sleep(2); check("coloros17.png" in sh("ls /sdcard/Pictures/ColorOS17Icons"), "Lưu được icon vào Thư viện")


def tien_ich():
    tab("more"); shot("g1_tien_ich")
    if tap("Chép mã ứng dụng", scrolls=4, wait=.6): shot("g2_chep_ma", 0); ok("Nút Chép mã ứng dụng bấm được")
    swipe(1500); shot("g3_cuoi_trang"); check(find("4.1.0.99") is not None, "Tiện ích ghi đúng bản 4.1.0.99")
    top(); 
    if tap("Icon 1×1", wait=4): shot("g4_chon_app_widget"); press(find("Clock", True, everywhere=True), 5); (tap("ADD AUTOMATICALLY", True, need=False, wait=5, everywhere=True) or tap("Add to home screen", need=False, wait=5, everywhere=True))
    start(wait=4); tab("more"); tap("Thêm thư mục", wait=5); (tap("ADD AUTOMATICALLY", True, need=False, wait=5, everywhere=True) or tap("Add to home screen", need=False, wait=5, everywhere=True))
    sh("input keyevent 3"); time.sleep(4); shot("g5_man_hinh_chinh"); say("widget:", sh("dumpsys appwidget | grep -i 'provider=.*coloros17' | head -8"))
    sh(f"am start -n {PKG}/com.example.coloros17icon.ui.IconPickerActivity"); time.sleep(4); shot("g6_launcher_chon_icon"); sh("input keyevent 4")


def giao_dien_toi():
    if API >= 29: sh("cmd uimode night yes"); time.sleep(4); start(wait=6)
    else:
        start(wait=6)
        for _ in range(2):
            n = by_id("theme_toggle"); press(n, 4) if n is not None else bad("không thấy nút đổi giao diện")
    shot("h1_toi_trang_dau")
    for q, f in (("Tài chính & Công", "nganhang"), ("Giải trí & Game", "game"), ("AI & Sáng tạo", "ai")):
        start(wait=5); n = find("Trên máy bạn", True)
        if n is None: bad("không thấy hàng nhóm icon"); continue
        y = center(n)[1]
        for _ in range(9):
            n = find(q, True)
            if n is not None and box(n)[2] < 1060: break
            sh(f"input swipe 800 {y} 400 {y} 500"); time.sleep(1)
        if n is None: bad("không thấy nhóm " + q); continue
        press(n, 2); swipe(500)
        for i in range(5): shot(f"h2_{f}_{i}", .4, full=True); swipe(1250, 1100, 1900)
        health("nhóm " + q)
    tab("apps", 5); shot("h3_toi_ung_dung"); tab("studio", 4); shot("h4_toi_studio"); tab("more"); shot("h5_toi_tien_ich"); health("giao diện tối")
    sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 1"); time.sleep(5); shot("h6_toi_xoay_ngang"); health("xoay ngang"); sh("settings put system user_rotation 0"); time.sleep(4); health("xoay dọc lại")
    ok("Đi hết các màn ở giao diện tối và xoay ngang")


# ---------------------------------------------------------------- bản 45 và bản sửa, chụp cùng một chỗ

KIEU = (("Fluid Glass", "fluid"), ("Clear Glass", "trong"), ("Slate Glass · Khớp", "khop"), ("Slate Glass · Trắng", "trang"), ("Nguyên bản phủ kính", "goc"), ("Theo hình nền", "nen"))


def chon_kieu(p):
    start("--es extra_open_package com.android.settings", 5); n = None
    for back in (420, 1100):
        base = next((x for x in (find(q) for q, _ in KIEU) if x is not None), None)
        if base is None: break
        y = center(base)[1]
        for _ in range(7):
            n = find(p)
            if n is not None and box(n)[2] - box(n)[0] > 200: press(n, 3); return True
            sh(f"input swipe {800 if back == 420 else 300} {y} {back if back == 420 else 760} {y} 500"); time.sleep(1)
    bad("không chọn được kiểu " + p); return False


def moi_kieu(pre, kieu=KIEU):
    for p, f in kieu:
        if not chon_kieu(p): continue
        tab("apps", 6); say(pre, p, grid(f"{pre}_{f}")); health(f"{pre} kiểu {p}")


def vi_tri_ban_phim():
    x = sh("dumpsys window windows"); i = x.find("InputMethod}"); 
    m = re.findall(r"touchable region=SkRegion\(\((\d+),(\d+),(\d+),(\d+)\)", x[i:i + 6000]) if i >= 0 else []
    return x[i:i + 6000] if not m else m


def ban_phim(pre, moi):
    start(wait=7); shot(pre + "_0_mo_app"); check(by_id("coverage") is not None, pre + ": mở app thấy phần xem trước")
    n = by_id("search"); press(n, 3); shot(pre + "_1_cham_o_tim", full=True); say("bàn phím hiện:", re.findall(r"mInputShown=\w+", sh("dumpsys input_method"))); say("vùng bàn phím:", str(vi_tri_ban_phim())[:300])
    sh("input text 'zalo'"); time.sleep(3); shot(pre + "_2_go_zalo", full=True); ns = nodes(); say("ô tìm:", [box(x) for x in ns if rid(x) == "search"], "kết quả:", [(x.get("text"), box(x)) for x in ns if rid(x) == "name"][:8])
    sh("input keyevent 4"); shot(pre + "_3_dong_ban_phim", 2); health(pre + " tìm icon")
    if not moi: sh(f"am force-stop {PKG}"); return
    names = [x.get("text") for x in nodes() if rid(x) == "name"]; check("Zalo" in names, "Đóng bàn phím vẫn còn kết quả tìm", str(names))
    sh("input keyevent 4"); shot(pre + "_4_quay_lai", 2); ns = nodes()
    check(by_id("coverage", ns) is not None and (by_id("search", ns) is None or "zalo" not in by_id("search", ns).get("text", "")), "Bấm quay lại thì phần xem trước hiện lại, ô tìm trống")
    press(by_id("search"), 3); sh("input keyevent 4"); shot(pre + "_5_cham_roi_dong", 2); say("chạm ô tìm rồi đóng bàn phím, phần xem trước", "hiện lại" if by_id("coverage") is not None else "chưa hiện lại")
    if by_id("coverage") is None: sh("input keyevent 4"); time.sleep(2); check(by_id("coverage") is not None, "Quay lại lần hai thì phần xem trước hiện lại")
    press(by_id("search"), 3); sh("input text 'ngan'"); time.sleep(2); shot(pre + "_6_go_ngan"); hit = next((x for x in nodes() if rid(x) == "name"), None)
    if hit is not None:
        press(hit, 3)
        if find("Gán cho một ứng dụng", everywhere=True) is None: shot(pre + "_7_cham_lan_mot"); press(hit, 3)
        shot(pre + "_7_mo_icon"); check(find("Gán cho một ứng dụng", everywhere=True) is not None, "Chạm kết quả khi đang tìm mở được bảng của icon"); sh("input keyevent 4"); time.sleep(2)
        if find("Gán cho một ứng dụng", everywhere=True) is not None: sh("input keyevent 4"); time.sleep(2)
    shot(pre + "_8_dong_bang"); sh("input keyevent 66"); time.sleep(1); start(wait=6); press(by_id("search"), 3); sh("input text 'zalo'"); time.sleep(2); sh("input keyevent 66"); time.sleep(2); shot(pre + "_9_phim_tim")
    say("nút Tìm trên bàn phím:", re.findall(r"mInputShown=\w+", sh("dumpsys input_method")))
    if "mInputShown=true" in sh("dumpsys input_method"): sh("input keyevent 4"); time.sleep(2)
    tab("apps", 4); shot(pre + "_10_sang_ung_dung"); tab("pack", 3); shot(pre + "_11_ve_bo_icon"); swipe(900); shot(pre + "_12_cuon")
    start(wait=6); press(by_id("search"), 3); sh("input text 'zalo'"); time.sleep(2); sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 1"); time.sleep(5)
    shot(pre + "_13_xoay_ngang"); health("xoay khi đang tìm"); sh("settings put system user_rotation 0"); time.sleep(4); shot(pre + "_14_xoay_lai"); check(PKG in sh("dumpsys activity activities | grep -m4 -i ResumedActivity"), "Xoay máy khi đang tìm vẫn ở trong ứng dụng"); health("xoay lại")


def tim_ung_dung(pre):
    start(wait=6); tab("apps", 5); press(by_id("search"), 3); sh("input text 'thu'"); time.sleep(3); shot(pre + "_ung_dung_tim", full=True); say(pre, "tìm trong Ứng dụng:", [x.get("text") for x in nodes() if rid(x) == "name"][:8])
    sh("input keyevent 4"); time.sleep(1); shot(pre + "_ung_dung_dong_phim"); health(pre + " tìm trong Ứng dụng"); sh(f"am force-stop {PKG}")


def ban_45():
    for f in sorted(glob.glob(f"{STUBS}/*.apk")):
        r = sh(["install", f], 120).strip()
        if "Success" not in r: say("ứng dụng giả không cài được:", f, r)
    say(sh(["install", f"{APKS}/cu45.apk"], 300).strip()); check(ver() and ver()[0].endswith(".45"), "Cài được bản 45 để so", str(ver())); start(wait=9)
    ban_phim("k45", False); tim_ung_dung("k45"); moi_kieu("b45")


def len_ban_moi():
    chon_kieu("Clear Glass"); tab("more"); tap("Lưu kiểu hiện tại", scrolls=3, wait=2); sh("input text 'Ho%sso%s45'"); time.sleep(1); tap("Lưu", True, wait=2); tap("1024 px", True, need=False, scrolls=2)
    sh("input keyevent 3"); time.sleep(3); sh(f"am force-stop {PKG}"); before = prefs()
    say(sh(["install", "-r", f"{APKS}/moi.apk"], 300).strip()); check(ver() and ver()[0].endswith(".99"), "Cài bản sửa đè lên bản 45", str(ver()))
    say(start(wait=9)); shot("n0_len_tu_45"); health("lên bản sửa"); so_sanh(before, prefs(), "45", [k for k in before if k != "known_packages"])


def ban_moi():
    ban_phim("kmoi", True); tim_ung_dung("kmoi"); moi_kieu("moi")
    chon_kieu("Fluid Glass")
    for pkg, n in THU + [("com.google.android.apps.youtube.music", "ytm"), ("vn.thu.dia1", "dia_do"), ("vn.thu.latrong", "app_la_trong_suot"), ("vn.thu.lakhong", "app_la_khong_icon"), ("vn.thu.larong", "adaptive_rong")]:
        if f"package:{pkg}" not in sh(f"pm list packages {pkg}").split(): say("máy ảo không có", pkg); continue
        start(f"--es extra_open_package {pkg}", 4); shot("d2_" + n, .2); health("mở " + pkg)


def so_sanh_goc_kinh():
    start("--es extra_open_package com.google.android.apps.youtube.music", 5); tap("So sánh", wait=4); shot("f5_so_sanh")


def nut_tim():
    """Chạm đúng nút kính lúp trên bàn phím ảo, chạm nhóm icon khi bàn phím đang mở, rồi thử ô tìm trống."""
    shown = lambda: "mInputShown=true" in sh("dumpsys input_method")
    for t, name in (("pack", "Zalo"), ("apps", None)):
        start(wait=6); tab(t, 4); press(by_id("search"), 3); sh("input text 'zalo'" if name else "input text 'you'"); time.sleep(2); shot(f"s_{t}_1", full=True)
        im = Image.open(f"{OUT}/s_{t}_1.jpg"); d = lambda q: abs(q[0] - q[1]) + abs(q[1] - q[2])
        pts = [(x, yy) for yy in range(int(H * .80), H - 60, 6) for x in range(960, 1070, 6) if d(im.getpixel((x, yy))) > 60]
        if not pts: bad("không tìm thấy nút kính lúp trên bàn phím"); continue
        cx, cy = sum(p[0] for p in pts) // len(pts), sum(p[1] for p in pts) // len(pts); say("nút kính lúp ở", cx, cy); sh(f"input tap {cx} {cy}"); time.sleep(2); shot(f"s_{t}_2"); health("nút kính lúp " + t)
        ns = [x.get("text") for x in nodes() if rid(x) == "name"]; say(t, "sau khi chạm kính lúp: bàn phím", "còn mở" if shown() else "đã đóng", ns[:6]); check(bool(ns) and (name is None or name in ns), f"Chạm kính lúp trên bàn phím vẫn còn kết quả ({t})", str(ns))
    start(wait=6); press(by_id("search"), 3); tap("Google", True, wait=2); shot("s_nhom_google", full=True); ns = [x.get("text") for x in nodes() if rid(x) == "name"]; say("chọn nhóm Google khi bàn phím mở:", ns[:8]); health("chọn nhóm khi đang tìm")
    if shown(): sh("input keyevent 4"); time.sleep(2)
    if by_id("coverage") is None: sh("input keyevent 4"); time.sleep(2)
    shot("s_ve_trang_dau"); check(by_id("coverage") is not None, "Thoát ô tìm trống thì phần xem trước hiện lại"); press(by_id("search"), 3); y2 = 1250; [sh(f"input swipe 540 {y2} 540 300 200") for _ in range(4)]; time.sleep(1); shot("s_cuon_khi_tim"); health("cuộn khi đang tìm")
    if shown(): sh("input keyevent 4"); time.sleep(1)
    top(); time.sleep(1); shot("s_cuon_ve_dau"); check(by_id("search") is not None, "Cuộn xa rồi về đầu vẫn thấy ô tìm")


def main():
    global H
    H = int(re.findall(r"x(\d+)", sh("wm size"))[-1]); say("cao màn hình", H)
    sh("settings put global hide_error_dialogs 1"); time.sleep(25); say(sh(["root"]).strip()); time.sleep(5); sh(["wait-for-device"]); say("quyền:", sh("id -u").strip())
    sh("settings put system font_scale 1.0"); sh("cmd uimode night no"); sh(["logcat", "-G", "16M"]); [sh(["logcat", "-c", "-b", x]) for x in ("main", "crash", "events")]
    PHAN = sys.argv[5] if len(sys.argv) > 5 else "het"
    if PHAN == "nuttim":
        def ytm():
            """Máy sạch, không có ứng dụng giả: chụp YouTube Music ở ba kiểu một màu, bản 45 rồi bản sửa."""
            say(sh(["install", f"{APKS}/cu45.apk"], 300).strip(), ver()); start(wait=9); moi_kieu("y45", KIEU[1:2] + KIEU[3:4] + KIEU[5:])
            say(sh(["install", "-r", f"{APKS}/moi.apk"], 300).strip(), ver()); start(wait=9); moi_kieu("ymoi", KIEU[1:2] + KIEU[3:4] + KIEU[5:]); chon_kieu("Fluid Glass")
        viec = (ytm, nut_tim)
    elif PHAN == "sosanh": viec = (ban_45, len_ban_moi, ban_moi)
    else: say(sh(["install", f"{APKS}/moi.apk"], 300).strip()); viec = (so_sanh_goc_kinh, tim_va_bang_icon, goi_ca_may, studio, tien_ich, giao_dien_toi)
    for f in viec: section(f)
    open(f"{OUT}/logcat.txt", "w").write(sh(["logcat", "-d", "-v", "time"])[-600000:])


try: main()
except Exception: say("KỊCH BẢN HỎNG", traceback.format_exc()); problems.append("kịch bản hỏng")
say("ĐẠT", len(passed)); [say("  +", p) for p in passed]
say("VẤN ĐỀ", len(problems)); [say("  -", p) for p in problems]
