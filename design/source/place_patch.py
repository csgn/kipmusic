# places and ground weather: side scene, engine, edit screen, boards
from pathlib import Path
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
G=lambda n,s='':f"<g data-n=\"o{n}\">{s}<use href=\"#{{H('p{n}')}}\"></use></g>"
wt=lambda n:f"<g style=\"opacity: {{H('oPud')}}\"><use href=\"#{{H('w{n}')}}\"></use></g>"
foot="<g clip-path=\"url(#{uid}k)\"><g data-n=\"o9\" style=\"opacity: {H('oTrk')}\"><use href=\"#wt-foot\"></use></g></g>"
PL=("<clipPath id=\"{uid}k\"><rect x=\"0\" y=\"280\" width=\"172\" height=\"60\"></rect></clipPath><g style=\"display: {H('dOth')}\">"+G(1)+"<use href=\"#{H('pb')}\"></use><g style=\"display: {H('dCar')}; opacity: {H('oTrk')}\"><use href=\"#wt-trk\"></use></g>"+G(2)+f"<g data-n=\"o7\">{wt(7)}<use href=\"#{{H('p7')}}\"></use></g>"
 "<g style=\"display: {H('dCar')}\"><g data-n=\"c2\" transform=\"translate(-400 0)\"><use href=\"#sp-van\" transform=\"scale(-.62 .62)\"></use></g><g data-n=\"c1\" transform=\"translate(-400 0)\"><use href=\"#sp-car\" transform=\"scale(.78)\"></use></g></g>"
 f"<g data-n=\"o5\"><use href=\"#{{H('p5')}}\"></use>{wt(5)}</g>"+G(8)+f"<g data-n=\"o6\">{wt(6)}<use href=\"#{{H('p6')}}\"></use></g></g>"+foot
 +"<g style=\"opacity: {H('oPud')}\" fill=\"none\" stroke=\"#FFFFFF\" stroke-width=\"1.600\">"+''.join(f'<ellipse data-n="q{i}" cx="-50" cy="300" rx="1" ry=".4" opacity="0"></ellipse>' for i in range(9))+"</g>")
edit('scene2.py',[
 ("{lay('l1',twice(hills))}<rect x=\"0\" y=\"169\"","<g style=\"display: {H('dSea')}\">{lay('l1',twice(hills))}<rect x=\"0\" y=\"169\""),
 ("<rect x=\"0\" y=\"282\" width=\"390\" height=\"160\" {S('wet')}>","</g><g style=\"display: {H('dBeach')}\"><rect x=\"0\" y=\"282\" width=\"390\" height=\"160\" {S('wet')}>"),
 ("{lay('l5',twice(sand))}{lay('l6',twice(front))}",f"<g data-n=\"l5\">{wt(5)}{{twice(sand)}}</g><g data-n=\"l6\">{wt(6)}{{twice(front)}}</g></g>"+PL),
 ('["l6",1.4,0]]','["l6",1.4,0],["o1",.02,0],["o2",.3,0],["o7",.76,0],["o8",.87,0],["o5",1,0],["o9",1,0],["o6",1.4,0]]'),
 ('if(N.bolt)N.bolt',r'''const car=this.state.place==="road"||this.state.place==="city";if(car){mv("c1",(t*165)%1500-260,283);mv("c2",1300-(t*300+500)%2100,266.5)}
if(N.q0&&(this.wx==="rain"||this.wx==="storm"))for(let i=0;i<9;i++){const u=t*1.15+i/9,n=Math.floor(u),f=u-n,q=N["q"+i],y=i%3===2?360+RN(n*3+i)*220:290+RN(n*3+i)*42,x=RN(n*7+i*5)*470-f*lerpT(v,STR)*1.12*lerpT(v,CAD)/120/1.15;q.setAttribute("cx",x.toFixed(1));q.setAttribute("cy",y.toFixed(1));q.setAttribute("rx",(2+f*15).toFixed(1));q.setAttribute("ry",(.6+f*3.6).toFixed(1));q.setAttribute("opacity",(.8*(1-f)).toFixed(2))}
if(N.bolt)N.bolt'''),
 ("o.oStar=P.star*",r'''const pk=s.place||"beach",pl=pk!=="beach",pd=PLACES[pk],wet=wx==="rain"||wx==="storm",TRn=TINT[tk];Object.assign(o,palOf(pl?pk:"forest",tk,P.gray,W[1],wx==="snow",wet));
if(wet){o.sand=wetC(o.sand,tk);o.wet=wetC(o.wet,tk)}o.pud=mixc(mixc(P.sky2,P.gray,W[1]*.6),tk==="night"?"#5F7FA8":"#FFFFFF",tk==="night"?.3:.22);if(tk==="night")o.pud=mixc(o.pud,pk==="city"?"#D8A75C":"#86A6D2",.42);o.oLit=tk==="night"?.3:tk==="dusk"?.2:0;o.trk=pd&&pd.car?mixc(hx3("#5B616E",(v,j)=>v*TRn[0][j]),P.gray,.25):mixc(o.sand,"#5A6A80",.38);if(pl&&!pd.car)o.trk=mixc(o.g5,"#5A6A80",.42);
o.oPud=wet?.78:0;o.oTrk=wx==="snow"?.8:0;o.dBeach=pl?"none":"inline";o.dSea=!pl||pd.sea?"inline":"none";o.dOth=pl?"inline":"none";o.dCar=pl&&pd.car?"inline":"none";const ak=pl?pk:"forest",wk=pl&&pd.car?"road":"trail";["1","2","7","8","5","6","b"].forEach(k=>o["p"+k]="pl-"+ak+"-"+k);["5","6","7"].forEach(k=>o["w"+k]="wt-"+wk+"-"+k);o.pw="pw-"+ak;o.placeName=pl?pd.n:"Beach";
o.oStar=P.star*'''),
 ('o.sceneLabel=TN[tk]','o.sceneLabel=o.placeName+", "+TN[tk].toLocaleLowerCase("en")'),
])
a=open('app.py').read()
def one(x,y,n=1):
    global a; assert a.count(x)==n,(a.count(x),x[:90]); a=a.replace(x,y)
one('W3=open("w3.js").read()','_w=open("w3.js").read(); _i=_w.index("// the side scene"); W3=_w[:_i]+open("places.js").read()+_w[_i:]\nPLDEF="<svg aria-hidden=\\"true\\" width=\\"0\\" height=\\"0\\" style=\\"position: absolute\\"><defs>"+open("places.svgpart").read()+"</defs></svg>"')
one('wx:"auto",time:"auto",','place:"beach",wx:"auto",time:"auto",')
one('wx:s.wx,time:s.time,speed:s.speed}','place:s.place,wx:s.wx,time:s.time,speed:s.speed}')
one('l6:o(1.4,0),eb:','l6:o(1.4,0),eb:')
one('const g=cv.getContext("2d")','const SD=st.place!=="beach"?{...sd,l1:o(.02,0),l2:o(.3,0),l7:o(.76,0),l8:o(.87,0),B1:sd.l1,B2:sd.l2}:sd;const g=cv.getContext("2d")')
one('draw3(this.pen(g,V),c,e,sd);','{const pn=this.pen(g,V);if(st.place!=="beach")pn.pl=st.place;draw3(pn,c,e,SD)}')
one('ground:y=>{A(1);g.fillStyle=V.sea1;','ground:(y,k="sea1")=>{A(1);g.fillStyle=V[k];')
one('poly:(q,k,a,o)=>','polys:(L,k,a)=>{A(a);g.fillStyle=C(k);g.beginPath();for(const q of L){q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath()}g.fill()},\npoly:(q,k,a,o)=>')
one('if(q.length<3||!a)return;A(a,o);','if(q.length<3||!a||o&&!+V[o])return;A(a,o);')
one('[pick("Weather","wx",','[pick("Place","place",[["beach","Beach"],["road","Coast road"],["forest","Forest"],["mount","Mountain"],["city","City"],["desert","Desert"]]),pick("Weather","wx",')
one('"Weather":"wx",','"Place":"place","Weather":"wx",')
one(',k=Math.min((s.tl||{})[m]||0,T.length-1)',',k=Math.min((s.tl||{})[m]||0,T.length-1),isYer=T[k].l==="Place"')if ',k=Math.min((s.tl||{})[m]||0,T.length-1)' in a else one('k=Math.min((s.tl||{})[m]||0,T.length-1),','k=Math.min((s.tl||{})[m]||0,T.length-1),isYer=T[k].l==="Place",')
one('toolName:cut(c.l),','toolName:cut(c.l),isAuto:m===3&&!isYer,')
one('!((s.tl||{})[3])','((s.tl||{})[3]===1)')
one('editScene:()=>this.view("edit",null,{from:s.view,mode:"char",tab:3})','editScene:()=>this.view("edit",null,{from:s.view,mode:"char",tab:3,tl:{...(s.tl||{}),3:1}})')
i=a.index('Automatic: weather from your location'); j=a.rindex('<sc-if value="{{{{isScene}}}}"',0,i); a=a[:j]+a[j:].replace('{{{{isScene}}}}','{{{{isAuto}}}}',1)
one('Clothes, color, weather','Clothes, place, weather, color')
one('\'view:"edit",tab:3,time:"dusk",wx:"unknown"\'','\'view:"edit",tab:3,tl:{3:1},time:"dusk",wx:"unknown"\'')
one("('A-Theme','Theme settings'","""('A-Place','Choose a place to run','view:"edit",tab:3,place:"forest",time:"day",wx:"clear"','{}'),
('A-Forest','Forest','place:"forest",time:"day",wx:"clear"','{top:0,topC:"#FFD23F",botC:"#23304F",hair:5,hairC:"#2A1A14",head:3,headC:"#E5484D",skinC:"#7A4A2E"}'),
('A-Road','Coast road','place:"road",time:"dusk",wx:"clear"','{}'),
('A-City','City','place:"city",time:"night",wx:"rain"','{top:3,topC:"#FFD23F",bot:1,botC:"#6E97FF"}'),
('A-Mountain','Mountain','place:"mount",time:"dawn",wx:"snow"','{top:2,topC:"#E5484D",bot:2,botC:"#23304F",head:2,headC:"#FFD23F"}'),
('A-Desert','Desert','place:"desert",time:"day",wx:"clear"','{top:1,topC:"#FFFFFF",botC:"#2FA39A",glass:1}'),
('A-Theme','Theme settings'""")
i=a.index("def app(u):"); i=a.index("return f'''\n<div ref",i); a=a[:i]+"D=PLDEF.replace('{{','{{').replace('}}','}}')\n    "+a[i:]
i=a.index("return f'''\n<div ref"); j=a.index('overflow: hidden">',i)+len('overflow: hidden">'); a=a[:j]+'{D}'+a[j:]
open('app.py','w').write(a)
edit('index.py',[("n['sample']=","""n['tP']={"x":0,"y":-6780,"text":"A: Places to run","kind":"title1","maxW":2740}
for i,(f,l) in enumerate([('A-Place','A Place picker'),('A-Forest','A Forest'),('A-Road','A Coast road, sunset'),('A-City','A City, night, rain'),('A-Mountain','A Mountain, morning, snow'),('A-Desert','A Desert')]):
    b[f+'.dc.html']={"x":i*470,"y":-6500,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['sample']=""")])
a=open('app.py').read();a=a.replace('href="{{{{o.ic}}}}"','href="#{{{{o.ic}}}}"').replace('"#i-','"i-').replace('`#i-','`i-');open('app.py','w').write(a)
