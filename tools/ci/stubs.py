"""Tạo các ứng dụng giả rỗng để thử phần đọc logo thật. Hình trong đó là hình học tự vẽ, không phải logo của hãng."""
import os, subprocess, sys, glob, random
from PIL import Image, ImageDraw
OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True)
SDK = os.environ["ANDROID_HOME"]
BT = sorted(glob.glob(SDK + "/build-tools/3*"))[-1]
PLAT = sorted(glob.glob(SDK + "/platforms/android-3[45]/android.jar"))[-1]
KS = OUT + "/stub.jks"
run = lambda *a: subprocess.run(a, check=True)
run("keytool", "-genkeypair", "-keystore", KS, "-storepass", "stubstub", "-keypass", "stubstub", "-alias", "s", "-keyalg", "RSA", "-dname", "CN=stub", "-validity", "3000")
Z = 432


def fg():
    im = Image.new("RGBA", (Z, Z)); d = ImageDraw.Draw(im)
    d.polygon([(216, 110), (322, 300), (110, 300)], fill="#FFFFFF"); d.ellipse((186, 200, 246, 260), fill="#FFC400"); return im


def square():
    im = Image.new("RGBA", (192, 192), "#FF7A00"); d = ImageDraw.Draw(im)
    d.rectangle((40, 40, 152, 90), fill="#101820"); d.rectangle((40, 104, 152, 152), fill="#FFFFFF"); return im


def circle():
    im = Image.new("RGBA", (192, 192)); d = ImageDraw.Draw(im); d.ellipse((4, 4, 188, 188), fill="#7A1FD0")
    d.rectangle((62, 62, 130, 130), fill="#FFFFFF"); d.ellipse((82, 82, 110, 110), fill="#22E0B0"); return im


def loose():
    im = Image.new("RGBA", (192, 192)); d = ImageDraw.Draw(im); d.ellipse((20, 20, 110, 110), fill="#E0218A"); d.rectangle((86, 86, 172, 172), fill="#0A84FF"); return im


ADAPT = '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@color/bg"/><foreground android:drawable="@drawable/fg"/></adaptive-icon>'
# tên, nhãn, gói, màn hình, kiểu icon
APPS = [
    ("tcb", "Thu 1 Techcombank", "vn.com.techcombank.bb.app", "com.techcombank.retail.MainActivity", "adaptive:#0A7A8C"),
    ("hm", "Thu 2 HM", "com.hm.goe", "com.hm.goe.startup.StartupActivity", "square"),
    ("mc", "Thu 3 Minecraft", "com.mojang.minecraftpe", "com.mojang.minecraftpe.MainActivity", "circle"),
    ("figma", "Thu 4 Figma", "com.figma.mirror", "com.figma.figma.MainActivity", "loose"),
    ("zalo", "Thu 5 Zalo", "com.zing.zalo", "com.zing.zalo.ui.ZaloLauncherActivity", "adaptive:#FFFFFF"),
    ("shopee", "Thu 6 Shopee trong suot", "com.shopee.vn", "com.shopee.app.ui.home.HomeActivity_", "blank"),
    ("vcb", "Thu 7 VCB mot mau", "com.VCB", "com.VCB.ui.activities.splash.SplashActivity", "flat"),
    ("lazada", "Thu 8 Lazada khong icon", "com.lazada.android", "com.lazada.activities.EnterActivity", "none"),
    ("tiktok", "Thu 9 TikTok hong XML", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme.splash.SplashActivity", "badxml"),
    ("momo", "Thu 10 MoMo hong anh", "com.mservice.momotransfer", "com.mservice.MainActivity", "badimg"),
    ("la1", "Thu 11 app la", "vn.thu.la", "vn.thu.la.Main", "adaptive:#2E7D32"),
    ("la2", "Thu 12 app la hong anh", "vn.thu.lahong", "vn.thu.lahong.Main", "badimg"),
]
random.seed(1)
JUNK = bytes(random.randrange(256) for _ in range(900))
for n, label, pkg, act, kind in APPS:
    d = f"{OUT}/{n}"; r = d + "/res"; os.makedirs(r + "/drawable-nodpi"); os.makedirs(r + "/values"); os.makedirs(r + "/raw")
    icon = 'android:icon="@drawable/ic"'; open(r + "/values/s.xml", "w").write('<resources><string name="x">x</string></resources>')
    if kind.startswith("adaptive"):
        os.makedirs(r + "/drawable-anydpi-v26"); open(r + "/drawable-anydpi-v26/ic.xml", "w").write(ADAPT)
        im = fg()
        if kind.endswith("#FFFFFF"):
            px = im.load(); [px.__setitem__((x, y), (0, 104, 255, 255)) for x in range(Z) for y in range(Z) if px[x, y][:3] == (255, 255, 255) and px[x, y][3]]
        im.save(r + "/drawable-nodpi/fg.png"); open(r + "/values/c.xml", "w").write(f'<resources><color name="bg">{kind.split(":")[1]}</color></resources>')
    elif kind in ("square", "circle", "loose"): globals()[kind]().save(r + "/drawable-nodpi/ic.png")
    elif kind == "blank": Image.new("RGBA", (192, 192)).save(r + "/drawable-nodpi/ic.png")
    elif kind == "flat": Image.new("RGBA", (192, 192), "#30C060").save(r + "/drawable-nodpi/ic.png")
    elif kind == "none": icon = ""
    elif kind == "badimg": open(r + "/drawable-nodpi/ic.webp", "wb").write(JUNK)
    elif kind == "badxml":
        open(r + "/raw/bad.bin", "wb").write(JUNK); os.makedirs(r + "/drawable")
        open(r + "/drawable/ic.xml", "w").write('<bitmap xmlns:android="http://schemas.android.com/apk/res/android" android:src="@raw/bad"/>')
    open(d + "/AndroidManifest.xml", "w").write(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}" android:versionCode="1" android:versionName="1">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/><application android:label="{label}" {icon} android:hasCode="false">
<activity android:name="{act}" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>''')
    run(BT + "/aapt2", "compile", "--dir", r, "-o", d + "/c.zip")
    run(BT + "/aapt2", "link", "-I", PLAT, "--manifest", d + "/AndroidManifest.xml", "-o", d + "/u.apk", d + "/c.zip")
    run(BT + "/zipalign", "-f", "4", d + "/u.apk", d + "/a.apk")
    run(BT + "/apksigner", "sign", "--ks", KS, "--ks-pass", "pass:stubstub", "--out", f"{OUT}/{n}.apk", d + "/a.apk")
print("đã tạo", len(APPS))
