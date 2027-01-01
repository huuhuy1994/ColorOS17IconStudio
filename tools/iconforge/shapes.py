"""Khối hình cơ bản trên lưới 100x100. Mỗi hàm trả về một mảnh SVG dùng currentColor."""
import math


def c(x, y, r): return f'<circle cx="{x}" cy="{y}" r="{r}"/>'
def el(x, y, rx, ry): return f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}"/>'
def r(x, y, w, h, q=0): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{q}"/>'
def p(d, rj=0):
    s = f' stroke="currentColor" stroke-width="{rj}" stroke-linejoin="round"' if rj else ''
    return f'<path d="{d}"{s}/>'
def l(d, w=8, cap="round"):
    return f'<path d="{d}" fill="none" stroke="currentColor" stroke-width="{w}" stroke-linecap="{cap}" stroke-linejoin="round"/>'
def ring(x, y, rad, w): return f'<circle cx="{x}" cy="{y}" r="{rad}" fill="none" stroke="currentColor" stroke-width="{w}"/>'
def rot(a, s, x=50, y=50): return f'<g transform="rotate({a} {x} {y})">{s}</g>'
def tr(s, x=0, y=0, k=1.0): return f'<g transform="translate({x} {y}) scale({k})">{s}</g>'
def at(s, cx, cy, k): return tr(s, cx - 50 * k, cy - 50 * k, k)
def txt(t, size=60, x=50, y=None, w=800, ls=0):
    y = y if y is not None else 50 + size * .36
    return (f'<text x="{x}" y="{y}" font-family="Inter" font-weight="{w}" font-size="{size}" '
            f'letter-spacing="{ls}" text-anchor="middle">{t}</text>')


def poly(pts, rj=0): return p("M" + "L".join(f"{x:.2f} {y:.2f}" for x, y in pts) + "Z", rj)
def star(x=50, y=50, ro=40, ri=None, n=5, rj=6, a0=-90):
    ri = ri or ro * .46
    pts = [(x + (ro if i % 2 == 0 else ri) * math.cos(math.radians(a0 + 180 / n * i)),
            y + (ro if i % 2 == 0 else ri) * math.sin(math.radians(a0 + 180 / n * i))) for i in range(2 * n)]
    return poly(pts, rj)
def ngon(x, y, rad, n, rj=6, a0=-90):
    return poly([(x + rad * math.cos(math.radians(a0 + 360 / n * i)), y + rad * math.sin(math.radians(a0 + 360 / n * i))) for i in range(n)], rj)
def gear(x=50, y=50, ro=42, ri=32, n=8, rj=5):
    pts, st = [], 360 / n
    for i in range(n):
        for f, rad in ((-.34, ri), (-.21, ro), (.21, ro), (.34, ri)):
            a = math.radians(-90 + st * (i + f))
            pts.append((x + rad * math.cos(a), y + rad * math.sin(a)))
    return poly(pts, rj) + c(x, y, ri * .97)
def spark(x=50, y=50, rad=46):
    k = rad / 46
    return tr(p("M0 -46C3 -15 15 -3 46 0C15 3 3 15 0 46C-3 15 -15 3 -46 0C-15 -3 -3 -15 0 -46Z", 3), x, y, k)
def heart(x=50, y=50, k=1.0):
    return at(p("M50 87C22 66 9 50 9 34C9 20 19 12 30 12C39 12 46 17 50 24C54 17 61 12 70 12C81 12 91 20 91 34C91 50 78 66 50 87Z", 3), x, y, k)
def shield(x=50, y=50, k=1.0): return at(p("M50 9C61 17 73 20 84 20V47C84 68 70 83 50 92C30 83 16 68 16 47V20C27 20 39 17 50 9Z", 5), x, y, k)
def drop(x=50, y=50, k=1.0): return at(p("M50 8C64 28 80 43 80 61C80 78 67 91 50 91C33 91 20 78 20 61C20 43 36 28 50 8Z", 3), x, y, k)
def bubble(x, y, w, h, q=16, tail="l"):
    x2, y2 = x + w, y + h
    t = f"M{x+w*.2} {y2-6}L{x+w*.14} {y2+15}L{x+w*.5} {y2-4}Z" if tail == "l" else f"M{x2-w*.2} {y2-6}L{x2-w*.14} {y2+15}L{x2-w*.5} {y2-4}Z"
    return r(x, y, w, h, q) + p(t, 3)
def plus(x, y, s, w): return r(x - w / 2, y - s / 2, w, s, w * .28) + r(x - s / 2, y - w / 2, s, w, w * .28)
def check(x=50, y=50, k=1.0, w=11): return at(l("M24 52L43 71L78 32", w / k), x, y, k)
def play(x=50, y=50, k=1.0): return at(p("M34 22L80 50L34 78Z", 10), x, y, k)
def bolt(x=50, y=50, k=1.0): return at(p("M58 8L24 56H46L40 92L76 42H53Z", 5), x, y, k)
def wifi(x, y, k=1.0, w=9, n=2):
    s = "".join(l(f"M{-14*i*k+x} {y-12*i*k}A{20*i*k} {20*i*k} 0 0 1 {14*i*k+x} {y-12*i*k}", w) for i in range(1, n + 1))
    return s
HANDSET = p("M33 14C36 14 39 16 40 19L46 34C47 37 46 40 44 42L38 48C43 58 49 64 59 69L65 62C67 60 70 59 73 60L87 66C90 67 92 70 92 73C92 85 83 93 71 91C40 86 17 62 13 33C12 22 21 13 33 14Z", 3)
CAR = (p("M22 46L30 26C32 21 36 19 41 19H59C64 19 68 21 70 26L78 46C86 48 90 53 90 60V72C90 75 88 77 85 77H15C12 77 10 75 10 72V60C10 53 14 48 22 46Z", 2)
       + r(15, 70, 17, 17, 5) + r(68, 70, 17, 17, 5))
CAR_K = p("M31 44L37 30C38 28 39 27 41 27H59C61 27 62 28 63 30L69 44Z", 2) + c(26, 59, 5.5) + c(74, 59, 5.5)
HOUSE = p("M50 13L89 46H79V80C79 84 76 87 72 87H28C24 87 21 84 21 80V46H11Z", 6)
CLOUD = c(33, 57, 19) + c(54, 45, 25) + c(74, 60, 16) + r(33, 50, 41, 26, 0)
DOC = p("M26 8H60L82 30V84C82 89 79 92 74 92H26C21 92 18 89 18 84V16C18 11 21 8 26 8Z", 2)
PLANE = p("M88 12C92 16 90 23 84 29L68 45L77 82L69 89L52 60L36 75L38 88L32 93L23 77L7 68L12 62L25 64L40 48L11 31L18 23L55 32L71 16C77 10 84 8 88 12Z", 3)
PERSON = c(50, 31, 18) + p("M16 84C16 66 31 56 50 56C69 56 84 66 84 84C84 88 81 90 78 90H22C19 90 16 88 16 84Z", 2)
PHONE_BODY = lambda x, y, w, h: r(x, y, w, h, w * .2)
