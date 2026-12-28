# the wardrobe: every piece is drawn once, in hidden defs, with the live colours; the run view, the selfie and the thumbnails point at it
import selfie as sf
from selfie import p,l,hr,hd,hD,sk,sD,top,tD,bot,bD,ph,H
pD,so,gv,bg,bG,jw,gl,pat=[H(k) for k in ('phoneD','sock','glove','bag','bagD','jew','glass','pat')]
Z=lambda k:'{{z_'+k+'}}'
D={}
def d(i,s): D[i]=s
def use(i,x=''): return f'<use href="#{i}"{x}></use>'
W='#FFFFFF'; K='#0E1015'
def c(x,y,r,f,x2=''): return f'<circle cx="{x}" cy="{y}" r="{r}" style="fill: {f}"{x2}></circle>'
def ring(x,y,r,w,f): return f'<circle cx="{x}" cy="{y}" r="{r}" fill="none" stroke-width="{w}" style="stroke: {f}"></circle>'
def r(x,y,w,h,q,f,x2=''): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{q}" style="fill: {f}"{x2}></rect>'
def ln(a,b,w,f): return f'<path d="M0 {a}V{b}" fill="none" stroke-linecap="round" style="stroke: {f}; stroke-width: {w}"></path>'
def butt(s): return s.replace('stroke-linecap="round"','stroke-linecap="butt"')
wa,wb,wc,wd,we,wf=[H(k) for k in ('wa','wb','wc','wd','we','wf')]
OFF='empty'; d(OFF,'')
TOPS=[(0,'Tişört'),(4,'Bol tişört'),(5,'Polo'),(1,'Atlet'),(6,'Kısa atlet'),(2,'Uzun kollu'),(7,'Fermuarlı'),(8,'Kapüşonlu'),(9,'Yelek'),(3,'Yağmurluk')]
SLV=[1,0,2,2,3,1,0,2,2,4]                       # sleeve of each top: none, short, long, wide short, short of the layer below
BOTS=[(0,'Şort'),(3,'Kısa şort'),(4,'Uzun şort'),(5,'Şort + tayt'),(6,'Kısa tayt'),(7,'Kapri tayt'),(1,'Tayt'),(2,'Eşofman'),(8,'Pantolon'),(9,'Etek')]
HEADS=[(0,'Yok'),(1,'Şapka'),(5,'Ters şapka'),(6,'Siperlik'),(8,'Enselikli'),(7,'Kova şapka'),(2,'Bere'),(3,'Saç bandı'),(9,'Bandana'),(4,'Başörtüsü')]
HAIRS=[(0,'Yok'),(1,'Kısa'),(6,'Küt'),(2,'Uzun'),(3,'At kuyruğu'),(7,'Örgü'),(4,'Topuz'),(5,'Afro')]
PHONES=[(2,'Yok'),(0,'Kulak üstü'),(1,'Kulak içi'),(3,'Kancalı'),(4,'Boyun bantlı'),(5,'Açık kulak')]
# ------------------------------------------------ run view (side), two shades: near and far limb
for f in ('','D'):
    T,B,S,G,N,SH=H('top'+f),H('bot'+f),H('skin'+f),H('glove'+f),H('sock'+f),H('shoe'+f); BD=H('botD')
    TD='#14161C'
    # thigh 0..40, shin 0..38
    th={0:ln(0,19,wb,B),1:ln(0,40,wc,B),2:ln(0,40,wb,B),3:ln(0,9,wb,B),4:ln(0,35,wf,B),5:ln(0,40,wc,TD)+ln(0,17,wb,B),6:ln(0,29,wc,B),7:ln(0,40,wc,B),8:ln(0,40,wb,B)+(l('M0 0V40',2.2,pat) if not f else ''),9:ln(0,16,wc,BD)}
    sn={1:ln(0,27,wd,B),2:ln(0,26,wa,B)+ln(25,27,wd,BD),5:ln(0,27,wd,TD),7:ln(0,11,wd,B),8:ln(0,20,wa,B)+butt(ln(0,32,wa,B))+(l('M0 0V30',2.2,pat) if not f else '')}
    for i in range(10): d(f'th{i}{f}',th[i]); d(f'sn{i}{f}',sn.get(i,''))
    d('sk0'+f,''); d('sk1'+f,ln(29,36,9.6,N)); d('sk2'+f,ln(9,36,10.2,N)+butt(ln(5,8,11,pat if 0 else N)))
    body=f'<path d="M-7 -4H4C8 0 14 1 18 3Q21 5 20 9H-7Q-9 2 -7 -4Z" style="fill: {SH}"></path>'
    lace='<path d="M4 -2L8 -4M8 0L12 -2" stroke="#1B1412" stroke-opacity=".35" stroke-width="1.600" stroke-linecap="round"></path>'
    d('fo0'+f,body+lace+'<path d="M-8 8H20" stroke="#DDE3EE" stroke-width="3" stroke-linecap="round"></path>')
    d('fo1'+f,body+lace+'<path d="M12 1Q20 2 20 9H12Z" fill="#2B2F3A"></path><path d="M-8 8.500H20" stroke="#2B2F3A" stroke-width="3" stroke-linecap="round"></path><path d="M-7 10.500H20" stroke="#2B2F3A" stroke-width="3" stroke-dasharray="3.500 2.500"></path>')
    d('fo2'+f,f'<path d="M-7 -13H5L6 -4C9 0 14 1 18 3Q21 5 20 9H-7Q-9 -2 -7 -13Z" style="fill: {SH}"></path><path d="M3 -9H7M4 -5H9M7 -1L11 -2" stroke="#1B1412" stroke-opacity=".35" stroke-width="1.600" stroke-linecap="round"></path><path d="M-8 8H20" stroke="#DDE3EE" stroke-width="3" stroke-linecap="round"></path>')
    # upper arm 0..25, forearm 0..21, hand at 24
    for i,(u,e) in enumerate([('',''),(ln(0,12,wa,T),''),(ln(0,25,wa,T),ln(0,15,wd,T)+butt(ln(14,18,wd,H('topD')))),(ln(0,16,wf,T),''),(ln(0,12,wa,H('topD')),'')]): d(f'ua{i}{f}',u); d(f'fa{i}{f}',e)
    d('gv0'+f,''); d('gv1'+f,c(0,24,6.4,G)+butt(ln(13.5,20,9.5,G))); d('gv2'+f,c(0,22.5,6.2,G)+butt(ln(13.5,20,9.5,G))+c(1.5,27.5,3.4,S))
for i,s in enumerate(['M-12 4Q-10 -8 -8.500 -20Q-11 -34 -11.500 -45Q-10 -56 0 -56Q9 -56 11.500 -46Q15.500 -39 14 -34Q9.500 -27 8.500 -19Q9.500 -7 11 4Q0 8 -12 4Z','M-10 4L-13.500 -43Q-13 -57 0 -57Q14 -57 15.500 -43L10.500 4Q0 8 -10 4Z','M-10 4L-12 -44Q-11 -56 0 -56Q12 -56 13 -43L10 4Q0 8 -10 4Z','M-12 9L-14 -44Q-12 -58 0 -58Q14 -57 15 -43L13 9Q0 13 -12 9Z']): D[f'sp{i}']=f'<path id="sp{i}" d="{s}"></path>'
cp=lambda i,u: f'<clipPath id="{i}">{use(u)}</clipPath>'
D['clips']=cp('scT','sp'+Z('sx'))+cp('scL','sp3')+cp('fcT','fp'+Z('sx'))+cp('fcL','fp3')
fill=lambda i,f: use(i,f' style="fill: {f}"')
tb=fill('sp'+Z('sx'),top); loose=fill('sp3',top); inT=lambda s,q='scT': f'<g clip-path="url(#{q})">{s}</g>'
skT=fill('sp'+Z('sx'),sk)
strap='M-20 -38Q-7 -42 -8 -60H5Q6 -46 20 -42'
zip_=l('M8 -54V9',2,tD)
d('to0',tb); d('to2',tb); d('to1',skT+inT(p(strap+'V20H-20Z',top))); d('to6',skT+inT(p(strap+'V-23H-20Z',top)+l('M-20 -24H20',3,tD)))
d('to3',loose+p('M-13 -44Q-20 -62 -4 -62L4 -54Z',tD)+l('M8 -54L8 9M-13 -2L13 -2',2.5,tD)); d('to4',loose)
d('to5',tb+p('M-7 -58Q1 -63 8 -56L6 -51Q0 -56 -8 -52Z',tD)+l('M8 -53V-42',2,tD))
d('to7',tb+l('M-4 -60L4 -59',9,top)+l('M8 -57V-38',2,tD)+l('M-8 -58Q0 -53 8 -57',1.6,tD))
d('to8',loose+p('M-4 -60Q-19 -62 -17 -47Q-12 -41 -3 -50L6 -55Z',tD)+l('M4 -8L12 -14',2.4,tD)+l('M5 -52Q8 -46 7 -42',1.8,pat))
d('to9',tb+loose+l('M-14 -40Q0 -36 14 -40M-13 -27Q0 -23 14 -27M-13 -14Q0 -10 13 -14M-12 -1Q0 3 13 -1',2,tD)+l('M-5 -59L4 -58',9,top)+l('M9 -56V9',2,tD))
PT={0:l('M-20 -27H20',4,pat),1:'',2:l('M-20 -40H20M-20 -30H20M-20 -20H20M-20 -10H20M-20 0H20',3.4,pat),3:p('M-20 -24H20V14H-20Z',tD)+l('M-20 -24H20',3,pat),4:p('M4 -46L-7 -26H0L-4 -10L9 -31H2L7 -46Z',pat),5:l('M-18 -2L18 -46',7,pat)}
for i,s in PT.items(): d(f'pa{i}T',inT(s)); d(f'pa{i}L',inT(s,'scL')); d(f'fpa{i}T',inT(s,'fcT')); d(f'fpa{i}L',inT(s,'fcL'))
d('skirt',p('M-11 -4H11L20 17Q0 25 -20 17Z',bot)+l('M-6 -1L-11 19M3 -1V21M9 -1L13 18',1.6,bD))
flask=lambda x,y,s=1: f'<g transform="translate({x} {y}) scale({s})"><rect x="-3.500" y="0" width="7" height="13" rx="3" fill="#BFE6FA"></rect><path d="M0 -3V0" stroke="#2B2F3A" stroke-width="3.400"></path></g>'
d('bb0','');d('bf0','');d('bb1','');d('bf1',l('M-11 0Q0 3 11 0',4,bg)+r(1,-9,18,14,5,bg)+l('M5 -4H15',1.8,bG))
d('bb2',p('M-9 -53Q-20 -52 -20 -38L-18 -22Q-14 -18 -8 -20Z',bG)); d('bf2',inT(p('M-20 -60H8L10 -22H3L2 -40Q-4 -46 -10 -40L-20 -20Z',bg),'scL')+l('M-9 -28H9',3,bG)+flask(7,-43))
d('bb3',r(-32,-53,24,44,8,bg)+r(-34,-30,14,17,5,bG)+l('M-24 -46H-14',2,bG)); d('bf3',l('M-7 -54Q9 -52 7 -36Q3 -20 -9 -17',4.5,bG))
d('bb4','');d('bf4',''); d('ab',f'<path d="M-5 9H5" stroke-width="13" style="stroke: {bg}"></path>'+r(-4,2,8,14,2,K)+r(-2.7,4,5.4,10,1,'#6E97FF'))
d('watch',l('M-4 15H4',3.2,bG if 0 else jw)+r(-3.6,11.5,7.2,7.2,2.2,K)+c(0,15,1.5,'#7CE0A3')); d('brac',l('M-4.500 10.500Q0 12 4.500 10.500',2.2,jw))
d('neckl',l('M-5 -56Q5 -49 10 -53',1.8,jw)+c(8.5,-49.5,2.2,jw)); d('ear',ring(1,-64.5,2.7,1.5,jw))
# head, side
head={1:p('M-8 -78Q-8 -95 6 -95Q19 -95 19 -82L30 -80Q31 -77 28 -77L-8 -77Z',hd),
 2:p('M-9 -80Q-10 -100 6 -100Q21 -100 20 -81Z',hd)+l('M-8 -81Q6 -86 19 -82',7,hD)+c(5,-101,5,hD),
 3:l('M-7 -82Q6 -88 18 -84',6,hd),
 4:p('M-10 -72Q-13 -97 6 -98Q21 -98 20 -85Q12 -88 9 -80Q6 -70 12 -60Q8 -48 -4 -46Q-16 -46 -14 -58Z',hd),
 5:p('M20 -80Q20 -96 6 -96Q-9 -96 -9 -82L-20 -79Q-22 -76 -18 -75L-8 -77Q6 -84 20 -80Z',hd)+l('M-9 -82Q6 -88 19 -83',2.2,hD),
 6:l('M-8 -80Q6 -87 18 -84',6,hd)+p('M16 -87L31 -81Q32 -78 28 -78L15 -80Z',hD),
 7:p('M-6 -84Q-6 -101 6 -101Q18 -101 18 -84Z',hd)+p('M-7 -88Q6 -84 19 -88L28 -78Q6 -83 -17 -77Z',hD),
 8:p('M-8 -82Q-17 -66 -16 -53L-3 -56L-2 -74Z',hD)+p('M-8 -78Q-8 -95 6 -95Q19 -95 19 -82L30 -80Q31 -77 28 -77L-8 -77Z',hd),
 9:p('M-7 -83L-20 -86L-16 -80L-22 -73L-7 -78Z',hD)+p('M-9 -79Q-10 -97 6 -97Q20 -97 19 -82Q6 -88 -9 -79Z',hd)+''.join(c(x,y,1.3,W) for x,y in ((-3,-86),(4,-91),(11,-88),(3,-85),(12,-93)))}
for i in range(10): d(f'hd{i}',head.get(i,''))
cap_=p('M-8 -70Q-12 -95 6 -96Q21 -96 19 -82Q10 -86 3 -82L0 -70Z',hr)
for i in range(8):
    d(f'hb{i}',{2:p('M-8 -86Q-18 -70 -13 -48Q-4 -46 3 -52L2 -74Z',hr),4:c(-9,-92,8,hr),5:c(0,-83,20,hr),6:p('M-8 -88Q-17 -72 -12 -58Q-4 -55 3 -58L3 -76Z',hr)}.get(i,''))
    d(f'ht{i}',{3:p('M2 -4Q-16 -4 -23 14Q-24 20 -20 24Q-14 14 2 8Z',hr),7:''.join(c(x,y,q,hr) for x,y,q in ((-3,2,6),(-8,9,5.6),(-11,17,5.2),(-12.5,25,4.6)))+l('M-16 29L-9.500 30.500',2.4,hd)+c(-14,34,3.4,hr)}.get(i,''))
    d(f'hf{i}',cap_ if i else '')
d('be0','');d('be1',p('M1 -73Q3 -58 10 -58Q19 -58 18 -70Q12 -66 8 -70Z',hr));d('be2',l('M12.500 -69.500Q16 -71 18.500 -69',3,hr));d('be3',f'<g opacity=".5">{D["be1"]}</g>'+D['be2'])
d('gl0','');d('gl1',f'<path d="M8 -80H21L20 -74Q13 -71 9 -76ZM8 -79L0 -77" stroke-width="1.500" style="fill: {gl}; stroke: {gl}"></path>')
d('gl2',p('M7 -82H22Q22 -73 15 -73Q9 -73 7 -77Z','#FF9A3D')+l('M7 -82H22M8 -80L-1 -77',2.2,gl)+l('M15 -79L18 -76',1.3,W)); d('gl3',ring(14.5,-77,4.4,1.7,gl)+l('M10 -78L0 -77',1.7,gl))
d('ph0',l('M2 -74Q0 -92 6 -99',4,ph)+c(2,-73,6.5,ph)+c(2,-73,2.8,pD)); d('ph1',c(3,-73,3.4,ph)+l('M4 -72L5.500 -67',2.8,ph)); d('ph2','')
d('ph3',c(3,-73,3.4,ph)+l('M4 -75Q1 -84 -3 -77Q-4 -72 -2 -69',2.3,ph)); d('ph4',c(3,-73,3.2,ph)+l('M2 -72Q-3 -64 -6 -57',1.5,ph)+l('M-9 -57Q-4 -52 5 -52',3.6,ph)); d('ph5',c(8,-73,3.2,ph)+l('M8 -75Q4 -86 -1 -77Q-3 -71 -11 -74',2.8,ph))
d('wi0','');d('wi1',l('M4 -68Q9 -56 12 -42Q14 -20 8 2',1.7,ph))
d('fs0',p('M-6 -77Q-6 -91 6 -91Q18 -91 18 -78L21 -73L18 -71Q18 -62 9 -62Q-6 -62 -6 -77Z',sk)); d('fs1',p('M-6 -77Q-6 -91 6 -91Q18 -91 18 -78L21.500 -73L18.500 -71L18.500 -65Q17 -61 10 -61Q-6 -62 -6 -77Z',sk)); d('fs2',D['fs0'])
d('ls0',l('M13 -80.500L17 -81.500',1.5,'#1B1412')); d('ls1',l('M10.500 -82.500L16.500 -82.500',2,'#1B1412')); d('ls2','')
S=lambda n,f='': use(n+(f if f else ''))
def leg(f): return (f'<g data-n="th{f}">{ln(0,40,wa,H("skin"+f))}{use("th"+Z("bt")+f)}<g transform="translate(0 40)"><g data-n="kn{f}">{ln(0,38,wd,H("skin"+f))}{use("sk"+Z("sk")+f)}{use("sn"+Z("bt")+f)}{ln(34,36,10,H("shoe"+f))}'
    f'<g transform="translate(0 38)"><g data-n="an{f}">{use("fo"+Z("sh")+f)}</g></g></g></g></g>')
def arm(f): return (f'<g transform="translate(0 -47)"><g data-n="ar{f}">{ln(0,25,we,H("skin"+f))}{use("ua"+Z("sl")+f)}'+('' if f else use(Z('ab')))+f'<g transform="translate(0 25)"><g data-n="el{f}">{ln(0,21,8,H("skin"+f))}{c(0,24,5.5,H("skin"+f))}{use("fa"+Z("sl")+f)}{use("gv"+Z("gv")+f)}'+('' if f else use(Z('jB'))+use(Z('jW')))+'</g></g></g></g>')
headS=f'''<g transform="translate(-1 6)">{use('hb'+Z('hr'))}<g transform="translate(-6 -84)"><g data-n="tail">{use('ht'+Z('hr'))}</g></g>{use('fs'+Z('sx'))}<ellipse data-n="eye" cx="13.500" cy="-77" rx="1.600" ry="2.300" fill="#1B1412"></ellipse>{use('ls'+Z('sx'))}{use('be'+Z('be'))}{use('hf'+Z('hr'))}{use(Z('jE'))}{use('gl'+Z('gg'))}{use('hd'+Z('hh'))}{use('wi'+Z('wr'))}{use('ph'+Z('pn'))}</g>'''
runner=f'''<g transform="translate(190 303) scale(1.12) translate(-190 -303)"><ellipse cx="190" cy="304" rx="30" ry="4.500" fill="#000000" opacity=".2"></ellipse><g style="opacity: {H('shO')}"><g transform="translate(190 304)"><g style="transform: matrix(1, 0, {H('shA')}, {H('shB')}, 0, 0)"><g transform="translate(-5 -86)" fill="none" stroke="#000000" stroke-linecap="round"><g data-n="sbob"><g data-n="sthD"><path d="M0 0V40" stroke-width="15"></path><g transform="translate(0 40)"><g data-n="sknD"><path d="M0 0V38" stroke-width="11"></path><g transform="translate(0 38)"><g data-n="sanD"><path d="M-5 6H15" stroke-width="9"></path></g></g></g></g></g><g data-n="sth"><path d="M0 0V40" stroke-width="15"></path><g transform="translate(0 40)"><g data-n="skn"><path d="M0 0V38" stroke-width="11"></path><g transform="translate(0 38)"><g data-n="san"><path d="M-5 6H15" stroke-width="9"></path></g></g></g></g></g><g data-n="slean2"><g transform="translate(0 -47)"><g data-n="sarD"><path d="M0 0V25" stroke-width="9"></path><g transform="translate(0 25)"><g data-n="selD"><path d="M0 0V24" stroke-width="8"></path></g></g></g></g><g transform="translate(0 -47)"><g data-n="sar"><path d="M0 0V25" stroke-width="9"></path><g transform="translate(0 25)"><g data-n="sel"><path d="M0 0V24" stroke-width="8"></path></g></g></g></g><path d="M0 -4V-46" stroke-width="24"></path><path d="M5 -76V-75" stroke-width="29"></path></g></g></g></g></g></g><g transform="translate(185 217)"><g data-n="bob"><g data-n="lean">{arm('D')}</g>{leg('D')}{leg('')}<g data-n="lean2">{use(Z('skt'))}<path d="M1 -54L4 -66" stroke-width="9" stroke-linecap="round" style="stroke: {sk}"></path><g style="transform: scaleX({H('bx')})">{use('bb'+Z('bb'))}{use('to'+Z('tp'))}{use('pa'+Z('pt'))}{use(Z('jN'))}{use('bf'+Z('bb'))}</g>{headS}{arm('')}</g></g></g></g>'''
# ------------------------------------------------ front view
for i,s in enumerate(['M-13.500 -48Q-14.500 -55 -7 -57H7Q14.500 -55 13.500 -48Q13 -36 10.800 -25Q11 -10 14 3Q0 7 -14 3Q-11 -10 -10.800 -25Q-13 -36 -13.500 -48Z','M-15.500 -48Q-16.500 -56 -7 -58H7Q16.500 -56 15.500 -48L12.500 3Q0 7 -12.500 3Z','M-14 -48Q-15 -55 -7 -57H7Q15 -55 14 -48L13 3Q0 7 -13 3Z','M-16 -48Q-17 -56 -7 -58H7Q17 -56 16 -48L16.500 8Q0 12 -16.500 8Z']): D[f'fp{i}']=f'<path id="fp{i}" d="{s}"></path>'
fT=fill('fp'+Z('sx'),top); fL=fill('fp3',top); fS=fill('fp'+Z('sx'),sk); inF=lambda s,q='fcT': inT(s,q)
sho=p('M-20 -46Q-20 -55 -7 -58H7Q20 -55 20 -46L13 -30H-13Z',top)
fst='M-12.500 -60H-7Q0 -40 7 -60H12.500Q10 -46 17 -36'
hzip=l('M0 -48V6',2,tD)
d('ft0',fT+sho);d('ft2',fT+sho);d('ft1',fS+inF(p(fst+'V20H-17V-36Q-10 -46 -12.500 -60Z',top)));d('ft6',fS+inF(p(fst+'V-23H-17V-36Q-10 -46 -12.500 -60Z',top)+l('M-20 -24H20',3,tD)))
d('ft3',fL+sho+p('M-12 -60Q0 -48 12 -60L15 -52Q0 -40 -15 -52Z',tD)+hzip+l('M-12 -14H-5M5 -14H12',2,tD)); d('ft4',fL+sho.replace('L13 -30H-13Z','L15 -30H-15Z'))
d('ft5',fT+sho+p('M-10 -59L0 -50L10 -59L12 -54L4 -46L0 -50L-4 -46L-12 -54Z',tD)+l('M0 -49V-37',2,tD)); d('ft7',fT+sho+p('M-8 -62H8L10 -54Q0 -48 -10 -54Z',top)+l('M-9 -54Q0 -48 9 -54',1.6,tD)+l('M0 -60V-34',2,tD))
d('ft8',fL+sho+p('M-13 -58Q0 -70 13 -58L11 -50Q0 -42 -11 -50Z',tD)+l('M-4 -46V-34M4 -46V-34',1.7,pat)+p('M-9 -4L-6 -16H6L9 -4Z',tD)); d('ft9',fL+p('M-16 -46Q-17 -56 -7 -58H7Q17 -56 16 -46V-30H-16Z',top)+l('M-15 -38H15M-15 -25H15M-15 -12H15M-15 1H15',2,tD)+p('M-9 -62H9L11 -53Q0 -47 -11 -53Z',tD)+l('M0 -50V9',2,'#14161C'))
from math import hypot
LG=[((-6,2),(-22,36),(-20,72),20),((8,2),(9,42),(9,77),-5)]
def pts(h,k,a,q):
    if q: return [((1-t)**2*h[0]+2*t*(1-t)*k[0]+t*t*a[0],(1-t)**2*h[1]+2*t*(1-t)*k[1]+t*t*a[1]) for t in [i/24 for i in range(25)]]
    return [(h[0]+(k[0]-h[0])*i/12,h[1]+(k[1]-h[1])*i/12) for i in range(12)]+[(k[0]+(a[0]-k[0])*i/12,k[1]+(a[1]-k[1])*i/12) for i in range(13)]
def seg(P,a,b): return 'M'+'L'.join(f'{x:.1f} {y:.1f}' for x,y in P[round(a*24):round(b*24)+1])
fl={i:'' for i in range(10)}; fsk={0:'',1:'',2:''}; fsh={0:'',1:'',2:''}; bare=''
for li,(h,k,a,turn) in enumerate(LG):
    P=pts(h,k,a,turn>0); z=lambda e,w,f,s=0: l(seg(P,s,e),w,f).replace('<path ',f'<path data-lg="{li} {round(s*24)} {round(e*24)}" ',1)
    bare+=z(1,11,sk)
    for i,s in {0:z(.33,15.5,bot),1:z(1,12.5,bot),2:z(.92,16,bot)+z(1,12.5,bD,.93),3:z(.17,15.5,bot),4:z(.52,17.5,bot),5:z(1,12.5,'#14161C')+z(.3,15.5,bot),6:z(.42,13,bot),7:z(.68,12.5,bot),8:butt(z(1,15,bot))+z(.97,2.2,pat),9:z(.25,12.5,bD)}.items(): fl[i]+=s
    fsk[1]+=z(1,11.8,so,.88); fsk[2]+=z(1,12.2,so,.62)
    g=f'<g data-fk="{li}" transform="translate({a[0]} {a[1]}) rotate({turn})">'; e='</g>'
    lc='<path d="M-4 4H4M-4 10H4" stroke="#1B1412" stroke-opacity=".35" stroke-width="2" stroke-linecap="round"></path>'
    up=f'<path d="M-7 0Q-8 -7 0 -7Q8 -7 7 0L8 18Q7.500 27 0 27Q-7.500 27 -8 18Z" style="fill: {H("shoe")}"></path>'
    so_=lambda f: f'<path d="M-8 0Q-9 -8 0 -8Q9 -8 8 0L9.500 20Q8.500 31 0 31Q-8.500 31 -9.500 20Z" fill="{f}"></path>'
    fsh[0]+=g+so_('#DCE3EE')+up+lc+e; fsh[1]+=g+so_('#2B2F3A').replace('></path>',' stroke="#2B2F3A" stroke-width="2.500" stroke-dasharray="3.500 3"></path>')+up+p('M-8 19Q0 14 8 19Q7 27 0 27Q-7 27 -8 19Z','#2B2F3A')+lc+e; fsh[2]+=g+so_('#DCE3EE')+up+r(-7.5,-15,15,16,4,H('shoe'))+l('M-5 -9H5',1.6,'#1B1412')+lc+e
for i in range(10): d(f'fl{i}',fl[i])
for i in range(3): d(f'fk{i}',fsk[i]); d(f'fo{i}F',fsh[i])
d('fskirt',p('M-13 -2H13L22 21Q0 29 -22 21Z',bot)+l('M-7 0L-12 24M0 0V26M7 0L12 24',1.6,bD))
AR='M-14 -50L-35 -32L-32 -60'
for i,s in enumerate(['',l('M-14 -50L-27.500 -39',11,top),l('M-14 -50L-35 -32L-32.500 -55',11.5,top)+butt(l('M-33.400 -49L-32.600 -57',11.8,tD)),l('M-14 -50L-30.500 -36',14,top),l('M-14 -50L-27.500 -39',11,tD)]): d(f'fa{i}F',s)
fing='M-33 -69L-37.500 -83','M-30 -69.500L-28 -84','M-28 -64L-26 -68.500'
def hand(f,x): return l(fing[0],4.2+x,f)+l(fing[1],4.2+x,f)+l(fing[2],3.6+x,f)+f'<ellipse cx="-31.500" cy="-64" rx="{5.8+x}" ry="{6.6+x}" style="fill: {f}"></ellipse>'
hsk=hand(sk,0)+l('M-34 -65Q-30.500 -67.500 -27.500 -64',1.3,sD)
d('fg0','');d('fg1',hand(gv,.7)+l('M-32.500 -56L-32.200 -58',11,gv)+l('M-34 -65Q-30.500 -67.500 -27.500 -64',1.3,H('gloveD')))
d('fg2',l('M-33 -69L-34.700 -75M-30 -69.500L-29.200 -76',5.2,gv)+f'<ellipse cx="-31.500" cy="-64" rx="6.500" ry="7.300" style="fill: {gv}"></ellipse>'+l('M-32.500 -56L-32.200 -58',11,gv)+l('M-34 -65Q-30.500 -67.500 -27.500 -64',1.3,H('gloveD')))
d('fjW',f'<g transform="translate(-33.300 -49) rotate(6)"><path d="M-5 0H5" stroke-width="4.200" style="stroke: {jw}"></path>'+r(-4.2,-4.2,8.4,8.4,2.4,K)+l('M0 0V-2.400M0 0H1.800',1.1,'#7CE0A3')+'</g>'); d('fjB',l('M-38.500 -42.500Q-34 -40.500 -29.500 -42',2.4,jw)+c(-34,-41,1.5,jw))
d('fjN',l('M-8 -57Q0 -42 8 -57',1.7,jw)+c(0,-48.5,2.4,jw)); d('fjE',ring(-14.5,-67.5,2.7,1.5,jw)+ring(14.5,-67.5,2.7,1.5,jw))
d('fb0','');d('fc0','');d('fb1','');d('fc1',l('M-13 0Q0 5 13 0',4,bg)+r(-10,-7,20,14,5,bg)+l('M-6 -2H6',1.8,bG)); d('fb2',''); d('fc2',p('M-14 -54L-5 -58L-4 -22H-13Z',bg)+p('M14 -54L5 -58L4 -22H13Z',bg)+l('M-5 -32H5M-5 -42H5',2.2,bG)+flask(-9,-42,.95)+flask(9,-42,.95))
d('fb3',r(-19,-61,38,52,9,bG)); d('fc3',l('M-9 -56Q-13 -40 -12 -20M9 -56Q13 -40 12 -20',4.5,bG)+l('M-11 -36H11',2,bG)); d('fb4','');d('fc4','')
d('fab',f'<g transform="translate(-24 -41.500) rotate(49)"><path d="M-6 0H6" stroke-width="9" style="stroke: {bg}"></path>'+r(-4,-5.5,8,11,1.8,K)+r(-2.7,-4,5.4,8,1,'#6E97FF')+'</g>')
for i in range(8):
    d(f'gb{i}',{2:p('M-16 -82Q-21 -54 -15 -42Q0 -36 15 -42Q21 -54 16 -82Z',hr),3:p('M8 -88Q28 -86 25 -58Q24 -48 19 -46Q21 -62 11 -74Z',hr),4:c(0,-101,8,hr),5:c(0,-83,23,hr),6:p('M-15 -86Q-23 -66 -18 -57Q0 -52 18 -57Q23 -66 15 -86Z',hr),7:''.join(''.join(c(s*x,y,q,hr) for x,y,q in ((15,-72,5),(17.5,-64,5),(18.5,-56,4.7),(18.5,-48,4.3)))+l(f'M{s*15.5} -43.500H{s*21.5}',2.4,hd)+c(s*18.5,-39.5,3.2,hr) for s in (-1,1))}.get(i,''))
    d(f'gf{i}',p('M-15 -77Q-18 -98 0 -98Q18 -98 15 -77Q14 -87 5 -89Q-6 -86 -11 -86Q-14 -83 -15 -77Z',hr) if i else '')
ears=c(-14,-76,3.2,sk)+c(14,-76,3.2,sk)
d('ff0',ears+p('M-14 -80Q-14 -95 0 -95Q14 -95 14 -80Q13.500 -61 0 -58.500Q-13.500 -61 -14 -80Z',sk)); d('ff1',ears+p('M-14 -80Q-14 -95 0 -95Q14 -95 14 -80L13.500 -69Q10.500 -58.500 0 -58.500Q-10.500 -58.500 -13.500 -69Z',sk)); d('ff2',ears+p('M-14 -80Q-14 -95 0 -95Q14 -95 14 -80Q14 -60 0 -59Q-14 -60 -14 -80Z',sk))
brow=lambda w: l('M-8 -83.500Q-5.500 -85 -3 -83.500M3 -83.500Q5.500 -85 8 -83.500',w,'#1B1412')
d('fe0',brow(1.2)+l('M-8.500 -79.500L-10.300 -81.300M8.500 -79.500L10.300 -81.300M-7.500 -80.700L-8.600 -82.300M7.500 -80.700L8.600 -82.300',1.2,'#1B1412')); d('fe1',brow(2.2)); d('fe2',brow(1.4))
d('fd0','');d('fd1',p('M-14 -75Q-13 -57 0 -56Q13 -57 14 -75Q11 -68 6 -71H-6Q-11 -68 -14 -75Z',hr)); d('fd2',l('M-5 -70.800Q-2.500 -72.500 0 -71.300Q2.500 -72.500 5 -70.800',2.4,hr)); d('fd3',f'<g opacity=".5">{D["fd1"]}</g>'+D['fd2'])
d('fq0','');d('fq1',f'<g style="fill: {gl}"><rect x="-11.500" y="-82" width="10" height="8" rx="3.200"></rect><rect x="1.500" y="-82" width="10" height="8" rx="3.200"></rect></g>'+l('M-2 -79H2M-11 -80L-14 -79M11 -80L14 -79',1.6,gl)+f'<g opacity=".5">{l("M-9.500 -77.500L-7 -80.500M3.500 -77.500L6 -80.500",1.2,W)}</g>')
d('fq2',p('M-13 -83H13Q14 -73 6 -73Q2 -73 0 -76Q-2 -73 -6 -73Q-14 -73 -13 -83Z','#FF9A3D')+l('M-14 -82.500H14',2.4,gl)+l('M-9 -76L-5.500 -80M4 -76L7.500 -80',1.3,W)); d('fq3',ring(-5.7,-78,4.9,1.6,gl)+ring(5.7,-78,4.9,1.6,gl)+l('M-1 -78.500H1M-10.600 -79L-14 -78.500M10.600 -79L14 -78.500',1.6,gl))
brim=p('M-17 -85Q0 -77 17 -85Q18 -91 0 -91.500Q-18 -91 -17 -85Z',hD); crown=p('M-15.500 -84Q-16 -100 0 -100Q16 -100 15.500 -84Z',hd)
fh={1:crown+brim,2:p('M-15.500 -86Q-16 -103 0 -103Q16 -103 15.500 -86Z',hd)+l('M-13 -87Q0 -90 13 -87',7,hD)+c(0,-105,5.5,hD),3:l('M-13.500 -88Q0 -91.500 13.500 -88',6,hd),
 4:p('M-18 -78Q-19 -101 0 -101Q19 -101 18 -78Q20 -52 12 -46H-12Q-20 -52 -18 -78ZM0 -90Q-11.500 -90 -11.500 -77Q-11.500 -62 0 -62Q11.500 -62 11.500 -77Q11.500 -90 0 -90Z',hd,None,'fill-rule="evenodd"'),
 5:p('M-15.500 -83Q-16 -100 0 -100Q16 -100 15.500 -83Q0 -90 -15.500 -83Z',hd)+p('M-6.500 -87Q0 -97 6.500 -87Q0 -88.500 -6.500 -87Z',H('capGap'))+l('M-14.500 -84.500Q0 -90 14.500 -84.500',2.6,hD),
 6:l('M-13.500 -88.500Q0 -91.500 13.500 -88.500',6,hd)+p('M-18 -85Q0 -76.500 18 -85Q18 -90 0 -90Q-18 -90 -18 -85Z',hD),
 7:p('M-13.500 -87Q-13 -103 0 -103Q13 -103 13.500 -87Z',hd)+p('M-14 -91Q0 -87 14 -91L23 -82Q0 -76 -23 -82Z',hD),
 8:p('M-15 -86Q-21 -70 -19 -56L-12 -60L-13 -78ZM15 -86Q21 -70 19 -56L12 -60L13 -78Z',hD)+crown+brim,
 9:p('M12 -88L25 -92L21 -86L27 -79L13 -84Z',hD)+p('M-15.500 -83Q-16.500 -100 0 -100Q16.500 -100 15.500 -83Q0 -90 -15.500 -83Z',hd)+''.join(c(x,y,1.4,W) for x,y in ((-10,-89),(-4,-94),(3,-90),(9,-94),(-1,-98),(11,-88)))}
for i in range(10): d(f'fh{i}',fh.get(i,''))
two=lambda f: f(-1)+f(1)
d('fn0',l('M-16.500 -78Q-18 -100.500 0 -100.500Q18 -100.500 16.500 -78',4,ph)+two(lambda s: r(-21 if s<0 else 13.5,-84,7.5,15,3.7,ph)+l(f'M{s*17.2} -80V-73',1.6,pD)))
d('fn1',two(lambda s: c(s*14,-75.5,3,ph)+l(f'M{s*14.3} -74L{s*13.7} -69',2.6,ph))); d('fn2',''); d('fn3',two(lambda s: c(s*13.6,-75,3,ph)+l(f'M{s*13.5} -77Q{s*14.5} -84 {s*18} -80Q{s*19} -75 {s*16.5} -72',2,ph)))
d('fn4',two(lambda s: c(s*14,-75,2.9,ph)+l(f'M{s*14} -73Q{s*15.5} -62 {s*10} -56',1.4,ph))+l('M-11 -57Q0 -44 11 -57',3.6,ph)); d('fn5',two(lambda s: c(s*12.7,-75,2.9,ph)+l(f'M{s*12.8} -77Q{s*14} -85 {s*18} -80Q{s*19.5} -76 {s*17} -73',2.6,ph)))
d('fw0','');d('fw1',l('M-14 -70Q-14 -56 0 -46Q14 -56 14 -70',1.4,ph)); d('fv0',''); d('fv1',l('M0 -50V-36Q1 -16 9 0',1.3,ph)+r(-1.2,-42,2.4,6,1.2,ph))
# holding arm in the picture plane
W0_=sf.W
sh3,cf3=sf.taper(sf.S,sf.E,sf.X,20,lambda t:W0_(t)+7+12*t,.25,4)
d('fr0','');d('fr1',p(sf.short,top)+l(sf.cuff,2.4,tD));d('fr2',p(sf.lng,top)+l('M239 178Q246 184 255 178M243 187Q249 189 255 184',2,tD));d('fr3',p(sh3,top)+l(cf3,2.4,tD));d('fr4',p(sf.short,tD)+l(sf.cuff,2.4,top))
bx=lambda s: f'<g style="transform: scaleX({H("bx")})">{s}</g>'
legsF=bare+use('fk'+Z('sk'))+use('fl'+Z('bt'))+use('fo'+Z('sh')+'F')
bodyF=l('M0 -52V-64',11,sD)+p('M-7 -58Q0 -51 7 -58L7 -60H-7Z',sk)+bx(use('ft'+Z('tp'))+use('fpa'+Z('pt'))+use(Z('fN'))+use('fc'+Z('bb')))
free=l(AR,8.5,sk)+use('fa'+Z('sl')+'F')+use(Z('fA'))+hsk+use('fg'+Z('gv'))+use(Z('fB'))+use(Z('fW'))
faceF=use('ff'+Z('sx'))+use('fd'+Z('be'))+use('gf'+Z('hr'))+sf.face[sf.face.index('<g class="blink">'):sf.face.index('</g>',sf.face.index('<g class="blink">'))+4]+use('fe'+Z('sx'))+l('M-1 -73.500Q0 -72.500 1.500 -73.500',1.4,sD)+sf.face[sf.face.rindex('<path d="M-5 -69.500'):]
hatF=use(Z('fE'))+use('fq'+Z('gg'))+use('fh'+Z('hh'))+use('fw'+Z('wr'))+use('fn'+Z('pn'))
def apply(scene2):
    scene2.runner=runner
    a=sf.plane.index('<g class="br">'); sf.plane=sf.plane[:a]+f'<g data-sr="b"><g class="br">{legsF}{use(Z("fskt"))}<g transform="translate(2 0) rotate(-5)">{bx(use("fb"+Z("bb")))}{bodyF}{use("fv"+Z("wr"))}<g data-sr="a">{free}</g></g></g></g></svg>'
    wrap=lambda s: f'<g data-sr="h"><g class="nod"><g transform="translate({sf.CX-4} 278) scale(2.15) rotate(9 0 -58)">{s}</g></g></g></svg>'
    b=sf.behind.index('<g class="nod">'); sf.behind=sf.behind[:b]+wrap(use('gb'+Z('hr')))
    skin=p(sf.skin,sk)+f'<path d="M243 179Q249 183 255 178" fill="none" stroke-width="2" stroke-linecap="round" style="stroke: {sD}"></path>'
    b=sf.head.index('>')+1; sf.head=sf.head[:b]+'<g data-sr="r">'+skin+use('fr'+Z('sl'))+'</g>'+wrap(faceF+hatF)
RAW=('sp','fp','clips')
DEFS='<svg aria-hidden="true" width="0" height="0" style="position: absolute"><defs>'+''.join(s if k.startswith(('sp','clips')) or k in ('fp0','fp1','fp2','fp3') else f'<g id="{k}">{s}</g>' for k,s in D.items())+'</defs></svg>'
if __name__=='__main__': print(len(D),len(DEFS),len(runner))
