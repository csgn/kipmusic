"""Splits the drawings of the approved prototype into the files the app reads.

Run: python3 design/source/export_scene.py
Output: app/src/main/assets/scene/
"""
import json, pathlib, re, subprocess, xml.dom.minidom

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/assets/scene"
page = (ROOT / "design/prototype/Main.dc.html").read_text()
script_at = page.index('<script type="text/x-dc"')
html, script = page[:script_at], page[script_at:]


def svg_at(start):
    depth = 0
    for m in re.finditer(r"<svg\b|</svg>", html[start:]):
        depth += -1 if m.group() == "</svg>" else 1
        if depth == 0:
            return html[start:start + m.end()]


def svg_with(text, after=0):
    return svg_at(html.rindex("<svg", 0, html.index(text, after)))


def group(text, start):
    """Returns the <g ...> element at start with its closing tag."""
    depth = 0
    for m in re.finditer(r"<g\b|</g>", text[start:]):
        depth += -1 if m.group() == "</g>" else 1
        if depth == 0:
            return text[start:start + m.end()]


def clean(svg):
    svg = svg.replace('<g class="br">', '<g data-n="br">')
    svg = re.sub(r' (class|ref|role|aria-[a-z]+|data-cam)="[^"]*"', "", svg)
    svg = re.sub(r"(\.\d*?[1-9])0+(?=[^\d])|\.0+(?=[^\d])", r"\1", svg)
    return re.sub(r"\s*\n\s*", "", svg).replace("></path>", "/>").replace("></circle>", "/>").replace("></use>", "/>")


def write(name, svg):
    svg = clean(svg)
    xml.dom.minidom.parseString(svg)
    (OUT / name).write_text(svg)


OUT.mkdir(parents=True, exist_ok=True)

# Shared parts. pw- and ps- are frozen pictures of the first-person view; the app draws that live.
parts = []
seen = set()
for holder in ('id="ss-pine"', 'id="empty"', 'id="i-sex-0"'):
    svg = svg_with(holder)
    for m in re.finditer(r'<g id="([^"]+)"', svg):
        if m.group(1) not in seen and not m.group(1).startswith(("pw-", "ps-")):
            seen.add(m.group(1))
            parts.append(group(svg, m.start()))
    parts += re.findall(r'<path id="[^>]*></path>', svg)
    parts += re.findall(r"<clipPath.*?</clipPath>", svg, re.S)
weather = html.index('<g id="g0wx"')
parts.append(group(html, weather))
known = "".join(parts)
for ref in set(re.findall(r'href="#([\w-]+)"', known)):
    assert f'id="{ref}"' in known, ref
write("parts.svg", "<svg><defs>" + "".join(parts) + "</defs></svg>")

write("side.svg", svg_with('ref="{{sv_f}}"'))

hand = html.index('data-cam="phone"')
palm = svg_at(html.index("<svg", hand))
fingers = svg_with('d="M-30 498L')
inner = lambda svg: svg[svg.index(">") + 1:svg.rindex("</svg>")]
write("hand.svg", "<svg><g id=\"palm\">" + inner(palm) + "</g><g id=\"fingers\">" + inner(fingers) + "</g></svg>")

back = html.index('href="#gb{{z_hr}}"')
body = svg_with('data-lg="0 0 24" d="M-6.0', back)
face = svg_with('href="#ff{{z_sx}}"', back)
write("selfie.svg", "<svg><g id=\"back\">" + inner(svg_with('href="#gb{{z_hr}}"')) + "</g><g id=\"body\">" + inner(body)
      + "</g><g id=\"face\">" + inner(face).replace('<g class="blink">', '<g data-n="blink">') + "</g></svg>")

apps = [svg_at(m.start()) for m in re.finditer(r'<svg aria-hidden="true" width="62" height="62" viewBox="0 0 84 84"', html)]
names = ["run", "music", "player", "calendar", "gallery", "medals", "podcast", "water", "character", "settings"]
assert len(apps) == len(names), len(apps)
write("apps.svg", "<svg>" + "".join(f'<g id="app-{n}">{inner(s)}</g>' for n, s in zip(names, apps)) + "</svg>")

# The place tables are computed in the prototype; the results are written out.
js = script[script.index(">") + 1:script.index("class Component")]
js = "\n".join(l for l in js.split("\n") if not l.startswith("const PIMG"))
tables = "SPR,SHD,PALM,CLOUD,HILL,HILL2,STAR,STAR2,CITY,PLACES,PUDS,PUDP,TRK,FOOT,PAL,PALX,TINT,WETK,TIMES,WX"
js += f"\nconst r=(k,v)=>typeof v==='number'?Math.round(v*1000)/1000:v;console.log(JSON.stringify({{{tables}}},r))"
data = json.loads(subprocess.run(["node", "-"], input=js, capture_output=True, text=True, check=True).stdout)
(OUT / "world.json").write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")))
for f in sorted(OUT.iterdir()):
    print(f.name, f.stat().st_size)
