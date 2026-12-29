# the selfie during a run: the runner keeps running towards the lens and the place slides away behind
e=open('selfie.py').read()
def two(a,b,n=1):
    global e; assert e.count(a)==n,(e.count(a),a[:90]); e=e.replace(a,b)
two('<div role="img" aria-label="Front camera: the character, head to toe" style="','<div data-self="1" role="img" aria-label="Front camera: the character, head to toe" style="')
two('</svg>{behind}{plane}{head}','''</svg><div aria-hidden="true" style="display: {H('dFlow')}; position: absolute; left: 0; top: 0; transform-origin: 0 0; transform: translate(388px, -14px) scale(-1.12, 1.12)"><div class="rise"><canvas data-flow="1" data-tip="1" data-q="{min(k*1.12,1.7):.2f}" data-w="312" data-h="330" data-x="-24" data-y="26" style="display: block; position: absolute; left: 24px; top: -26px; width: 312px; height: 330px"></canvas></div><svg width="390" height="330" viewBox="0 -26 390 330" style="position: absolute; left: 0; top: -26px"><use href="#{u}wx"></use></svg></div>{behind}{plane}{head}''')
open('selfie.py','w').write(e)
s=open('app.py').read()
def one(a,b,n=1):
    global s; assert s.count(a)==n,(s.count(a),a[:90]); s=s.replace(a,b)
one('const r=Math.min(2,window.devicePixelRatio||1),w=+cv.dataset.w,','const tp=cv.dataset.tip,r=Math.min(2.6,Math.min(2,window.devicePixelRatio||1)*(+cv.dataset.q||1)),w=+cv.dataset.w,')
one('if(cv.width!==w*r){cv.width=w*r;cv.height=h*r}const g=cv.getContext("2d");g.setTransform(r,0,0,r,r*+cv.dataset.x','if(cv.width!==Math.round(w*r)){cv.width=Math.round(w*r);cv.height=Math.round(h*r)}const g=cv.getContext("2d");g.setTransform(r,0,0,r,r*+cv.dataset.x')
one('g.fillStyle=V.sky;g.fillRect(-60,-320,560,324);draw3(pn,c,0,sd)}}','''g.fillStyle=V.sky;g.fillRect(-60,-320,560,324);if(tp){pn.mv=-D;const b=(f,d)=>(D*f-t*d)%780;draw3(this.tip(pn),{a:0,d:0,h:215,y:66},0,{...sd,l0:b(.015,5),l3:b(.32,0),l2:b(.09,8),B2:b(.09,8)})}else draw3(pn,c,0,sd)}}
// the lens held high and tipped down: same remap as the still selfie picture
tip(P){const T=27*Math.PI/180,F=250,CY=141,c=Math.cos(T),s=Math.sin(T),FL=330,Y0=66,lim=Y0-FL*.7*c/s,m=p=>{const x=(p[0]-195)/FL,y=(p[1]-Y0)/FL,z=y*s+c;return [195+F*x/z,CY+F*(y*c-s)/z]},
clip=q=>{const o=[];q.forEach((A,j)=>{const B=q[(j+1)%q.length],a=A[1]-lim,b=B[1]-lim;if(a>=0)o.push(A);if((a>=0)!==(b>=0)){const t=a/(a-b);o.push([A[0]+(B[0]-A[0])*t,A[1]+(B[1]-A[1])*t])}});return o},HY=m([0,Y0])[1];
return {pl:P.pl,mv:P.mv,shO:P.shO,shA:P.shA,shB:P.shB,sx:P.sx,sy:P.sy,sky:()=>P.sky(HY),ground:(y,k)=>P.ground(HY,k),sun:()=>{},ball:()=>{},dot:(q,r,k,o,a)=>{if(q[1]>lim)P.dot(m(q),r,k,o,a)},poly:(q,k,a,o)=>{q=clip(q);if(q.length>2)P.poly(q.map(m),k,a,o)},polys:(L,k,a)=>P.polys(L.map(clip).filter(q=>q.length>2).map(q=>q.map(m)),k,a),
line:(q,k,w,a)=>{q=q.filter(p=>p[1]>lim);if(q.length>1){const A=m(q[0]),B=m([q[0][0]+1,q[0][1]]);P.line(q.map(m),k,w*Math.hypot(B[0]-A[0],B[1]-A[1]),a)}}}}
// running towards the lens: feet come forward low and swing back high, knees fold, head and shoulders bounce
self(){const R=this.root,s=this.state;if(!R||!R.querySelectorAll||s.rev)return;const L=R.querySelectorAll("[data-self]");if(!L.length)return;const v=this.v||0,w=s.active&&this.anOn()?Math.min(1,v/3.5):0;if(!w&&!this.sfW)return;const c=s.c;this.sfW=w;this.zNow=w?["fk"+c.sock,"fl"+c.bot,"fo"+c.shoe+"F"]:null;
const mx=(a,b)=>a+(b-a)*w,hi=.35+.65*Math.max(0,Math.min(1,(v-4)/6)),f=x=>x.toFixed(1),SM=x=>x*x*(3-2*x),leg=(i,H,K,A,t,cv)=>{const p=(this.ph+i*.5)%1,z=i?1:-1;let y,kx,ky,sc;
if(p<.42){const q=p/.42;y=82-15*q;kx=z*(10+1.5*q);ky=41-4*q;sc=1.06-.14*q}else{const q=(p-.42)/.58,b=Math.sin(Math.PI*q);y=67+15*SM(q)-hi*30*b;kx=z*(11.5-1.5*q+3*b*hi);ky=37+4*q-hi*6*b;sc=.92+.14*q-hi*.34*b}
const X=mx(A[0],z*7.5+1),Y=mx(A[1],y),kX=mx(K[0],kx+1),kY=mx(K[1],ky),P=[];for(let j=0;j<25;j++){const t=cv?j/24:j<12?j/12:(j-12)/12;P.push(cv?[(1-t)*(1-t)*H[0]+2*t*(1-t)*kX+t*t*X,(1-t)*(1-t)*H[1]+2*t*(1-t)*kY+t*t*Y]:j<12?[H[0]+(kX-H[0])*t,H[1]+(kY-H[1])*t]:[kX+(X-kX)*t,kY+(Y-kY)*t])}return {P:P.map(q=>f(q[0])+" "+f(q[1])),k:"translate("+f(X)+" "+f(Y)+") rotate("+f(mx(t,z*-5))+") scale("+mx(1,.94+.06*sc).toFixed(3)+" "+mx(1,sc).toFixed(3)+")"}},
G=[leg(0,[-6,2],[-22,36],[-20,72],20,1),leg(1,[8,2],[9,42],[9,77],-5,0)],by=-w*(1.2+1.8*hi)*Math.cos(4*Math.PI*(this.ph-.1)),sw=w*(1+hi)*Math.sin(2*Math.PI*this.ph);
const T={b:"translate("+f(sw*.5)+" "+by.toFixed(2)+") rotate("+(sw*.7).toFixed(2)+")",a:"rotate("+(sw*4).toFixed(2)+" -14 -50)",h:"translate("+f(sw*1.1)+" "+(by*2.1).toFixed(2)+")",r:"translate(0 "+(by*1.1).toFixed(2)+")"};
for(const n of R.querySelectorAll("[data-lg]")){const g=n.closest("[id]"),z=this.zNow;if(g&&z&&!z.includes(g.id))continue;const [a,b,c]=n.getAttribute("data-lg").split(" ");n.setAttribute("d","M"+G[a].P.slice(+b,+c+1).join("L"))}
for(const n of R.querySelectorAll("[data-fk]")){const g=n.closest("[id]"),z=this.zNow;if(!g||!z||z.includes(g.id))n.setAttribute("transform",G[n.getAttribute("data-fk")].k)}
for(const o of L)for(const n of o.querySelectorAll("[data-sr]"))n.setAttribute("transform",T[n.getAttribute("data-sr")])}''')
one('componentDidUpdate(){if(this.flows())this.flow();','componentDidUpdate(){this.self();if(this.flows())this.flow();')
open('app.py','w').write(s)
t=open('scene2.py').read(); a='if(fw)this.flow()}'; assert t.count(a)==1; open('scene2.py','w').write(t.replace(a,'if(fw){this.flow();this.self()}}'))
