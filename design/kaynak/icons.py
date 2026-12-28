# option thumbnails, drawn with the live colours
from selfie import p,l,hr,hd,hD,sk,sD,top,tD,bot,ph,H
A=H('accIc')
def g(i,s): return f'<g id="i-{i}">{s}</g>'
hs=lambda s:f'<g transform="translate(24 70.500) scale(.62)">{s}</g>'
eyes='<ellipse cx="-5.500" cy="-77" rx="1.900" ry="2.600" fill="#1B1412"></ellipse><ellipse cx="5.500" cy="-77" rx="1.900" ry="2.600" fill="#1B1412"></ellipse>'
f0=p('M-14 -80Q-14 -95 0 -95Q14 -95 14 -80Q14 -60 0 -59Q-14 -60 -14 -80Z',sk); face=f0+eyes+l('M-4 -68.500Q0 -65.500 4 -68.500',1.8,'#7A2F2A')
cap=p('M-15 -77Q-18 -98 0 -98Q18 -98 15 -77Q14 -87 5 -89Q-6 -86 -11 -86Q-14 -83 -15 -77Z',hr)
import wear as w_
from wear import use,D as WD,c as ci,r as re_,ring,jw,bg,gv,so
no='<circle cx="24" cy="24" r="12" fill="none" stroke="#C3C7CF" stroke-width="3.500"></circle><path d="M16 32L32 16" stroke="#C3C7CF" stroke-width="3.500"></path>'
ln_=lambda d,w=3.6,c='#FFFFFF':f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"></path>'
bare=use('ff2')+eyes+l('M-4 -68.500Q0 -65.500 4 -68.500',1.8,'#7A2F2A')
o=[g('sex-0','<circle cx="24" cy="18" r="9" fill="none" stroke="#FFFFFF" stroke-width="3.600"></circle>'+ln_('M24 27V41M18 35H30')),g('sex-1','<circle cx="20" cy="28" r="9" fill="none" stroke="#FFFFFF" stroke-width="3.600"></circle>'+ln_('M27 21L37 11M28.500 11H37V19.500')),g('sex-2','<circle cx="24" cy="18" r="9" fill="none" stroke="#FFFFFF" stroke-width="3.600"></circle>'+ln_('M24 27V41')),
 g('skin-0',f'<circle cx="24" cy="24" r="15" style="fill: {sk}"></circle>')]
o+=[g(f'hair-{i}',hs(use(f'gb{i}')+bare+use(f'gf{i}'))) for i in range(8)]
o+=[g(f'beard-{i}',hs(use('ff2')+use(f'fd{i}')+eyes+('' if i==1 else l('M-4 -68Q0 -65 4 -68',1.6,'#7A2F2A')))) for i in range(4)]
o+=[g(f'head-{i}',hs(bare+use(f'fh{i}'))) for i in range(10)]
o+=[g(f'phone-{i}',hs(bare+use(f'fn{i}')) if i!=2 else no) for i in range(6)]
o+=[g('wire-0',ln_('M15 16L33 32L24 40V8L33 16L15 32',3.4,'#7FA6FF')),g('wire-1',ln_('M12 10V20Q12 30 22 30Q30 30 30 36')+'<rect x="26" y="30" width="8" height="8" rx="2" fill="#FFFFFF"></rect>'+ln_('M30 38V43',2.6)+'<circle cx="12" cy="9" r="4.500" fill="#FFFFFF"></circle>')]
o+=[g(f'glass-{i}',hs(bare+use(f'fq{i}'))) for i in range(4)]
ts=lambda s:f'<g transform="translate(24 41) scale(.62)">{s}</g>'
SA={0:l('M-17 -47L-24 -30M17 -47L24 -30',8,sk),1:l('M-17 -47L-24 -33M17 -47L24 -33',12,top),2:l('M-17 -48L-25 -24L-24 -4M17 -48L25 -24L24 -4',11,top),3:l('M-18 -47L-27 -28M18 -47L27 -28',14,top),4:l('M-17 -47L-24 -33M17 -47L24 -33',12,tD)}
o+=[g(f'top-{i}',ts(SA[k]+use(f'ft{i}'))) for i,k in enumerate(w_.SLV)]
o+=[g(f'pat-{i}',ts(SA[1]+use('ft0')+use(f'fpa{i}T'))) for i in range(6)]
bs=lambda s:f'<g transform="translate(24 7) scale(.46)">{s}</g>'
def lg(e,w,f,s=0): return ''.join(l(f'M{q*(7+3*s/70):.1f} {s}L{q*(7+3*e/70):.1f} {e}',w,f) for q in (-1,1))
hip=lambda f,w=15: p(f'M-{w} -4H{w}V8H-{w}Z',f)
BI={0:lg(20,16,bot),1:lg(70,13,bot),2:lg(62,16,bot)+lg(70,13,w_.bD,64),3:lg(9,16,bot),4:lg(36,18,bot),5:lg(70,13,'#3A3F4C')+lg(20,16,bot),6:lg(30,13.5,bot),7:lg(48,13,bot),8:lg(70,15.5,bot)+lg(68,2.4,w_.pat),9:lg(12,13,w_.bD)}
o+=[g(f'bot-{i}',bs(lg(70,10,sk)+s+(p('M-14 -4H14L24 26Q0 34 -24 26Z',bot) if i==9 else hip(bot)))) for i,s in BI.items()]
o+=[g(f'shoe-{i}',f'<g transform="translate(16 27) scale(1.450)">{use(f"fo{i}")}</g>') for i in range(3)]
ft=lambda s:f'<g transform="translate(18 -9) scale(1.050)">{l("M0 0V38",11,sk)}{s}<g transform="translate(0 38)">{use("fo0")}</g></g>'
o+=[g('sock-0',no)]+[g(f'sock-{i}',ft(use(f'sk{i}'))) for i in (1,2)]
hd_=lambda s:f'<g transform="translate(74 118) scale(1.550)">{l("M-32.300 -40L-32 -60",8.5,sk)+w_.hsk}{s}</g>'
o+=[g('glove-0',no)]+[g(f'glove-{i}',hd_(use(f'fg{i}'))) for i in (1,2)]
bk=lambda i:ts(use(f'fb{i}')+use('ft2')+use(f'fc{i}'))
o+=[g('bag-0',no),g('bag-1',ts(use('ft0')+use('fc1'))),g('bag-2',bk(2)),g('bag-3',f'<rect x="12" y="9" width="24" height="32" rx="8" style="fill: {bg}"></rect><rect x="15" y="25" width="18" height="12" rx="3.500" style="fill: {w_.bG}"></rect>'+l('M20 9Q20 5 24 5Q28 5 28 9',2.6,w_.bG)+l('M18 30H30',1.8,bg)),g('bag-4',l('M18 2L26 46',13,sk)+f'<g transform="translate(22 24) rotate(-10) scale(1.900)">{l("M-5 0H5",9,bg)}{re_(-4,-5.5,8,11,1.8,"#0E1015")}{re_(-2.7,-4,5.4,8,1,"#6E97FF")}</g>')]
o+=[g('jew-0',no),g('jew-1',f'<path d="M24 5V43" stroke-width="10" style="stroke: {jw}"></path>'+re_(13,13,22,22,6,'#0E1015')+ln_('M24 24V18M24 24H28.500',2.6,'#7CE0A3')),g('jew-2',f'<ellipse cx="24" cy="24" rx="14" ry="10" fill="none" stroke-width="4" style="stroke: {jw}"></ellipse>'+ci(24,34,3.6,jw)),g('jew-3',l('M9 9Q12 32 24 32Q36 32 39 9',3,jw)+ci(24,35,4.5,jw)),g('jew-4',ring(16,27,8,3.2,jw)+ring(33,27,8,3.2,jw)+ci(16,17,2.4,jw)+ci(33,17,2.4,jw))]
for i,wd in enumerate((5,8,12)): o.append(g(f'build-{i}',f'<circle cx="24" cy="11" r="5.500" style="fill: {sk}"></circle><path d="M{24-wd} 23Q{24-wd} 19 {28-wd} 19H{20+wd}Q{24+wd} 19 {24+wd} 23L{23+wd*.8:.1f} 42H{25-wd*.8:.1f}Z" style="fill: {sk}"></path>'))
sun=lambda x,y,r:f'<circle cx="{x}" cy="{y}" r="{r}" fill="#FFE05C"></circle>'
cl=lambda x,y,s=1,c='#DDE5EE':f'<path transform="translate({x} {y}) scale({s})" d="M0 0Q-8 0 -8 -6.500Q-8 -12 -2 -12Q1 -20 10 -20Q18 -19.500 20 -13Q29 -14 30 -6.500Q30 0 23 0Z" fill="{c}"></path>'
auto='<path d="M14 35L24 12L34 35M18 27H30" fill="none" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"></path>'
rain=lambda c:f'<path d="M17 31l-2.500 7M25 31l-2.500 7M33 31l-2.500 7" stroke="{c}" stroke-width="3" stroke-linecap="round"></path>'
wx=dict(auto=auto,clear=sun(24,24,9)+'<path d="M24 7V10M24 38V41M7 24H10M38 24H41M12 12L14 14M34 34L36 36M36 12L34 14M14 34L12 36" stroke="#FFE05C" stroke-width="3" stroke-linecap="round"></path>',cloud=sun(32,16,7)+cl(13,34),rain=cl(13,26)+rain('#6FB9F2'),storm=cl(13,25,1,'#9AA6B8')+'<path d="M26 25L18 35H23L20 43L31 31H26L29 25Z" fill="#FFE05C"></path>',snow=cl(13,26)+''.join(f'<circle cx="{x}" cy="{y}" r="2.300" fill="#FFFFFF"></circle>' for x,y in ((16,33),(24,38),(32,33))),fog='<path d="M10 16H34M15 24H39M9 32H33" stroke="#DDE5EE" stroke-width="4" stroke-linecap="round"></path>')
o+=[g('wx-'+k,v) for k,v in wx.items()]
sky=lambda a,b,c,x:f'<rect width="48" height="48" fill="{a}"></rect>{x}<rect y="29" width="48" height="19" fill="{b}"></rect><rect y="39" width="48" height="9" fill="{c}"></rect>'
o+=[g('time-auto',auto),g('time-dawn',sky('#F2B8A6','#7F9CC4','#E3C6A4','<circle cx="24" cy="29" r="8" fill="#FFE9A8"></circle>')),g('time-day',sky('#7CCBF6','#2E9BDD','#EBCB90',sun(31,14,6))),g('time-dusk',sky('#F08A4B','#8C3F6B','#B06A54','<circle cx="24" cy="29" r="9" fill="#FFD166"></circle>')),g('time-night',sky('#0A1430','#173A66','#3F3A46','<path d="M34 17A8.500 8.500 0 1 1 24 7A7 7 0 0 0 34 17Z" fill="#FFF1CC"></path>'))]
P=lambda bg,x:f'<rect width="48" height="48" fill="{bg}"></rect>{x}'
pn=lambda x,y,s,c:f'<path d="M{x} {y-22*s}L{x+8*s} {y}H{x-8*s}Z" fill="{c}"></path>'
o+=[g('place-0',P('#7CCBF6','<rect y="22" width="48" height="12" fill="#2E9BDD"></rect><path d="M0 34Q12 30 24 33T48 32V48H0Z" fill="#EBCB90"></path><path d="M34 42Q33 28 37 18" fill="none" stroke="#8A5A3C" stroke-width="3"></path><path d="M37 18Q28 12 24 20M37 18Q36 9 28 10M37 18Q44 10 48 18" fill="none" stroke="#2A9D6B" stroke-width="3.500" stroke-linecap="round"></path>')),
 g('place-1',P('#7CCBF6','<rect y="17" width="48" height="12" fill="#2E9BDD"></rect><path d="M0 27H48V48H0Z" fill="#525865"></path><path d="M0 26H48" stroke="#FFFFFF" stroke-width="3"></path><path d="M4 38H16M22 38H34M40 38H48" stroke="#FFD23F" stroke-width="3"></path>')),
 g('place-2',P('#BFE3C4','<rect y="36" width="48" height="12" fill="#C49A66"></rect>'+pn(9,37,1.1,'#2F8A5B')+pn(39,37,1.2,'#2F8A5B')+pn(24,38,1.5,'#1F7350'))),
 g('place-3',P('#8FD0F5','<path d="M-4 38L16 12L28 27L34 20L52 38Z" fill="#7890B8"></path><path d="M10 20L16 12L22 20L18 19L15 22Z" fill="#FFFFFF"></path><rect y="36" width="48" height="12" fill="#96CB70"></rect>')),
 g('place-4',P('#8FD0F5','<path d="M3 38V18H15V38ZM17 38V9H30V38ZM32 38V22H45V38Z" fill="#6F88AA"></path><path d="M21 15V32M26 15V32M9 23V33M38 27V34" stroke="#FFD98A" stroke-width="2.600" stroke-dasharray="3 3"></path><rect y="37" width="48" height="11" fill="#525865"></rect>')),
 g('place-5',P('#FFD9A8','<path d="M26 32L29 19H42L46 32Z" fill="#CF7A52"></path><path d="M0 34Q14 27 28 32T48 31V48H0Z" fill="#F0C284"></path><path d="M15 42V17M15 33H8V25M15 30H22V23" fill="none" stroke="#37895F" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"></path>'))]
o+=[g('main-0',f'<rect x="5" y="14" width="38" height="20" rx="10" style="fill: {H("pBg")}"></rect><path d="M21 20V28M27 20V28" stroke-width="3.500" style="stroke: {H("pFg")}"></path>'),g('side-0',f'<rect x="9" y="11" width="30" height="26" rx="12" style="fill: {H("sBg")}" stroke="#FFFFFF" stroke-opacity=".35"></rect><path d="M19 18V30L28 24Z" style="fill: {H("sFg")}"></path><path d="M30 18V30" stroke-width="3" style="stroke: {H("sFg")}"></path>'),g('acc-0',f'<path d="M7 24H41" stroke="#50545E" stroke-width="5" stroke-linecap="round"></path><path d="M7 24H27" stroke-width="5" stroke-linecap="round" style="stroke: {H("acc")}"></path><circle cx="27" cy="24" r="6" style="fill: {H("acc")}"></circle>')]
o+=[g(f'r-{i}',f'<rect x="7" y="12" width="34" height="24" rx="{r}" style="fill: {A}"></rect>') for i,r in enumerate((12,6,1))]
gt=['M24 19V30M24 30L21 42M24 30L27 42M24 21L19 30M24 21L29 30','M24 19L23 30M23 30L18 42M23 30L29 35L30 42M24 21L18 28M24 21L30 27','M26 18L22 29M22 29L16 35L8 34M22 29L31 32L30 41M25 20L17 21L15 27M25 20L31 26L36 22','M29 17L20 27M20 27L13 34L5 32M20 27L31 29L33 39M28 19L19 17L14 22M28 19L33 26L40 22']
hx=[(24,11),(25,11),(28,10),(33,10)]
o+=[g(f'gait-{i}',f'<circle cx="{x}" cy="{y}" r="5" fill="#FFFFFF"></circle><path d="{d}" fill="none" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"></path>') for i,(d,(x,y)) in enumerate(zip(gt,hx))]
ICONS='<svg aria-hidden="true" width="0" height="0" style="position: absolute"><defs>'+''.join(o)+'</defs></svg>'

c=lambda k:H('cv'+k)
COVER=f'<svg role="img" aria-label="Albüm kapağı: {H("title")}" width="342" height="300" viewBox="0 0 342 300" style="display: block; position: absolute; left: 0; top: 0"><rect width="342" height="300" style="fill: {c("A")}"></rect>'+''.join(f'<circle cx="171" cy="176" r="{r}" style="fill: {c(k)}"></circle>' for r,k in ((150,'B'),(112,'C'),(74,'D')))+f'<path d="M0 196Q43 176 86 196T171 196T257 196T342 196V300H0Z" style="fill: {c("E")}"></path><path d="M0 230Q43 210 86 230T171 230T257 230T342 230V300H0Z" style="fill: {c("F")}"></path><path d="M0 264Q43 244 86 264T171 264T257 264T342 264V300H0Z" style="fill: {c("A")}"></path></svg>'
