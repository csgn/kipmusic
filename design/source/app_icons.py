"""Writes the app icons and their entries in the manifest: python3 design/source/app_icons.py

The colours are read from IconLook.kt. The note is drawn the way RunningNote.kt draws it at rest.
"""
import math, re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / 'app/src/main'
RES = MAIN / 'res'
KOTLIN = MAIN / 'kotlin/dev/kipmusic'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

text = (KOTLIN / 'data/IconLook.kt').read_text()
def table(name):
    body = text[text.index(f'enum class {name}('):].split('\n}')[0]
    return [(m[1], [f'#{x[2:]}' for x in re.findall(r'0x\w{6}', m[2])]) for m in re.finditer(r'^    (\w+)\((0x.*)\),$', body, re.M)]
SHOES, BACKS = table('IconShoe'), table('IconBack')
assert (len(SHOES), len(BACKS)) == (12, 8)

note = (KOTLIN / 'ui/RunningNote.kt').read_text()
def shape(name): return re.search(rf'const val {name} = "(.*)"', note)[1]

LEGS = [((5.8, 9.1), (3.6, 23), (1.95, 31.53), (0, 44.43), 12), ((32.9, 2.5), (35.6, 15), (32.85, 23.96), (30.9, 36.86), 0)]
THICK, WIDE, PARTS, SOCK, STRIPE, SAG, STEP, END = 5.27, 9, 24, .72, .815, .9, 1 / 38, 1.015

add = lambda p, q, k=1.0: (p[0] + q[0] * k, p[1] + q[1] * k)
def at(leg, t):
    l = 1 - t; k = (l**3, 3 * l * l * t, 3 * l * t * t, t**3)
    return tuple(sum(k[i] * leg[i][a] for i in range(4)) for a in (0, 1))
def way(leg, t):
    l = 1 - t; k = (l * l, 2 * l * t, t * t)
    d = [sum(k[i] * (leg[i + 1][a] - leg[i][a]) for i in range(3)) for a in (0, 1)]
    return d[0] / math.hypot(*d), d[1] / math.hypot(*d)
side = lambda v: (v[1], -v[0])
half = lambda t: (THICK + (WIDE - THICK) * (1 - t)**2) / 2
sock = lambda t: half(t) + .4 - .85 * (t - SOCK) / (1 - SOCK)
def line(points): return 'M' + 'L'.join(f'{x:.2f} {y:.2f}' for x, y in points) + 'Z'
def part(leg, a, b, wide, left=lambda t: -1):
    ts = [a + (b - a) * i / PARTS for i in range(PARTS + 1)]
    return line([add(at(leg, t), side(way(leg, t)), wide(t) * left(t)) for t in ts] + [add(at(leg, t), side(way(leg, t)), wide(t)) for t in ts[::-1]])
def ring(leg, t, a, b, wide):
    w = way(leg, t)
    def point(u, low):
        d = low + SAG * (1 - u * u)
        return add(add(at(leg, t), w, d), side(w), u * wide(t + d * STEP))
    us = [-1 + i / 4 for i in range(9)]
    return line([point(u, a) for u in us] + [point(u, b) for u in us[::-1]])

def fill(d, color, alpha=1): return f'<path android:pathData="{d}" android:fillColor="{color}"' + (f' android:fillAlpha="{alpha}"' if alpha != 1 else '') + ' />'
def stroke(d, color, width): return f'<path android:pathData="{d}" android:strokeColor="{color}" android:strokeWidth="{width}" android:strokeLineCap="round" />'
def blend(attr, d, color, more=''):
    return (f'<path android:pathData="{d}"{more}><aapt:attr name="android:{attr}"><gradient android:type="linear" android:startX="0" android:startY="-4" android:endX="0" android:endY="50" '
            f'android:startColor="#FFFFFF" android:endColor="{color}" /></aapt:attr></path>')
def lighter(c): return '#' + ''.join(f'{round(v + (255 - v) * .42):02X}' for v in (int(c[i:i + 2], 16) for i in (1, 3, 5)))

def front(colors):
    main, deep, shade, legs, lace, stripe = colors
    rim = lighter(main)
    out = []
    def foot(leg, *paths):
        x, y = leg[3]
        out.append(f'<group android:translateX="{x}" android:translateY="{y}" android:rotation="{leg[4]}" android:scaleX="-1.08" android:scaleY="1.08">')
        out.extend('  ' + p for p in paths); out.append('</group>')
    def draw(leg):
        foot(leg, fill(shape('MOUTH'), deep), stroke(shape('MOUTH'), rim, 1.1))
        out.append(blend('fillColor', part(leg, 0, SOCK + .02, half), legs))
        out.append(fill(part(leg, .2, SOCK + .02, half, lambda t: 1 - .72 * min((t - .2) / .2, 1)), shade, .2))
        out.append(fill(part(leg, SOCK, END, sock), '#FFFFFF'))
        out.append(fill(ring(leg, STRIPE, 0, 1.8, sock), stripe))
        out.append(fill(ring(leg, SOCK, .6, 2.3, sock), shade, .2))
        out.append(fill(part(leg, SOCK, END, sock, lambda t: .28), shade, .2))
        top, w, wide = at(leg, SOCK), way(leg, SOCK), sock(SOCK) - .1
        a, m, b = add(top, side(w), -wide), add(top, w, SAG * 1.6), add(top, side(w), wide)
        out.append(stroke(f'M{a[0]:.2f} {a[1]:.2f}Q{m[0]:.2f} {m[1]:.2f} {b[0]:.2f} {b[1]:.2f}', '#FFFFFF', 3.4))
        foot(leg, fill(shape('SHOE'), main), fill(shape('SHOE_SHADE'), shade, .32), fill(shape('SOLE'), main), fill(shape('SOLE_SHADE'), shade, .38),
             stroke(shape('LACES'), lace, 1.6), stroke(shape('RIM'), rim, 1.1))
    draw(LEGS[0])
    out.append(blend('strokeColor', 'M5.8 9.1L32.9 2.5', legs, ' android:strokeWidth="9" android:strokeLineCap="round"'))
    draw(LEGS[1])
    body = '\n'.join('    ' + l for l in out)
    return (f'<vector {NS} xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'  <!-- Written by design/source/app_icons.py -->\n'
            f'  <group android:scaleX="0.78" android:scaleY="0.78" android:translateX="46.16" android:translateY="30.64">\n{body}\n  </group>\n</vector>\n')

def back(colors):
    return f'<shape {NS} android:shape="rectangle">\n    <gradient android:angle="315" android:startColor="{colors[0]}" android:endColor="{colors[1]}" />\n</shape>\n'

def file(shoe, ground): return f'icon_{shoe}_{ground}'.lower()
for i, (name, colors) in enumerate(SHOES): (RES / f'drawable/{"ic_launcher_on" if i == 0 else "icon_on_" + name.lower()}.xml').write_text(front(colors))
for i, (name, colors) in enumerate(BACKS): (RES / f'drawable/{"ic_launcher_back" if i == 0 else "icon_back_" + name.lower()}.xml').write_text(back(colors))
doors = []
for i, (shoe, _) in enumerate(SHOES):
    for k, (ground, _) in enumerate(BACKS):
        first = i == k == 0
        (RES / f'mipmap-anydpi/{"ic_launcher" if first else file(shoe, ground)}.xml').write_text(
            f'<adaptive-icon {NS}>\n    <background android:drawable="@drawable/{"ic_launcher_back" if k == 0 else "icon_back_" + ground.lower()}" />\n'
            f'    <foreground android:drawable="@drawable/{"ic_launcher_on" if i == 0 else "icon_on_" + shoe.lower()}" />\n    <monochrome android:drawable="@drawable/ic_launcher_mono" />\n</adaptive-icon>\n')
        name = '.MainActivity' if first else f'.Icon{shoe}{ground}'
        icon = 'ic_launcher' if first else file(shoe, ground)
        doors.append(f'''        <activity-alias android:name="{name}" android:enabled="{str(first).lower()}" android:exported="true" android:icon="@mipmap/{icon}" android:targetActivity=".KipActivity">
            <intent-filter><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent-filter>
        </activity-alias>''')
manifest = MAIN / 'AndroidManifest.xml'
old = manifest.read_text()
start, end = '        <!-- App icons: written by design/source/app_icons.py -->\n', '        <!-- End of the app icons -->\n'
a, b = old.index(start) + len(start), old.index(end)
manifest.write_text(old[:a] + '\n'.join(doors) + '\n' + old[b:])
