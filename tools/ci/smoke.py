"""Chạy thử bản release trên máy ảo: đi qua mọi màn hình, tạo gói cá nhân, chụp ảnh và bắt lỗi."""
import re, subprocess, sys, time, os
import xml.etree.ElementTree as ET

APK, OUT = sys.argv[1], sys.argv[2]
PKG = "com.example.coloros17icon.obsidian"
log = open(f"{OUT}/smoke.log", "w")
problems = []


def say(*a):
    print(*a, flush=True); print(*a, file=log, flush=True)


def sh(cmd, check=False, timeout=120):
    try:
        return sh_(cmd, check, timeout)
    except subprocess.TimeoutExpired:
        say("adb treo, thử lại:", cmd); subprocess.run(["adb", "reconnect"], capture_output=True); time.sleep(8)
        return sh_(cmd, check, timeout)


def sh_(cmd, check, timeout):
    r = subprocess.run(["adb"] + (["shell", cmd] if isinstance(cmd, str) else cmd), capture_output=True, timeout=timeout)
    out = (r.stdout + r.stderr).decode("utf8", "replace")
    if check and r.returncode: say("ERR", cmd, out)
    return out


def shot(name):
    time.sleep(1.2)
    if "00_" not in name and "home" not in name and "widget_open" not in name and find("isn't responding"):
        problems.append("TREO " + name); say("ANR at", name); tap("Wait", need=False)
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    try:
        from PIL import Image
        im = Image.open(f"{OUT}/{name}.png").convert("RGB")
        im.resize((im.width * 2 // 3, im.height * 2 // 3), Image.LANCZOS).save(f"{OUT}/{name}.jpg", quality=86)
        os.remove(f"{OUT}/{name}.png")
    except Exception as e:
        say("shot", name, e)


def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml")
        x = subprocess.run(["adb", "exec-out", "cat", "/sdcard/u.xml"], capture_output=True).stdout.decode("utf8", "replace")
        try:
            return list(ET.fromstring(x[x.index("<?xml"):]).iter("node"))
        except Exception:
            time.sleep(1)
    return []


def center(n):
    a = list(map(int, re.findall(r"\d+", n.get("bounds"))))
    return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2


def find(text, exact=False):
    for n in nodes():
        for v in (n.get("text", ""), n.get("content-desc", "")):
            if v and (v == text if exact else text.lower() in v.lower()): return n
    return None


def tap(text, exact=False, long=False, need=True, wait=1.2):
    n = find(text, exact)
    if n is None:
        if need: problems.append(f"không thấy '{text}'"); say("MISSING", text)
        return False
    x, y = center(n)
    sh(f"input swipe {x} {y} {x} {y} 900" if long else f"input tap {x} {y}")
    time.sleep(wait)
    return True


def tab(i, wait=3):
    ids = ["tab_pack", "tab_apps", "tab_studio", "tab_more"]
    for n in nodes():
        if n.get("resource-id", "").endswith(":id/" + ids[i]):
            x, y = center(n); sh(f"input tap {x} {y}"); time.sleep(wait); return
    problems.append("không thấy thẻ " + ids[i])


def scroll(dy=900): sh(f"input swipe 540 1500 540 {1500 - dy} 350"); time.sleep(1.2)


def crash(where):
    c = sh(["logcat", "-d", "-b", "crash"])
    if PKG in c or "coloros17icon" in c:
        problems.append("CRASH " + where); say("CRASH at", where); say(c[-6000:])
        sh(["logcat", "-c", "-b", "crash"])


def main():
    sh("settings put global hide_error_dialogs 1"); time.sleep(25)  # chờ launcher của máy ảo khởi động xong
    sh(["logcat", "-c"]); sh(["logcat", "-c", "-b", "crash"])
    old = f"{OUT}/old.apk"
    if os.path.exists(old):
        # Cài đè từ bản 4.0 đang dùng: dữ liệu phải còn và không văng.
        say("cài bản cũ:", sh(["install", old], timeout=300).strip())
        sh(f"am start -W -n {PKG}/com.example.coloros17icon.ui.MainActivity"); time.sleep(10); shot("00_old")
        sh(f"am force-stop {PKG}"); sh(["logcat", "-c", "-b", "crash"]); os.remove(old)
    r = sh(["install", "-r", APK], timeout=300); say("cài bản mới:", r.strip())
    if "Success" not in r: problems.append("cài đè thất bại: " + r.strip())
    sh("settings put system font_scale 1.0"); sh("cmd uimode night no")
    say(sh(f"am start -W -n {PKG}/com.example.coloros17icon.ui.MainActivity")); time.sleep(9)
    crash("start"); shot("01_pack")
    if any("CRASH" in p for p in problems): return
    chip = find("Trên máy bạn", True)
    if chip is None: scroll(500); chip = find("Trên máy bạn", True)
    if chip is None: problems.append("không thấy chip Trên máy bạn"); say("PROBLEMS:", problems); return
    tap("Trên máy bạn", True, wait=3); y = center(find("Trên máy bạn", True))[1]
    scroll(600); shot("02a_on_device"); tab(0, 3)
    y = center(find("Trên máy bạn", True) or chip)[1]
    for _ in range(2): sh(f"input swipe 950 {y} 200 {y} 500"); time.sleep(1.5)
    if tap("Tài chính & Công", True, wait=3): scroll(900); shot("02b_finance"); crash("finance"); tab(0, 3)
    for _ in range(3): sh(f"input swipe 150 {y} 950 {y} 200"); time.sleep(.6)
    tap("Tất cả", True, wait=3)
    for _ in range(9): sh("input swipe 540 1500 540 400 120"); time.sleep(.6)
    time.sleep(2); shot("02c_end"); crash("fling 616 icon")
    say("bo nho:", sh(f"dumpsys meminfo {PKG} | grep -E 'TOTAL' | head -2"))
    tab(0, 4)
    time.sleep(1); scroll(1100); shot("02_pack_grid")
    tap("Máy ảnh"); shot("03_icon_sheet"); sh("input keyevent 4")
    tab(1, 5); shot("04_apps")
    tap("Tìm ứng dụng"); sh("input text cai"); time.sleep(3); shot("05_search")
    n = [x for x in nodes() if x.get("focused") == "true" and "EditText" in x.get("class", "")]
    if not n: problems.append("ô tìm kiếm mất tiêu điểm khi gõ")
    sh("input keyevent 67"); sh("input keyevent 67"); sh("input keyevent 67"); sh("input keyevent 4"); time.sleep(2)
    if tap("Settings", long=True, need=False) or tap("Cài đặt", long=True, need=False):
        tap("Chrome", need=False); shot("06_multiselect"); tap("Bỏ chọn")
    crash("apps")
    tap("Settings", need=False, wait=3); shot("07_studio"); crash("studio")
    if find("Kiểu kính") is None: problems.append("Studio không mở ở đầu trang")
    for p, f in (("Clear Glass", "08_clear"), ("Slate Glass · Khớp", "09_slate")):
        tap(p, wait=3); shot(f)
    tap("So sánh", wait=4); shot("10_compare"); tap("Xem một icon", need=False)
    tap("Fluid Glass", wait=3)
    scroll(1100); shot("11_sliders"); scroll(1400); shot("12_per_app"); crash("studio scroll"); scroll(1500); scroll(1500)
    tap("Logo thật", True, need=False, wait=2); tap("Tách nét", True, need=False, wait=2); shot("13_override")
    tap("Bỏ tùy chỉnh", need=False)
    scroll(1500); scroll(1500); shot("13b_bottom")
    tap("Lưu icon vào", wait=3); tap("ALLOW", True, need=False, wait=4); say("gallery:", sh("ls -la /sdcard/Pictures/ColorOS17Icons"))
    if "coloros17.png" not in sh("ls /sdcard/Pictures/ColorOS17Icons"): problems.append("không lưu được PNG")
    tab(3); shot("14_more"); scroll(1300); shot("15_more2"); scroll(1500); shot("16_more3")
    tap("Kiểm tra bản mới", wait=6); shot("17_update"); crash("more")
    # Giao diện tối
    sh("cmd uimode night yes"); time.sleep(4); tab(0, 4); shot("18_dark_pack")
    tab(2, 4); shot("19_dark_studio"); tab(3); shot("20_dark_more"); crash("dark")
    sh("cmd uimode night no"); time.sleep(3)
    # Gói cá nhân
    sh(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    tab(0)
    if find("Tạo gói icon cho cả máy") is None: sh("input swipe 540 700 540 1900 300"); time.sleep(1.5)
    tap("Tạo gói icon cho cả máy", wait=2)
    t0 = time.time()
    while time.time() - t0 < 90:
        if "PackageInstallerActivity" in sh("dumpsys activity activities | grep -m3 ResumedActivity"): break
        time.sleep(1)
    say("hộp thoại cài sau", round(time.time() - t0), "giây"); time.sleep(2)
    shot("21_install_prompt")
    (tap("Install", True, need=False, wait=12) or tap("INSTALL", True, wait=12)); tap("DONE", True, need=False); shot("22_apply_sheet"); crash("pack")
    path = sh("pm path com.example.coloros17icon.pack").strip()
    say("pack:", path)
    if not path.startswith("package:"):
        problems.append("gói cá nhân chưa được cài"); say(sh(["logcat", "-d", "-s", "IconStudio:*", "PackageInstaller:*", "PackageManager:*"])[-5000:])
    else:
        sh(["pull", path.split("package:")[1].splitlines()[0], f"{OUT}/pack.apk"])
        say(sh("dumpsys package com.example.coloros17icon.pack")[:2500])
    sh("input keyevent 4"); time.sleep(1)
    # Widget: đồng hồ, thư mục, thanh 2x1
    tab(3)
    if tap("Icon 1×1", wait=4):
        shot("23_pick_widget_app"); tap("Clock", wait=5); shot("24_pin_dialog"); (tap("ADD AUTOMATICALLY", True, need=False, wait=5) or tap("Add to home screen", need=False, wait=5))
    sh(f"am start -n {PKG}/com.example.coloros17icon.ui.MainActivity"); time.sleep(3)
    tab(3); tap("Thanh 2×1", True, wait=5); (tap("ADD AUTOMATICALLY", True, need=False, wait=5) or tap("Add to home screen", need=False, wait=5))
    sh(f"am start -n {PKG}/com.example.coloros17icon.ui.MainActivity"); time.sleep(3)
    tab(3); tap("Thêm thư mục", wait=5); (tap("ADD AUTOMATICALLY", True, need=False, wait=5) or tap("Add to home screen", need=False, wait=5))
    sh("input keyevent 3"); time.sleep(4); shot("25_home_widgets"); crash("widget")
    sh("input swipe 900 1200 100 1200 200"); time.sleep(3); shot("25b_home_widgets2")
    say("widget:", sh("dumpsys appwidget | grep -A2 -i 'provider=.*coloros17' | head -20"))
    if tap("Clock", need=False, wait=4): shot("25c_widget_open"); sh("input keyevent 3")
    # Màn chọn icon của launcher
    sh(f"am start -n {PKG}/com.example.coloros17icon.ui.IconPickerActivity"); time.sleep(4); shot("26_picker"); crash("picker")
    sh("input keyevent 4")
    say(sh(f"dumpsys jobscheduler {PKG}")[:1200])
    sh(["root"]); time.sleep(3)
    say("anr:", sh("head -c 600 /data/anr/* | grep -aE 'Cmd line|Subject|==>'"))
    say("log:", sh(["logcat", "-d", "-s", "IconStudio:*"]))
    open(f"{OUT}/logcat.txt", "w").write(sh(["logcat", "-d"])[-400000:])
    say("PROBLEMS:", problems or "không có")


try:
    main()
except Exception as e:
    import traceback
    say("DRIVER", traceback.format_exc())
    open(f"{OUT}/logcat.txt", "w").write(sh(["logcat", "-d"])[-400000:])
