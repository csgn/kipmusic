import re,json,os
ROOT=os.path.dirname(os.path.abspath(__file__))+'/project/'
P={'play':'<path d="M7 4.5v15l12.5-7.5z" fill="C"/>','pause':'<path d="M6 4h4.4v16H6zM13.6 4H18v16h-4.4z" fill="C"/>',
'next':'<path d="M4 5v14l10-7zM16 5h3.6v14H16z" fill="C"/>','prev':'<path d="M20 5v14l-10-7zM4.4 5H8v14H4.4z" fill="C"/>',
'lock':'<path d="M6 11h12v9H6zM8.5 11V7.5a3.5 3.5 0 0 1 7 0V11" S/>','back':'<path d="M15 5l-7 7 7 7" S/>','plus':'<path d="M12 5v14M5 12h14" S/>',
'heart':'<path d="M12 20S4 15 4 9.2A4.2 4.2 0 0 1 12 7a4.2 4.2 0 0 1 8 2.200C20 15 12 20 12 20z" S/>',
'shuffle':'<path d="M3 7h4l9 10h5M3 17h4l2.5-2.800M13 9.800L16 7h5M18.5 4.500L21 7l-2.5 2.500M18.5 14.500L21 17l-2.5 2.5" S/>',
'repeat':'<path d="M4 11V9a2 2 0 0 1 2-2h13M16.5 4.500L19 7l-2.5 2.500M20 13v2a2 2 0 0 1-2 2H5M7.5 14.500L5 17l2.5 2.5" S/>',
'list':'<path d="M4 6h16M4 12h16M4 18h10" S/>','run':'<path d="M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4zM9.5 8v8l6.5-4z" S/>',
'head':'<path d="M4 15v-3a8 8 0 0 1 16 0v3M4 14h3.500v6H4zM16.5 14H20v6h-3.500z" S/>','note':'<path d="M9 18V5l10-2v13M9 18a2.5 2.5 0 1 1-2.5-2.500H9zM19 16a2.5 2.5 0 1 1-2.5-2.500H19z" S/>',
'file':'<path d="M6 3h8l4 4v14H6zM14 3v4h4" S/>'}
def ic(m):
    n,s,c=m.group(1).split()
    b=P[n].replace('"C"','"%s"'%c).replace(' S/>',' fill="none" stroke="%s" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>'%c)
    return f'<svg aria-hidden="true" width="{s}" height="{s}" viewBox="0 0 24 24" style="flex: none; display: block">{b}</svg>'
SONGS='''const S=[["Sabah Ayazı","Kuzey Hattı",217],["Uzun Yol","Deniz Kolektif",254],["Son Kilometre","Ara Sokak",198],["Köprüden Sonra","Mavi Perde",231],["Yokuş Yukarı","Kuzey Hattı",205]];
const T=s=>Math.floor(s/60)+":"+String(s%60).padStart(2,"0");
'''
PLAY=SONGS+'''class Component extends DCLogic {
state={i:0,sec:83,playing:true,locked:false,fav:true,shuffle:false,repeat:false};
componentDidMount(){this.t=setInterval(()=>{if(matchMedia("(prefers-reduced-motion: reduce)").matches||!this.state.playing)return;const n=this.state.sec+1;if(n>=S[this.state.i][2])this.go(1);else this.setState({sec:n})},1000)}
componentWillUnmount(){clearInterval(this.t);clearTimeout(this.h)}
go(d){this.setState({i:(this.state.i+d+S.length)%S.length,sec:0})}
renderVals(){const s=this.state,x=S[s.i],p=s.sec/x[2]*100,n=S[(s.i+1)%S.length];
return {title:x[0],artist:x[1],nextTitle:n[0],elapsed:T(s.sec),total:T(x[2]),remain:T(x[2]-s.sec),sec:s.sec,max:x[2],pct:p.toFixed(2),dash:p.toFixed(2)+" 100",dot:(-p).toFixed(2),cls:s.playing?"run":"run stop",mx:(30+3.3*p).toFixed(1),my:(110-2.4*p*(1-p/100)).toFixed(1),
playing:s.playing,paused:!s.playing,playLabel:s.playing?"Duraklat":"Oynat",toggle:()=>this.setState({playing:!s.playing}),next:()=>this.go(1),prev:()=>this.go(-1),
seek:e=>this.setState({sec:+e.target.value}),locked:s.locked,lock:()=>this.setState({locked:true}),
holdStart:()=>{this.h=setTimeout(()=>this.setState({locked:false}),700)},holdEnd:()=>clearTimeout(this.h),holdKey:e=>{if(e.key==="Enter")this.setState({locked:false})},
shuffle:s.shuffle,repeat:s.repeat,fav:s.fav,tShuffle:()=>this.setState({shuffle:!s.shuffle}),tRepeat:()=>this.setState({repeat:!s.repeat}),tFav:()=>this.setState({fav:!s.fav}),
oShuffle:s.shuffle?1:.55,oRepeat:s.repeat?1:.55,favFill:s.fav?"currentColor":"none"}}
}'''
LIB=SONGS+'''class Component extends DCLogic {
state={i:0,playing:true};
renderVals(){const s=this.state;return {title:S[s.i][0],artist:S[s.i][1],playing:s.playing,paused:!s.playing,playLabel:s.playing?"Duraklat":"Oynat",toggle:()=>this.setState({playing:!s.playing}),next:()=>this.setState({i:(s.i+1)%S.length}),prev:()=>this.setState({i:(s.i+S.length-1)%S.length}),
songs:S.map((x,i)=>({t:x[0],a:x[1],d:T(x[2]),bg:i===s.i?"ON":"transparent",pick:()=>this.setState({i,playing:true})}))}}
}'''
ADD='''class Component extends DCLogic {
state={v:"",err:false,q:[{t:"Gece Vardiyası",s:"İniyor, %62",p:62,k:"run"},{t:"Rüzgâr Arkadan",s:"Bekliyor",p:0,k:"wait"},{t:"Sabah Ayazı",s:"Hazır",p:100,k:"ok"},{t:"Kıyı Boyu",s:"İndirilemedi. Bağlantı koptu.",p:0,k:"err"}]};
renderVals(){const s=this.state;return {v:s.v,err:s.err,typing:e=>this.setState({v:e.target.value,err:false}),
add:()=>{if(/youtu\\.?be/.test(s.v))this.setState({v:"",err:false,q:[{t:"Yeni link",s:"Bekliyor",p:0,k:"wait"},...s.q]});else this.setState({err:true})},
q:s.q.slice(0,5).map((x,i)=>({...x,run:x.k==="run",bad:x.k==="err",retry:()=>this.setState({q:s.q.map((y,j)=>j===i?{...y,s:"Bekliyor",k:"wait"}:y)})}))}}
}'''
HEAD='''class Component extends DCLogic {
state={n:0,p:0};
renderVals(){const m=(k,l)=>l.map((t,i)=>({t,on:this.state[k]===i,bg:this.state[k]===i?"ON"+k:"OFF",fg:this.state[k]===i?"FON"+k:"FOFF",pick:()=>this.setState({[k]:i})}));
return {nx:m("n",["Sonraki şarkı","15 sn ileri","Sonraki liste","Favorile"]),pv:m("p",["Önceki şarkı","15 sn geri","Önceki liste","Favorile"]),reset:()=>this.setState({n:0,p:0})}}
}'''
def page(f,title,fonts,base,body,js,acc,extra=''):
    body=re.sub(r'\[\[(.+?)\]\]',ic,body)
    h=f'''<!doctype html>
<html lang="tr">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?{fonts}&display=swap">
<style>
body{{margin:0}}
a{{color:inherit;text-decoration:none}}a:hover{{color:inherit}}
button{{font:inherit;color:inherit;background:none;border:0;padding:0;cursor:pointer;text-align:inherit}}
input{{font:inherit}}
:focus-visible{{outline:3px solid {acc};outline-offset:2px}}
{extra}
</style>
</helmet>
<div style="width: 390px; height: 844px; box-sizing: border-box; overflow: hidden; position: relative; display: flex; flex-direction: column; {base}">
{body.strip()}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":390,"height":844}}}}'>
{js}
</script>
</body>
</html>
'''
    open(ROOT+f+'.dc.html','w').write(h)
N=[('Kutuphane','Kütüphane','list'),('Calar','Çalar','note'),('Kosu','Koşu','run'),('Kulaklik','Kulaklık','head')]
def fn(d,k): return 'Main' if (d,k)==('A','Kosu') else f'{d}-{k}'
def nav(d,cur,style,on,off,font=''):
    r=''
    for k,l,i in N:
        c=on if k==cur else off
        r+=f'<a href="{fn(d,k)}.dc.html" style="flex: 1; height: 64px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 13px; font-weight: {700 if k==cur else 500}; color: {c}">[[{i} 24 {c}]]<span>{l}</span></a>'
    return f'<nav aria-label="Ana menü" style="display: flex; flex: none; padding: 0 8px 8px; {style}">{r}</nav>'
def pp(size,c): return f'<sc-if value="{{{{playing}}}}" hint-placeholder-val="{{{{ true }}}}">[[pause {size} {c}]]</sc-if><sc-if value="{{{{paused}}}}" hint-placeholder-val="{{{{ false }}}}">[[play {size} {c}]]</sc-if>'
def lockov(bg,fg,btn,btnfg,r):
    return f'''<sc-if value="{{{{locked}}}}" hint-placeholder-val="{{{{ false }}}}"><div style="position: absolute; inset: 0; background: {bg}; color: {fg}; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 20px; padding: 32px; text-align: center">[[lock 88 {fg}]]
<div style="font-size: 30px; font-weight: 700; line-height: 1.15">Ekran kilitli</div><div style="font-size: 18px">{{{{title}}}} çalıyor. Kulaklık tuşları açık.</div>
<button onPointerDown="{{{{holdStart}}}}" onPointerUp="{{{{holdEnd}}}}" onPointerLeave="{{{{holdEnd}}}}" onKeyDown="{{{{holdKey}}}}" style="margin-top: 24px; width: 100%; height: 112px; border-radius: {r}; background: {btn}; color: {btnfg}; font-size: 22px; font-weight: 700; text-align: center; touch-action: none; user-select: none">Açmak için basılı tut</button></div></sc-if>'''
