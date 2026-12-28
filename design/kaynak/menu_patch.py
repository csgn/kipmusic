# phone home screen with app icons; the bottom tab bar is gone, a thin home line stays
import math
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
PILL='<span style="display: block; width: 128px; height: 5px; border-radius: 3px; background: #FFFFFF"></span>'
ST='flex: none; width: 100%; height: 44px; box-sizing: border-box; padding-bottom: 9px; display: flex; align-items: flex-end; justify-content: center'
edit('lib.py',[("def nav(d,cur,style,on,off,font=''):\n","def nav(d,cur,style,on,off,font=''):\n    if d=='A': return '''<a href=\"A-Menu.dc.html\" aria-label=\"Ana ekran\" style=\""+ST+"\">"+PILL+"</a>'''\n")])
BAR='<button class="ns" onClick="{{{{goHome}}}}" aria-label="Ana ekran" style="'+ST+'">'+PILL+'</button>'
# ---- icons: flat pictures in the style of the scenes
W='#FFFFFF'; I='#10131A'
ln=lambda d,w,c=W:f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"></path>'
gear=''.join(f'<path d="M42 16V26" stroke="{W}" stroke-width="10" stroke-linecap="round" transform="rotate({a} 42 42)"></path>' for a in range(0,360,45))+f'<circle cx="42" cy="42" r="18.500" fill="{W}"></circle><circle cx="42" cy="42" r="8.500" fill="#59606E"></circle>'
ART={
 'run':f'<path d="M0 66H84V84H0Z" fill="#23304F"></path>'+ln('M8 75H24M36 75H52M64 75H80',3.6)+ln('M9 34H20M5 44H17M10 54H18',3.6,'#FFD9C2')+f'<path d="M27 27L40 25Q43 34 50 38L68 45Q76 48 76 57H27Q23 42 27 27Z" fill="{W}"></path><path d="M25 55H77V58Q77 63 72 63H30Q25 63 25 58Z" fill="{I}"></path>'+ln('M45 41L50 35M52 45L57 39',3.2,'#FF7A59'),
 'lib':f'<ellipse cx="28" cy="59" rx="10" ry="8" fill="{W}"></ellipse><ellipse cx="57" cy="54" rx="10" ry="8" fill="{W}"></ellipse><path d="M33 59V25L67 18V54H61.500V32L38.500 37V59Z" fill="{W}"></path>',
 'play':'<circle cx="42" cy="46" r="34" fill="#4F86C6"></circle><circle cx="42" cy="46" r="25" fill="#A9CFEA"></circle><circle cx="42" cy="46" r="16" fill="#FFD9C2"></circle><path d="M0 58Q14 50 28 58T56 58T84 58V84H0Z" fill="#2B5FA3"></path>'+f'<path d="M34 27Q34 23 37.500 25L59 38Q62 40 59 42L37.500 55Q34 57 34 53Z" fill="{W}"></path>',
 'cal':'<path d="M0 0H84V26H0Z" fill="#E5484D"></path>',
 'cam0':f'<path d="M18 28H28L33 20H51L56 28H66Q73 28 73 35V58Q73 65 66 65H18Q11 65 11 58V35Q11 28 18 28Z" fill="{I}"></path><circle cx="42" cy="46" r="14" fill="{W}"></circle><circle cx="42" cy="46" r="9" fill="#2F7DE1"></circle><circle cx="38.500" cy="42.500" r="2.600" fill="{W}"></circle><circle cx="64" cy="36" r="2.600" fill="#FFD23F"></circle>',
 'set':gear,
 'char':'<g transform="translate(-6 0) scale(1.98)">@HEAD@</g>',
 'gal':'<path d="M0 0H84V84H0Z" fill="#2FA39A"></path><rect x="24" y="14" width="46" height="46" rx="7" fill="#1F7A70" transform="rotate(8 47 37)"></rect><rect x="13" y="20" width="52" height="50" rx="7" fill="#FFFFFF"></rect><path d="M18 25H60V58H18Z" fill="#A9DDF5"></path><circle cx="50" cy="34" r="5" fill="#FFD23F"></circle><path d="M18 58V50L30 38L41 49L48 43L60 54V58Z" fill="#3FA65A"></path>',
 'ach':f'<path d="M28 12H40L45 34H33ZM56 12H44L39 34H51Z" fill="#E5484D"></path><circle cx="42" cy="51" r="21" fill="{I}"></circle><circle cx="42" cy="51" r="16" fill="{W}"></circle><path d="M42 39.500L45.500 47L53.500 48L47.600 53.500L49.200 61.500L42 57.500L34.800 61.500L36.400 53.500L30.500 48L38.500 47Z" fill="#E08A00"></path>',
 'su':'<path d="M42 11C42 11 20 36 20 51A22 22 0 0 0 64 51C64 36 42 11 42 11Z" fill="#FFFFFF"></path><path d="M21.500 47Q28 42 35 47T49 47T62.500 47Q64 49 64 51A22 22 0 0 1 20 51Q20 49 21.500 47Z" fill="#2F7DE1"></path>'}
import icons as _ic
_h=_ic.hs(_ic.use('gb{{{{z_hr}}}}')+_ic.use('ff{{{{z_sx}}}}')+_ic.use('fd{{{{z_be}}}}')+_ic.eyes+_ic.l('M-4 -68.500Q0 -65.500 4 -68.500',1.8,'#7A2F2A')+_ic.use('gf{{{{z_hr}}}}')+_ic.use('fh{{{{z_hh}}}}'))
ART['char']=ART['char'].replace('@HEAD@',_h.replace('{{{{','{{').replace('}}}}','}}').replace('{{','{{{{').replace('}}','}}}}'))
BG={'gal':'#2FA39A','ach':'#FFD23F','su':'#9BD4F5','run':'#FF7A59','lib':'#8B5CD6','play':'#1D3B73','cal':'#FFFFFF','char':'#F28AB2','set':'#59606E'}
def tile(k,l,tag,at,over='',al=''):
    al=f' aria-label="{al}"' if al else ''
    return f'<{tag} {at}{al} style="display: flex; flex-direction: column; align-items: center; gap: 5px; font-size: 14px; line-height: 18px; font-weight: 600; color: #FFFFFF"><span data-ic="1" style="position: relative; display: block; width: 72px; height: 72px; border-radius: 19px; overflow: hidden; background: {BG[k]}"><svg aria-hidden="true" width="72" height="72" viewBox="0 0 84 84" style="display: block">{ART[k]}</svg>{over}</span>{l}</{tag}>'
B=lambda k:'onClick="{{{{'+k+'}}}}"'
A=lambda h,k:f'href="{h}.dc.html" '+B(k)
DAY='<span style="position: absolute; left: 0; right: 0; top: 24px; text-align: center; color: #10131A; font-size: 37px; line-height: 44px; font-weight: 700; letter-spacing: -0.04em">{{{{hoDay}}}}</span>'
HOME='''<sc-if value="{{{{isHome}}}}" hint-placeholder-val="{{{{ false }}}}"><div data-home="1" style="position: relative; height: 720px; box-sizing: border-box; padding: 20px 14px 30px; display: flex; flex-direction: column; background: #000000"><h1 style="position: absolute; width: 1px; height: 1px; margin: 0; overflow: hidden; clip-path: inset(50%)">Ana ekran</h1>
<div style="flex: none; padding: 0 4px"><div style="{disp} font-size: 68px; line-height: 64px; font-weight: 700; font-variant-numeric: tabular-nums">{{{{hoClk}}}}</div><div style="margin-top: 5px; font-size: 17px; line-height: 22px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{{{hoDate}}}}, {{{{hoWx}}}}</div></div>
<sc-if value="{{{{active}}}}" hint-placeholder-val="{{{{ false }}}}"><button onClick="{{{{resume}}}}" aria-label="Koşuya dön" style="flex: none; margin-top: 14px; height: 60px; padding: 0 20px; border-radius: 30px; background: {{{{acc}}}}; color: {{{{accFg}}}}; display: flex; align-items: center; justify-content: space-between; font-size: 19px; font-weight: 700"><span>Koşuya dön</span><span style="font-variant-numeric: tabular-nums">{{{{kmText}}}} km&ensp;{{{{tText}}}}</span></button></sc-if><sc-if value="{{{{idle}}}}" hint-placeholder-val="{{{{ true }}}}"><a href="A-Hafta.dc.html" style="flex: none; margin-top: 14px; height: 60px; padding: 0 18px; border-radius: 30px; background: {G}; display: flex; align-items: center; gap: 12px; font-size: 16px; font-weight: 700"><span style="flex: none; width: 34px; height: 34px; border-radius: 17px; background: #FFD23F; color: #10131A; display: grid; place-items: center">[[medal 22 currentColor]]</span><span style="margin-right: auto">Geçen haftanın özeti hazır</span>[[fwd 22 currentColor]]</a></sc-if>
<div style="flex: none; margin-top: 14px; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px"><button onClick="{{{{hoChar}}}}" aria-label="Karakteri düzenle" style="height: 132px; border-radius: 26px"><span data-ic="1" style="position: relative; display: block; height: 132px; border-radius: 26px; overflow: hidden">{selfie(u,151,132,-66,-22,.84)}</span></button>
<div style="position: relative; height: 132px; border-radius: 26px; overflow: hidden; background: {G}"><a href="A-Calar.dc.html" onClick="{{{{hoPlay}}}}" aria-label="Çaları aç: {{{{title}}}}, {{{{hoArt}}}}" style="position: absolute; inset: 0"><span data-ic="1" aria-hidden="true" style="position: absolute; left: 0; top: 0; width: 151px; height: 76px; overflow: hidden"><span style="position: absolute; left: 0; top: -28px; width: 342px; height: 300px; transform-origin: 0 0; transform: scale(.442)">{COVER}</span></span><span style="position: absolute; left: 14px; right: 10px; top: 84px; font-size: 15px; line-height: 19px; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{{{title}}}}</span><span style="position: absolute; left: 14px; right: 10px; top: 104px; font-size: 13px; line-height: 17px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #C3C7CF">{{{{hoArt}}}}</span></a><sc-if value="{{{{hasMusic}}}}" hint-placeholder-val="{{{{ true }}}}"><button onClick="{{{{toggle}}}}" aria-label="{{{{playLabel}}}}" style="position: absolute; right: 8px; top: 23px; width: 46px; height: 46px; border-radius: 23px; background: {{{{acc}}}}; color: {{{{accFg}}}}; display: grid; place-items: center">{pp(24,'currentColor')}</button></sc-if></div></div>
<nav aria-label="Uygulamalar" style="margin-top: auto; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); row-gap: 13px; justify-items: center">'''+tile('run','Koşu','button',B('hoRun'))+tile('lib','Müzik','a',A('A-Kutuphane','hoLib'))+tile('play','Çalar','a',A('A-Calar','hoPlay'))+tile('cal','Takvim','a',A('A-Takvim','hoCal'),DAY,'Takvim')+tile('gal','Galeri','a',A('A-Galeri','hoGal'))+tile('ach','Başarımlar','a',A('A-Basarim','hoAch'))+tile('su','Su','a',A('A-Su','hoSu'))+tile('char','Karakter','button',B('hoChar'))+tile('set','Ayarlar','button',B('hoSet'))+'''</nav></div></sc-if>
'''
ZOOM='''<sc-if value="{{{{hasAp}}}}" hint-placeholder-val="{{{{ false }}}}"><div aria-hidden="true" style="position: absolute; inset: 0; border-radius: 38px; overflow: hidden; background: #000000; transform-origin: {{{{apO}}}}; animation: {{{{apA}}}}"><div style="position: absolute; inset: 0; background: {{{{apB}}}}; animation: {{{{apF}}}}"></div></div></sc-if>'''
a=open('app.py').read()
def one(x,y,n=1):
    global a; assert a.count(x)==n,(a.count(x),x[:90]); a=a.replace(x,y)
one("CSS2+='\\n'+KEYF+","P['apps']='<path d=\"M4 6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM13 6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2zM4 15a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM13 15a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2z\" fill=\"C\"/>'\nfrom icons import COVER\nCSS2+='\\n@keyframes apI{from{transform:scale(.2105,.1);border-radius:90px/190px}}@keyframes apX{to{transform:scale(.2105,.1);border-radius:90px/190px}}@keyframes apV{40%,to{opacity:0}}@keyframes apW{0%,40%{opacity:0}to{opacity:1}}'+KEYF+")
one('["setup","set","edit","sum"]','["home","setup","set","edit","sum"]')
one('rootRef=el=>{this.root=el};','''rootRef=el=>{this.root=el};
// an app grows out of its icon and shrinks back into it
launch(e,bg,go){if(!this.anOn())return go({});if(this.state.ap)return;const c=e.currentTarget,el=c.querySelector("[data-ic]")||c,R=this.root.querySelector("[data-home]");let x=el.offsetWidth/2,y=el.offsetHeight/2;for(let n=el;n&&n!==R;n=n.offsetParent){x+=n.offsetLeft;y+=n.offsetTop}
this.apP={bg,o:((x-36)/.7895).toFixed(1)+"px "+((y-36)/.9).toFixed(1)+"px"};clearTimeout(this.aq);this.setState({ap:"in"});this.aq=setTimeout(()=>go({ap:null}),300)}
link(e,bg){if(this.lk||!this.anOn())return;e.preventDefault();const a=e.currentTarget;this.launch(e,bg,()=>{this.lk=true;a.click();this.lk=false;this.aq=setTimeout(()=>this.setState({ap:null}),700)})}
goHome(){const z=this.anOn()&&this.apP&&this.isP(this.state.view);clearTimeout(this.aq);this.view("home",null,{ap:z?"out":null,speed:this.state.active?this.state.speed:0});if(z)this.aq=setTimeout(()=>this.setState({ap:null}),300)}''')
one('componentWillUnmount(){this.stopEngine();','componentWillUnmount(){this.stopEngine();clearTimeout(this.aq);')
one('goSet:()=>this.view("set"),','''goHome:()=>this.goHome(),isHome:pv==="home",hoClk:String(new Date().getHours()).padStart(2,"0")+":"+String(new Date().getMinutes()).padStart(2,"0"),hoDay:new Date().getDate(),hoWx:s.wx==="unknown"?"hava bilinmiyor":V.wxText,hoArt:no?"Liste seçilmedi":x[1],hoDate:new Date().toLocaleDateString("tr-TR",{day:"numeric",month:"long",weekday:"long"}),
hoRun:e=>s.active?this.view("run"):this.launch(e,"#FF7A59",o=>this.view("setup",null,{speed:0,...o})),hoSet:e=>this.launch(e,"#59606E",o=>this.view("set",null,o)),hoChar:e=>this.launch(e,"#F28AB2",o=>this.view("edit",null,{from:"home",mode:"char",tab:0,...o})),hoLib:e=>this.link(e,"#8B5CD6"),hoPlay:e=>this.link(e,"#1D3B73"),hoCal:e=>this.link(e,"#FFFFFF"),hoGal:e=>this.link(e,"#2FA39A"),hoAch:e=>this.link(e,"#FFD23F"),hoSu:e=>this.link(e,"#9BD4F5"),
hasAp:!!s.ap,phW:s.cam?"transform":"auto",apO:this.apP?this.apP.o:"50% 50%",apB:this.apP?this.apP.bg:"#000000",apA:s.ap==="out"?"apX .3s cubic-bezier(.4,0,.2,1) both":"apI .3s cubic-bezier(.2,.7,.2,1) both",apF:s.ap==="out"?"apW .3s linear both":"apV .3s linear both",''')
one('onClick="{{{{goSet}}}}" aria-label="Ayarlar"','onClick="{{{{goHome}}}}" aria-label="Ana menü"')
i=a.index('aria-label="Ana menü"'); j=a.index('[[gear 26 currentColor]]',i); assert j-i<400; a=a[:j]+'[[apps 26 currentColor]]'+a[j+24:]
one("inner=f'''<sc-if value=\"{{{{isSetup}}}}\"","inner=f'''"+HOME+"<sc-if value=\"{{{{isSetup}}}}\"")
i=a.index('<a href="A-Takvim.dc.html" aria-label="Takvime dön"'); j=a.index('</a>',i)+4; a=a[:i]+a[j:]
one('padding: 14px 14px 0"><h1 style="margin: 0 auto 0 0; {disp} font-size: 32px','padding: 16px 14px 0 18px"><h1 style="margin: 0 auto 0 0; {disp} font-size: 36px')
one('padding: 0 14px 18px; display: grid"><button onClick="{{{{begin}}}}"','padding: 0 14px; display: grid"><button onClick="{{{{begin}}}}"')
one('place-items: center">Koşuya başla</button></div></div></sc-if>','place-items: center">Koşuya başla</button></div>'+BAR+'</div></sc-if>')
one('padding: 20px 16px 18px; display: flex','padding: 18px 16px 0; display: flex')
one('font-weight: 600">Yeni koşu</button></div></div></div></sc-if>','font-weight: 600">Yeni koşu</button></div></div>'+BAR+'</div></sc-if>')
i=a.index("{nav('A','Ayarlar'"); j=a.index('</div></sc-if>',i); a=a[:i]+BAR+a[j:]
one("P=dbl2(pov(u,'@@'))","inner+=f'''"+ZOOM+"'''\n    P=dbl2(pov(u,'@@').replace('data-cam=\"phone\" style=\"','data-cam=\"phone\" style=\"will-change: {{phW}}; '))")
one("    pre=a[:i].split(\"page('Main'\")[0]","""    import re as _re
    blk,n=_re.subn(r'<span style="([^"]*)">Sabah koşusu</span>',r'<a href="A-Kutuphane.dc.html" aria-label="Kütüphaneyi aç, çalan liste: Sabah koşusu" style="\\1; gap: 8px">[[list 20 currentColor]]Sabah koşusu</a>',blk); assert n==1,n
    pre=a[:i].split("page('Main'")[0]""")
one("('A-YeniKosu','Yeni koşu'","('A-Menu','Ana ekran','active:false,view:\"home\",speed:0','{}'),\n('A-MenuKosu','Ana ekran, koşu sürerken','view:\"home\",time:\"dusk\",wx:\"clear\",place:\"forest\"','{sex:0,hair:3,hairC:\"#B5512B\",head:6,headC:\"#F28AB2\",top:1,topC:\"#F28AB2\",pat:5,bot:9,botC:\"#23304F\",sock:2,phone:3,phoneC:\"#FFFFFF\"}'),\n('A-YeniKosu','Yeni koşu'")
open('app.py','w').write(a)
edit('index.py',[("n['ornek']=","""n['tM']={"x":0,"y":-9380,"text":"A: Telefon ana ekranı","kind":"title1","maxW":860}
for i,(f,l) in enumerate([('A-Menu','A Ana ekran'),('A-MenuKosu','A Ana ekran, koşu sürerken')]):
    b[f+'.dc.html']={"x":i*470,"y":-9100,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['ornek']=""")])
