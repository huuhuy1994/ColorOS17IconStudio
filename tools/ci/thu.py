from drv import *
PKG="com.example.coloros17icon.obsidian"
try:
    quiet()
    say(adb("install","-r","-g","/tmp/out/app.apk",timeout=300))
    L=["Bộ icon","Ứng dụng","Studio","Tiện ích"]
    for mode,tag in (("yes","toi"),("no","sang")):
        sh(f"cmd uimode night {mode}"); time.sleep(1); sh(f"am force-stop {PKG}"); sh("logcat -b crash -c")
        sh(f"am start -n {PKG}/com.example.coloros17icon.ui.MainActivity"); time.sleep(9 if tag=="toi" else 6)
        if find("Mở cài đặt") is not None: shot(f"{tag}_0_hoi")
        tap("Đóng",True,need=False); crash("mở "+tag); idle_frames(PKG,"bộ icon"); shot(f"{tag}_1_pack"); scroll(900); shot(f"{tag}_2_cuon",1)
        for i,l in enumerate(L[1:],3): tap(l,True,wait=2.5); shot(f"{tag}_{i}_{i}"); crash(l)
        for k in ("Tự cập nhật","Tiện ích màn hình chính"):
            tap(k,True,wait=1.2); shot(f"{tag}_o_{k.split()[0]}"); tap(k,True,wait=1); crash(k)
        tap("Hướng dẫn áp dụng",True,wait=2); shot(f"{tag}_a_apdung"); tap("Đóng",True); crash("áp dụng")
        tap("Studio",True,wait=2); tap("Màu biểu tượng",True,wait=1.2); shot(f"{tag}_9_mau")
        for k in ("Tinh chỉnh","Từng app","Lưu"):
            tap(k,True,wait=1.5); shot(f"{tag}_9_{k.split()[0]}"); crash(k)
            if k=="Tinh chỉnh": scroll(500); shot(f"{tag}_9_Tinh2"); idle_frames(PKG,"tinh chỉnh")
            if k=="Từng app": tap("Nguồn biểu tượng",True,wait=1.2); shot(f"{tag}_9_nguon"); tap("Ứng dụng đang chỉnh",True,wait=3); shot(f"{tag}_9_chonapp"); crash("chọn ứng dụng"); sh("input keyevent 4"); time.sleep(1.2)
        tap("So sánh trước và sau",True,wait=3.5); shot(f"{tag}_9_truocsau"); crash("trước và sau"); tap("Đóng",True)
        tap("So sánh màn hình chính",True,wait=2); shot(f"{tag}_9_sosanh"); tap("Kiểu",True,wait=1)
        tap("Ứng dụng",True,wait=2); scroll(500); dock_demo(L,f"{tag}_dock")
    sh(f"am start -n {PKG}/com.example.coloros17icon.ui.IconPickerActivity"); time.sleep(4); shot("sang_b_chonicon"); crash("chọn icon")
except Exception: bad(traceback.format_exc())
finish()
