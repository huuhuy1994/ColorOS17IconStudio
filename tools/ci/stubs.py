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


def disc(size, r, body, mark, ring=True):
    """Đĩa tròn đặc, bên trong có vòng và hình tam giác màu khác: loại logo dễ thành khối trơn khi tô một màu."""
    k = 4; c = size * k / 2; im = Image.new("RGBA", (size * k, size * k)); d = ImageDraw.Draw(im); o = lambda q, f: d.ellipse((c - q * k, c - q * k, c + q * k, c + q * k), fill=f)
    o(r, body)
    if ring: o(r * .57, mark); o(r * .51, body)
    d.polygon([(c - r * .15 * k, c - r * .27 * k), (c - r * .15 * k, c + r * .27 * k), (c + r * .29 * k, c)], fill=mark); return im.resize((size, size), Image.LANCZOS)


def disc_white(): return disc(192, 92, "#D81E3A", "#FFFFFF")
def disc_dark(): return disc(192, 92, "#1DB45A", "#141414")
def disc_tonal(): return disc(192, 92, "#77AAFF", "#113388")
def disc_edge():
    """Vòng trắng ở ngoài cùng, trong lòng cùng màu với nền."""
    im = Image.new("RGBA", (192, 192), "#5B2BD8"); d = ImageDraw.Draw(im); d.ellipse((30, 30, 162, 162), fill="#FFFFFF"); d.ellipse((42, 42, 150, 150), fill="#5B2BD8"); d.polygon([(82, 66), (82, 126), (132, 96)], fill="#FFFFFF"); return im
def quarters():
    im = Image.new("RGBA", (192, 192)); d = ImageDraw.Draw(im)
    for i, c in enumerate(("#EA4335", "#4285F4", "#FBBC05", "#34A853")): d.pieslice((6, 6, 186, 186), i * 90, i * 90 + 90, fill=c)
    return im
def rimmed():
    im = Image.new("RGBA", (192, 192)); d = ImageDraw.Draw(im); d.rounded_rectangle((20, 6, 172, 186), 40, fill="#00B8C4"); d.rounded_rectangle((30, 16, 162, 176), 32, fill="#FFFFFF"); return im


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
    ("dia1", "Thu 13 dia do vong trang", "vn.thu.dia1", "vn.thu.dia1.Main", "adaptive:#FFFFFF:disc"),
    ("dia2", "Thu 14 dia do kieu cu", "vn.thu.dia2", "vn.thu.dia2.Main", "disc_white"),
    ("dia3", "Thu 15 dia xanh net den", "vn.thu.dia3", "vn.thu.dia3.Main", "disc_dark"),
    ("dia4", "Thu 16 dia hai sac xanh", "vn.thu.dia4", "vn.thu.dia4.Main", "disc_tonal"),
    ("dia5", "Thu 17 vong trang nen tim", "vn.thu.dia5", "vn.thu.dia5.Main", "disc_edge"),
    ("bon", "Thu 18 bon mau", "vn.thu.bon", "vn.thu.bon.Main", "quarters"),
    ("vien", "Thu 19 trang vien mau", "vn.thu.vien", "vn.thu.vien.Main", "rimmed"),
    ("la3", "Thu 20 app la trong suot", "vn.thu.latrong", "vn.thu.latrong.Main", "blank"),
    ("la4", "Thu 21 app la khong icon", "vn.thu.lakhong", "vn.thu.lakhong.Main", "none"),
    ("la5", "Thu 22 adaptive trong suot", "vn.thu.larong", "vn.thu.larong.Main", "adaptive:#00000000:blank"),
]
random.seed(1)
JUNK = bytes(random.randrange(256) for _ in range(900))
for n, label, pkg, act, kind in APPS:
    d = f"{OUT}/{n}"; r = d + "/res"; os.makedirs(r + "/drawable-nodpi"); os.makedirs(r + "/values"); os.makedirs(r + "/raw")
    icon = 'android:icon="@drawable/ic"'; open(r + "/values/s.xml", "w").write('<resources><string name="x">x</string></resources>')
    if kind.startswith("adaptive"):
        os.makedirs(r + "/drawable-anydpi-v26"); open(r + "/drawable-anydpi-v26/ic.xml", "w").write(ADAPT)
        im = disc(Z, 120, "#E81010", "#FFFFFF") if kind.endswith(":disc") else Image.new("RGBA", (Z, Z)) if kind.endswith(":blank") else fg()
        if kind.endswith("#FFFFFF"):
            px = im.load(); [px.__setitem__((x, y), (0, 104, 255, 255)) for x in range(Z) for y in range(Z) if px[x, y][:3] == (255, 255, 255) and px[x, y][3]]
        im.save(r + "/drawable-nodpi/fg.png"); open(r + "/values/c.xml", "w").write(f'<resources><color name="bg">{kind.split(":")[1]}</color></resources>')
    elif kind in globals(): globals()[kind]().save(r + "/drawable-nodpi/ic.png")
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
