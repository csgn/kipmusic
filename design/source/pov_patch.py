import re
def rd(f): return open(f).read()
def one(s,x,y,c=1):
    assert s.count(x)==c,(s.count(x),x[:110]); return s.replace(x,y)
dbl=lambda s:s.replace('{{','{{{{').replace('}}','}}}}')
# ---- engine: several scenes at once, eye marker
s=rd('scene2.py')
s=one(s,'<ellipse cx="13.500" cy="-77" rx="1.600" ry="2.300" fill="#1B1412"></ellipse>','<ellipse data-n="eye" cx="13.500" cy="-77" rx="1.600" ry="2.300" fill="#1B1412"></ellipse>')
s=one(s,'''<svg ref="{H('svgRef')}"''','''<svg ref="{H('sv_'+uid[-1])}"''')
s=one(s,'svgRef=el=>{this.svg=el;this.nodes=null;if(el)this.paint()};','svgs=new Map();svRef=k=>el=>{if(!el){const o=this.svgs.get(k);if(o&&!o.el.isConnected)this.svgs.delete(k)}else{this.svgs.set(k,{el,nodes:null});this.paint()}};\nrefs=Object.fromEntries([..."resfczp"].map(k=>["sv_"+k,this.svRef(k)]));')
s=one(s,'if(this.svg&&this.anOn()){','if((this.svg||this.svgs.size)&&this.anOn()){')
s=one(s,'paint(){if(!this.svg)return;','paint(){if(this.svgs.size)for(const [k,o] of this.svgs){if(!o.el.isConnected){this.svgs.delete(k);continue}this.svg=o.el;this.nodes=o.nodes;this.draw();o.nodes=this.nodes}else this.draw()}\ndraw(){if(!this.svg)return;')
s=one(s,'o.svgRef=this.svgRef;','Object.assign(o,this.refs);')
s=one(s,'<rect x="0" y="-220" width="390" height="162" {S(\'sky\')}></rect>','<g data-n="bg"><rect x="0" y="-220" width="390" height="162" {S(\'sky\')}></rect>')
i=s.index('{runner}\n<rect class="c" x="0" y="-220"'); s=s[:i]+'</g>{runner}\n<g data-n="bg2">'+s[i+len('{runner}\n'):]
q=s.index('</svg>',i); s=s[:q]+'</g>'+s[q:]
open('scene2.py','w').write(s)
# ---- lib: static pages get the frame too
l=rd('lib.py')
l=one(l,'''body='<div class="anp" style="height: 844px; display: flex; flex-direction: column">'+body+'</div>\'''','''body=povStatic('q','<div class="anp" style="position: relative; height: 720px; display: flex; flex-direction: column">'+body+'</div>')''')
l=l.replace('import re','import re\nfrom pov import pov,povStatic',1) if 'import re\n' in l else 'from pov import pov,povStatic\n'+l
l=one(l,'height: 64px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 13px','height: 60px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px; font-size: 13px')
l=one(l,'padding: 0 8px 8px; {style}','padding: 0 6px 6px; {style}')
open('lib.py','w').write(l)
# ---- app
a=rd('app.py')
a=one(a,'view:"run",from:"run"','view:"run",cam:null,pv:"setup",active:true,from:"run"')
a=one(a,'if(q.view==="run"||q.view==="full"||(q.view==="edit"&&q.from==="run"))','if(q.active&&!q.cam)')
i=a.index('begin(){this.setState'); j=a.index('stopCount(){')
a=a[:i]+r'''isP(v){return ["setup","set","edit","sum"].includes(v)}
// one continuous shot between the runner's eye (0) and the side camera (1)
view(v,then,o){const s=this.state,a=this.isP(s.view),b=this.isP(v),end=()=>{this.camV=null;this.setState({cam:null});if(then)then()};cancelAnimationFrame(this.cr);if(v==="edit")this.snap={c:s.c,th:s.th,wx:s.wx,time:s.time,speed:s.speed};
if(a===b||!this.anOn()){this.setState({view:v,...o});end();return}
const dir=b?"in":"out";this.setState({view:v,cam:dir,pv:b?v:s.view,...o});this.cp=b?1:0;let t0=null;
const f=n=>{if(t0===null)t0=n;const t=Math.min(1,Math.max(0,(n-t0)/2100));this.cp=b?1-t:t;this.camPaint();if(t<1)this.cr=requestAnimationFrame(f);else end()};this.cr=requestAnimationFrame(f)}
camPaint(){const R=this.root;if(!R)return;const q=n=>R.querySelector('[data-cam="'+n+'"]'),w=q("world"),ph=q("phone"),side=q("side"),cv=q("gl"),bar=q("bar");if(!ph||!side||!cv)return;
const p=this.cp,clamp=x=>Math.max(0,Math.min(1,x)),sm=(a,b)=>{const x=clamp((p-a)/(b-a));return x*x*x*(x*(6*x-15)+10)},dn=ss(clamp(p/.42)),up=sm(0,.6),e=sm(.14,1),c=camAt(e,up),V=this.camV||(this.camV=this.sceneVals()),svg=side.querySelector("svg"),n=k=>svg.querySelector('[data-n="'+k+'"]');
// phone: tips away and drops as the gaze lifts to the horizon
ph.style.transform="translate3d(0,"+(dn*960).toFixed(1)+"px,0) rotateX("+(dn*38).toFixed(2)+"deg)";
w.style.visibility=p<.02?"visible":"hidden";cv.style.display=p>0?"block":"none";
const st=this.state,pc=st.sec/S[st.i][2]*100,o=(f,d)=>-((this.dist*f+this.tm*d)%780),sd={mx:30+3.3*pc,my:110-2.4*pc*(1-pc/100),l0:o(.015,5),l1:o(.02,0),l2:o(.09,8),l3:o(.32,0),l4:o(.32,0),l5:o(1,0),l6:o(1.4,0),eb:3.5+3.5*Math.sin(this.tm*1.2)};
const g=cv.getContext("2d"),r=Math.min(2,window.devicePixelRatio||1);if(cv.width!==390*r){cv.width=390*r;cv.height=844*r}g.setTransform(r,0,0,r,0,0);g.lineCap=g.lineJoin="round";draw3(this.pen(g,V),c,e,sd);
if(V.oRain||V.oSnow){g.fillStyle="#FFFFFF";g.strokeStyle="#CFE4F5";g.lineWidth=2;for(let i=0;i<70;i++){const x=(i*137.5)%400,y=(i*211+this.tm*(V.oRain?700:90))%870-20;if(V.oRain){g.globalAlpha=V.oRain;g.beginPath();g.moveTo(x,y);g.lineTo(x-7,y+26);g.stroke()}else{g.globalAlpha=V.oSnow;g.beginPath();g.arc(x,y,2.4,0,7);g.fill()}}}
if(V.oFog2){g.globalAlpha=V.oFog2;g.fillStyle="#DCE4EA";g.fillRect(0,0,390,844)}g.globalAlpha=1;
// the runner is a flat figure on the running line, projected by the same camera
const sn=Math.sin(c.a),cs=Math.cos(c.a),a0=-195*cs+c.d*sn,on=a0+100*cs>12,fade=clamp((p-.965)/.035);svg.style.visibility=on?"visible":"hidden";svg.style.transformOrigin="0 0";
const m=[195*cs+FL*sn,c.y*cs,0,cs,0,FL,0,0,0,0,FL,0,195*a0+FL*(-195*sn-c.d*cs),c.y*a0+FL*(c.h-453),0,a0];svg.style.transform=p<1?"matrix3d("+m.map(x=>(x/FL).toFixed(7)).join()+")":"none";
for(const k of ["bg","bg2"]){const b=n(k);if(b)b.style.opacity=fade}
bar.style.transform="translateY("+(190*(1-sm(.7,1))).toFixed(1)+"px)"}
pen(g,V){const C=k=>k[0]==="#"?k:V[k],P=q=>{g.beginPath();q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]))},A=(a,o)=>{g.globalAlpha=a*(o?+V[o]:1)};
return {sky:y=>{A(1);g.fillStyle=V.sky;g.fillRect(0,0,390,y+2);const h=g.createLinearGradient(0,y-229,0,y+3);h.addColorStop(0,V.sky);h.addColorStop(1,V.sky2);g.fillStyle=h;g.fillRect(0,y-229,390,232)},ground:y=>{A(1);g.fillStyle=V.sea1;g.fillRect(0,y,390,860-y)},
dot:(q,r,k,o,a)=>{A(a,o);g.fillStyle=k;g.beginPath();g.arc(q[0],q[1],r,0,7);g.fill()},
sun:(q,r,a)=>{A(a,"oCel");g.fillStyle=V.cel;if(V.dSun!=="none"){g.beginPath();g.arc(q[0],q[1],r,0,7);g.fill()}else{g.save();g.translate(q[0],q[1]);g.rotate(-14*Math.PI/180);g.scale(r*.1167,r*.1167);g.translate(-11,-12.3);g.fill(new Path2D("M21 13.5A9.3 9.3 0 1 1 10.5 3A8 8 0 0 0 21 13.5Z"));g.restore()}},
poly:(q,k,a,o)=>{if(q.length<3||!a)return;A(a,o);g.fillStyle=C(k);P(q);g.closePath();g.fill()},line:(q,k,w,a)=>{if(q.length<2||!a)return;A(a);g.strokeStyle=C(k);g.lineWidth=w;P(q);g.stroke()},
ball:(q,r,a)=>{A(a);[["#FFFFFF",0,7],["#2F7DE1",-1.57,-.49],["#2F7DE1",.52,1.57],["#2F7DE1",2.62,3.63],["#FFC93C",-.49,.52],["#FFC93C",3.63,4.71]].forEach(([k,s,e])=>{g.fillStyle=k;g.beginPath();g.moveTo(q[0],q[1]-r);if(e<7)g.moveTo(q[0],q[1]-r);g.arc(q[0],q[1]-r,r,s,e);if(e<7)g.lineTo(q[0],q[1]-r);g.fill()})}}}
rootRef=el=>{this.root=el};
begin(){clearInterval(this.cd);this.view("count",()=>{this.setState({speed:4.8});this.cd=setInterval(()=>{const n=this.state.cnt-1;if(n<1){clearInterval(this.cd);this.setState({view:"run",speed:10.6,active:true})}else this.setState({cnt:n})},1000)},{cnt:3,speed:0,km:0,t:0,sec:0,ctl:false,locked:false,active:false,playing:this.state.list>=0})}
finish(){this.view("sum",null,{fin:false,speed:0,playing:false,active:false})}
'''+a[j:]
a=one(a,'stopCount(){clearInterval(this.cd);this.setState({view:"setup",speed:0})}','stopCount(){clearInterval(this.cd);this.view("setup",null,{speed:0,active:false})}')
a=one(a,'componentDidUpdate(){this.settle()}','componentDidUpdate(){if(!this.anOn())this.settle();if(this.state.cam)this.camPaint()}')
a=one(a,'clearInterval(this.cd)}\nisP','clearInterval(this.cd);cancelAnimationFrame(this.cr)}\nisP')
a=one(a,'isSetup:s.view==="setup",isCount:s.view==="count",isSum:s.view==="sum",isSet:s.view==="set"','isPov:!!s.cam||this.isP(s.view),isSetup:pv==="setup",isSum:pv==="sum",isSet:pv==="set",isSide:!!s.cam||s.view==="count",isCount:s.view==="count"&&!s.cam,rootRef:this.rootRef,active:s.active,idle:!s.active,goSet:()=>this.view("set"),resume:()=>this.view("run")')
a=one(a,'const LS=[["Morning run","14 songs"]','const pv=s.cam?s.pv:s.view,LS=[["Morning run","14 songs"]')
a=one(a,'toSetup:()=>this.setState({view:"setup",speed:0})','toSetup:()=>this.view("setup",null,{speed:0})')
a=one(a,'isRun:s.view==="run",isEdit:s.view==="edit",edit:()=>this.setState({view:"edit",from:s.view}),editScene:()=>this.setState({view:"edit",from:s.view,mode:"char",tab:3})','isRun:s.view==="run"&&!s.cam,isEdit:pv==="edit",edit:()=>this.view("edit",null,{from:s.view}),editScene:()=>this.view("edit",null,{from:s.view,mode:"char",tab:3})')
a=one(a,'done:()=>this.setState({view:s.from})','done:()=>this.view(s.from)')
a=one(a,'this.h=setTimeout(()=>this.setState({fin:false,view:"sum",speed:0,playing:false}),900)','this.h=setTimeout(()=>this.finish(),900)')
a=one(a,'if(e.key==="Enter")this.setState({view:"sum",speed:0,playing:false})','if(e.key==="Enter")this.finish()')
a=one(a,'previewH:s.mode==="theme"?"330px":"286px"','previewH:"280px",isSelfie:s.mode!=="theme"&&s.tab<3,isOut:s.mode!=="theme"&&s.tab===3,isPrev:s.mode==="theme"||s.tab===4,shot:!!s.shot,shoot:()=>{if(s.shot)return;const end=()=>{this.setState({shot:false});this.view(s.from)};if(this.anOn()){this.setState({shot:true});this.h=setTimeout(end,420)}else end()},undo:()=>{const b=this.snap;this.view(s.from,null,b||{})},flip:()=>this.setState({mode:"char",tab:s.mode!=="theme"&&s.tab===3?0:3}),flipLabel:s.mode!=="theme"&&s.tab===3?"Switch to front camera":"Switch to back camera"')
# markup
i=a.index("def app(u): return f'''"); j=a.index("'''",a.index("'''",i)+3); b=a[i:j]
def seg(n):
    st=b.index('<sc-if value="{{{{is'+n+'}}}}"'); m=re.compile(r'<sc-if|</sc-if>'); d=0
    for t in m.finditer(b,st):
        d+=1 if t[0]=='<sc-if' else -1
        if d==0: return b[st:t.end()]
S={n:seg(n) for n in ('Setup','Count','Sum','Set','Run','Edit','Full')}
sheet=b[b.index('<sc-if value="{{{{sheet}}}}"'):]
off=lambda x:'<div style="position: absolute; left: -24px; top: 0; width: 390px; height: 100%">'+x+'</div>'
def cut(t,x,y):  # remove from x up to y
    p=t.index(x); q=t.index(y,p); return t[:p]+t[q:]
u=S['Setup']; u=u.replace('height: 844px; display: flex','height: 720px; display: flex',1)
p=u.index('<div style="position: relative; flex: none; width: 390px; height: 296px'); q=u.index('<div style="flex: 1; min-height: 0',p)
u=u[:p]+dbl('<div style="flex: none; display: flex; align-items: center; gap: 4px; padding: 14px 14px 0"><a href="A-Calendar.dc.html" aria-label="Back to calendar" style="width: 48px; height: 48px; display: grid; place-items: center; margin-left: -10px">[[back 28 currentColor]]</a><h1 style="margin: 0 auto 0 0; ')+'{disp}'+dbl(' font-size: 32px; line-height: 1; font-weight: 700">New run</h1><button onClick="{{editScene}}" aria-label="Weather and time: {{wxText}}" style="height: 44px; padding: 0 16px; border-radius: 22px; background: ')+'{G}'+dbl('; font-weight: 600">{{wxText}}</button></div>\n')+u[q:]
u=one(u,'padding: 16px 16px 12px','padding: 18px 14px 12px'); u=one(u,'gap: 16px">','gap: 20px">'); u=one(u,'padding: 0 16px 18px; display: grid','padding: 0 14px 18px; display: grid')
u=one(u,'display: flex; align-items: center; gap: 8px"><sc-for list="{{{{presets}}}}"','display: flex; align-items: center; gap: 4px"><sc-for list="{{{{presets}}}}"')
u=one(u,'height: 58px; padding: 0 18px','height: 58px; padding: 0 14px')
S['Setup']=u
u=S['Sum']; u=u.replace('height: 844px; display: flex','height: 720px; display: flex',1)
p=u.index('<div style="position: relative; flex: none; width: 390px; height: 330px'); q=u.index('<div style="flex: 1; padding: 22px',p)
u=u[:p]+'<div style="position: relative; flex: none; height: 250px; border-radius: 0 0 38px 38px; overflow: hidden">'+off("{scene2('0 60 390 250',250,u+'z',74)}")+'</div>\n'+u[q:]
u=one(u,'padding: 22px 20px 18px','padding: 20px 16px 18px'); u=one(u,'font-size: 40px; line-height: 1.05','font-size: 38px; line-height: 1.05'); S['Sum']=u
u=S['Set']; u=u.replace('height: 844px; display: flex','height: 720px; display: flex',1)
p=u.index('<div style="position: relative; flex: none; width: 390px; height: 300px'); q=u.index('<div style="flex: 1; padding: 18px',p)
u=u[:p]+dbl('<h1 style="flex: none; margin: 0; padding: 20px 18px 0; ')+'{disp}'+dbl(' font-size: 38px; line-height: 1; font-weight: 700">Settings</h1>')+u[q:]
u=one(u,'padding: 18px 16px 0; display: flex; flex-direction: column; gap: 10px">',dbl('padding: 18px 12px 0; display: flex; flex-direction: column; gap: 10px"><sc-if value="{{active}}" hint-placeholder-val="{{ false }}"><button onClick="{{resume}}" style="flex: none; height: 64px; border-radius: {{rB}}; background: {{acc}}; color: {{accFg}}; text-align: center; font-size: 20px; font-weight: 700">Back to run</button></sc-if>')); S['Set']=u
u=S['Edit']; u=u.replace('height: 844px; display: flex','height: 720px; display: flex',1)
u=one(u,"position: relative; flex: none; width: 390px; height: {{{{previewH}}}}","position: relative; flex: none; height: {{{{previewH}}}}")
u=one(u,"{scene2('0 34 390 330',330,u+'e',46)}",off("{scene2('0 74 390 280',280,u+'e',66)}").replace('left: -24px','left: 0'))
pass
u=one(u,'left: 14px; right: 14px; top: 14px; display: flex; justify-content: space-between','left: 12px; right: 12px; top: 12px; display: flex; justify-content: space-between')
u=one(u,'padding: 12px 10px 6px','padding: 10px 8px 4px'); u=one(u,'height: 44px; padding: 0 13px; border-radius: 22px; font-weight: 600','height: 44px; padding: 0 10px; border-radius: 22px; font-size: 15px; font-weight: 600')
u=one(u,'padding: 12px 16px 16px; display: flex; flex-direction: column; gap: 14px','padding: 10px 14px 30px; display: flex; flex-direction: column; gap: 12px')
u=one(u,'style="width: 45px; height: 45px; border-radius: 23px; box-sizing: border-box; border: 3px','style="width: 44px; height: 44px; margin: 0 -2.5px; border-radius: 22px; box-sizing: border-box; border: 3px')
u=one(u,'position: relative; width: 45px; height: 45px; border-radius: 23px','position: relative; width: 44px; height: 44px; margin: 0 -2.5px; border-radius: 22px'); u=u.replace('style="height: 44px; padding: 0 16px; border-radius: 22px; font-weight: 600; background: {{{{cBg','style="height: 44px; padding: 0 13px; border-radius: 22px; font-weight: 600; background: {{{{cBg').replace('style="height: 44px; padding: 0 16px; border-radius: 22px; font-weight: 600; background: {{{{tBg','style="height: 44px; padding: 0 13px; border-radius: 22px; font-weight: 600; background: {{{{tBg'); S['Edit']=u
u=S['Edit']
sc=off("{scene2('0 74 390 280',280,u+'e',66)}").replace('left: -24px','left: 0'); u=one(u,sc,dbl('<sc-if value="{{isPrev}}" hint-placeholder-val="{{ false }}">')+sc+'</sc-if>{cam2}')
u=one(u,'<button onClick="{{{{done}}}}" style="height: 44px; padding: 0 20px; border-radius: 22px; background: {W}; color: {K}; font-weight: 700">Bitti</button></div>',dbl('</div><sc-if value="{{shot}}" hint-placeholder-val="{{ false }}"><div class="flash" style="position: absolute; inset: 0; background: #FFFFFF"></div></sc-if>'))
assert u.endswith('</div></sc-if>')
u=u[:-len('</div></sc-if>')]+dbl('<div style="flex: none; height: 98px; padding: 0 14px 10px; display: grid; grid-template-columns: 1fr 76px 1fr; align-items: center; border-top: 1px solid #26292F"><button onClick="{{undo}}" style="justify-self: start; height: 48px; padding: 0 14px; font-weight: 600">Cancel</button><button onClick="{{shoot}}" aria-label="Save" style="width: 76px; height: 76px; border-radius: 38px; box-sizing: border-box; border: 4px solid #FFFFFF; display: grid; place-items: center"><span style="width: 60px; height: 60px; border-radius: 30px; background: #FFFFFF"></span></button><button onClick="{{flip}}" aria-label="{{flipLabel}}" style="justify-self: end; margin-right: 8px; width: 52px; height: 52px; border-radius: 26px; background: ')+'{G}'+dbl('; display: grid; place-items: center">[[flip 26 currentColor]]</button></div></div></sc-if>'); S['Edit']=u
# side camera shares the run screen's framing, so nothing jumps
u=S['Count']; p=u.index('<div role="status"'); digits=u[p:].replace('height: 84px','height: 92px').replace('bottom: 22px','bottom: 24px'); digits=digits[:digits.rindex('</div></sc-if>')]
S['Side']=dbl('<sc-if value="{{isSide}}" hint-placeholder-val="{{ false }}"><div style="position: absolute; inset: 0; overflow: hidden; background: #000000"><canvas data-cam="gl" aria-hidden="true" style="position: absolute; left: 0; top: 0; width: 390px; height: 844px; display: none"></canvas><div data-cam="side" style="position: absolute; left: 0; top: 0; width: 390px; height: 844px">')+"{scene2('0 -150 390 702',702,u+'c')}"+dbl('</div><svg data-cam="bar" aria-hidden="true" width="390" height="188" viewBox="0 -46 390 188" style="position: absolute; left: 0; bottom: 0"><path d="M0 -46V142H390V-46A44 44 0 0 1 346 0H44A44 44 0 0 1 0 -46Z" fill="#000000"></path></svg><sc-if value="{{isCount}}" hint-placeholder-val="{{ false }}">')+digits+'</sc-if></div></sc-if>'
u=S['Run']
p=u.index('<a href="A-Calendar.dc.html" aria-label="Back to calendar"'); q=u.index('</a>',p)+4; u=u[:p]+u[q:]
u=one(u,'<button onClick="{{{{openSheet}}}}" aria-label="Change music: {{{{listName}}}}" style="pointer-events: auto;','<button onClick="{{{{openSheet}}}}" aria-label="Change music: {{{{listName}}}}" style="pointer-events: auto; margin-left: 4px;')
u=one(u,'onClick="{{{{edit}}}}" aria-label="Edit character and theme"','onClick="{{{{goSet}}}}" aria-label="Settings"'); u=one(u,'[[user 26 currentColor]]','[[gear 26 currentColor]]')
pp="{pp(52,'currentColor')}"
u=one(u,pp,'<sc-if value="{{{{hasMusic}}}}" hint-placeholder-val="{{{{ true }}}}">'+pp+'</sc-if><sc-if value="{{{{noMusic}}}}" hint-placeholder-val="{{{{ false }}}}">[[plus 40 currentColor]]</sc-if>'); S['Run']=u
a=a[:i]+'''def app(u):
    cam2=cam(u)
    inner=f\'\'\''''+'\n'.join(S[k] for k in ('Setup','Sum','Set','Edit'))+'''\'\'\'
    P=dbl2(pov(u,'@@')).replace('@@',inner)
    return f\'\'\'
<div ref="{{{{rootRef}}}}" data-an="{{{{anA}}}}" style="position: relative; height: 844px; overflow: hidden">'''+S['Side']+'''
<sc-if value="{{{{isPov}}}}" hint-placeholder-val="{{{{ false }}}}">\'\'\'+P+f\'\'\'</sc-if>
'''+S['Run']+'\n'+S['Full']+'\n'+sheet+a[j:]
a=one(a,'def stats2()','dbl2=lambda s:s\ndef stats2()')
a=a.replace('from lib import *','from lib import *\nfrom selfie import cam',1)
a=one(a,"P['user']=","P['flip']='<path d=\"M4 11a8 8 0 0 1 14-4.500M20 13a8 8 0 0 1-14 4.500M18.500 2.500v4.500H14M5.500 21.500V17H10\" S/>'\nP['user']=")
a=one(a,'hasMusic:!no,','hasMusic:!no,noMusic:no,')
for f in ('A-NewRun','A-Summary','A-Settings'):
    p=a.index("('"+f+"',"); a=a[:p]+a[p:].replace('view:','active:false,view:',1)
# player page inside the frame
a=one(a,"blk=blk.replace('href=\"Main","blk=blk.replace(\"height: 376px; overflow: hidden; border-radius: 0 0 44px 44px\\\">{scene2('0 -46 390 376',376,'gp')}\",\"height: 262px; overflow: hidden; border-radius: 0 0 38px 38px\\\"><div style=\\\"position: absolute; left: -24px; top: 0; width: 390px; height: 262px\\\">{scene2('0 42 390 262',262,'gp',40)}</div>\").replace('padding: 22px 20px 0; display: flex; flex-direction: column; gap: 16px','padding: 16px 16px 0; display: flex; flex-direction: column; gap: 10px').replace('font-size: 42px','font-size: 36px').replace('height: 60px; border-radius: 30px; background: {W}','height: 54px; border-radius: 27px; background: {W}').replace('padding: 14px 20px\"><div style=\"display: flex; justify','padding: 12px 14px\"><div style=\"display: flex; justify')\n    blk=blk.replace('href=\"Main")
a=one(a,"js('speed:0'),R,CSS2)","js('speed:0,active:false'),R,CSS2)") if a.count("js('speed:0'),R,CSS2)")==1 else a
a=one(a,"helpers+'class","helpers+W3+'class")
a=one(a,'def js(','W3=open("w3.js").read()\ndef js(')
open('app.py','w').write(a)
# ---- library, add, headphones
t=rd('bak/a5.py').replace("{NV('Headphones')}","{NV('Settings')}")
i=t.index('def header('); j=t.index('\n',i)
t=t[:i]+'''def header(t,sub,extra=''): return f'<header style="flex: none; padding: 20px 16px 0"><h1 style="margin: 0; {disp} font-size: 36px; line-height: 1; font-weight: 700">{t}</h1><div style="margin-top: 6px; font-size: 15px">{sub}</div>{extra}</header>\''''+t[j:]
t=one(t,'padding: 16px 20px 0; display: flex; flex-direction: column; gap: 14px','padding: 14px 14px 0; display: flex; flex-direction: column; gap: 12px')
t=one(t,'border-radius: 16px; background: {G}; padding: 12px; min-height: 84px','border-radius: 16px; background: {G}; padding: 10px; min-width: 0; min-height: 80px'); t=one(t,'<div style="display: flex; gap: 10px">{pl}','<div style="display: flex; gap: 8px">{pl}')
t=one(t,'height: 58px; padding: 0 12px; border-radius: 14px','height: 56px; padding: 0 12px; border-radius: 14px')
t=one(t,'padding: 18px 20px 0; display: flex; flex-direction: column; gap: 12px"><label','padding: 16px 14px 0; display: flex; flex-direction: column; gap: 10px"><label')
t=one(t,'padding: 0 24px; border-radius: 28px','padding: 0 18px; border-radius: 28px')
t=one(t,'padding: 20px 20px 0; display: flex; flex-direction: column; gap: 24px','padding: 18px 14px 0; display: flex; flex-direction: column; gap: 18px')
t=one(t,'height: 56px; border-radius: 28px; text-align: center','height: 52px; border-radius: 26px; text-align: center')
t=one(t,'margin: 8px 12px; height: 68px','margin: 8px 16px; height: 64px')
open('a.py','w').write(t)
k=rd('bak/cal5.py')
k=one(k,'padding: 18px 16px 0; display: flex; flex-direction: column; gap: 12px','padding: 18px 12px 0; display: flex; flex-direction: column; gap: 10px')
k=one(k,'width: 390px; height: 844px; background: rgba','width: 100%; height: 100%; background: rgba'); k=one(k,'font-size: 40px; line-height: 1; font-weight: 700">Calendar','font-size: 36px; line-height: 1; font-weight: 700">Calendar')
k=one(k,'padding: 0 20px 0 14px; border-radius: 25px','padding: 0 18px 0 12px; border-radius: 25px')
k=one(k,'<div style="height: 284px; flex: none">','<div style="min-height: 240px; flex: none">')
open('cal.py','w').write(k)
