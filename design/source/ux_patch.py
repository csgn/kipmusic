# findings of the ten review rounds
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
bk=lambda h,l:f'<a href="{h}.dc.html" aria-label="{l}" style="width: 44px; height: 44px; margin: -4px 0 -4px -10px; display: grid; place-items: center">[[back 28 currentColor]]</a>'
edit('a.py',[
 ("def header(t,sub,extra=''): return f'<header style=\"flex: none; padding: 20px 16px 0\"><h1 style=\"margin: 0; {disp} font-size: 36px; line-height: 1; font-weight: 700\">{t}</h1>",
  "def header(t,sub,extra='',back=''): return f'<header style=\"flex: none; padding: 20px 14px 0\"><div style=\"display: flex; align-items: center; gap: 2px\">{back}<h1 style=\"margin: 0; {disp} font-size: {34 if back else 36}px; line-height: 36px; font-weight: 700\">{t}</h1></div>"),
 ("header('Add music','YouTube link or a file on the phone')","header('Add music','YouTube link or a file on the phone',back='''"+bk('A-Library','Back to library')+"''')"),
 ("header('Headphone buttons','Choose what happens while the phone is in your pocket')","header('Headphone buttons','Choose what happens while the phone is in your pocket',back='''"+bk('A-Settings','Back to settings')+"''')"),
])
edit('a.py',[('<a href="A-Player.dc.html" style="flex: 1; min-width: 0">','<a href="A-Player.dc.html" style="flex: 1; min-width: 0; height: 64px; display: flex; flex-direction: column; justify-content: center">')])
edit('cal.py',[('#70757F','#8E939D'),('padding: 12px 4px 0"><div style="display: flex; justify-content: space-between; align-items: baseline"><h2','padding: 9px 4px 6px"><div style="display: flex; justify-content: space-between; align-items: baseline"><h2'),
 ('padding: 10px 0 8px','padding: 7px 0 4px'),('margin-top: 4px; font-size: 15px; color: #C3C7CF">{{{{r.l}}}}','margin-top: 1px; font-size: 15px; line-height: 19px; color: #C3C7CF">{{{{r.l}}}}'),
 ('padding: 18px 12px 0; display: flex; flex-direction: column; gap: 10px','padding: 16px 12px 0; display: flex; flex-direction: column; gap: 8px'),('padding: 14px 18px; border-radius: 26px','padding: 12px 18px; border-radius: 26px')])
edit('scene2.py',[("{v2(snow)}</g></g></g></svg>'''","""{v2(snow)}</g></g><g class="c" style="opacity: {H('oQuiet')}"><linearGradient id="{uid}q" x1="0" y1="0" x2="0" y2="1"><stop offset=".72" class="c" style="stop-color: {H('sky')}; stop-opacity: .82"></stop><stop offset="1" class="c" style="stop-color: {H('sky')}; stop-opacity: 0"></stop></linearGradient><rect x="0" y="-240" width="390" height="250" fill="url(#{uid}q)"></rect></g></g></svg>'''"""),
 ('o.oSnow=wx==="snow"?1:0;','o.oSnow=wx==="snow"?1:0;o.oQuiet=wx==="snow"||wx==="rain"||wx==="storm"?1:0;')])
edit('app.py',[
 ('if(q.active&&!q.cam)this.setState({t:q.t+1,km:q.km+q.speed/3600});','if(q.active){if(q.cam)this.miss=(this.miss||0)+1;else{const n=1+(this.miss||0);this.miss=0;this.setState({t:q.t+n,km:q.km+n*q.speed/3600})}}'),
 ('playLabel:s.list<0?"Add music":s.playing?"Pause":"Play"','playShort:s.playing?"Pause":"Play",playLabel:s.list<0?"Add music":s.playing?"Pause music":"Play music"'),
 ("{pp(28,'currentColor')}{{{{playLabel}}}}","{pp(28,'currentColor')}{{{{playShort}}}}"),
 ("gap: 12px; font-size: 28px; font-weight: 700","gap: 12px; font-size: 27px; font-weight: 700"),
 ('card(no,"Add later","Start without music"','card(no,s.view==="setup"?"Add later":"No music",s.view==="setup"?"Start without music":"Go on without music"'),
 # options: colours in one row without scrolling, long lists show half of the next one
 ('hasSw:!c.o,','hasSw:!c.o,optW:c.o&&(c.o.chips.length>5||c.o.chips.length===4)?74:66,toolVal:c.o?"":": "+((c.c.cols.find(o=>o.on)||{n:": custom"}).n.split(": ")[1]),'),
 ('{{{{toolName}}}}</sc-if>','{{{{toolName}}}}{{{{toolVal}}}}</sc-if>'),
 ('flex: none; width: 64px; display: flex; flex-direction: column; align-items: center; gap: 4px; font-size: 12.5px; line-height: 16px; font-weight: 600; white-space: nowrap; color: {{{{o.fg}}}}"><span style="width: 56px; height: 56px; border-radius: 16px; box-sizing: border-box; border: 3px solid {{{{o.ring}}}}; padding: 2px"><span style="display: grid','flex: none; width: {{{{optW}}}}px; display: flex; flex-direction: column; align-items: center; gap: 4px; font-size: 12.5px; line-height: 16px; font-weight: 600; white-space: nowrap; color: {{{{o.fg}}}}"><span style="width: 56px; height: 56px; border-radius: 16px; box-sizing: border-box; border: 3px solid {{{{o.ring}}}}; padding: 2px"><span style="display: grid'),
 ('padding: 0 10px; display: flex; gap: 2px"><sc-for list="{{{{opts}}}}"','padding: 0 6px; display: flex"><sc-for list="{{{{opts}}}}"'),
 ('justify-content: center; gap: 6px">\n<div style="text-align: center; font-size: 15px','justify-content: flex-start; gap: 6px; padding-top: 10px; box-sizing: border-box">\n<div style="text-align: center; font-size: 15px'),
 ('<div class="md" style="display: flex; width: 468px','<div class="md" style="display: flex; width: 468px'),
 ('style="flex: none; height: 44px; overflow: hidden; touch-action: pan-y"','style="flex: none; height: 44px; overflow: hidden; touch-action: pan-y; -webkit-mask-image: linear-gradient(90deg, transparent 5%, #000000 22%, #000000 78%, transparent 95%); mask-image: linear-gradient(90deg, transparent 5%, #000000 22%, #000000 78%, transparent 95%)"'),
])
s=open('app.py').read()
# colour-only settings: seven round swatches side by side
i=s.index('<sc-for list="{{{{sw}}}}"'); j=s.index('</label></sc-if></div></div>',i)
s=s[:i]+'''<sc-for list="{{{{sw}}}}" as="o" hint-placeholder-count="0"><button onClick="{{{{o.pick}}}}" aria-label="{{{{o.n}}}}" aria-pressed="{{{{o.on}}}}" style="flex: none; width: 47px; height: 56px; display: grid; place-items: center"><span style="width: 47px; height: 47px; border-radius: 24px; box-sizing: border-box; border: 3px solid {{{{o.ring}}}}; padding: 3px"><span style="display: block; width: 35px; height: 35px; border-radius: 18px; box-sizing: border-box; border: 1px solid #50545E; background: {{{{o.c}}}}"></span></span></button></sc-for><sc-if value="{{{{hasSw}}}}" hint-placeholder-val="{{{{ false }}}}"><label style="position: relative; flex: none; width: 47px; height: 56px; display: grid; place-items: center; cursor: pointer"><span style="width: 41px; height: 41px; border-radius: 21px; box-sizing: border-box; border: 3px solid {{{{ownRing}}}}; background: #2A2D34; display: grid; place-items: center">[[plus 20 #FFFFFF]]</span><input type="color" aria-label="{{{{cAnyLabel}}}}" value="{{{{cVal}}}}" onChange="{{{{cAny}}}}" style="position: absolute; inset: 0; width: 100%; height: 100%; opacity: 0; cursor: pointer">'''+s[j:]
# cancel during the countdown looks like a button
k=s.index('onClick="{{{{stopCount}}}}"'); e=s.index('>',k); seg=s[k:e]; assert 'background: {K}' in seg,seg; s=s[:k]+seg.replace('background: {K}','background: {G}')+s[e:]
open('app.py','w').write(s)

# ---- round 4: long names, long runs, dark accents, fog edge
EL='overflow: hidden; text-overflow: ellipsis; white-space: nowrap'
edit('app.py',[
 ('[[note 20 currentColor]]{{{{listName}}}}</button>','[[note 20 currentColor]]<span style="min-width: 0; '+EL+'">{{{{listName}}}}</span></button>'),
 ('margin: 0 4px; font-size: 18px; display: flex; justify-content: space-between"><span>{{{{artist}}}}</span><span style="font-weight: 700;','margin: 0 4px; font-size: 18px; display: flex; justify-content: space-between; gap: 14px"><span style="min-width: 0; '+EL+'">{{{{artist}}}}</span><span style="flex: none; font-weight: 700;'),
 ('<span style="display: block; font-weight: 700">{{{{o.t}}}}</span>','<span style="display: block; font-weight: 700; '+EL+'">{{{{o.t}}}}</span>',2),
 ('tText:hm+":"+String(s.t%60).padStart(2,"0")','stK:s.t>=3600||s.km>=100?.78:1,tText:(s.t>=3600?Math.floor(hm/60)+":"+String(hm%60).padStart(2,"0"):hm)+":"+String(s.t%60).padStart(2,"0")'),
 ('kmText:km,','kmText:s.km>=100?s.km.toFixed(1):km,'),
 ('<span style="font-size: {num}px; font-variant-numeric: tabular-nums">','<span style="font-size: calc({num}px * {{stK}}); line-height: {num}px; font-variant-numeric: tabular-nums">'),
])
q=open('app.py').read(); i=q.index("def stats("); j=q.index('dbl2=',i); blk=q[i:j].replace('{{stK}}','{{{{stK}}}}'); q=q[:i]+blk+q[j:]; open('app.py','w').write(q)
edit('a.py',[
 ('<span><span style="display: block; font-weight: 600; font-size: 17px; line-height: 1.2">{{{{s.t}}}}</span><span style="font-size: 14px">{{{{s.a}}}}</span></span><span style="font-weight: 600">','<span style="min-width: 0; padding-right: 14px"><span style="display: block; font-weight: 600; font-size: 17px; line-height: 1.2; '+EL+'">{{{{s.t}}}}</span><span style="display: block; font-size: 14px; '+EL+'">{{{{s.a}}}}</span></span><span style="flex: none; font-weight: 600">'),
 ('<span style="display: block; font-weight: 700; line-height: 1.2">{{{{title}}}}</span><span style="font-size: 14px">{{{{artist}}}}</span></a>','<span style="display: block; font-weight: 700; line-height: 1.2; '+EL+'">{{{{title}}}}</span><span style="display: block; padding-right: 12px; font-size: 14px; '+EL+'">{{{{artist}}}}</span></a>'),
 ('font-size: 42px; line-height: 1; font-weight: 800">{{{{title}}}}</h1><div style="margin-top: 6px; font-size: 18px">','font-size: 42px; line-height: 1.08; font-weight: 800; padding-bottom: 3px; '+EL+'">{{{{title}}}}</h1><div style="margin-top: 3px; font-size: 18px; '+EL+'">'),
])
edit('cal.py',[('ms=s=>Math.floor(s/60)+":"+String(Math.round(s%60)).padStart(2,"0")','ms=q=>{const s=Math.round(q),h=Math.floor(s/3600),m=Math.floor(s/60);return (h?h+":"+String(m%60).padStart(2,"0"):m)+":"+String(s%60).padStart(2,"0")}')])
edit('scene2.py',[('<path class="c" fill="#FFFFFF" d="M0 120h390v60','<linearGradient id="{uid}f" gradientUnits="userSpaceOnUse" x1="0" y1="70" x2="0" y2="165"><stop offset="0" stop-color="#FFFFFF" stop-opacity="0"></stop><stop offset="1" stop-color="#FFFFFF"></stop></linearGradient><path class="c" fill="url(#{uid}f)" d="M0 70h390v110')])
edit('scene2.py',[('o.acc=th.acc;o.accFg=ink(th.acc);o.accIc=ct(th.acc,"#000000")<3?"#FFFFFF":th.acc;','o.accIc=ct(th.acc,"#000000")<3?"#FFFFFF":th.acc;o.acc=o.accIc;o.accFg=ink(o.acc);')])
edit('app.py',[('gap: 12px; font-size: 32px; font-weight: 700','gap: 10px; font-size: 29px; font-weight: 700')])
# ---- round 5: back key, focus
edit('lib.py',[(':focus-visible{{outline:3px solid {acc};outline-offset:2px}}',':focus-visible{{outline:3px solid {acc};outline-offset:2px;box-shadow:0 0 0 7px #000000}}')])
edit('app.py',[('role="dialog"','role="dialog" aria-modal="true" tabindex="-1" ref="{{{{dlg}}}}" onKeyDown="{{{{dlgKey}}}}"'),
 ('rootRef=el=>{this.root=el};','rootRef=el=>{this.root=el};\ndlg=el=>{if(el){this.back=document.activeElement;el.focus({preventScroll:true})}else if(this.back&&this.back.isConnected)this.back.focus({preventScroll:true})};\ndlgKey=e=>{if(e.key==="Escape")this.setState({sheet:false})};'),
 ('rootRef:this.rootRef,','rootRef:this.rootRef,dlg:this.dlg,dlgKey:this.dlgKey,')])
edit('cal.py',[('role="dialog"','role="dialog" aria-modal="true" tabindex="-1" ref="{{{{dlg}}}}" onKeyDown="{{{{dlgKey}}}}"'),('renderVals(){','dlg=el=>{if(el){this.back=document.activeElement;el.focus({preventScroll:true})}else if(this.back&&this.back.isConnected)this.back.focus({preventScroll:true})};\ndlgKey=e=>{if(e.key==="Escape")this.setState({sheet:false})};\nrenderVals(){'),('sheet:s.sheet,open:','dlg:this.dlg,dlgKey:this.dlgKey,sheet:s.sheet,open:')])

# ---- rounds 7 and 8
edit('app.py',[('Here it is only for trying out.','This is only for trying out.'),
 ('unknown:s.wx==="unknown",','unknown:s.wx==="unknown"&&!((s.tl||{})[3]),flipV:s.mode==="theme"||s.tab===4?"hidden":"visible",'),
 ('aria-label="{{{{flipLabel}}}}" style="','aria-label="{{{{flipLabel}}}}" style="visibility: {{{{flipV}}}}; ')])
