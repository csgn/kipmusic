# in-app camera, calories, links to the memories
def edit(f,prs):
    s=open(f).read()
    for a,b,*n in prs:
        c=s.count(a); assert c==(n[0] if n else 1),(f,c,a[:90]); s=s.replace(a,b)
    open(f,'w').write(s)
import json,os
IMG=json.load(open('photos.json')) if os.path.exists('photos.json') else {}
edit('lib.py',[("P['cal']=","""P['medal']='<path d="M8.500 3l3.500 6 3.500-6M12 9a6 6 0 1 0 0 12 6 6 0 0 0 0-12zM12 13v4" S/>'
P['flame']='<path d="M12 3c.5 3.500 5.500 5.500 5.500 11a5.500 5.500 0 0 1-11 0c0-2 1-3.500 2-4.500.3 1.500 1 2.300 2 2.500C10.500 9 10.500 6 12 3z" S/>'
P['cam']='<path d="M4 8h3.500L9 5.500h6L16.500 8H20a1.500 1.500 0 0 1 1.500 1.500v8A1.500 1.500 0 0 1 20 19H4a1.500 1.500 0 0 1-1.500-1.500v-8A1.500 1.500 0 0 1 4 8zM12 10a3.200 3.200 0 1 0 0 6.400A3.200 3.200 0 0 0 12 10z" S/>'
P['x']='<path d="M6 6l12 12M18 6L6 18" S/>'
P['check']='<path d="M5 12.500l4.500 4.500L19 7.500" S/>'
P['more']='<path d="M5 12h.01M12 12h.01M19 12h.01" S/>'
P['drop']='<path d="M12 3.500S5.500 10.500 5.500 15a6.500 6.500 0 0 0 13 0C18.500 10.500 12 3.500 12 3.500z" S/>'
P['bell']='<path d="M6 16.500V11a6 6 0 0 1 12 0v5.500l1.500 1.500h-15zM10 21h4" S/>'
P['tag']='<path d="M4 4h7.500L20 12.500 12.500 20 4 11.500zM8 8h.01" S/>'
P['trash']='<path d="M5 7h14M9.500 7V4.500h5V7M7 7l1 13h8l1-13" S/>'
P['undo']='<path d="M8 5L4 9l4 4M4 9h9.500a5.500 5.500 0 0 1 0 11H9" S/>'
P['bolt']='<path d="M13 2.500L5 13.500h6L10 21.500 19 10h-6z" fill="C"/>'
P['mic']='<path d="M12 3a3 3 0 0 0-3 3v5.500a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3.200M8.500 21.200h7" S/>'
P['down']='<path d="M5 9l7 7 7-7" S/>'
P['pen']='<path d="M4 20l1-4.500L16 4.500l3.500 3.500L8.500 19z" S/>'
P['shoe']='<path d="M3 17.500h18v-2.500l-6-2.500-3.500-5.500L8 8.500 3 7z" S/>'
P['photo']='<path d="M4 5h16v14H4zM4 16l5-5 4 4 2.500-2.500L20 17M15.500 9h.01" S/>'
P['cal']=""")])
edit('lib.py',[('box-shadow:0 0 0 7px #000000}}','box-shadow:0 0 0 7px #000000}}[role=dialog]:focus-visible{{outline:none;box-shadow:none}}')])
a=open('app.py').read()
def one(x,y,n=1):
    global a; assert a.count(x)==n,(a.count(x),x[:90]); a=a.replace(x,y)
one('["home","setup","set","edit","sum"]','["home","setup","set","edit","sum","foto"]')
one('hLx:pv==="edit"&&','hLx:(pv==="edit"||pv==="foto")&&'); one('hLy:pv==="edit"&&','hLy:(pv==="edit"||pv==="foto")&&')
one('goHome:()=>this.goHome(),','''isFoto:pv==="foto",goFoto:()=>this.view("foto",null,{from:s.view==="full"?"run":s.view,mode:"char",tab:0,rec:0,vid:!!s.vid}),fClose:()=>{clearInterval(this.rc);this.view(s.from==="home"?"home":"run",null,{rec:0})},
fTypes:["Photo","Video"].map((t,i)=>({t,on:!!s.vid===!!i,bg:!!s.vid===!!i?"#FFFFFF":"transparent",fg:!!s.vid===!!i?"#000000":"#FFFFFF",pick:()=>{if(!s.rec)this.setState({vid:!!i})}})),fVid:!!s.vid,fRec:!!s.rec,fRecT:"0:"+String(Math.max(0,(s.rec||1)-1)).padStart(2,"0"),fR:s.rec?"9px":"30px",fS:s.rec?34:60,fC:s.vid?"#E5484D":"#FFFFFF",
fLabel:!s.vid?"Take photo":s.rec?"Stop video":"Start video",fNote:s.active?"Goes into the memory of this run":"Goes into the gallery",fN:s.pics||0,fHas:!!s.pics,fImg:"url("+(s.lastF?PIMG[0]:PIMG[1])+")",fTell:s.pics?"Latest shot, "+s.pics+" new. Open gallery":"Open gallery",
fShoot:()=>{const add=()=>{const q=this.state;this.setState({pics:(q.pics||0)+1,lastF:this.side(q)==="front"})};if(s.vid){if(s.rec){clearInterval(this.rc);this.setState({rec:0});add()}else{this.setState({rec:1});this.rc=setInterval(()=>this.setState({rec:this.state.rec+1}),1000)}return}if(s.shot)return;add();if(this.anOn()){this.setState({shot:true});this.h=setTimeout(()=>this.setState({shot:false}),420)}},
kcalText:Math.round(s.km*72.5),goHome:()=>this.goHome(),''')
one('componentWillUnmount(){this.stopEngine();','componentWillUnmount(){this.stopEngine();clearInterval(this.rc);')
FOTO='''<sc-if value="{{{{isFoto}}}}" hint-placeholder-val="{{{{ false }}}}"><div style="height: 720px; display: flex; flex-direction: column; background: #000000"><div style="position: relative; flex: none; width: 342px; height: 534px; perspective: 1000px"><div data-vf="1" style="position: absolute; inset: 0; overflow: hidden; border-radius: 0 0 36px 36px; animation: {{{{camT}}}}"><sc-if value="{{{{isSelfie}}}}" hint-placeholder-val="{{{{ true }}}}">{selfie(u,342,534,-178,-4,1.9)}</sc-if><sc-if value="{{{{isOut}}}}" hint-placeholder-val="{{{{ false }}}}"><svg role="img" aria-label="Back camera: surroundings" width="342" height="534" viewBox="0 0 342 534" style="display: block; position: absolute; left: 0; top: 0"><g transform="translate(-24 190)"><use href="#{u}wg"></use></g></svg></sc-if></div>
<div style="position: absolute; left: 12px; right: 12px; top: 14px; display: flex; align-items: center; justify-content: space-between; gap: 8px"><button onClick="{{{{fClose}}}}" aria-label="Close camera" style="flex: none; width: 48px; height: 48px; border-radius: 24px; background: {G}; display: grid; place-items: center">[[x 24 currentColor]]</button><sc-if value="{{{{fRec}}}}" hint-placeholder-val="{{{{ false }}}}"><span role="status" style="height: 36px; padding: 0 14px; border-radius: 18px; background: #C73A3F; display: flex; align-items: center; font-weight: 700; font-variant-numeric: tabular-nums">{{{{fRecT}}}}</span></sc-if><span style="height: 36px; padding: 0 14px; border-radius: 18px; background: {G}; display: flex; align-items: center; font-size: 14px; font-weight: 600">{{{{fNote}}}}</span></div>
<sc-if value="{{{{shot}}}}" hint-placeholder-val="{{{{ false }}}}"><div class="flash" style="position: absolute; inset: 0; background: #FFFFFF"></div></sc-if></div>
<div style="flex: none; height: 44px; margin-top: 4px; display: flex; justify-content: center; gap: 4px"><sc-for list="{{{{fTypes}}}}" as="o" hint-placeholder-count="2"><button onClick="{{{{o.pick}}}}" aria-pressed="{{{{o.on}}}}" style="height: 44px; display: grid; place-items: center"><span style="height: 32px; padding: 0 16px; border-radius: 16px; display: flex; align-items: center; font-size: 15px; font-weight: 700; background: {{{{o.bg}}}}; color: {{{{o.fg}}}}">{{{{o.t}}}}</span></button></sc-for></div>
<div style="flex: none; height: 92px; padding: 0 24px; display: grid; grid-template-columns: 1fr 76px 1fr; align-items: center"><a href="A-Gallery.dc.html" aria-label="{{{{fTell}}}}" style="justify-self: start; position: relative; width: 52px; height: 52px; border-radius: 15px; box-sizing: border-box; border: 2px solid #FFFFFF; background: {G}; display: grid; place-items: center"><sc-if value="{{{{fHas}}}}" hint-placeholder-val="{{{{ false }}}}"><span style="position: absolute; inset: 0; border-radius: 12px; background-image: {{{{fImg}}}}; background-size: cover; background-position: center"></span><span style="position: absolute; right: -9px; top: -9px; min-width: 22px; height: 22px; box-sizing: border-box; padding: 0 5px; border-radius: 11px; background: {{{{acc}}}}; color: {{{{accFg}}}}; font-size: 13px; line-height: 22px; font-weight: 700; text-align: center">{{{{fN}}}}</span></sc-if>[[photo 24 currentColor]]</a><button onClick="{{{{fShoot}}}}" aria-label="{{{{fLabel}}}}" style="width: 76px; height: 76px; border-radius: 38px; box-sizing: border-box; border: 4px solid #FFFFFF; display: grid; place-items: center"><span class="fsh" style="width: {{{{fS}}}}px; height: {{{{fS}}}}px; border-radius: {{{{fR}}}}; background: {{{{fC}}}}"></span></button><button onClick="{{{{flip}}}}" aria-label="{{{{flipLabel}}}}" style="justify-self: end; width: 52px; height: 52px; border-radius: 26px; background: {G}; display: grid; place-items: center"><span class="flp" style="display: block; transform: {{{{flT}}}}">[[flip 26 currentColor]]</span></button></div></div></sc-if>
'''
i=a.index("inner=f'''")+len("inner=f'''"); a=a[:i]+FOTO+a[i:]
one("    return SONGS+helpers","    return 'const PIMG='+json.dumps([IMG.get('mini-front',''),IMG.get('mini-back','')])+';\\n'+SONGS+helpers")
a="import json,os\nIMG=json.load(open('photos.json')) if os.path.exists('photos.json') else {}\n"+a
one('[data-an="1"] .flp{transition','[data-an="1"] .fsh{transition:width .2s,height .2s,border-radius .2s}[data-an="1"] .flp{transition')
# run screen: camera next to the scene
one('<button onClick="{{{{editScene}}}}" style="position: absolute; left: 14px; top: 164px','<button onClick="{{{{goFoto}}}}" aria-label="Take a photo or video" style="position: absolute; right: 14px; top: 216px; width: 44px; height: 44px; display: grid; place-items: center; background: {{{{hBg}}}}; color: {{{{hFg}}}}; border-radius: {{{{rS}}}}; box-sizing: border-box">[[cam 23 currentColor]]</button>\n<button onClick="{{{{editScene}}}}" style="position: absolute; left: 14px; top: 164px')
# summary: calories, new badge, memory
one("def stats2(): return stats('{{accIc}}',34,30).replace('{{paceNum}}','{{pcText}}')","def stats2(): return stats('{{accIc}}',28,28).replace('{{paceNum}}','{{pcText}}')+'<span role=\"img\" aria-label=\"About {{kcalText}} kilocalories\" style=\"display: flex; flex-direction: column; align-items: center; gap: 6px\"><span style=\"display: grid; color: {{accIc}}\">[[flame 28 currentColor]]</span><span style=\"font-size: 28px; line-height: 28px; font-variant-numeric: tabular-nums\">{{kcalText}}</span></span>'")
one('<div class="in d1" style="display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); {disp} line-height: 1; font-weight: 700">{stats2()}','<div class="in d1" style="display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); {disp} line-height: 1; font-weight: 700">{stats2()}')
one('<div class="in d2" style="font-size: 16px; color: #C3C7CF">The recording stays on this phone only.</div>','<a href="A-Awards.dc.html" class="in d2" style="height: 52px; padding: 0 14px 0 9px; border-radius: 26px; background: {G}; display: flex; align-items: center; gap: 10px; font-size: 16px; font-weight: 700"><span style="flex: none; width: 34px; height: 34px; border-radius: 17px; background: #FFD23F; color: #10131A; display: grid; place-items: center">[[medal 22 currentColor]]</span><span style="margin-right: auto">New award: 100 kilometres</span>[[fwd 20 currentColor]]</a>')
one('height: 270px; border-radius: 0 0 38px 38px; overflow: hidden">{selfie(u,342,270,-30,-46,1.12)}','height: 250px; border-radius: 0 0 38px 38px; overflow: hidden">{selfie(u,342,250,-30,-52,1.12)}')
one('padding: 18px 16px 0; display: flex; flex-direction: column; gap: 18px','padding: 16px 16px 0; display: flex; flex-direction: column; gap: 15px')
one('<a href="A-Calendar.dc.html" style="height: 68px; flex: none; border-radius: {{{{rB}}}}; background: {{{{acc}}}}; color: {{{{accFg}}}}; font-size: 22px; font-weight: 700; display: grid; place-items: center">See in calendar</a>','<a href="A-Memory.dc.html" style="height: 64px; flex: none; border-radius: {{{{rB}}}}; background: {{{{acc}}}}; color: {{{{accFg}}}}; font-size: 22px; font-weight: 700; display: grid; place-items: center">Open memory</a>')
one("('A-NewRun','New run'","('A-Camera','Camera during a run','view:\"foto\",time:\"day\",wx:\"clear\",place:\"forest\",pics:2,lastF:true','{}'),\n('A-NewRun','New run'")
open('app.py','w').write(a)
