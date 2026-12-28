from scene import wave,twice,palm
CSS2='''.c{transition:fill .8s,stroke .8s,opacity .8s,stop-color .8s}
@media (prefers-reduced-motion:reduce){.c{transition:none}}'''
def H(n): return '{{'+n+'}}'
def st(**k): return 'style="'+'; '.join(f"{a.replace('_','-')}: {b}" for a,b in k.items())+'"'
def ln(y2,w,c,y1=0,d=None): return f'<line x1="0" y1="{y1}" x2="0" y2="{y2}" stroke-linecap="round" style="stroke: {c}; stroke-width: {w}'+(f'; display: {d}' if d else '')+'"></line>'
def leg(s,f):
    sk,bt=H('skin'+f),H('bot'+f); sh=H('shoe'+f)
    return (f'<g data-n="th{f}">{ln(40,H("wa"),sk)}{ln(19,H("wb"),bt,0,H("dShort"))}{ln(40,H("wc"),bt,0,H("dTight"))}{ln(40,H("wb"),bt,0,H("dJog"))}'
     f'<g transform="translate(0 40)"><g data-n="kn{f}">{ln(38,H("wd"),sk)}{ln(27,H("wd"),bt,0,H("dTight"))}{ln(26,H("wa"),bt,0,H("dJog"))}{ln(36,10,sh,33)}'
     f'<g transform="translate(0 38)"><g data-n="an{f}"><path d="M-7 -4H4C8 0 14 1 18 3Q21 5 20 9H-7Q-9 2 -7 -4Z" style="fill: {sh}"></path><path d="M-8 8H20" stroke="#DDE3EE" stroke-width="3" stroke-linecap="round"></path></g></g></g></g></g>')
def arm(f):
    sk,tp=H('skin'+f),H('top'+f)
    return (f'<g transform="translate(0 -47)"><g data-n="ar{f}">{ln(25,H("we"),sk)}{ln(12,H("wa"),tp,0,H("dSleeve"))}{ln(25,H("wa"),tp,0,H("dLong"))}'
     f'<g transform="translate(0 25)"><g data-n="el{f}">{ln(21,8,sk)}<circle cx="0" cy="24" r="5.500" style="fill: {sk}"></circle>{ln(16,H("wd"),tp,0,H("dLong"))}</g></g></g></g>')
def p(d,fill,disp=None,extra=''): return f'<path d="{d}" style="fill: {fill}'+(f'; display: {disp}' if disp else '')+f'"{extra}></path>'
hr,hd=H('hair'),H('head')
head=f'''<g transform="translate(-1 6)"><circle cx="0" cy="-83" r="20" style="fill: {hr}; display: {H('dAfro')}"></circle>{p('M-8 -86Q-18 -70 -13 -48Q-4 -46 3 -52L2 -74Z',hr,H('dLongHair'))}<g transform="translate(-6 -84)"><g data-n="tail">{p('M2 -4Q-16 -4 -23 14Q-24 20 -20 24Q-14 14 2 8Z',hr,H('dTail'))}</g></g><circle cx="-9" cy="-92" r="8" style="fill: {hr}; display: {H('dBun')}"></circle>
{p('M-6 -77Q-6 -91 6 -91Q18 -91 18 -78L21 -73L18 -71Q18 -62 9 -62Q-6 -62 -6 -77Z',H('skin'))}<ellipse cx="13.500" cy="-77" rx="1.600" ry="2.300" fill="#1B1412"></ellipse>
{p('M1 -73Q3 -58 10 -58Q19 -58 18 -70Q12 -66 8 -70Z',hr,H('dBeard'))}{p('M-8 -70Q-12 -95 6 -96Q21 -96 19 -82Q10 -86 3 -82L0 -70Z',hr,H('dHair'))}
<path d="M8 -80H21L20 -74Q13 -71 9 -76ZM8 -79L0 -77" fill="#0E1015" stroke="#0E1015" stroke-width="1.500" style="display: {H('dGlass')}"></path>
{p('M-8 -78Q-8 -95 6 -95Q19 -95 19 -82L30 -80Q31 -77 28 -77L-8 -77Z',hd,H('dCap'))}<g style="display: {H('dBeanie')}">{p('M-9 -80Q-10 -100 6 -100Q21 -100 20 -81Z',hd)}<path d="M-8 -81Q6 -86 19 -82" fill="none" stroke-width="7" stroke-linecap="round" style="stroke: {H('headD')}"></path><circle cx="5" cy="-101" r="5" style="fill: {H('headD')}"></circle></g>
<path d="M-7 -82Q6 -88 18 -84" fill="none" stroke-width="6" stroke-linecap="round" style="stroke: {hd}; display: {H('dBand')}"></path>{p('M-10 -72Q-13 -97 6 -98Q21 -98 20 -85Q12 -88 9 -80Q6 -70 12 -60Q8 -48 -4 -46Q-16 -46 -14 -58Z',hd,H('dScarf'))}
<g style="display: {H('dOver')}"><path d="M2 -74Q0 -92 6 -99" fill="none" stroke-width="4" stroke-linecap="round" style="stroke: {H('phone')}"></path><circle cx="2" cy="-73" r="6.500" style="fill: {H('phone')}"></circle></g><g style="display: {H('dIn')}"><circle cx="3" cy="-73" r="3.500" style="fill: {H('phone')}"></circle><path d="M2 -72Q-2 -62 -4 -56" fill="none" stroke-width="2" style="stroke: {H('phone')}"></path></g></g>'''
runner=f'''<g transform="translate(190 303) scale(1.12) translate(-190 -303)"><ellipse cx="190" cy="304" rx="40" ry="5" fill="#000000" opacity=".35"></ellipse><g transform="translate(185 217)"><g data-n="bob"><g data-n="lean">{arm('D')}</g>{leg('','D')}{leg('','')}<g data-n="lean2"><path d="M1 -54L4 -66" stroke-width="9" stroke-linecap="round" style="stroke: {H('skin')}"></path><g style="transform: scaleX({H('bx')})">{p('M-10 4L-12 -44Q-11 -56 0 -56Q12 -56 13 -43L10 4Q0 8 -10 4Z',H('top'))}<path d="M-11.500 -27L12 -27" stroke="#FFFFFF" stroke-width="4" style="display: {H('dStripe')}"></path><g style="display: {H('dJacket')}">{p('M-12 9L-14 -44Q-12 -58 0 -58Q14 -57 15 -43L13 9Q0 13 -12 9Z',H('top'))}{p('M-13 -44Q-20 -62 -4 -62L4 -54Z',H('topD'))}<path d="M8 -54L8 9M-13 -2L13 -2" fill="none" stroke-width="2.500" style="stroke: {H('topD')}"></path></g></g>{head}{arm('')}</g></g></g></g>'''
S=lambda k,**x: 'class="c" '+st(fill=H(k),**x)
hills=f'<path d="M0 170L40 158Q90 132 150 150Q190 160 230 170ZM430 170Q500 140 560 146Q620 152 690 170Z" {S("hill")}></path><g fill="#FFD9A0" class="c" style="opacity: {H("oStar")}"><circle cx="96" cy="156" r="1.500"></circle><circle cx="110" cy="160" r="1.500"></circle><circle cx="136" cy="158" r="1.500"></circle><circle cx="540" cy="158" r="1.500"></circle><circle cx="566" cy="161" r="1.500"></circle></g>'
def cl(x,y,s): return f'<path transform="translate({x} {y}) scale({s})" d="M0 0Q-16 0 -16 -13Q-16 -25 -3 -25Q3 -42 22 -40Q38 -39 42 -26Q62 -28 63 -12Q63 0 48 0Z"></path>'
clouds=cl(50,86,1.1)+cl(190,66,.8)+cl(300,104,1.25)+cl(450,74,1)+cl(570,100,1.3)+cl(690,70,.85)
palms=palm(120,300,1.15)+palm(560,302,.95)
palms=palms.replace('stroke="#3A2C2A"',f'class="c" style="stroke: {H("trunk")}"').replace('<g fill="none" stroke="#1F6B57"',f'<g fill="none" class="c" style="stroke: {H("frond")}"')
sand=f'<g {S("peb")}><circle cx="60" cy="316" r="2.500"></circle><circle cx="210" cy="332" r="3"></circle><circle cx="430" cy="312" r="2"></circle><circle cx="560" cy="340" r="3"></circle><circle cx="700" cy="320" r="2.500"></circle></g><path d="M20 326h34M150 312h22M300 340h46M480 324h30M620 314h20M730 338h30" stroke-width="4" stroke-linecap="round" class="c" style="stroke: {H("wet")}"></path><path d="M350 318l4 -9 4 9 9 1 -7 6 2 9 -8 -5 -8 5 2 -9 -7 -6z" fill="#FF8E72"></path><path d="M640 334a10 10 0 0 1 20 0z" fill="#F3E3D3"></path>'
front='<g transform="translate(70 392)"><path d="M18 0H168L150 46H0Z" fill="#F4F1EA"></path><path d="M18 0H42L24 46H0ZM68 0H92L74 46H50ZM118 0H142L124 46H100Z" fill="#E5484D"></path></g><g transform="translate(410 470)"><ellipse cx="4" cy="32" rx="34" ry="6" fill="#000000" opacity=".22"></ellipse><circle r="32" fill="#FFFFFF"></circle><path d="M0 -32A32 32 0 0 1 28 -15L0 0ZM28 16A32 32 0 0 1 0 32L0 0ZM-28 16A32 32 0 0 1 -28 -15L0 0Z" fill="#2F7DE1"></path><path d="M28 -15A32 32 0 0 1 28 16L0 0ZM-28 -15A32 32 0 0 1 0 -32L0 0Z" fill="#FFC93C"></path></g><g transform="translate(610 396)"><path d="M0 0H46L38 48H8Z" fill="#2FA39A"></path><path d="M2 0Q23 -34 44 0" fill="none" stroke="#F4F1EA" stroke-width="4"></path></g><path d="M250 500l7 -16 7 16 17 2 -13 11 4 17 -15 -9 -15 9 4 -17 -13 -11z" fill="#FF8E72"></path><path d="M700 520a20 20 0 0 1 40 0z" fill="#F3E3D3"></path>'
import random
R=random.Random(4)
rain=' '.join(f'M{R.randint(-20,430)} {R.randint(0,440)}l-7 26' for _ in range(46))
snow=''.join(f'<circle cx="{R.randint(-10,400)}" cy="{R.randint(0,440)}" r="{R.choice([1.8,2.4,3.2])}"></circle>' for _ in range(60))
def v2(s,h=440): return s+f'<g transform="translate(0 -{h})">{s}</g><g transform="translate(0 -{2*h})">{s}</g><g transform="translate(0 {h})">{s}</g>'
def scene2(view,h,uid,dy=0):
    f='M0 266'+'q32.500 -13 65 0t65 0'*12+'V300H0Z'
    def lay(n,s): return f'<g data-n="{n}">{s}</g>'
    return f'''<svg ref="{H('svgRef')}" role="img" aria-label="{H('sceneLabel')}" width="390" height="{h}" viewBox="{view}" preserveAspectRatio="xMidYMid slice" style="display: block; position: absolute; inset: 0"><defs><linearGradient id="{uid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" class="c" style="stop-color: {H('sky')}"></stop><stop offset="1" class="c" style="stop-color: {H('sky2')}"></stop></linearGradient></defs>
<rect x="0" y="-220" width="390" height="162" {S('sky')}></rect><rect x="0" y="-60" width="390" height="232" fill="url(#{uid})"></rect><g fill="#FFFFFF" class="c" style="opacity: {H('oStar')}"><circle cx="38" cy="96" r="1.300"></circle><circle cx="60" cy="-52" r="1.300"></circle><circle cx="206" cy="-34" r="1.200"></circle><circle cx="330" cy="-60" r="1.500"></circle><circle cx="120" cy="-168" r="1.300"></circle><circle cx="282" cy="-180" r="1.200"></circle><circle cx="92" cy="30" r="1.500"></circle><circle cx="150" cy="70" r="1.200"></circle><circle cx="248" cy="22" r="1.400"></circle><circle cx="300" cy="104" r="1.200"></circle><circle cx="356" cy="56" r="1.500"></circle></g>
<g transform="translate(0 {dy})"><path d="M30 110Q195 -10 360 110" fill="none" stroke="#FFFFFF" stroke-opacity=".4" stroke-width="2" stroke-dasharray="1 9" stroke-linecap="round"></path><g style="transform: translate({H('mx')}px, {H('my')}px)"><circle cx="0" cy="0" r="21" {S('cel',opacity=H('oCel'),display=H('dSun'))}></circle><path transform="rotate(-14) scale(2.45) translate(-11 -12.300)" d="M21 13.500A9.300 9.300 0 1 1 10.500 3A8 8 0 0 0 21 13.500Z" {S('cel',opacity=H('oCel'),display=H('dMoon'))}></path></g></g>
<g {S('cloud',opacity=H('oCloud'))}>{lay('l0',twice(clouds))}</g><path data-n="bolt" d="M300 96L280 134H296L284 168L318 124H300L312 96Z" fill="#FFF1A8" opacity="0"></path>
{lay('l1',twice(hills))}<rect x="0" y="169" width="390" height="120" {S('sea1')}></rect><rect x="0" y="196" width="390" height="90" {S('sea2')}></rect><rect x="0" y="230" width="390" height="60" {S('sea3')}></rect>
<g style="transform: translate({H('mx')}px, 0px)"><path data-n="gl" d="M-20 176h40M-13 186h26M-24 197h20M4 197h17M-10 210h24M-18 224h12M2 224h14M-7 240h16" stroke-width="3" stroke-linecap="round" class="c" style="stroke: {H('cel')}; opacity: {H('oGl')}"></path></g>
<g class="c" stroke="#FFFFFF" stroke-opacity=".3">{lay('l2',wave(205,130,5,'inherit',2.5).replace(' stroke="inherit"','')+wave(236,97.5,7,'inherit',3).replace(' stroke="inherit"',''))}</g>
<rect x="0" y="282" width="390" height="160" {S('wet')}></rect><g data-n="eb"><g data-n="l3"><path d="{f}" {S('foam')} transform="translate(0 6)"></path><path d="{f}" {S('wet')} transform="translate(0 15)"></path></g></g><rect x="0" y="296" width="390" height="360" {S('sand')}></rect>
{lay('l4',twice(palms))}{lay('l5',twice(sand))}{lay('l6',twice(front))}<path class="c" fill="#FFFFFF" d="M0 120h390v60q-60 22 -130 6t-130 8t-130 -6zM0 214q70 -20 140 0t130 0t120 -4v60q-70 18 -140 2t-130 4t-120 -4z" style="opacity: {H('oFog')}"></path>{runner}
<rect class="c" x="0" y="-220" width="390" height="880" fill="#DCE4EA" style="opacity: {H('oFog2')}"></rect>
<g class="c" style="opacity: {H('oRain')}"><g data-n="rain">{v2(f'<path d="{rain}" stroke="#D6E8FA" stroke-width="2" stroke-linecap="round" fill="none"></path>')}</g></g><g class="c" fill="#FFFFFF" style="opacity: {H('oSnow')}"><g data-n="snow">{v2(snow)}</g></g></svg>'''
ENGINE=r'''
const mixc=(a,b,k)=>"#"+[1,3,5].map(i=>Math.round(parseInt(a.slice(i,i+2),16)*(1-k)+parseInt(b.slice(i,i+2),16)*k).toString(16).padStart(2,"0")).join("");
const TIMES={dawn:{sky:"#C98BA6",sky2:"#FFD0A8",hill:"#7D5878",sea1:"#8187B8",sea2:"#7089C2",sea3:"#5F8DCB",foam:"#FFF4EC",wet:"#A98475",sand:"#D3AC92",peb:"#EBCDB8",cel:"#FFE7AE",cloud:"#FCE6DD",trunk:"#6B4A45",frond:"#477D66",star:0,gray:"#9A939C"},
day:{sky:"#4FB2F0",sky2:"#BDE6FA",hill:"#4A8D93",sea1:"#2584C6",sea2:"#2A97DA",sea3:"#3FB2E8",foam:"#FFFFFF",wet:"#CFA973",sand:"#ECCB93",peb:"#FBE6BF",cel:"#FFE15C",cloud:"#FFFFFF",trunk:"#8A5A3C",frond:"#2B9A66",star:0,gray:"#8595A3"},
dusk:{sky:"#7A3468",sky2:"#FF9A57",hill:"#4F2750",sea1:"#743A6C",sea2:"#93446E",sea3:"#B5536C",foam:"#FFE5D2",wet:"#7F4A48",sand:"#AE6B56",peb:"#D39A7F",cel:"#FFD36B",cloud:"#E27B66",trunk:"#3A2030",frond:"#34495A",star:.25,gray:"#6E5A66"},
night:{sky:"#000000",sky2:"#071021",hill:"#0C1B33",sea1:"#0D2C54",sea2:"#114070",sea3:"#17568F",foam:"#EAF4FF",wet:"#332D3B",sand:"#453C4A",peb:"#7A6E80",cel:"#FFF3D6",cloud:"#28303F",trunk:"#3A2C2A",frond:"#1F6B57",star:.8,gray:"#141922"}};
const WX={clear:["Açık",0,1,0],cloud:["Bulutlu",.2,.8,.9],rain:["Yağmurlu",.5,.15,1],storm:["Fırtınalı",.68,0,1],snow:["Karlı",.3,.4,.8],fog:["Sisli",.45,.45,.3]};
const TN={dawn:"Sabah",day:"Gündüz",dusk:"Gün batımı",night:"Gece"};
const hourTime=h=>h>=5&&h<9?"dawn":h>=9&&h<17?"day":h>=17&&h<20?"dusk":"night";
// foot-planted gait: the sole follows the ground, hip moves on one smooth curve, thigh and knee come from both
// [stance share, foot lands ahead, hip height, hip swing, hip phase, lift, lift skew, strike pitch, toe-off pitch, late lift]
const GP={walk:[.57,.43,82.800,1.5,.29,1,.5,-17,32,2],run:[.21,.33,78.700,-3,.15,26,.37,-3,18,10],sprint:[.18,.25,76.500,-4,.13,25,.34,-2,16,17]};
const STR=[[0,0],[3,78],[4.8,108],[6,124],[7.5,146],[10,182],[14,226],[18,262]];
const DR=Math.PI/180,ss=u=>{u=Math.max(0,Math.min(1,u));return u*u*u*(10-15*u+6*u*u)};
const quin=(a,va,ca,b,vb,cb,u)=>{const u2=u*u,u3=u2*u,u4=u3*u,u5=u4*u;return a*(1-10*u3+15*u4-6*u5)+va*(u-6*u3+8*u4-3*u5)+ca*(.5*u2-1.5*u3+1.5*u4-.5*u5)+b*(10*u3-15*u4+6*u5)+vb*(-4*u3+7*u4-3*u5)+cb*(.5*u3-u4+.5*u5)};
const ik=(x,y)=>{let d=Math.hypot(x,y);const m=75.500;if(d>m)d=m+2.3*(1-Math.exp(-(d-m)/2.3));const kn=Math.acos(Math.max(-1,Math.min(1,(d*d-3044)/3040))),th=Math.atan2(-x,y)-Math.atan2(38*Math.sin(kn),40+38*Math.cos(kn));return [th/DR,kn/DR]};
const hipY=(g,p)=>g[2]+g[3]*Math.cos(4*Math.PI*(p-g[4]));
const stance=(g,L,w,p)=>{const T=g[0]*L,q=p/g[0],X=T*g[1]-T*q,f=w*(g[7]*(1-ss(q/.3))+g[8]*ss((q-.45)/1.1)*2),px=f<0?-7:12,c=Math.cos(f*DR),n=Math.sin(f*DR);return [X+px-(px*c-9*n),hipY(g,p)-(px*n+9*c),f]};
const legAt=(g,L,w,p)=>{p-=Math.floor(p);const b=g[0],A=q=>{const [x,y,f]=stance(g,L,w,q),[t,k]=ik(x,y);return [x,y,f-t-k]};if(p<=b){const [x,y,f]=stance(g,L,w,p),[t,k]=ik(x,y);return [t,k,f-t-k]}
const D=1-b,u=(p-b)/D,h=.004,o=[0,1,2].map(i=>{const a0=A(b)[i],a1=A(b-h)[i],a2=A(b-2*h)[i],z0=A(0)[i],z1=A(h)[i],z2=A(2*h)[i];return quin(a0,(1.5*a0-2*a1+.5*a2)/h*D,0,z0,(-1.5*z0+2*z1-.5*z2)/h*D,0,u)});
const e=g[6],k=3/e-3,B=Math.pow(u,3)*Math.pow(1-u,k)/(Math.pow(e,3)*Math.pow(1-e,k)),[t,kn]=ik(o[0],o[1]-w*(g[5]*B+g[9]*Math.pow(u/.7,7)*Math.pow((1-u)/.3,3)));return [t,kn,o[2]]};
const ramp=(x,a,b)=>Math.max(0,Math.min(1,(x-a)/(b-a)));
const lerpT=(x,t)=>{for(let i=1;i<t.length;i++)if(x<=t[i][0])return t[i-1][1]+(t[i][1]-t[i-1][1])*(x-t[i-1][0])/(t[i][0]-t[i-1][0]);return t[t.length-1][1]};
const CAD=[[0,70],[3,95],[6,122],[7.5,156],[10,167],[14,180],[18,200]];
const gait=v=>v<1?"Duruyor":v<6.5?"Yürüyor":v<=14?"Koşuyor":"Depar";
class Base extends DCLogic {
v=null;ph=.9;dist=140;tm=0;nodes=null;
svgRef=el=>{this.svg=el;this.nodes=null;if(el)this.paint()};
startEngine(){this.mq=matchMedia("(prefers-reduced-motion: reduce)");let last=0;const f=n=>{const dt=Math.min(.05,(n-last)/1000||0);last=n;if(this.svg&&!this.mq.matches){const g=this.state.speed;if(this.v===null)this.v=g;if(this.v1==null)this.v1=this.v;const e=1-Math.exp(-dt*1.7);this.v1+=(g-this.v1)*e;this.v+=(this.v1-this.v)*e;if(Math.abs(g-this.v)<.02&&Math.abs(g-this.v1)<.02)this.v=this.v1=g;this.ph=(this.ph+dt*lerpT(this.v,CAD)/120)%1;this.dist+=lerpT(this.v,STR)*1.12*lerpT(this.v,CAD)/120*dt;this.tm+=dt;this.paint()}this.raf=requestAnimationFrame(f)};this.raf=requestAnimationFrame(f)}
stopEngine(){cancelAnimationFrame(this.raf)}
settle(){if(this.mq&&this.mq.matches){this.v=this.state.speed;this.ph=.9;this.paint()}}
paint(){if(!this.svg)return;if(this.v===null)this.v=this.state.speed;if(!this.nodes){this.nodes={};this.svg.querySelectorAll("[data-n]").forEach(e=>this.nodes[e.getAttribute("data-n")]=e)}
const N=this.nodes,v=this.v,t=this.tm,p=this.ph,rot=(k,a)=>N[k]&&N[k].setAttribute("transform","rotate("+a.toFixed(2)+")"),mv=(k,x,y)=>N[k]&&N[k].setAttribute("transform","translate("+x.toFixed(2)+" "+y.toFixed(2)+")");
const w0=1-ss(ramp(v,0,3)),r=ss(ramp(v,5,8.8)),s=ss(ramp(v,12,17)),wR=r*(1-s),wS=s,wW=(1-r)*(1-w0),B=(a,b,c,d)=>a*w0+b*wW+c*wR+d*wS;
const w=1-w0,mW=(1-r),g=GP.walk.map((x,i)=>x*mW+GP.run[i]*wR+GP.sprint[i]*wS);g[3]*=w;g[2]+=(86.300-g[2])*w0;const L=lerpT(v,STR);
[["",0],["D",.5]].forEach(([k,o])=>{const q=legAt(g,L,w,p+o);rot("th"+k,q[0]);rot("kn"+k,q[1]);rot("an"+k,q[2]);
const cs=Math.cos(2*Math.PI*(p+o)),idle=Math.sin(t*1.8)*1.5;rot("ar"+k,B(5+idle,3+23*cs,5+40*cs,4+54*cs));rot("el"+k,B(-14,-24+8*cs,-91+13*cs,-96+16*cs))});
mv("bob",0,86-hipY(g,p));const le=B(1,3,9,15);rot("lean",le);rot("lean2",le);rot("tail",B(-8,-2,10,22)+Math.sin(4*Math.PI*p)*B(0,4,12,14));
[["l0",.015,5],["l1",.02,0],["l2",.09,8],["l3",.32,0],["l4",.32,0],["l5",1,0],["l6",1.4,0]].forEach(([k,f,d])=>mv(k,-((this.dist*f+t*d)%780),0));mv("eb",0,3.5+3.5*Math.sin(t*1.2));
mv("rain",-((t*190)%440)*0,(t*720)%440);mv("snow",Math.sin(t*.8)*8,(t*52)%440);if(N.bolt)N.bolt.setAttribute("opacity",this.wx==="storm"?Math.max(0,1-((t+4)%6)*2.2).toFixed(2):0)}
sceneVals(){const s=this.state,c=s.c,wx=s.wx==="auto"||s.wx==="unknown"?"clear":s.wx,tk=s.time==="auto"?hourTime(new Date().getHours()):s.time,P=TIMES[tk],W=WX[wx],o={};this.wx=wx;o.dSun=tk==="night"?"none":"inline";o.dMoon=tk==="night"?"inline":"none";
["sky","sky2","hill","sea1","sea2","sea3","foam","wet","sand","peb","cel","trunk","frond"].forEach(k=>o[k]=mixc(P[k],P.gray,W[1]*(k==="cel"||k==="foam"?.3:1)));o.cloud=mixc(P.cloud,P.gray,wx==="rain"||wx==="storm"?.75:.1);
if(wx==="snow"){const sn=mixc("#F4F8FC",P.gray,tk==="night"?.35:.05);o.sand=mixc(o.sand,sn,.85);o.wet=mixc(o.wet,sn,.45);o.hill=mixc(o.hill,sn,.5);o.frond=mixc(o.frond,sn,.45);o.peb=sn}
o.oStar=P.star*(wx==="clear"?1:.15);o.oCel=W[2];o.oGl=.75*W[2];o.oCloud=W[3];o.oRain=wx==="rain"?.75:wx==="storm"?1:0;o.oSnow=wx==="snow"?1:0;o.oFog=wx==="fog"?.4:0;o.oFog2=wx==="fog"?.3:0;
const D=x=>mixc(x,"#101020",.32),d=b=>b?"inline":"none",k=[.86,1,1.2][c.build];
["skin","top","bot","shoe"].forEach(n=>{o[n]=c[n+"C"];o[n+"D"]=D(c[n+"C"])});o.hair=c.hairC;o.head=c.headC;o.headD=D(c.headC);o.phone=c.phoneC;
o.wa=13*k;o.wb=18.5*k;o.wc=14.5*k;o.wd=10.5*k;o.we=9*k;o.bx=[.88,1,1.22][c.build];
const covered=c.head===4;o.dHair=d(c.hair>0&&!covered);o.dLongHair=d(c.hair===2&&!covered);o.dTail=d(c.hair===3&&!covered);o.dBun=d(c.hair===4&&!covered);o.dAfro=d(c.hair===5&&!covered);o.dBeard=d(c.beard===1);
o.dCap=d(c.head===1);o.dBeanie=d(c.head===2);o.dBand=d(c.head===3);o.dScarf=d(covered);o.dGlass=d(c.glass===1);o.dOver=d(c.phone===0);o.dIn=d(c.phone===1);
o.dSleeve=d(c.top===0);o.dLong=d(c.top>1);o.dJacket=d(c.top===3);o.dStripe=d(c.top!==3);o.dShort=d(c.bot===0);o.dTight=d(c.bot===1);o.dJog=d(c.bot===2);
const m=s.speed<1?0:60/s.speed,mm=Math.floor(m),ss=Math.round((m-mm)*60);o.pace=s.speed<1?"0:00 /km":(ss===60?mm+1:mm)+":"+String(ss%60).padStart(2,"0")+" /km";o.gaitName=gait(s.speed);o.speedText=s.speed.toFixed(1).replace(".",",")+" km/sa";
o.wxText=s.wx==="unknown"?"Hava bilinmiyor, seç":(s.wx==="auto"?"18° ":"")+W[0];o.sceneLabel=TN[tk]+", "+W[0]+". Karakter: "+o.gaitName;o.svgRef=this.svgRef;const th=s.th,L=h=>{const f=i=>{const x=parseInt(h.slice(i,i+2),16)/255;return x<=.04045?x/12.92:((x+.055)/1.055)**2.4};return .2126*f(1)+.7152*f(3)+.0722*f(5)},ink=h=>L(h)>.179?"#000000":"#FFFFFF",ct=(a,b)=>{const x=L(a),y=L(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05)};
const btn=(k,col)=>{o[k+"Bg"]=col;o[k+"Fg"]=ink(col)};btn("p",th.main);btn("s",th.side);btn("h",th.side);o.rB=[44,22,4][th.r]+"px";o.rS=[26,14,3][th.r]+"px";o.acc=th.acc;o.accFg=ink(th.acc);o.accIc=ct(th.acc,"#000000")<3?"#FFFFFF":th.acc;o.ink=ink;o.skyInk=ink(o.sky);return o}
}
'''
DEF='{build:1,skinC:"#D79A6C",hair:1,hairC:"#2A1A14",beard:0,top:0,topC:"#FF7A59",bot:0,botC:"#6E97FF",shoeC:"#FFFFFF",head:1,headC:"#FFFFFF",phone:0,phoneC:"#6E97FF",glass:0}'

TH='{main:"#FFFFFF",side:"#1A1C21",acc:"#6E97FF",r:0}'
