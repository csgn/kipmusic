# sun and moon follow the clock, shadows follow the light, a breather during the run
import re
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
LIGHT=r'''// sunrise and sunset for today's date (41 degrees north until the phone's own place is known)
const [SR,SS]=(()=>{const d=new Date(),n=Math.floor((d-new Date(d.getFullYear(),0,0))/864e5),e=-23.44*Math.cos(2*Math.PI*(n+10)/365)*Math.PI/180,H=Math.acos(-Math.tan(.7156)*Math.tan(e))*12/Math.PI;return [13-H,13+H]})();
const nowH=()=>{const d=new Date();return d.getHours()+d.getMinutes()/60+d.getSeconds()/3600},timeH=t=>typeof t==="number"?t:t==="dawn"?SR+.6:t==="day"?SR+(SS-SR)*.34:t==="dusk"?SS-.45:t==="night"?23:nowH();
const phase=h=>{const K=[[SR-1,"night"],[SR+.2,"dawn"],[SR+.9,"dawn"],[SR+2,"day"],[SS-2,"day"],[SS-.7,"dusk"],[SS+.1,"dusk"],[SS+1.1,"night"]];if(h<=K[0][0]||h>=K[7][0])return ["night","night",0];for(let i=1;i<8;i++)if(h<=K[i][0])return [K[i-1][1],K[i][1],K[i-1][1]===K[i][1]?0:(h-K[i-1][0])/(K[i][0]-K[i-1][0])]};
// one arc from the left horizon to the right one; the shadow falls away from it, long when it is low
const lightAt=(h,cel)=>{const up=h>=SR&&h<=SS,p=up?(h-SR)/(SS-SR):((h-SS+24)%24)/(24-SS+SR),alt=4*p*(1-p),kx=Math.max(-1.15,Math.min(1.15,(1-2*p)*1.25/(alt*.9+.25)));return {mx:(20+350*p).toFixed(1),my:(176-126*alt).toFixed(1),sunX:(195+(p-.5)*300).toFixed(1),sunY:(60-42*alt).toFixed(1),dSun:up?"inline":"none",dMoon:up?"none":"inline",shA:(-kx).toFixed(3),shB:(-(.1+.16*alt)).toFixed(3),shC:kx.toFixed(3),shD:(-(.16+.2*alt)).toFixed(3),shBx:(kx*20).toFixed(1),shO:((up?.3*(.45+.55*Math.min(1,alt*3)):.17)*cel).toFixed(3)}};
'''
s=open('scene2.py').read()
def one(a,b,n=1):
    global s; assert s.count(a)==n,(s.count(a),a[:80]); s=s.replace(a,b)
i=s.index('const hourTime='); j=s.index('\n',i)+1; s=s[:i]+LIGHT+s[j:]
one('sceneVals(){const s=this.state,c=s.c,wx=s.wx==="auto"||s.wx==="unknown"?"clear":s.wx,tk=s.time==="auto"?hourTime(new Date().getHours()):s.time,','''sceneVals(){const h=timeH(this.state.time),[a,b,t]=phase(h),o=this.sv1(a);if(t){const q=this.sv1(b);for(const k in q){const x=o[k],y=q[k];if(typeof y==="number"&&typeof x==="number")o[k]=x+(y-x)*t;else if(x!==y&&/^#[0-9a-f]{6}$/i.test(y)&&/^#[0-9a-f]{6}$/i.test(x))o[k]=mixc(x,y,t)}if(t>.5)o.sceneLabel=q.sceneLabel;o.skyInk=o.ink(o.sky)}return Object.assign(o,lightAt(h,o.oCel))}
sv1(tk){const s=this.state,c=s.c,wx=s.wx==="auto"||s.wx==="unknown"?"clear":s.wx,''')
one('M30 110Q195 -10 360 110','M20 176Q195 -76 370 176')
one('<ellipse cx="4" cy="32" rx="34" ry="6" fill="#000000" opacity=".22"></ellipse>',"<ellipse cx=\"4\" cy=\"32\" rx=\"34\" ry=\"6\" fill=\"#000000\" opacity=\".22\" style=\"transform: translate('+H('shBx')+'px, 0px)\"></ellipse>")
one("palms=palms.replace(","SHM=\"transform: matrix(1, 0, \"+H('shA')+\", \"+H('shB')+\", 0, 0)\"\npalms=''.join(f'<g transform=\"translate({x} {y}) scale({k})\" style=\"opacity: {H(\"shO\")}\"><path style=\"{SHM}\" fill=\"#000000\" d=\"M-4 0L8 -96C-30 -84 -44 -100 -34 -112C-20 -136 -4 -142 14 -118C34 -146 54 -136 50 -122C64 -104 40 -84 18 -96L4 0Z\"></path></g>' for x,y,k in ((120,300,1.15),(560,302,.95)))+palms.replace(")
one('rot=(k,a)=>N[k]&&N[k].setAttribute("transform","rotate("+a.toFixed(2)+")"),mv=(k,x,y)=>N[k]&&N[k].setAttribute("transform","translate("+x.toFixed(2)+" "+y.toFixed(2)+")");','put=(k,q)=>{if(N[k])N[k].setAttribute("transform",q);if(N["s"+k])N["s"+k].setAttribute("transform",q)},rot=(k,a)=>put(k,"rotate("+a.toFixed(2)+")"),mv=(k,x,y)=>put(k,"translate("+x.toFixed(2)+" "+y.toFixed(2)+")");')
open('scene2.py','w').write(s)
# the shadow figure moves with the same joints
w=open('wear.py').read(); a='<ellipse cx="190" cy="304" rx="40" ry="5" fill="#000000" opacity=".35"></ellipse>'
if a in w:
    ln=lambda d,k:f'<path d="{d}" stroke-width="{k}"></path>'
    leg=lambda f:f'<g data-n="sth{f}">{ln("M0 0V40",15)}<g transform="translate(0 40)"><g data-n="skn{f}">{ln("M0 0V38",11)}<g transform="translate(0 38)"><g data-n="san{f}">{ln("M-5 6H15",9)}</g></g></g></g></g>'
    arm=lambda f:f'<g transform="translate(0 -47)"><g data-n="sar{f}">{ln("M0 0V25",9)}<g transform="translate(0 25)"><g data-n="sel{f}">{ln("M0 0V24",8)}</g></g></g></g>'
    fig=f'''<ellipse cx="190" cy="304" rx="30" ry="4.500" fill="#000000" opacity=".2"></ellipse><g style="opacity: {{H('shO')}}"><g transform="translate(190 304)"><g style="transform: matrix(1, 0, {{H('shA')}}, {{H('shB')}}, 0, 0)"><g transform="translate(-5 -86)" fill="none" stroke="#000000" stroke-linecap="round"><g data-n="sbob">{leg("D")}{leg("")}<g data-n="slean2">{arm("D")}{arm("")}<path d="M0 -4V-46" stroke-width="24"></path><path d="M5 -76V-75" stroke-width="29"></path></g></g></g></g></g></g>'''
    w=w.replace(a,fig); open('wear.py','w').write(w)
s=open('selfie.py').read(); a='<ellipse cx="-3" cy="96" rx="36" ry="16" fill="#000000" opacity=".22"></ellipse>'
one(a,"<ellipse cx=\"-3\" cy=\"96\" rx=\"33\" ry=\"14\" fill=\"#000000\" opacity=\".16\"></ellipse><g transform=\"translate(-3 98)\" style=\"opacity: {H('shO')}\"><path style=\"transform: matrix(1, 0, {H('shC')}, {H('shD')}, 0, 0)\" fill=\"#000000\" d=\"M-20 0L-14 -60C-26 -96 -24 -118 -9 -122C-24 -150 -14 -172 0 -172C14 -172 24 -150 9 -122C24 -118 26 -96 14 -60L20 0Z\"></path></g>")
open('selfie.py','w').write(s)
# app: the clock moves the light, music no longer does
s=open('app.py').read()
one('mx:(30+3.3*p).toFixed(1),my:(110-2.4*p*(1-p/100)).toFixed(1),','')
one('sd={mx:30+3.3*pc,my:110-2.4*pc*(1-pc/100),','sd={mx:+V.mx,my:+V.my,')
one('const pn=this.pen(g,V);','const pn=this.pen(g,V);pn.sx=+V.sunX;pn.sy=+V.sunY;pn.shA=+V.shA;pn.shB=+V.shB;pn.shO=+V.shO;')
one('this.t=setInterval(()=>{const q=this.state;if(q.active){','if(this.state.brk)this.brkRun();if(this.state.lapse)this.lp=setInterval(()=>this.setState({time:((+this.state.time||0)+.1)%24}),250);this.t=setInterval(()=>{const q=this.state,mi=new Date().getMinutes();if(q.mi!==mi)this.setState({mi});if(q.active&&!q.brk){')
one('componentWillUnmount(){this.stopEngine();','componentWillUnmount(){this.stopEngine();clearInterval(this.lp);clearInterval(this.bk);')
# ---- breather
one('begin(){clearInterval(this.cd);','''brkRun(){clearInterval(this.bk);this.bk=setInterval(()=>this.setState({brkT:(this.state.brkT||0)+1}),1000)}
mola(){const s=this.state;if(s.brk)return;this.setState({brk:true,brkT:0,brkN:(s.brkN||0)+1,spd:s.speed,speed:0});this.brkRun()}
devam(){const s=this.state;clearInterval(this.bk);this.setState({brk:false,brkSum:(s.brkSum||0)+(s.brkT||0),speed:s.spd||10.6})}
begin(){clearInterval(this.cd);''')
one('active:false,playing:this.state.list>=0})}','active:false,brk:false,brkN:0,brkSum:0,brkT:0,playing:this.state.list>=0})}')
one('finish(){this.view("sum",null,{','finish(){clearInterval(this.bk);const z=this.state;this.view("sum",null,{brk:false,brkSum:(z.brkSum||0)+(z.brk?z.brkT||0:0),brkT:0,')
one('goalDone:s.goalT===2?"Hedefsiz koşu tamamlandı":gp>=1?"Hedef tamamlandı":"Hedefin %"+Math.floor(gp*100)+" kadarı tamam",','goalDone:(s.goalT===2?"Hedefsiz koşu tamamlandı":gp>=1?"Hedef tamamlandı":"Hedefin %"+Math.floor(gp*100)+" kadarı tamam")+(s.brkN?", "+s.brkN+" mola "+T(s.brkSum||0):""),isBrk:!!s.brk,notBrk:!s.brk,cRun:!s.brk&&!s.podO,cBrk:!!s.brk&&!s.podO,mola:()=>this.mola(),devam:()=>this.devam(),brkText:T(s.brkT||0),brTx:(s.brkT||0)%8<4?"Nefes al":"Nefes ver",')
one('goFull:()=>this.hide({view:"full"})','goFull:()=>s.brk||this.hide({view:"full"})')
one('lock:()=>this.show({locked:true,view:"full"})','lock:()=>s.brk||this.show({locked:true,view:"full"})')
one("P['apps']=","P['wind']='<path d=\"M3 9h11a3 3 0 1 0-3-3M3 13.500h15a3 3 0 1 1-3 3M3 18h7\" S/>'\nP['apps']=")
one('[data-an="1"] .fsh{','@keyframes brz{from{transform:scale(.64)}to{transform:scale(1)}}[data-an="1"] .brz{animation:brz 4s ease-in-out infinite alternate}[data-an="1"] .fsh{')
R=s.index('<sc-if value="{{{{isRun}}}}"')
a='<button onClick="{{{{toggle}}}}" style="position: absolute; left: 14px; right: 14px; bottom: 134px; height: 92px;'
i=s.index(a,R); b='<div style="position: absolute; left: 0; right: 0; top: 0; padding: 12px 16px 0; pointer-events: none'; j=s.index(b,i); blk=s[i:j]
e='<button onClick="{{{{goFoto}}}}"'; k=blk.index(e); m='<div style="position: absolute; left: 14px; right: 14px; bottom: 14px'; n=blk.index(m)
big,mid,skip=blk[:k],blk[k:n],blk[n:]
f0=s.index('<button onPointerDown="{{{{finStart}}}}"',j); f1=s.index('</button>',f0)+9; fin=s[f0:f1]
nb=lambda x:'<sc-if value="{{{{notBrk}}}}" hint-placeholder-val="{{{{ true }}}}">'+x+'</sc-if>'
BRK='''<sc-if value="{{{{cBrk}}}}" hint-placeholder-val="{{{{ false }}}}"><div style="position: absolute; left: 14px; top: 222px; width: 128px; height: 128px; border-radius: 64px; background: {G}; display: grid; place-items: center"><span class="brz" aria-hidden="true" style="position: absolute; inset: 5px; border-radius: 60px; box-sizing: border-box; border: 6px solid {{{{accIc}}}}"></span><span role="status" style="position: relative; text-align: center; font-size: 17px; line-height: 21px; font-weight: 700">{{{{brTx}}}}<span style="display: block; font-size: 15px; font-weight: 600; font-variant-numeric: tabular-nums">Mola {{{{brkText}}}}</span></span></div>
<button onClick="{{{{devam}}}}" style="position: absolute; left: 14px; right: 14px; bottom: 134px; height: 92px; background: {{{{acc}}}}; color: {{{{accFg}}}}; border-radius: {{{{rB}}}}; box-sizing: border-box; display: flex; align-items: center; justify-content: center; gap: 12px; font-size: 27px; font-weight: 700">[[run0 46 currentColor]]Koşuya devam et</button>
<div style="position: absolute; left: 14px; right: 14px; bottom: 14px; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px"><button onClick="{{{{toggle}}}}" aria-label="{{{{playLabel}}}}" style="height: 108px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 17px; font-weight: 700; background: {{{{sBg}}}}; color: {{{{sFg}}}}; border-radius: {{{{rB}}}}; box-sizing: border-box">{pp(44,'currentColor')}Müzik</button>'''+re.sub(r'aria-label="Koşuyu bitirmek için basılı tut" style="[^"]*"','aria-label="Koşuyu bitirmek için basılı tut" style="position: relative; overflow: hidden; height: 108px; border-radius: {{{{rB}}}}; background: {{{{sBg}}}}; color: {{{{sFg}}}}; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 17px; font-weight: 700; touch-action: none; user-select: none; -webkit-user-select: none"',fin)+'''</div></sc-if>
'''
MB='<button onClick="{{{{mola}}}}" aria-label="Nefes molası ver" style="justify-self: end; width: 68px; height: 60px; border-radius: 30px; background: {G}; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; font-size: 14px; letter-spacing: 0; font-weight: 600">[[wind 26 currentColor]]Mola</button>'
s=s[:f0]+nb(MB)+'<sc-if value="{{{{isBrk}}}}" hint-placeholder-val="{{{{ false }}}}"><span style="justify-self: end; width: 68px; text-align: center; font-size: 14px; line-height: 18px; letter-spacing: 0; font-weight: 600">Süre durdu</span></sc-if>'+s[f1:]
cb=lambda x:nb(x).replace('notBrk','cRun')
s=s[:i]+cb(big)+'\n'+mid+cb(skip)+BRK+s[j:]
s=s.replace('[[run0 46 currentColor]]','[[play 42 currentColor]]')
one("('A-YeniKosu','Yeni koşu'","""('A-Mola','Nefes molası','brk:true,brkT:0,brkN:1,spd:10.6,speed:0,time:"day",wx:"clear",place:"forest"','{}'),
('A-GunAkisi','Bir gün, hızlandırılmış','lapse:true,time:6.5,wx:"clear"','{}'),
('A-Isik9','Sabah ışığı','time:9.3,wx:"clear",place:"mount"','{}'),
('A-Isik16','Akşamüstü ışığı','time:16.4,wx:"clear",place:"desert"','{}'),
('A-YeniKosu','Yeni koşu'""")
open('app.py','w').write(s)
# the still pages (music, calendar...) read the same clock
l=open('lib.py').read(); x="if f.startswith('A-') and 'data-an' not in body: "; assert l.count(x)==1
l=l.replace(x,"if f.startswith('A-') and 'data-an' not in body:\n        if 'SKY=' not in js: js=(skyjs() if 'const mixc=' not in js else 'const SKY='+skyjs().split('const SKY=')[1])+js\n        assert js.count('renderVals(){')==1; js=js.replace('renderVals(){','renderVals(){return {...SKY(),...this.vals()}}\\nvals(){')\n        ",1)
l=l.replace('def page(f,',"""def skyjs():
    t=open('scene2.py').read(); g=lambda a,b:t[t.index(a):t.index(b,t.index(a))]
    return g('const mixc=','\\n')+'\\n'+g('const TIMES=','const WX=')+g('// sunrise and sunset','// foot-planted')+'const SKY=()=>{const h=nowH(),[a,b,t]=phase(h),o={};for(const k in TIMES.day)if(k!=="star"&&k!=="gray"&&k!=="peb")o[k]=mixc(TIMES[a][k],TIMES[b][k],t);o.oStar=TIMES[a].star*(1-t)+TIMES[b].star*t;return Object.assign(o,lightAt(h,1))};\\n'
def page(f,""",1)
open('lib.py','w').write(l)
