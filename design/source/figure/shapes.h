#pragma once
// Renders the figure from distance fields. usage: fig out.ppm key=value ...
#include <cmath>
#include <cstdio>
#include <cstring>
#include <map>
#include <string>
#include <vector>
#include <algorithm>
#include <thread>
#include <atomic>
using namespace std;
typedef float F;
struct V{F x,y,z; V(F a=0,F b=0,F c=0):x(a),y(b),z(c){} V operator+(V o)const{return V(x+o.x,y+o.y,z+o.z);} V operator-(V o)const{return V(x-o.x,y-o.y,z-o.z);} V operator*(F k)const{return V(x*k,y*k,z*k);} V operator*(V o)const{return V(x*o.x,y*o.y,z*o.z);} V operator/(V o)const{return V(x/o.x,y/o.y,z/o.z);} V operator-()const{return V(-x,-y,-z);} };
F dot(V a,V b){return a.x*b.x+a.y*b.y+a.z*b.z;} F len(V a){return sqrtf(dot(a,a));} V nrm(V a){return a*(1/max(len(a),1e-9f));} V cross(V a,V b){return V(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x);}
F cl(F x,F a=0,F b=1){return min(max(x,a),b);} F mix(F a,F b,F t){return a+(b-a)*t;} V mix(V a,V b,F t){return a+(b-a)*t;} F ss(F a,F b,F x){x=cl((x-a)/(b-a));return x*x*(3-2*x);}
F smin(F a,F b,F k){F h=max(k-fabsf(a-b),0.f)/k;return min(a,b)-h*h*k*.25f;} F smax(F a,F b,F k){return -smin(-a,-b,k);}
F ell(V p,V r){F k0=len(p/r),k1=len(p/(r*r));return k0<1e-5f?-min(r.x,min(r.y,r.z)):k0*(k0-1)/k1;}
F cap(V p,V a,V b,F r1,F r2){V pa=p-a,ba=b-a;F h=cl(dot(pa,ba)/dot(ba,ba));return len(pa-ba*h)-mix(r1,r2,h);}
F box(V p,V b,F r){V q(fabsf(p.x)-b.x+r,fabsf(p.y)-b.y+r,fabsf(p.z)-b.z+r);return len(V(max(q.x,0.f),max(q.y,0.f),max(q.z,0.f)))+min(max(q.x,max(q.y,q.z)),0.f)-r;}
F cyl(V p,F r,F h,F e){F a=hypotf(p.y,p.z)-r+e,b=fabsf(p.x)-h+e;return min(max(a,b),0.f)+hypotf(max(a,0.f),max(b,0.f))-e;} // along x
struct B3{V x,y,z,o; V in(V p)const{p=p-o;return V(dot(p,x),dot(p,y),dot(p,z));} V out(V p)const{return o+x*p.x+y*p.y+z*p.z;}};
B3 frame(V o,V fwd,V up){B3 b;b.o=o;b.z=nrm(fwd);b.x=nrm(cross(up,b.z));b.y=cross(b.z,b.x);return b;}
map<string,F> A; F arg(const char*k,F d){auto i=A.find(k);return i==A.end()?d:i->second;}
enum{SKIN,SKIND,TOP,BOT,SHOE,SOLE,RUB,SOCK,HAIR,HEAD,HEADD,PHONE,PDARK,WHITE,BLACK,MOUTH,ACC,LACE,WHITE2,TRIM,GLASS,BAG,BAGD,LIPS,BLUSH,NM};
V C[NM]; F GL[NM];
struct H{F d;int m;}; 
inline void u(H&h,F d,int m){if(d<h.d){h.d=d;h.m=m;}}
struct Leg{V hip,knee,ank,toe;}; struct Arm{V sh,el,wr,dir,nor;int hand;};
Leg L[2]; Arm R[2]; B3 HB,TB,FB[2]; F HS=1,LW=1,FS=1,HH=1; int shoe=0,phone=1,hat=1,top=0,only=0,glass=0,bag=0,hairt=0; F dome=1; thread_local bool exact=false; enum{P_SKIN=1,P_HAIR=2,P_HAT=4,P_PHONE=8,P_GLASS=16,P_EYES=32}; F look_=.012f; thread_local int hp_=31;
// a shoe: +z to the toe, y up from the ground, x to the side. One unit is about the length of the shoe.
H shoeD(V p,F side){ H h{9,SHOE}; F z=p.z,y=p.y,x=p.x;
  // width along the length
  F t=cl((z+.5f)/1.0f); F w=mix(.142f,.190f,ss(.25f,.72f,t))-.03f*ss(.75f,1.f,t)-.025f*exp(-powf((t-.42f)/.14f,2)); F xs=x-side*.03f*ss(.3f,1.f,t);
  F rock=.13f*powf(max(0.f,t-.72f)/.28f,2)+.05f*powf(max(0.f,.12f-t)/.12f,2);
  F st=shoe==0?.15f:shoe==1?.115f:.085f; // height of the sole
  F heel=shoe==0?.035f:.01f; F stz=st+heel*(1-ss(.1f,.7f,t));
  // outline of the sole: a rounded strip
  F ez=max(fabsf(z)-.5f+w,0.f); F out=hypotf(xs,ez)-w;
  F ys=y-rock; F hh=stz*.5f;
  { F flare=.022f*(1-cl(ys/stz)); F e=.035f; F a=out-flare-.012f+e-.012f*cosf(cl((ys-hh)/hh,-1,1)*1.5f),b=fabsf(ys-hh)-hh+e; F d=min(max(a,b),0.f)+hypotf(max(a,0.f),max(b,0.f))-e;
    if(shoe==0){ F g=fabsf(ys-stz*(.56f+.10f*sinf(t*6.0f)))-.007f; d=max(d,-max(g,-(out+.03f))); }
    int m=SOLE; if(ys<.03f) m=RUB; if(shoe==1){ m= ys<.05f||(t>.86f)?RUB:SOLE; F lug=fabsf(fmodf(z+5.f,.115f)-.0575f)-.03f; if(ys<.05f) d=max(d,-max(-(lug),ys-.032f)); }
    if(shoe==2&&t>.84f&&ys>.03f) m=SOLE;
    u(h,d*.8f,m); }
  // upper
  V q(xs,y-rock*.8f,z); F ub=stz-.02f;
  F toe=ell(q-V(0,ub+.015f,.245f),V(w*1.06f,.185f,.262f));
  F mid=ell(q-V(0,ub+.07f,.0f),V(.165f,.235f,.30f));
  F hl=ell(q-V(0,ub+.11f,-.29f),V(.155f,.27f,.200f));
  F ch=shoe==2?.62f:.40f; F col=cap(q,V(0,ub+.12f,-.22f),V(0,ch+.06f,-.235f),.145f,shoe==2?.150f:.135f);
  if(shoe==2) col=smin(col,cap(q,V(0,ub+.14f,-.08f),V(0,ch+.04f,-.165f),.135f,.130f),.05f); F tong=cap(q,V(0,ub+.16f,.12f),V(0,ch+(shoe==2?.02f:.05f),-.09f),.10f,.075f);
  F up=smin(smin(smin(toe,mid,.12f),hl,.12f),col,.10f); up=max(up,-(q.y-ub-.005f));
  F open=q.y-(ch+.035f*ss(-.1f,-.36f,z)-.05f*exp(-powf((z+.23f)/.09f,2))); F upc=smax(up,open,.03f);
  F in=cap(q,V(0,ch-.12f,-.235f),V(0,ch+.4f,-.235f),.105f,.112f); upc=smax(upc,-in,.03f);
  int m=SHOE; F lat=x*side; (void)lat;
  // painted panels: heel counter, toe guard, wave on the side
  if(z<-.33f+.10f*(q.y-ub)) m=ACC; F wave=q.y-(ub+.17f+.10f*sinf((z+.18f)*7.5f)); if(fabsf(wave)<.030f&&z<.13f&&z>-.40f&&fabsf(xs)>.07f) m=ACC;
  if(shoe==1&&(q.y<ub+.075f+.05f*ss(.2f,.45f,z))) m=RUB; if(shoe==2&&z>.27f&&q.y<ub+.12f) m=SOLE;
  if(in<.028f&&q.y>ch-.12f) m=PDARK;
  u(h,upc,m); F tg=smax(tong,q.y-ch-(.09f),.03f); u(h,tg,m==PDARK?PDARK:SHOE); if(h.d==tg) h.m=q.y>ch+.045f?ACC:SHOE;
  // laces lie on the shoe, whatever its shape
  { F z0,z1,gap,zz; if(shoe==2){zz=(z-q.y)*.72f+.10f*fabsf(x);z0=-.010f;gap=.062f;z1=z0-6*gap;} else {zz=z+.16f*fabsf(x);z0=.255f;gap=.062f;z1=z0-5*gap;}
    int n=shoe==2?6:5; F k=min(max(floorf((zz-z1)/gap),0.f),n-1.f); F c=zz-z1-(k+.5f)*gap; F d=hypotf(max(fabsf(min(upc,tg)-.012f)-.004f,0.f),max(max(fabsf(c)-.010f,fabsf(x)-.088f),0.f))-.010f; if(z>-.17f) u(h,d*.6f,LACE); }
  if(shoe!=1){ V b(0,shoe==2?ch+.075f:ch+.070f,shoe==2?-.085f:-.045f); F d=ell(q-b,V(.026f,.022f,.024f)); for(int s=-1;s<=1;s+=2){ d=min(d,cap(q,b,b+V(s*.060f,.012f,.018f),.012f,.021f)); d=min(d,cap(q,b,b+V(s*.050f,-.035f,.055f),.011f,.011f)); } u(h,d,LACE); }
  else { V b(0,ch+.085f,-.04f); u(h,ell(q-b,V(.038f,.030f,.034f)),RUB);} 
  F tab=cap(q,V(0,ch-.02f,-.375f),V(0,ch+.075f,-.385f),.03f,.026f); u(h,tab,ACC);
  return h; }
F brimY(F x){return -.9f*x*x;}
H headD(V p){ H h{9,SKIN}; V a(fabsf(p.x),p.y,p.z);
  F sk=ell(p-V(0,.05f,-.02f),V(.37f,.40f,.37f)); F jaw=ell(p-V(0,-.16f,.045f),V(.275f,.245f,.285f)); F f=smin(sk,jaw,.16f);
  f=smin(f,ell(a-V(.17f,-.10f,.23f),V(.10f,.09f,.08f)),.10f);
  // eye hollows, ears, nose
  F ear=ell(a-V(.375f,-.045f,-.03f),V(.05f,.095f,.065f)); ear=smax(ear,-ell(a-V(.415f,-.04f,.0f),V(.035f,.06f,.035f)),.02f); f=smin(f,ear,.03f);
  f=smin(f,ell(p-V(0,-.075f,.372f),V(.052f,.045f,.05f)),.05f);
  int m=SKIN; F mz=p.z;
  // mouth: an open smile painted on the face
  if(mz>.15f){ F mx=p.x,my=p.y+.215f; F top_=my-(.35f*mx*mx-.0f),bot=my+.105f*sqrtf(max(0.f,1-powf(mx/.125f,2))); if(fabsf(mx)<.125f&&top_<0&&bot>0){ m=top_>-.036f?WHITE2:MOUTH; if(top_<-.036f&&hypotf(mx/.07f,(my+.10f)/.035f)<1) m=LIPS; } 
    if(hypotf((a.x-.225f)/.062f,(p.y+.135f)/.04f)<1) m=BLUSH; }
  if(hp_&P_SKIN) u(h,f,m);
  // eyes
  if(hp_&(P_EYES|P_SKIN)) { V e(.135f,.015f,.302f); F d=ell(a-e,V(.074f,.096f,.058f)); int em=WHITE; F ex=(p.x>0?1:-1)*.135f; F gx=look_,gy=0; F px=p.x-ex-gx,py=p.y-.012f-gy; if(hypotf(px/.045f,py/.062f)<1) em=BLACK; if(hypotf(px-.016f,py-.026f)<.0165f) em=WHITE2; if(hp_&P_EYES) u(h,d,em);
    F br=cap(a,V(.072f,.158f,.338f),V(.135f,.174f,.318f),.016f,.019f); br=min(br,cap(a,V(.135f,.174f,.318f),V(.205f,.146f,.272f),.019f,.012f)); if(hp_&P_SKIN) u(h,br,HAIR); }
  // hair
  if(hp_&P_HAIR) { F d=ell(p-V(0,.075f,-.045f),V(.402f,.425f,.392f)); F line=p.z-(.12f+.02f*sinf(p.x*30)*0); d=smax(d,smin(p.z-.055f,-(p.y-.245f-.0f),.03f)*.8f,.03f); d=smax(d,-(p.y+.23f),.05f); (void)line;
    if(hairt==1){ F b=cap(p,V(0,.10f,-.38f),V(0,-.05f,-.62f),.12f,.13f); b=smin(b,cap(p,V(0,-.05f,-.62f),V(0,-.36f,-.66f),.13f,.05f),.06f); d=smin(d,b,.04f);} 
    if(!hat){ F tuft=ell(p-V(.04f,.42f,.10f),V(.30f,.13f,.26f)); d=smin(d,tuft,.10f); d=smin(d,ell(p-V(.12f,.40f,.27f),V(.16f,.09f,.12f)),.07f);} u(h,d,HAIR); }
  if((hp_&P_HAT)&&hat==1){ V q=p-V(0,.225f,-.03f); // a five panel cap, a little back on the head
    F ca=cosf(-.10f),sa=sinf(-.10f); q=V(q.x,q.y*ca-q.z*sa,q.y*sa+q.z*ca);
    F d=ell(q,V(.430f,.345f,.430f)); d=smax(d,-(q.y+.005f),.02f); F inn=ell(q,V(.400f,.32f,.400f)); d=max(d,-max(inn,-(q.y-.10f)*1.f)); int m=HEAD; F an=atan2f(q.x,q.z); F seam=min(fabsf(q.x),min(fabsf(fabsf(an)-1.05f),fabsf(fabsf(an)-2.1f))*.4f); if(q.y<.055f) m=HEADD; else if(seam<.005f&&q.y<.33f) m=HEADD;
    u(h,d,m); u(h,ell(q-V(0,.348f,0),V(.035f,.02f,.035f)),HEADD);
    // the peak bends down at its sides
    V b=q-V(0,.050f,.33f); b.y+=.62f*b.x*b.x+.06f*b.z; F e=hypotf(b.x/.335f,b.z/.345f); F r=(e-1)*.30f; F th=.014f; F pd=max(r,fabsf(b.y)-th); pd=hypotf(max(r+.01f,0.f),max(fabsf(b.y)-th+.01f,0.f))-.01f+min(max(r+.01f,fabsf(b.y)-th+.01f),0.f); pd=max(pd,-(ell(q,V(.418f,.345f,.418f)))); int bm=b.y<-.004f?HEADD:HEAD; if(fabsf(e-.88f)<.012f) bm=HEADD; u(h,pd*.62f,bm); 
    // mark on the front
    if(h.m==HEAD&&h.d==d){ F mx=q.x,my=q.y-.175f; F ann=min(hypotf(mx+.040f,my+.045f)-.034f,min(hypotf(mx-.055f,my+.025f)-.034f,min(max(fabsf(mx+.012f)-.009f,fabsf(my-.022f)-.07f),min(max(fabsf(mx-.082f)-.009f,fabsf(my-.042f)-.07f),max(fabsf(mx-.035f)-.052f,fabsf(my-.095f-.2f*(mx-.035f))-.017f))))); if(q.z>0&&ann<0) h.m=ACC; } }
  if((hp_&P_HAT)&&hat==2){ V q=p-V(0,.16f,-.03f); F d=ell(q,V(.44f,.40f,.44f)); d=smax(d,-(q.y-.0f),.03f); F an=atan2f(q.x,q.z); d+=.006f*cosf(an*44)*ss(.36f,.2f,q.y); int m=HEAD; u(h,d*.8f,m); F ry=hypotf(max(fabsf(q.y-.045f)-.055f,0.f),max(fabsf(hypotf(q.x,q.z)-.436f)-.004f,0.f))-.032f; ry+=.007f*cosf(an*34); u(h,ry*.8f,HEADD); F pom=len(q-V(0,.45f,0))-.095f; pom+=.012f*sinf(q.x*90)*sinf(q.y*90)*sinf(q.z*90); u(h,pom*.6f,HEADD);} 
  if((hp_&P_HAT)&&hat==3){ V q=p-V(0,.17f,-.02f); F y=q.y; F rr=hypotf(q.x,q.z); F d=max(fabsf(rr-(.370f-.19f*max(0.f,y-.03f)))-.012f,fabsf(y-.07f)-.055f); d-=.008f; int m=fabsf(y-.07f)<.012f?ACC:HEAD; u(h,d,m);} 
  F bw=hat==0||hat==3?.445f:.460f;
  if((hp_&P_PHONE)&&(phone==1||phone==6)){ // over the ear: a flat band, slider and a cup with a soft ring
    V q=p-V(0,.09f,-.03f); F yy=q.y; F ry=hat==0||hat==3?.42f:.505f; F ang=atan2f(yy/ry,q.x/bw); F rr=hypotf(q.x/bw,yy/ry); F rad=(rr-1)*min(bw,ry); F th=yy<.02f?.0f:1.f; (void)th;(void)ang;
    F bd=hypotf(max(fabsf(rad)-.010f,0.f),max(fabsf(q.z)-.052f*(.55f+.45f*ss(.0f,.42f,yy)),0.f))-.013f; bd=max(bd,-(yy-.03f)); u(h,bd*.85f,PHONE);
    F pd=hypotf(max(fabsf(rad+.024f)-.004f,0.f),max(fabsf(q.z)-.040f,0.f))-.014f; pd=max(pd,-(yy-.27f)); u(h,pd*.85f,PDARK);
    V c(fabsf(p.x)-.470f,p.y+.045f,p.z+.03f); F tilt=.10f; c=V(c.x*cosf(tilt)+c.y*sinf(tilt),c.y*cosf(tilt)-c.x*sinf(tilt),c.z);
    V e=c; e.y*=.90f; F cup=cyl(e-V(.035f,0,0),.138f,.045f,.038f); u(h,cup,PHONE); u(h,cyl(e-V(.082f,0,0),.088f,.010f,.007f),PDARK); u(h,cyl(e-V(.090f,0,0),.058f,.010f,.006f),ACC);
    F cu=hypotf(hypotf(e.y,e.z)-.098f,e.x+.032f)-.036f; u(h,cu,PDARK);
    F yo=hypotf(max(fabsf(c.x-.022f)-.004f,0.f),max(fabsf(c.z)-.022f,0.f))-.012f; yo=max(yo,fabsf(c.y-.15f)-.075f); u(h,yo,PDARK); if(phone==6){ F w=cap(p,V(.50f,-.18f,-.02f),V(.36f,-.55f,.12f),.010f,.010f); u(h,w,PDARK);} }
  if((hp_&P_PHONE)&&phone==2){ V e(.392f,-.045f,.03f); V c=a-e; F d=ell(c,V(.042f,.045f,.045f)); u(h,d,PHONE); F st=cap(a,e+V(.018f,-.02f,.012f),e+V(.012f,-.125f,.035f),.020f,.015f); u(h,st,PHONE); u(h,cyl(c-V(.036f,0,0),.022f,.008f,.004f),ACC);} 
  if((hp_&P_PHONE)&&phone==3){ V e(.398f,-.045f,.02f); V c=a-e; u(h,ell(c,V(.045f,.055f,.052f)),PHONE); u(h,cyl(c-V(.038f,0,0),.027f,.008f,.004f),ACC); F pr=1e9; V o(.405f,-.03f,-.04f); V pv=o; for(int i=0;i<=8;i++){ F g=mix(.35f,3.5f,i/8.f); V n(.405f-.004f*i,-.035f+.115f*sinf(g),-.035f+.085f*cosf(g)); if(i) pr=min(pr,cap(a,pv,n,.0165f,.0165f)); pv=n;} u(h,pr,PHONE);} 
  if((hp_&P_PHONE)&&(phone==4||phone==5)){ V e(.405f,-.005f,.075f); V c=a-e; if(phone==4){ u(h,ell(c+V(0,.04f,.03f),V(.045f,.060f,.050f)),PHONE);} else u(h,cap(a,e+V(0,.0f,.0f),e+V(-.006f,-.05f,.015f),.034f,.030f),PHONE); u(h,cyl(c+V(-.034f,phone==4?.04f:.02f,phone==4?.03f:-.005f),.018f,.010f,.004f),ACC);
    F pr=1e9; V pv; for(int i=0;i<=6;i++){ F g=mix(.25f,2.6f,i/6.f); V n(.415f-.004f*i,-.02f+.12f*sinf(g),-.02f+.085f*cosf(g)); if(i) pr=min(pr,cap(a,pv,n,.014f,.014f)); pv=n;} u(h,pr,PHONE); V m1=pv+V(-.02f,-.10f,-.05f); u(h,cap(a,pv,m1,.014f,.022f),PHONE); V bv=m1; for(int i=1;i<=7;i++){ F g=i/7.f*1.5708f; V n(m1.x*cosf(g),mix(m1.y,-.20f,sinf(g)),m1.z-(.50f+m1.z)*sinf(g)); u(h,cap(a,bv,n,.016f,.016f),PHONE); bv=n; }} 
  if((hp_&P_GLASS)&&glass){ // a bent sports lens
    V q=p-V(0,.02f,.02f); F rr=hypotf(q.x,q.z*1.02f)-.398f; F lw=.122f-.055f*exp(-powf(q.x/.055f,2))*(q.y<0?1:0)-.14f*fabsf(q.x)*(q.y<0?1.f:.35f); F g=hypotf(max(fabsf(rr)-.004f,0.f),max(fabsf(q.y-.0f)-lw+.03f+.12f*fabsf(q.x)*0,0.f))-.012f; g=max(g,-(q.z-.10f)); int m= q.y>.066f-.05f*fabsf(q.x)?ACC:fabsf(q.y-.02f-.55f*(q.x-.13f))<.012f&&q.x>.10f&&q.x<.20f?WHITE2:GLASS; u(h,g,m); F tm=cap(a,V(.385f,.075f,.13f),V(.405f,.035f,-.14f),.016f,.013f); u(h,tm,PDARK);} 
  return h; }
H handD(const Arm&a,int s,V p){ H h{9,SKIN}; B3 b=frame(a.wr,a.dir,a.nor); V q=b.in(p); q.x*=s; F k=HH; q=q*(1/k); // z along the hand, y is the back of it, x to the thumb
  F d=ell(q-V(0,0,.085f),V(.068f,.048f,.085f)); d=smin(d,cap(q,V(0,0,-.03f),V(0,0,.04f),.052f,.045f),.04f);
  if(a.hand==0){ for(int i=0;i<4;i++){ F x=.050f-.034f*i; F l=i==3?.012f:0; V k1(x,.020f,.150f-l),k2(x,-.030f,.165f-l),k3(x,-.062f,.115f); d=smin(d,min(cap(q,k1,k2,.022f,.021f),cap(q,k2,k3,.021f,.019f)),.012f);} d=smin(d,min(cap(q,V(.060f,-.005f,.055f),V(.066f,-.050f,.105f),.024f,.021f),cap(q,V(.066f,-.050f,.105f),V(.018f,-.082f,.128f),.021f,.018f)),.015f); }
  else { V r=V(.045f,0,.15f); d=smin(d,min(cap(q,r,r+V(.030f,.004f,.10f),.0215f,.0205f),cap(q,r+V(.030f,.004f,.10f),r+V(.048f,.004f,.175f),.0205f,.017f)),.012f); V m(.010f,0,.155f); d=smin(d,min(cap(q,m,m+V(-.020f,.004f,.115f),.022f,.021f),cap(q,m+V(-.020f,.004f,.115f),m+V(-.032f,.004f,.195f),.021f,.0175f)),.012f);
    for(int i=2;i<4;i++){ F x=.045f-.036f*i; d=smin(d,min(cap(q,V(x,.0f,.145f),V(x,-.045f,.165f),.021f,.021f),cap(q,V(x,-.045f,.165f),V(x+.01f,-.062f,.11f),.020f,.018f)),.012f);} d=smin(d,min(cap(q,V(.060f,-.012f,.05f),V(.050f,-.060f,.105f),.024f,.021f),cap(q,V(.050f,-.060f,.105f),V(-.012f,-.070f,.125f),.021f,.018f)),.014f); }
  h.d=d*k; return h; }
inline V hexc(const char*s){int v=strtol(s,0,16);auto f=[](int c){return powf(c/255.f,2.2f);};return V(f(v>>16&255),f(v>>8&255),f(v&255));}
