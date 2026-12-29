# first person frame: the beach through the runner's eyes, the phone held in both hands
import re
H=lambda k:'{{'+k+'}}'
DAY=dict(sky='#4FB3F2',sky2='#BFE6FA',hill='#4A8F8C',sea1='#2484C6',sea2='#2E9BDD',sea3='#40B2E8',foam='#FFFFFF',wet='#CFA76E',sand='#EBCB90',trunk='#8A5A3C',frond='#2A9D6B',cel='#FFE05C',cloud='#FFFFFF',skin='#D79A6C',skinD='#A8764F',oStar='0',oCel='1',oCloud='.85',oRain='0',oSnow='0',oFog2='0',oGl='.75',dSun='inline',dMoon='none',hLx='0',hLy='0')
def palm(x,y,s,k=1): return f'<g transform="translate({x} {y}) scale({s*k:.3f} {s})"><path d="M0 0Q-4 -50 14 -104" fill="none" stroke-width="8" stroke-linecap="round" style="stroke: {H("trunk")}"></path><g fill="none" stroke-width="8" stroke-linecap="round" style="stroke: {H("frond")}"><path d="M14 -104Q-14 -126 -36 -100"></path><path d="M14 -104Q-4 -142 -30 -136"></path><path d="M14 -104Q24 -144 50 -138"></path><path d="M14 -104Q44 -124 62 -96"></path><path d="M14 -104Q34 -104 42 -78"></path></g></g>'
def cl(x,y,s): return f'<path transform="translate({x} {y}) scale({s})" d="M0 0Q-16 0 -16 -13Q-16 -25 -3 -25Q3 -42 22 -40Q38 -39 42 -26Q62 -28 63 -12Q63 0 48 0Z"></path>'
import random
R=random.Random(9)
rain=' '.join(f'M{R.randint(0,410)} {R.randint(-260,840)}l-7 26' for _ in range(80))
snow=''.join(f'<circle cx="{R.randint(0,390)}" cy="{R.randint(-260,840)}" r="{R.choice([1.8,2.6,3.4])}"></circle>' for _ in range(80))
def WORLD():
    s=open('world.svgpart').read(); i=s.index('<path',s.rindex('style="fill: {{cloud}}',0,s.index('{{hill}}'))); return s[:i]+f'<!--P--><g style="display: {H("dBeach")}"><!--/P-->'+s[i:]+f'<!--P--></g><g style="display: {H("dOth")}"><use href="#{H("pw")}"></use></g><!--/P-->'
def world(u): return f'''<svg aria-hidden="true" width="390" height="1160" viewBox="0 -300 390 1160" style="display: block; position: absolute; left: 0; top: -300px"><defs><linearGradient id="{u}pw" x1="0" y1="0" x2="0" y2="1"><stop offset="0" style="stop-color: {H('sky')}"></stop><stop offset="1" style="stop-color: {H('sky2')}"></stop></linearGradient></defs><g id="{u}wg">'''+WORLD().replace('UID',u)+f'''<g id="{u}wx"><path d="{rain}" fill="none" stroke="#CFE4F5" stroke-width="2" stroke-linecap="round" style="opacity: {H('oRain')}"></path><g fill="#FFFFFF" style="opacity: {H('oSnow')}">{snow}</g>
<rect x="0" y="-300" width="390" height="1160" fill="#DCE4EA" style="opacity: {H('oFog2')}"></rect></g></g></svg>'''
# one right hand: the palm is behind, the thumb runs up the right edge, four fingertips come round the left edge
palm=f'<path d="M430 900V620H384V740Q378 812 268 836V900Z" style="fill: {H("skinD")}"></path>'
TH='M432 890H344C352 852 368 826 371 790C373 756 367 716 364 680C361 650 357 622 357 600C357 580 364 569 374 570C386 571 393 584 397 612L432 700Z'
def tip(y,x,h):
    r=h/2; d=f'M-30 {y+4}L{x-r:.1f} {y}A{r*.86:.1f} {r:.1f} 0 0 1 {x-r:.1f} {y+h}L-30 {y+h+5}Z'
    return f'<path d="{d}" transform="translate(3 4)" fill="#000000" fill-opacity=".32"></path><path d="{d}" style="fill: {H("skin")}"></path><path d="M{x-r-6:.1f} {y+h*.24:.1f}H{x-r+2:.1f}A{r*.5:.1f} {h*.26:.1f} 0 0 1 {x-r+2:.1f} {y+h*.76:.1f}H{x-r-6:.1f}Q{x-r-10:.1f} {y+r:.1f} {x-r-6:.1f} {y+h*.24:.1f}Z" fill="#FFFFFF" fill-opacity=".45"></path>'
hand=tip(494,24,40)+tip(541,28,42)+tip(590,27,40)+tip(636,22,34)+f'<path d="{TH}" transform="translate(-3 4)" fill="#000000" fill-opacity=".34"></path><path d="{TH}" style="fill: {H("skin")}"></path><path d="M366 594C366 583 370 578 375 578C381 579 384 586 385 596C385 602 367 602 366 594Z" fill="#FFFFFF" fill-opacity=".45"></path><path d="M371 676Q378 671 385 675M372 684Q378 681 384 684" fill="none" stroke="#000000" stroke-opacity=".16" stroke-width="2" stroke-linecap="round"></path>'
lay=lambda s,z='':f'<svg aria-hidden="true" width="390" height="844" viewBox="0 0 390 844" style="position: absolute; left: 0; top: 0; pointer-events: none">{s}</svg>'
IW,IH=342,720
def phone(inner): return f'''{lay(palm)}<div style="position: absolute; left: 16px; top: 92px; width: 358px; height: 736px; border-radius: 46px; background: #000000; box-shadow: 0 0 0 2px #5B616C"></div><div style="position: absolute; left: 24px; top: 100px; width: {IW}px; height: {IH}px; border-radius: 38px; overflow: hidden; background: #000000">{inner}</div>{lay(hand)}'''
def pov(u,inner,flow=False):
    # flow: the live page. The picture behind the phone rides up with the gaze and scrolls during a run
    w=world(u)
    if flow: w=f'<div class="lift" style="position: absolute; inset: 0; transform: translateY({H("wTy")}px)">{w}<canvas data-flow="1" data-w="390" data-h="1160" data-x="0" data-y="300" aria-hidden="true" style="display: {H("dFlow")}; position: absolute; left: 0; top: -300px; width: 390px; height: 1160px"></canvas><svg aria-hidden="true" width="390" height="1160" viewBox="0 -300 390 1160" style="display: {H("dFlow")}; position: absolute; left: 0; top: -300px"><use href="#{u}wx"></use></svg></div>'
    return f'''<div data-cam="world" style="position: absolute; inset: 0; overflow: hidden">{w}</div><div style="position: absolute; inset: 0; perspective: 900px; overflow: hidden; pointer-events: none"><div data-cam="phone" style="position: absolute; left: 0; top: 0; width: 390px; height: 844px; pointer-events: auto; transform-origin: 195px 844px">{phone(inner)}</div></div>'''
KEEP={'sky','sky2','hill','sea1','sea2','sea3','foam','wet','sand','trunk','frond','cel','cloud','oStar','dSun','dMoon','sunX','sunY','shA','shB','shO'}
def static(s): s=re.sub(r'<!--P-->.*?<!--/P-->','',s,flags=re.S); s=re.sub(r'<path[^>]*opacity: \{\{oPud\}\}[^>]*></path>','',s); return re.sub(r'\{\{(\w+)\}\}',lambda m:m[0] if m[1] in KEEP else DAY.get(m[1],m[0]),s)
def povStatic(u,inner):
    a,b=pov(u,'@@').split('@@'); return static(a)+inner+static(b)
