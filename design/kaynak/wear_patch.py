# wardrobe options, selfie seen from above, front/back camera turn
import wear
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
s=open('scene2.py').read()
i=s.index('const covered=c.head===4;'); j=s.index('const m=s.speed<1?0:60/s.speed',i)
s=s[:i]+r'''const covered=c.head===4,LOOSE=[3,4,8,9].includes(c.top),PAT=[0,1,2,4,5].includes(c.top),light=h=>{const f=i=>parseInt(h.slice(i,i+2),16);return .3*f(1)+.59*f(3)+.11*f(5)>190},e="empty";
o.wf=16.500*k;["sock","glove","bag","glass","jew"].forEach(n=>o[n]=c[n+"C"]);["phone","glove","bag","sock"].forEach(n=>o[n+"D"]=D(c[n+"C"]));o.pat=light(c.topC)?"#23304F":"#FFFFFF";o.capGap=c.hair?c.hairC:c.skinC;
const Z={sx:c.sex,bt:c.bot,sk:c.sock,sh:c.shoe,sl:SLV[c.top],gv:c.glove,hr:covered?0:c.hair,be:c.beard,gg:c.glass,hh:c.head,wr:c.phone<2&&c.wire?1:0,pn:c.phone,bb:c.bag,tp:c.top,pt:PAT?c.pat+(LOOSE?"L":"T"):"1T",ab:c.bag===4?"ab":e,fA:c.bag===4?"fab":e,skt:c.bot===9?"skirt":e,fskt:c.bot===9?"fskirt":e};
[["W","watch",1],["B","brac",2],["N","neckl",4],["E","ear",8]].forEach(([q,n,b])=>{const on=c.jew&b&&!(covered&&b>2);Z["j"+q]=on?n:e;Z["f"+q]=on?"fj"+q:e});for(const q in Z)o["z_"+q]=Z[q];o.zs="ps-"+(pl?pk:"beach");
'''+s[j:]
s=s.replace('const gait=v=>','const SLV='+str(wear.SLV).replace(' ','')+';\nconst gait=v=>',1)
i=s.index("DEF='"); j=s.index('\n',i)
s=s[:i]+'''DEF='{sex:2,build:1,skinC:"#D79A6C",hair:1,hairC:"#2A1A14",beard:0,top:0,topC:"#FF7A59",pat:0,bot:0,botC:"#6E97FF",shoe:0,shoeC:"#FFFFFF",sock:0,sockC:"#FFFFFF",glove:0,gloveC:"#8E95A3",head:1,headC:"#FFFFFF",phone:0,phoneC:"#6E97FF",wire:0,glass:0,glassC:"#1A1C21",bag:0,bagC:"#2FA39A",jew:0,jewC:"#F2C14E"}\''''+s[j:]
open('scene2.py','w').write(s)
# selfie: the ground seen from the raised arm
edit('selfie.py',[("{use('translate(388 -14) scale(-1.12 1.12)')}","<g transform=\"translate(388 -14) scale(-1.12 1.12)\"><use href=\"#{H('zs')}\"></use><use href=\"#{u}wx\"></use></g>")])
a=open('app.py').read()
def one(x,y,n=1):
    global a; assert a.count(x)==n,(a.count(x),x[:90]); a=a.replace(x,y)
one('from selfie import cam,selfie\n','import wear,scene2 as sc2\nwear.apply(sc2)\nfrom selfie import cam,selfie\n')
one('D=PLDEF.replace(',"D=(PLDEF+wear.DEFS).replace(")
J=lambda L:'['+','.join(f'[{v},"{t}"]' for v,t in L)+']'
i=a.index('chip=(l,k,a)=>'); j=a.index('\n',i)
a=a[:i]+'''chip=(l,k,a)=>({l,chips:a.map((x,i)=>{const [v,t]=Array.isArray(x)?x:[i,x];return {...mk(c[k]===v,t,()=>this.set(k,v)),v}}),cols:[],col:false}),
multi=(l,k,a)=>({l,chips:[{...mk(!c[k],"Yok",()=>this.set(k,0)),v:0},...a.map((t,i)=>({...mk(!!(c[k]&(1<<i)),t,()=>this.set(k,c[k]^(1<<i))),v:i+1}))],cols:[],col:false}),'''+a[j:]
one('["#23304F","lacivert"]];','["#23304F","lacivert"],["#1A1C21","siyah"],["#8E95A3","gri"],["#E5484D","kırmızı"],["#F28AB2","pembe"],["#8B5CD6","mor"],["#3FA65A","yeşil"]],\nmt=[["#F2C14E","altın"],["#DDE3EA","gümüş"],["#E8A48C","rose"],["#1A1C21","siyah"],["#6E97FF","mavi"],["#E5484D","kırmızı"]];')
one('return [[col("Ten"','return [[chip("Cinsiyet","sex",[[0,"Kadın"],[1,"Erkek"],[2,"Nötr"]]),col("Ten"')
one('chip("Saç","hair",["Yok","Kısa","Uzun","At kuyruğu","Topuz","Afro"])','chip("Saç","hair",'+J(wear.HAIRS)+')')
one('chip("Sakal","beard",["Yok","Var"])','chip("Sakal","beard",[[0,"Yok"],[3,"Kısa"],[1,"Uzun"],[2,"Bıyık"]])')
i=a.index('[chip("Üst","top"'); j=a.index('[pick("Yer"',i)
a=a[:i]+'[chip("Üst","top",'+J(wear.TOPS)+'),col("Üst rengi","topC",cl),...([0,1,2,4,5].includes(c.top)?[chip("Desen","pat",[[1,"Düz"],[0,"Şerit"],[2,"Çizgili"],[3,"İki renk"],[4,"Şimşek"],[5,"Verev"]])]:[]),chip("Alt","bot",'+J(wear.BOTS)+'),col("Alt rengi","botC",cl),chip("Ayakkabı","shoe",["Koşu","Patika","Bilekli"]),col("Ayakkabı rengi","shoeC",cl),chip("Çorap","sock",["Yok","Kısa","Uzun"]),col("Çorap rengi","sockC",cl),chip("Eldiven","glove",["Yok","Tam","Parmaksız"]),col("Eldiven rengi","gloveC",cl)],\n[chip("Başlık","head",'+J(wear.HEADS)+'),col("Başlık rengi","headC",cl),chip("Kulaklık","phone",'+J(wear.PHONES)+'),col("Kulaklık rengi","phoneC",cl),...(c.phone<2?[chip("Bağlantı","wire",["Bluetooth","Kablolu"])]:[]),chip("Gözlük","glass",["Yok","Güneş","Sporcu","Numaralı"]),col("Gözlük rengi","glassC",cl),chip("Çanta","bag",["Yok","Bel çantası","Koşu yeleği","Sırt çantası","Kol bandı"]),col("Çanta rengi","bagC",cl),multi("Takı","jew",["Saat","Bileklik","Kolye","Küpe"]),col("Takı rengi","jewC",mt)],\n'+a[j:]
one('"Ayakkabı rengi":"shoe",','"Cinsiyet":"sex","Desen":"pat","Ayakkabı":"shoe","Çorap":"sock","Eldiven":"glove","Bağlantı":"wire","Çanta":"bag","Takı":"jew",')
# thumbnails follow the option's own number, not its place in the list
one(':l==="Gün"?["auto","dawn","day","dusk","night"][i]:i)',':l==="Gün"?["auto","dawn","day","dusk","night"][i]:(T.find(t=>t.l===l)?.o?.chips[i]?.v??i))')
import re
m=re.search(r'optW:[^,]*?:66',a); assert m,'optW'; a=a.replace(m[0],'optW:c.o&&c.o.chips.some(o=>o.t.length>10)?86:'+m[0][5:])
one('gap: 10px"><sc-for list="{{{{tools}}}}"','gap: {{{{toolG}}}}px"><sc-for list="{{{{tools}}}}"')
one('style="width: 50px; height: 50px; border-radius: 25px; box-sizing: border-box; border: 3px solid {{{{o.ring}}}}; background: #1A1C21','style="flex: none; width: 50px; height: 50px; border-radius: 25px; box-sizing: border-box; border: 3px solid {{{{o.ring}}}}; background: #1A1C21')
one('toolName:cut(c.l),','toolName:cut(c.l),toolG:T.length>5?4:10,')
a=a.replace('background: #2A2D34','background: #4A4F5B').replace('border: 3px solid {{{{o.ring}}}}; background: #1A1C21; display: grid','border: 3px solid {{{{o.ring}}}}; background: #4A4F5B; display: grid').replace('op:no(t)?.45:1','op:no(t)?.55:1')
# colours: one scrolling line
x='<sc-if value="{{{{hasDots}}}}" hint-placeholder-val="{{{{ true }}}}"><div style="display: flex; justify-content: center">'
one(x,'<sc-if value="{{{{hasDots}}}}" hint-placeholder-val="{{{{ true }}}}"><div class="st" style="position: relative; flex: none; overflow-x: auto; scrollbar-width: none"><div style="display: flex; width: max-content; margin: 0 auto; padding: 0 10px">')
i=a.index('{{{{hasDots}}}}'); j=a.index('</label></div></sc-if>',i); a=a[:j]+'</label></div></div></sc-if>'+a[j+len('</label></div></sc-if>'):]
i=a.index('{{{{hasDots}}}}'); j=a.index('</sc-if>',i); a=a[:i]+a[i:j].replace('style="width: 44px; height: 44px; border-radius: 22px','style="flex: none; width: 44px; height: 44px; border-radius: 22px').replace('<label style="position: relative; width: 44px','<label style="position: relative; flex: none; width: 44px')+a[j:]
one('const e=this.root&&this.root.querySelector&&this.root.querySelector(".st"),b=e&&e.querySelector(\'[aria-pressed="true"]\');if(e)this.stK=k;if(b)e.scrollLeft=b.offsetLeft-(e.clientWidth-b.offsetWidth)/2','if(this.root&&this.root.querySelectorAll)for(const e of this.root.querySelectorAll(".st")){this.stK=k;const b=e.querySelector(\'[aria-pressed="true"]\');if(b)e.scrollLeft=b.offsetLeft-(e.clientWidth-b.offsetWidth)/2}')
# --- camera turn: the old picture swings edge-on and blurs, the new one swings in and sharpens; the controls stay
one('isSelfie:s.mode!=="theme"&&s.tab<3,isOut:s.mode!=="theme"&&s.tab===3,isPrev:s.mode==="theme"||s.tab===4,','isSelfie:(s.hold||this.side(s))==="front",isOut:(s.hold||this.side(s))==="back",isPrev:(s.hold||this.side(s))==="run",camT:s.turn||"none",flT:"rotate("+(s.fl||0)*180+"deg)",')
one('\ncamUi(){','''
side(s){return s.mode==="theme"||s.tab===4?"run":s.tab===3?"back":"front"}
turn(o){const s=this.state,a=s.hold||this.side(s),b=this.side({...s,...o});if(a===b||!this.anOn())return this.setState({...o,hold:null,turn:null});clearTimeout(this.tq);this.setState({...o,hold:a,turn:"camO .2s ease-in both"});this.tq=setTimeout(()=>{this.setState({hold:null,turn:"camI .36s cubic-bezier(.2,.7,.25,1) both"});this.tq=setTimeout(()=>this.setState({turn:null}),380)},200)}
camUi(){''')
one('go=i=>this.setState(i===4?','go=i=>this.turn(i===4?')
one('flip:()=>this.setState({mode:"char",','flip:()=>this.turn({fl:(s.fl||0)+1,mode:"char",')
i=a.index('<sc-if value="{{{{isPrev}}}}"'); j=a.index('{cam2}',i)+6
a=a[:i]+'<div style="position: absolute; inset: 0; background: #000000; perspective: 900px"><div style="position: absolute; inset: 0; overflow: hidden; border-radius: 0 0 36px 36px; animation: {{{{camT}}}}">'+a[i:j]+'</div></div>'+a[j:]
i=a.index('aria-label="{{{{flipLabel}}}}"'); j=a.index('</button>',i); k=a.index('>',i)+1
a=a[:k]+'<span class="flp" style="display: block; transform: {{{{flT}}}}">'+a[k:j]+'</span>'+a[j:]
one("[data-an=\"1\"] .md{","[data-an=\"1\"] .flp{transition:transform .45s cubic-bezier(.3,.7,.2,1)}@keyframes camO{to{transform:rotateY(88deg) scale(.86);filter:blur(9px)}}@keyframes camI{from{transform:rotateY(-88deg) scale(.86);filter:blur(12px)}55%{filter:blur(5px)}to{transform:none;filter:blur(0)}}[data-an=\"1\"] .md{")
# leaving the editor drops a half-made turn
# --- boards
one("('A-Tema','Tema ayarı'","""('A-Cinsiyet','Karakter: cinsiyet','view:"edit",tab:0,time:"day",wx:"clear"','{sex:0,hair:7,hairC:"#6B3A1E",head:0,top:6,topC:"#8B5CD6",bot:6,botC:"#1A1C21",phone:2,jew:9}'),
('A-Ust','Üst giyim','view:"edit",tab:1,time:"day",wx:"clear",place:"city"','{sex:1,hair:1,beard:3,head:5,headC:"#23304F",top:8,topC:"#3FA65A",bot:8,botC:"#1A1C21",phone:0,phoneC:"#1A1C21"}'),
('A-Alt','Alt giyim','view:"edit",tab:1,tl:{1:2},time:"day",wx:"clear",place:"mount"','{sex:0,hair:3,hairC:"#B5512B",head:6,headC:"#F28AB2",top:1,topC:"#F28AB2",pat:5,bot:9,botC:"#23304F",sock:2,phone:3,phoneC:"#FFFFFF",jew:1}'),
('A-Baslik','Başlıklar','view:"edit",tab:2,time:"day",wx:"clear",place:"desert"','{sex:1,hair:5,skinC:"#7A4A2E",beard:1,head:7,headC:"#FFD23F",top:4,topC:"#FFFFFF",pat:4,bot:4,botC:"#E5484D",phone:1,phoneC:"#FFFFFF"}'),
('A-KulaklikSec','Kulaklık ve kablo','view:"edit",tab:2,tl:{2:2},time:"dusk",wx:"clear",place:"road"','{sex:0,hair:6,head:0,top:0,topC:"#FFD23F",pat:2,bot:5,botC:"#6E97FF",phone:0,phoneC:"#E5484D",wire:1}'),
('A-Canta','Çantalar','view:"edit",tab:2,tl:{2:3},time:"day",wx:"clear",place:"forest"','{sex:1,hair:1,hairC:"#E3B457",beard:2,head:9,headC:"#E5484D",top:2,topC:"#6E97FF",pat:1,bot:7,botC:"#23304F",shoe:1,shoeC:"#FFD23F",bag:2,bagC:"#FF7A59",phone:5,phoneC:"#1A1C21",glove:2}'),
('A-Taki','Takılar','view:"edit",tab:2,tl:{2:4},time:"night",wx:"clear",place:"city"','{sex:0,hair:4,hairC:"#2A1A14",skinC:"#A8693F",head:0,top:1,topC:"#1A1C21",pat:1,bot:1,botC:"#8B5CD6",shoe:2,phone:2,jew:15}'),
('A-Tema','Tema ayarı'""")
for x,y in (('{top:3,topC:"#FFD23F",bot:1,botC:"#6E97FF"}','{sex:0,hair:7,top:3,topC:"#FFD23F",bot:1,botC:"#6E97FF",head:8,headC:"#FF7A59",phone:4,phoneC:"#FFFFFF"}'),('{top:2,topC:"#E5484D",bot:2,botC:"#23304F",head:2,headC:"#FFD23F"}','{sex:1,top:9,topC:"#E5484D",bot:2,botC:"#23304F",head:2,headC:"#FFD23F",glove:1,shoe:1,shoeC:"#FF7A59",bag:3,beard:1}'),('{top:1,topC:"#FFFFFF",botC:"#2FA39A",glass:1}','{sex:1,top:1,topC:"#FFFFFF",pat:3,bot:3,botC:"#2FA39A",glass:2,head:8,headC:"#FFFFFF",bag:2,bagC:"#2FA39A",sock:2,phone:3}'),('{top:0,topC:"#FFD23F",botC:"#23304F",hair:5,hairC:"#2A1A14",head:3,headC:"#E5484D",skinC:"#7A4A2E"}','{sex:0,top:1,topC:"#FFD23F",pat:4,bot:5,botC:"#23304F",hair:5,hairC:"#2A1A14",head:3,headC:"#E5484D",skinC:"#7A4A2E",shoe:1,bag:1,bagC:"#E5484D"}')): one(x,y)
open('app.py','w').write(a)
edit('index.py',[("n['ornek']=","""n['tD']={"x":0,"y":-8080,"text":"A: Dolap","kind":"title1","maxW":3210}
for i,(f,l) in enumerate([('A-Cinsiyet','A Cinsiyet'),('A-Ust','A Üst giyim'),('A-Alt','A Alt giyim'),('A-Baslik','A Başlıklar'),('A-KulaklikSec','A Kulaklık, kablo seçimi'),('A-Canta','A Çantalar'),('A-Taki','A Takılar')]):
    b[f+'.dc.html']={"x":i*470,"y":-7800,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['ornek']=""")])
