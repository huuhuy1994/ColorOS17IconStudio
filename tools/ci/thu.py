from drv import *
PKG="com.example.coloros17icon.obsidian"
try:
    quiet()
    say(adb("install","-r","-g","/tmp/out/app.apk",timeout=300))
    L=["Bộ icon","Ứng dụng","Studio","Tiện ích"]
    for mode,tag in (("yes","toi"),("no","sang")):
        sh(f"cmd uimode night {mode}"); time.sleep(1); sh(f"am force-stop {PKG}"); sh("logcat -b crash -c")
        sh(f"am start -n {PKG}/com.example.coloros17icon.ui.MainActivity"); time.sleep(9 if tag=="toi" else 6)
        tap("Wait",True,need=False); tap("Để sau",True,need=False); crash("mở "+tag); shot(f"{tag}_1_pack"); scroll(900); shot(f"{tag}_2_cuon",.3)
        for i,l in enumerate(L[1:],3): tap(l,True,wait=2.5); shot(f"{tag}_{i}_{i}"); crash(l)
        scroll(900); shot(f"{tag}_6_more2")
        n=[x for x in nodes() if x.get("class","").endswith("Switch")]
        if n:
            x,y=center(n[0]); b=box(n[0]); sh(f"input motionevent DOWN {b[2]-60} {y}"); shot(f"{tag}_7_congtac",.5); sh(f"input motionevent UP {b[2]-60} {y}"); time.sleep(1); shot(f"{tag}_8_congtac_sau",.3); tap("Tiện ích",True)
        for k in ("Cách dựng icon","Tự cập nhật"):
            if k[0]=="T": scroll(900)
            tap(k,True,wait=1.2); shot(f"{tag}_o_{k.split()[0]}"); tap(k,True,wait=1); crash(k)
        tap("Studio",True,wait=2)
        for k in ("Tinh chỉnh","Từng app","Lưu"): tap(k,True,wait=1.5); shot(f"{tag}_9_{k.split()[0]}"); crash(k)
        tap("So sánh màn hình chính",True,wait=2); shot(f"{tag}_9_sosanh"); tap("Kiểu",True,wait=1)
        tap("Ứng dụng",True,wait=2); scroll(500); dock_demo(L,f"{tag}_dock")
        tap("Áp dụng gói icon",True,wait=2); shot(f"{tag}_a_apdung"); sh("input keyevent 4"); time.sleep(1); crash("áp dụng")
except Exception: bad(traceback.format_exc())
finish()
