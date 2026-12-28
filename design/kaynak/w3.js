// One 3D beach for both cameras. X: running direction, Z: towards the sea, Y: up. The runner stands at the origin.
const FL=330,QX=(a,b,c,t)=>(1-t)*(1-t)*a+2*(1-t)*t*b+t*t*c,
qs=(...q)=>{const o=[];for(let i=0;i<=7;i++){const t=i/7;o.push([QX(q[0],q[2],q[4],t),QX(q[1],q[3],q[5],t)])}return o},
PALM=[qs(0,0,-4,-50,14,-104),qs(14,-104,-14,-126,-36,-100),qs(14,-104,-4,-142,-30,-136),qs(14,-104,24,-144,50,-138),qs(14,-104,44,-124,62,-96),qs(14,-104,34,-104,42,-78)],
CLOUD=[...qs(0,0,-16,0,-16,-13),...qs(-16,-13,-16,-25,-3,-25),...qs(-3,-25,3,-42,22,-40),...qs(22,-40,38,-39,42,-26),...qs(42,-26,62,-28,63,-12),...qs(63,-12,63,0,48,0)],
HILL=[[0,1],[40,-11],...qs(40,-11,90,-37,150,-19),...qs(150,-19,190,-9,230,1)],HILL2=[[430,1],...qs(430,1,500,-29,560,-23),...qs(560,-23,620,-17,690,1)],
STAR=[[350,318],[354,309],[358,318],[367,319],[360,325],[362,334],[354,329],[346,334],[348,325],[341,319]],STAR2=[[250,500],[257,484],[264,500],[281,502],[268,513],[272,530],[257,521],[242,530],[246,513],[233,502]];
// the side scene's pixels read back as places on the ground
const gx=(x,y)=>{const D=FL*134/(y-169);return [(x-195)*D/FL,D-330]};
const camAt=(e,up)=>({a:Math.PI/2*e,d:330*e,h:163-29*e,y:66+234*up+19*e});
function draw3(G,c,e,sd){const sn=Math.sin(c.a),cs=Math.cos(c.a),far=1-ss(Math.min(1,e/.45)),near=ss(Math.max(0,Math.min(1,(e-.4)/.3))),
pr=(X,Z,Y=0)=>{const D=X*cs+(Z+c.d)*sn;return [195+FL*(X*sn-(Z+c.d)*cs)/D,c.y+FL*(c.h-Y)/D,FL/D,D]},
gr=pts=>{const o=[],n=pts.length,N=6,dp=q=>q[0]*cs+(q[1]+c.d)*sn;for(let i=0;i<n;i++){const A=pts[i],B=pts[(i+1)%n],a=dp(A),b=dp(B);if(a>=N)o.push(pr(...A));if((a>=N)!==(b>=N)){const t=(N-a)/(b-a);o.push(pr(A[0]+(B[0]-A[0])*t,A[1]+(B[1]-A[1])*t))}}return o},
sky=(az,el)=>{const t=az-c.a;return Math.abs(t)>1.35?null:[195-FL*Math.tan(t),c.y+el]},azs=x=>Math.PI/2-Math.atan((x-195)/FL),
flat=(pts,f)=>{const q=pts.map(f);return q.every(Boolean)?q:null},
half=(edge,k)=>G.poly(gr([[-60000,edge[0][1]],...edge,[60000,edge[edge.length-1][1]],[60000,-60000],[-60000,-60000]]),k,1),
line=(z,k)=>half([[0,z]],k),mod=(x,o)=>((x+o)%780+780)%780;
G.sky(c.y);
for(const [az,el,r] of [[.5,-44,1.5],[.2,-54,1.3],[-.15,-36,1.5],[.3,-126,1.5],[-.05,-186,1.5],[-.38,-156,1.3],[.4,-256,1.5]]){const q=sky(az,el);if(q&&far>0)G.dot(q,r,"#FFFFFF","oStar",far)}
if(sd&&near>0)for(const [x,y] of [[38,96],[60,-52],[206,-34],[330,-60],[92,30]]){const q=sky(azs(x),y-169);if(q)G.dot(q,1.4,"#FFFFFF","oStar",near)}
{const q=G.sx==null?sky(.268,-50):sky(Math.atan((195-G.sx)/FL),G.sy-66);if(q&&far>0)G.sun(q,17,far)}if(sd&&near>0){const q=sky(azs(sd.mx),sd.my-169);if(q)G.sun(q,21,near)}
for(const [az,el,s] of [[-.02,-34,.62],[.42,-120,1],[-.25,-170,1.2]]){const q=sky(az,el);if(q&&far>0)G.poly(CLOUD.map(p=>[q[0]+p[0]*s,q[1]+p[1]*s]),"cloud",far,"oCloud")}
if(sd&&near>0)for(const [x,y,s] of [[50,86,1.1],[190,66,.8],[300,104,1.25],[450,74,1],[570,100,1.3],[690,70,.85]]){const u=mod(x,sd.l0),q=sky(azs(u>560?u-780:u),y-169);if(q)G.poly(CLOUD.map(p=>[q[0]+p[0]*s,q[1]+p[1]*s]),"cloud",near,"oCloud")}
const mv=G.mv||0,fl=(X,P,m=90)=>m+(((X-m-mv)%P)+P)%P,
flq=L=>{if(!mv)return L;const g={};L.forEach(d=>{const z=d[1][0][1];(g[z]=g[z]||[]).push(d)});return Object.values(g).flatMap(R=>{const xs=R.map(d=>d[1][0][0]).sort((a,b)=>a-b);if(R.length<3)return R;const P=R.length*(xs[1]-xs[0]);return R.map(d=>{const x=d[1][0][0],n=fl(x,P,-160)-x;return [d[0],d[1].map(p=>[p[0]+n,p[1]])]})})};
const PL=G.pl?PLACES[G.pl]:null,sea=!PL||PL.sea,zOf=y=>FL*134/(y-169)-330;if(PL&&G.cut)G.cut();
if(PL)for(const [k,l,q] of PL.prof){const strip=(f,al)=>{const o=q.concat(q.map(p=>[p[0]+780,p[1]]),q.map(p=>[p[0]+1560,p[1]])).map(f).filter(Boolean);if(o.length>1)G.poly([[o[0][0],c.y+3],...o,[o[o.length-1][0],c.y+3]],k,al)};
if(far>0)strip(p=>p[0]>1000?null:sky((PL.az||1.05)-p[0]/440,p[1]),far);if(sd&&near>0)strip(p=>sky(azs(p[0]-780+sd["l"+l]),p[1]),near)}
if(sea){const h=flat([[.13,1],[.05,-14],[-.04,-28],[-.12,-30],[-.2,-22],[-.3,-34],[-.45,-38],[-.62,-26],[-.8,1]],p=>sky(p[0],p[1]));if(h)G.poly(h,"hill",1)}
if(sea&&sd)for(const H of [HILL,HILL2])for(const k of [0,780]){const h=flat(H,p=>{const x=p[0]+sd.l1+k;return sky(azs(x),p[1])});if(h&&Math.abs(h[0][0]-h[h.length-1][0])<2500)G.poly(h,"hill",near)}
const sp=(n,x,y,k,m,al)=>{if(k<=0||x<-260*k-60||x>450+260*k)return;if(G.use)return G.use(n,x,y,k,m);const Q=typeof SHD==="undefined"?null:SHD[n];if(Q&&G.shO)G.poly(Q.map(p=>[x+(p[0]+G.shA*p[1])*k,y+G.shB*p[1]*k]),"#000000",al*G.shO);for(const [col,q,w] of SPR[n]){const r=q.map(p=>[x+m*p[0]*k,y+p[1]*k]);w?G.line(r,col,w*k,al):G.poly(r,col,al)}};
const PT=PL&&PL.car?"road":"trail",wthP=()=>{if(PT==="road")for(const [a,b] of TRK){const z1=zOf(a),z2=zOf(b);G.poly(gr([[-900,z1],[9000,z1],[9000,z2],[-900,z2]]),"trk",1,"oTrk")}if(far>0)for(const [X0,Z,a,b] of PUDP[PT]){const X=mv?fl(X0,1900,-150):X0,q=gr(BLOB(X,Z,a,b));if(q.length>2)G.poly(q,"pud",far,"oPud")}},
wth=l=>{if(sd&&near>0){for(const [m,x,y,r] of PUDS[PT])if(m===l)for(const o of [-780,0,780]){const v=x+sd["l"+l]+o;if(v>-90&&v<480)G.poly(gr(BLOB(v,y,r,r*.16).map(p=>gx(...p))),"pud",near,"oPud")}
if(l===5)for(const [x,y] of FOOT){const v=mod(x,sd.l5);if(v<172)G.poly(gr(EL(v,y,9,2.4,8).map(p=>gx(...p))),"trk",near,"oTrk")}}};
const put=(ls)=>{if(sd&&near>0)for(const [n,l,x,y,s] of PL.side)if(ls.includes(l)){const u=mod(x,sd["l"+l]);for(const v of [u+780,u,u-780])if(v>-160&&v<1150){const g=gx(v,y),q=pr(...g);if(q[3]>25)sp(n,q[0],q[1],q[2]*s*(g[1]+330)/FL,1,near)}}},
dec=l=>{if(sd&&near>0)for(const [m,k,P,op] of PL.dec)if(m===l)for(const o of [-780,0,780]){const v=P.map(p=>[p[0]+sd["l"+l]+o,p[1]]);if(v.some(p=>p[0]>-60)&&v.some(p=>p[0]<460)){const q=gr(v.map(p=>gx(...p)));if(q.length>2)G.poly(q,k,near,op)}}};
if(PL){if(far>0)for(const [n,az,s] of PL.sky||[]){const q=sky(az,1);if(q)sp(n,q[0],q[1],s,1,far)}put([1])}
G.ground(c.y,PL?PL.ground:"sea1");if(sea){line(1308,"sea2");line(395,"sea3")}

if(sea){const E=(dy,w)=>{const o=[];for(let x=-700;x<=1700;x+=13){const s=x-(sd?sd.l3:0),y=266+(sd?sd.eb:3.5)+dy-6.5*(.42+.58*e)*Math.sin(s*2*Math.PI/130)/(1+(Math.max(0,Math.abs(x-195)-240)/420)**2);o.push(gx(x,y))}return o};
for(const [r,am,pe] of [[36,2.5,130],[67,3.5,97.5]]){const o=[];for(let x=-700;x<=1500;x+=13)o.push(gx(x,169+r-am*(.3+.7*e)*Math.sin((x-(sd?sd.B2??sd.l2:0))*2*Math.PI/pe)/(1+(Math.max(0,Math.abs(x-195)-240)/420)**2)));G.line(o.map(q=>pr(...q)).filter(q=>q[3]>8),"#FFFFFF",2.6,.3)}
if(!PL){half(E(6),"foam");half(E(15),"wet");line(18,"sand")}}
if(PL){for(const [y,k] of PL.bands)line(zOf(y),k);if(far>0)for(const [k,q] of flq(PL.pdec||[])){const r=gr(q);if(r.length>2)G.poly(r,k,far)}
const w3=q=>{const o=[],N=6,dp=p=>p[0]*cs+(p[1]+c.d)*sn;q.forEach((A,i)=>{const B=q[(i+1)%q.length],a=dp(A),b=dp(B);if(a>=N)o.push(pr(...A));if((a>=N)!==(b>=N)){const t=(N-a)/(b-a);o.push(pr(...A.map((v,j)=>v+(B[j]-v)*t)))}});return o},quad=(a,b,z,y0,y1)=>w3([[a,z,y0],[b,z,y0],[b,z,y1],[a,z,y1]]);
if(PL.wall===CITY){const CW=mv?[-1,1].flatMap(sg=>{const R=CITY.filter(r=>Math.sign(r[2])===sg),lo=Math.min(...R.map(r=>r[0])),P=Math.max(...R.map(r=>r[1]))-lo+40;return R.map(r=>{const n=fl(r[1],P,10)-r[1];return [r[0]+n,r[1]+n,r[2],r[3],r[4],r[0]]})}).sort((p,q)=>q[0]-p[0]):CITY;
if(far>0)for(const [a,b,z,h,k,a0=a] of CW){const f=w3([[a,z,0],[a,z+Math.sign(z)*300,0],[a,z+Math.sign(z)*300,h],[a,z,h]]);if(f.length>2)G.poly(f,k+"d",far);const r=quad(a,b,z,0,h);if(r.length>2)G.poly(r,k,far);const nx=Math.min(7,Math.round((b-a)/62)),ny=Math.round(h/42),W={gl:[],gw:[]};for(let i=0;i<nx;i++)for(let j=0;j<ny;j++){const dx=(b-a)/nx,dy=(h-34)/ny,u=quad(a+dx*(i+.2),a+dx*(i+.8),z,30+dy*(j+.2),30+dy*(j+.75));if(u.length>2)W[RN(a0+i*7+j*13)>.45?"gl":"gw"].push(u)}for(const w in W)if(W[w].length)G.polys(W[w],w,far)}}
else for(const [a,b,z,y0,y1,k] of PL.wall||[]){const r=quad(a,b,z,y0,y1);if(r.length>2)G.poly(r,k,1)}
if(sea&&far>0)for(let X=3510-mv%130;X>60;X-=130){const q=pr(X,196);if(q[3]>25)G.poly([[q[0]-3*q[2],q[1]],[q[0]+3*q[2],q[1]],[q[0]+3*q[2],q[1]-22*q[2]],[q[0]-3*q[2],q[1]-22*q[2]]],"g8",far)}
wthP();dec(7);wth(7);for(const [n,X,Z,s] of mv?PL.pov.map(r=>[r[0],fl(r[1],2700),r[2],r[3]]).sort((a,b)=>b[1]-a[1]):PL.pov.slice().sort((a,b)=>b[1]-a[1])){const al=(Z>0?far:1)*(mv?Math.min(1,Math.max(0,(2790-X)/300)):1),q=pr(X,Z);if(al>0&&q[3]>25)sp(n,q[0],q[1],q[2]*s,1,al)}
put([2]);put([7]);dec(5);wth(5);put([8]);dec(6);wth(6);put([6]);return}
if(G.mark)G.mark();wthP();wth(5);wth(6);
if(far>0)for(let i=0;i<9;i++){const X=mv?fl(150+i*95,855,-40):150+i*95,z=i%2?-16:4,q=[];for(let k=0;k<12;k++)q.push([X+13*Math.cos(k*Math.PI/6),z+5*Math.sin(k*Math.PI/6)]);G.poly(gr(q),"wet",far)}
const palm=(X,Z,s,al,m=1)=>{const q=pr(X,Z);if(q[3]<25)return;const k=q[2]*s;PALM.forEach((b,i)=>G.line(b.map(p=>[q[0]+m*p[0]*k,q[1]+p[1]*k]),i?"frond":"trunk",8*k,al))};
for(const [X,Z,s,m] of [[2300,-420,1.7,1],[1500,-420,1.6,-1],[1000,-430,1.5,1],[640,-330,1.35,-1]].map(r=>mv?[fl(r[0],2400),...r.slice(1)]:r).sort((a,b)=>b[0]-a[0]))palm(X,Z,s,mv?far*Math.min(1,Math.max(0,(2490-X)/250)):1,m);
if(sd&&near>0){for(const [x,y,s] of [[560,302,.95],[120,300,1.15]]){const u=mod(x,sd.l4);for(const v of [u,u-780])if(v>-120&&v<510){const g=gx(v,y);palm(g[0],g[1],s*(g[1]+330)/FL,near)}}
const gp=(P,l,k,dx=0,dy=0)=>{for(const o of [0,780]){const v=P.map(p=>[p[0]+dx+l+o,p[1]+dy]);if(v.some(p=>p[0]>-60&&p[0]<450)){const q=gr(v.map(p=>gx(...p)));if(q.length>2)G.poly(q,k,near)}}};
gp(STAR,sd.l5,"#FF8E72");gp(STAR2,sd.l6,"#FF8E72");gp([[18,0],[168,0],[150,46],[0,46]],sd.l6,"#F4F1EA",70,392);for(const x of [0,50,100])gp([[18+x,0],[42+x,0],[24+x,46],[x,46]],sd.l6,"#E5484D",70,392);
for(const [x,y,w] of [[20,326,34],[150,312,22],[300,340,46],[480,324,30],[620,314,20]])gp([[x,y-2],[x+w,y-2],[x+w,y+2],[x,y+2]],sd.l5,"wet");
for(const o of [0,780]){const x=410+sd.l6+o;if(x>-60&&x<450){const g=gx(x+4,502),q=pr(...g);if(q[3]>25)G.ball(q,32*q[2]*(g[1]+330)/FL,near)}}}}
