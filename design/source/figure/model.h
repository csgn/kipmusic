// The figure cut into parts that can be worn, all in one pose with the arms out.
#pragma once
#include "shapes.h"
enum Bone{HIP,TORSO,HEADB,UPARM,ELBOW=5,FORE=7,HAND=9,THIGH=11,KNEE=13,SHIN=15,FOOT=17,HIPH=19,SHO=21,EYES=23,TAIL=24,BONES=25};
const F AH=.34f*.49f, UP=.30f, FO=.31f, TH=.43f, SHN=.43f;
struct Skel{ V hip; V sh[2],el[2],wr[2],ad[2],an[2]; V lh[2],kn[2],ak[2]; } SK;
void bind(){ HS=1.16f;FS=.49f;LW=1.02f;HH=1.06f; SK.hip=V(0,AH+.86f,0); TB=frame(SK.hip+V(0,.06f,0),V(0,0,1),V(0,1,0));
  for(int s=0;s<2;s++){ F k=s?1:-1; SK.ad[s]=nrm(V(k*.66f,-.75f,0)); SK.an[s]=nrm(V(k*.75f,.66f,0)); SK.sh[s]=TB.out(V(k*.2805f,.52f,0)); SK.el[s]=SK.sh[s]+SK.ad[s]*UP; SK.wr[s]=SK.el[s]+SK.ad[s]*FO;
    R[s].sh=SK.sh[s];R[s].el=SK.el[s];R[s].wr=SK.wr[s];R[s].dir=SK.ad[s];R[s].nor=SK.an[s];
    SK.lh[s]=SK.hip+V(k*.115f,0,0); SK.kn[s]=SK.lh[s]+V(0,-TH,0); SK.ak[s]=SK.kn[s]+V(0,-SHN,0);
    L[s].hip=SK.lh[s];L[s].knee=SK.kn[s];L[s].ank=SK.ak[s];
    B3 b=frame(V(),V(0,0,1),V(0,1,0)); b.o=SK.ak[s]-b.y*(.38f*FS)+b.z*(.235f*FS); FB[s]=b; }
  HB=frame(V(),V(0,0,1),V(0,1,0)); HB.o=TB.out(V(0,.745f,.02f))+HB.y*(.37f*HS)+HB.z*.02f; }
H headPart(V p,int which){ hp_=which; H a=headD(HB.in(p)*(1/HS)); a.d*=HS; return a; }
F skull(V p){ V a(fabsf(p.x),p.y,p.z); F f=smin(ell(p-V(0,.05f,-.02f),V(.37f,.40f,.37f)),ell(p-V(0,-.16f,.045f),V(.275f,.245f,.285f)),.16f); return smin(f,ell(a-V(.17f,-.10f,.23f),V(.10f,.09f,.08f)),.10f); }
H neck(V p){ H h{9,SKIN}; V q=TB.in(p); u(h,cap(q,V(0,.50f,0),V(0,.92f,.03f),.108f,.104f),SKIN); return h; }
// Hair in the space of the head. Under a hat it ends below the rim.
H hairD(V p,int kind,bool under){ H h{9,HAIR}; V a(fabsf(p.x),p.y,p.z); F face=smin(p.z-.055f,-(p.y-.245f),.03f); auto done=[&](F d){ return under?smax(d,p.y-.27f,.03f):d; };
  F d=ell(p-V(0,.075f,-.045f),V(.402f,.425f,.392f)); d=smax(d,face*.8f,.03f); d=smax(d,-(p.y+.23f),.05f);
  if(kind==1){ if(!under){ d=smin(d,ell(p-V(.04f,.42f,.10f),V(.30f,.13f,.26f)),.10f); d=smin(d,ell(p-V(.12f,.40f,.27f),V(.16f,.09f,.12f)),.07f); } u(h,under?smax(d,p.y-.40f,.03f):d,HAIR); }
  if(kind==6||kind==2){ F b=ell(p-V(0,.0f,-.06f),V(.455f,.50f,.43f)); b+=.005f*cosf(atan2f(p.x,p.z)*26)*ss(.25f,-.05f,p.y); b=smax(b,smin(p.z-.10f+.25f*max(0.f,-p.y),-(p.y-.215f-.12f*p.x),.04f)*.8f,.04f);
    if(kind==6) b=smax(b,-(p.y+.27f),.06f); else { V q(p.x/1.45f,p.y,p.z); F l=cap(q,V(0,.05f,-.20f),V(0,-.66f,-.27f),.27f,.14f); l+=.006f*cosf(p.x*52)*ss(.0f,-.3f,p.y); l=smax(l,p.z+.02f,.04f); b=smin(smax(b,-(p.y+.30f),.06f),l,.08f); } u(h,done(b)*.9f,HAIR); }
  if(kind==3||kind==4||kind==7||kind==5){ if(kind!=5){ d+=.0035f*cosf(p.x*60)*ss(-.05f,.25f,p.y); u(h,done(d)*.9f,HAIR); } }
  if(kind==3){ F y=under?-.10f:.10f; V b(0,y+.05f,-.40f); F t=smin(cap(p,b+V(0,.03f,-.06f),b+V(0,-.10f,-.20f),.075f,.115f),cap(p,b+V(0,-.10f,-.20f),b+V(0,-.50f,-.22f),.115f,.035f),.05f); t+=.005f*cosf(p.x*70); u(h,t*.9f,HAIR); F r=hypotf(hypotf(p.x,p.y-b.y-.01f)-.060f,p.z-b.z-.005f)-.026f; u(h,r,ACCH); }
  if(kind==4){ V b=under?V(0,-.02f,-.46f):V(0,.44f,-.20f); F t=len(p-b)-.155f; t+=.010f*sinf(atan2f(p.y-b.y,p.x)*3+len(p-b)*0+(p.z-b.z)*26); u(h,t*.8f,HAIR); V n=nrm(b-V(0,.08f,-.05f)); V o=b-n*.125f; F al=dot(p-o,n); u(h,hypotf(len(p-o-n*al)-.105f,al)-.024f,ACCH); }
  if(kind==7){ F t=9; for(int i=0;i<7;i++){ F k=i/6.f; V c(.385f+.02f*sinf(k*3),-.13f-.52f*k,-.13f+.16f*k); F s=i&1?1:-1; t=smin(t,ell(a-c-V(s*.012f,0,0),V(.062f,.058f,.060f)*(1-.25f*k)),.012f); } u(h,t,HAIR); V e(.405f,-.70f,.035f); u(h,ell(a-e,V(.040f,.026f,.040f)),ACCH); u(h,ell(a-e-V(0,-.055f,0),V(.036f,.055f,.034f)),HAIR); }
  if(kind==5){ V c(0,.17f,-.09f); F t=ell(p-c,V(.60f,.565f,.54f)); t+=.010f*sinf(p.x*33)*sinf(p.y*33)*sinf(p.z*33); t=smax(t,smin(p.z-.13f,-(p.y-.27f),.05f)*.8f,.05f); t=smax(t,-(p.y+.27f),.08f); u(h,(under?smax(t,p.y-.24f,.06f):t)*.8f,HAIR); }
  return h; }
H beardD(V p,int kind){ H h{9,HAIR}; V a(fabsf(p.x),p.y,p.z); F f=skull(p);
  if(kind==2||kind==1){ F t=cap(a,V(.012f,-.152f,.372f),V(.085f,-.170f,.340f),.030f,.026f); t=smin(t,cap(a,V(.085f,-.170f,.340f),V(.150f,-.158f,.300f),.026f,.008f),.02f); u(h,t,HAIR); }
  if(kind==3||kind==1){ F t=f-(kind==1?.026f:.013f); t+=.003f*sinf(p.x*80)*sinf(p.y*80)*sinf(p.z*80); F top=p.y+.150f-.85f*max(0.f,a.x-.19f); if(kind==1) t=smin(t,smin(ell(p-V(0,-.40f,.17f),V(.215f,.20f,.15f)),cap(p,V(0,-.42f,.20f),V(0,-.62f,.23f),.13f,.05f),.10f),.08f); t=smax(t,top,.02f); t=smax(t,-(p.z-.02f),.03f); F m=(hypotf(p.x/.152f,(p.y+.262f)/.088f)-1)*.088f; if(p.z>.1f) t=smax(t,-m,.015f); u(h,t*.85f,HAIR); }
  return h; }
F smin3(F a,F b,F c,F k){ return smin(smin(a,b,k),c,k); }
H hatD(V p,int kind){ H h{9,HEAD}; hp_=P_HAT; exact=true; hat=1; visor_=false; V a(fabsf(p.x),p.y,p.z);
  if(kind==1) return headD(p);
  if(kind==5) return headD(V(-p.x,p.y,-p.z-.06f));
  if(kind==6){ visor_=true; h=headD(p); visor_=false; return h; }
  if(kind==2){ hat=2; h=headD(p); hat=1; return h; }
  if(kind==3){ hat=3; h=headD(p); hat=1; return h; }
  if(kind==8){ h=headD(p); V q=p-V(0,0,-.03f); F r=hypotf(q.x,q.z); F y=.23f-q.y; F w=.424f+.048f*ss(.0f,.09f,y)+.045f*cl(y/.5f)+.010f*cosf(atan2f(q.x,q.z)*9)*cl(y/.5f); F d=max(fabsf(r-w)-.010f,fabsf(q.y+.055f)-.295f)-.004f; d=smax(d,q.z+.06f-.12f*cl(y),.02f); u(h,d*.8f,q.y<-.31f?HEADD:HEAD); return h; }
  if(kind==7){ V q=p-V(0,.17f,-.03f); F r=hypotf(q.x,q.z); F d=ell(q,V(.440f,.40f,.440f)); d=smax(d,q.y-.325f,.07f); d=smax(d,-(q.y-.02f),.01f); d=max(d,-max(ell(q,V(.415f,.36f,.415f)),q.y-.10f)); int m=q.y<.095f&&q.y>.045f?HEADD:HEAD; u(h,d,m); V c(r,q.y,0); F b=cap(c,V(.430f,.040f,0),V(.625f,-.085f,0),.017f,.015f); u(h,b*.95f,fabsf(r-.600f)<.008f?HEADD:HEAD); return h; }
  if(kind==9){ V q=p-V(0,.13f,-.03f); F d=ell(q,V(.428f,.392f,.428f)); F rim=q.y-(.02f+.10f*ss(-.1f,.35f,q.z)); d=smax(d,-rim,.02f); d=max(d,-ell(q,V(.405f,.37f,.405f))); F an=atan2f(q.x,q.z); int m=HEAD; { F v=(q.y-.13f)/.105f; F row=floorf(v+.5f); F n=row>1.5f?8:12; F cx=(an/6.2832f*n+(fmodf(row+8,2)*.5f)); F fx=(cx-floorf(cx+.5f))*6.2832f/n*hypotf(q.x,q.z),fy=(v-row)*.105f; if(row<2.5f&&hypotf(fx,fy)<.020f) m=WHITE2; } if(rim<.030f) m=HEADD; u(h,d,m);
    V k(0,.03f,-.455f); u(h,ell(q-k,V(.050f,.045f,.040f)),HEADD); V aq(fabsf(q.x),q.y,q.z); V e=aq-k; F t=9; { V b(.0f,0,0),c(.075f,-.17f,-.05f); V pa=e-b,ba=c-b; F s=cl(dot(pa,ba)/dot(ba,ba)); V z=pa-ba*s; t=hypotf(max(hypotf(z.x,z.y)-(.018f+.035f*s),0.f),max(fabsf(z.z)-.004f,0.f))-.009f; } u(h,t*.8f,HEAD); return h; }
  if(kind==4){ F d=ell(p-V(0,.035f,-.045f),V(.452f,.462f,.448f)); F n=cap(p,V(0,-.26f,.0f),V(0,-.56f,.01f),.27f,.33f); d=smin(d,n,.12f); d=smax(d,-(p.y+.60f-.10f*cosf(p.x*4)),.03f); F an=atan2f(p.x,p.z); d+=.006f*sinf(p.y*46+an*2)*ss(-.24f,-.36f,p.y); F o=(sqrtf(powf(p.x/.300f,2)+powf((p.y+.035f)/(p.y>-.035f?.315f:.345f),2))-1)*.30f; if(p.z>-.05f) d=smax(d,-o,.025f); int m=o<.030f&&p.z>0?HEADD:HEAD; if(fabsf(p.y+.30f+.35f*p.x)<.008f&&p.z>0) m=HEADD; u(h,d*.85f,m); }
  return h; }
H glassD(V p,int kind){ if(kind==2){ hp_=P_GLASS; glass=1; return headD(p); } H h{9,GLASS}; V a(fabsf(p.x),p.y,p.z); F rr=hypotf(p.x,(p.z-.02f)*1.02f)-.412f; F lx=fabsf(a.x-.152f)-.108f,ly=fabsf(p.y-.008f+.03f*(a.x-.15f))-(kind==1?.086f:.094f); F r=kind==1?.055f:.075f; F e=hypotf(max(lx+r,0.f),max(ly+r,0.f))-r+min(max(lx+r,ly+r),0.f); bool front=p.z>.08f;
  if(kind==1){ F l=hypotf(max(fabsf(rr)-.003f,0.f),max(e+.004f,0.f))-.006f; if(!front) l=9; int m=GLASS; if(e>-.014f) m=PDARK; else if(fabsf(p.y-.02f-.7f*(p.x-.19f*(p.x>0?1:-1)))<.012f) m=LENS; u(h,l*.8f,m); }
  else { F l=hypotf(fabsf(rr),fabsf(e))-.0125f; if(front) u(h,l*.8f,GLASS); }
  int fm=kind==1?PDARK:GLASS; u(h,cap(a,V(0,.030f,.434f),V(.050f,.024f,.428f),.010f,.010f),fm); u(h,cap(a,V(.262f,.040f,.345f),V(.392f,.045f,.120f),.012f,.012f),fm); u(h,cap(a,V(.392f,.045f,.120f),V(.412f,.025f,-.13f),.012f,.012f),fm); return h; }
H lashD(V p){ H h{9,BLACK}; V a(fabsf(p.x),p.y,p.z); F d=9; F xs[3][4]={{.165f,.102f,.182f,.140f},{.192f,.082f,.228f,.112f},{.206f,.052f,.250f,.070f}}; F zz[3]={.332f,.318f,.305f}; for(int i=0;i<3;i++) d=min(d,cap(a,V(xs[i][0],xs[i][1],zz[i]),V(xs[i][2],xs[i][3],zz[i]+.004f),.0105f,.006f)); u(h,d,BLACK); return h; }
H ringD(V p){ H h{9,JEWEL}; V a(fabsf(p.x),p.y,p.z); V c(.408f,-.178f,.010f); V e=a-c; u(h,hypotf(hypotf(e.y,e.z)-.042f,e.x)-.0105f,JEWEL); return h; }
template<class T> H inHead(V p,T f){ H h=f(HB.in(p)*(1/HS)); h.d*=HS; return h; }
// the bare upper body, for tops that show it and for soft shade on it
F trunk(V q){ V t(q.x/1.36f,q.y,q.z-.01f); F d=cap(t,V(0,.10f,0),V(0,.52f,.0f),.165f*LW,.174f*LW); d=smin(d,ell(t-V(0,.46f,.03f),V(.178f,.168f,.178f)*LW),.10f); return d*.85f; }
H arm(V p,int s){ H h{9,SKIN}; F d=smin(cap(p,SK.sh[s],SK.el[s],.082f*LW,.066f*LW),cap(p,SK.el[s],SK.wr[s],.070f*LW,.050f*LW),.03f); u(h,d,SKIN); return h; }
H hand(V p,int s,int shape){ Arm a=R[s]; a.hand=shape; H h=handD(a,s?-1:1,p); F d=smin(h.d,cap(p,SK.el[s]+SK.ad[s]*.27f,SK.wr[s],.052f*LW,.052f*LW),.02f); V q=frame(a.wr,a.dir,a.nor).in(p); h.d=d; h.m=q.z>.142f||q.y<-.052f?FINGER:q.z>-.022f?PALM:q.z>-.034f?CUFF:SKIN; if(shape==1&&q.z>.142f) h.m=FINGER; return h; }
H watch(V p,int s){ H h{9,BLACK}; V ax=SK.ad[s],o=SK.wr[s]-ax*.055f; F al=dot(p-o,ax),r=len(p-o-ax*al); F st=hypotf(max(fabsf(al)-.022f,0.f),max(fabsf(r-.060f*LW)-.004f,0.f))-.008f; u(h,st,BLACK); B3 b=frame(o,ax,SK.an[s]); V q=b.in(p); u(h,box(q-V(0,.072f*LW,0),V(.040f,.016f,.042f),.014f),PDARK); u(h,box(q-V(0,.086f*LW,0),V(.031f,.005f,.033f),.004f),ACC); return h; }
H leg(V p,int s){ H h{9,SKIN}; const Leg&l=L[s]; F d=cap(p,l.hip,l.knee,.112f*LW,.082f*LW); d=smin(d,cap(p,l.knee,l.ank,.080f*LW,.058f*LW),.03f); V cf=mix(l.knee,l.ank,.32f)+V(0,0,-.028f); B3 cb=frame(cf,V(0,-1,0),V(0,0,-1)); d=smin(d,ell(cb.in(p),V(.072f,.070f,.15f)*LW),.05f); u(h,d,SKIN); return h; }
H sock(V p,int s,int kind){ H h{9,SOCK}; const Leg&l=L[s]; F top=l.knee.y-(kind==2?.075f:.60f*SHN); F al=top-p.y; F so=leg(p,s).d-.013f; if(kind==1) so=min(so,cap(p,V(l.ank.x,top,0),l.ank,.073f*LW,.066f*LW)); so=smax(so,-al,.018f); so=smax(so,l.ank.y-.03f-p.y,.01f); int m=SOCK; if(al>.03f&&al<.055f) m=ACCK; if(kind==2&&al>.075f&&al<.095f) m=ACCK; so+=.0020f*sinf(al*260)*(al<.028f?1:0); u(h,so*.9f,m); return h; }
H shoeP(V p,int s){ H a=shoeD(FB[s].in(p)*(1/FS),s?1:-1); a.d*=FS; return a; }
F chest(V q,F o){ V t(q.x/1.36f,q.y,q.z-.01f); F d=cap(t,V(0,.10f,0),V(0,.52f,.0f),.176f*LW+o,.185f*LW+o); d=smin(d,ell(t-V(0,.46f,.03f),V(.19f,.18f,.19f)*LW+V(o,o,o)),.10f)*.85f; return d; }
F slope(V q,F d,F o){ return smax(d,(q.y-(.70f+o-.42f*fabsf(q.x)))*.8f,.10f); }
H trunkP(V p){ H h{9,SKIN}; V q=TB.in(p); F d=slope(q,trunk(q),-.012f); for(int s=0;s<2;s++) d=smin(d,cap(p,SK.sh[s],SK.sh[s]+SK.ad[s]*.06f,.084f*LW,.082f*LW),.07f); u(h,d,SKIN); return h; }
int pattern(V q,F al,bool side){ int b=0; F y=side?.27f-al:q.y; if(!side&&fabsf(q.y-.27f)<.030f) b|=1; F k=side?al:q.y+.03f; if(fabsf(fmodf(k+5,.105f)-.0525f)<.0175f) b|=2; if(side||q.y>.44f) b|=4; (void)y;
  if(q.z>.05f&&!side){ F x=q.x,v=q.y-.32f; auto in=[&](F x0,F y0,F x1,F y1){return (x1-x0)*(v-y0)-(y1-y0)*(x-x0)>0;}; bool up=v>-.012f&&v<.125f&&in(.075f,.125f,-.005f,.125f)&&in(-.005f,.125f,-.070f,-.012f)&&!in(.075f,.125f,.022f,-.012f); bool lo=v<=.018f&&v>-.150f&&!in(-.045f,-.150f,-.010f,.018f)&&in(-.045f,-.150f,.080f,.018f); if(up||lo) b|=8; }
  F di=q.z>0?q.x:-q.x; if(!side&&fabsf(di*.8f+q.y-.32f)<.050f) b|=16; return PART+b; }
// 0 tee, 1 tank, 2 long sleeve, 3 raincoat, 4 loose tee, 5 polo, 6 crop tank, 7 zip top, 8 hoodie, 9 vest
H topP(V p,int k){ H h{9,TOP}; V q=TB.in(p); const F loose[]={0,-.002f,-.002f,.022f,.030f,0,-.002f,0,.018f,.020f},low[]={-.055f,-.055f,-.055f,-.165f,-.130f,-.055f,.215f,-.055f,-.065f,-.050f},sl[]={.222f,0,.515f,.515f,.310f,.215f,0,.515f,.515f,0}; F o=loose[k]; bool bare_=k==1||k==6||k==9; bool lng=k==2||k==3||k==7||k==8;
  if(k==9) q.y+=0; F d=chest(q,o+(k==9?.013f*fabsf(sinf(q.y*25.f)):0)-(q.y<.05f&&k==3?.0f:0)); if(k==3) d-=.10f*max(0.f,-q.y+.02f); d=slope(q,d,o);
  F edge=9,al=0; bool side=false; F inn=9; for(int s=0;s<2;s++){ V sh=SK.sh[s],ax=SK.ad[s]; al=dot(p-sh,ax);
    if(!bare_){ F e=sl[k]; F c; if(lng){ F f=k==8||k==3?.012f:0; c=smin(cap(p,sh,SK.el[s],.110f*LW+f,.090f*LW+f),cap(p,SK.el[s],sh+ax*e,.090f*LW+f,.074f*LW+f*.6f),.03f); if(k==8||k==3) c+=.004f*sinf(al*60)*ss(.2f,.4f,al); } else c=cap(p,sh,sh+ax*e,.116f*LW+o*.8f,.116f*LW+o); F cut=al-e; c=smax(c,cut,.018f); d=smin(d,c,.09f); inn=min(inn,cap(p,sh+ax*(e-.045f),sh+ax*(e+.15f),lng?.058f*LW:.096f*LW+o*.8f,lng?.060f*LW:.100f*LW+o)); if(cap(p,sh,sh+ax*(e+.1f),.17f,.17f)<0){ edge=min(edge,-cut); if((s?q.x:-q.x)>.262f) side=true; } }
    else { F r=k==9?.112f:.120f; d=smax(d,-cap(p,sh+V(0,.03f,0)-ax*.02f,sh+ax*.35f,r,r+.03f),.025f); d=smax(d,(s?q.x:-q.x)-(k==9?.285f:.205f+.35f*max(0.f,.46f-q.y)),.03f); } }
  al=dot(p-SK.sh[q.x>0],SK.ad[q.x>0]);
  F bot=-(q.y-low[k]-.016f*cosf(q.x*9)); d=smax(d,bot,.02f); { V t(q.x/1.36f,q.y,q.z-.01f); F ib=max(cap(t,V(0,-.4f,0),V(0,.5f,0),.158f*LW+o,.158f*LW+o)*.85f,q.y-low[k]-.06f); d=max(d,-ib); } d=smax(d,-inn,.012f);
  bool coll=k==3||k==7||k==8||k==9; F r=k==1||k==6?.172f:.142f; V nc(q.x,(q.y-(k==1||k==6?.735f:.74f))*1.05f,q.z-.05f); F nk=len(nc)-r; if(coll){ V c(q.x,0,q.z-.015f); F rr=hypotf(q.x,q.z-.015f-.06f*(q.y-.7f)); F cl_=max(fabsf(rr-.140f)-.012f,fabsf(q.y-.70f)-(k==8?.055f:.085f))-.004f; if(k==9||k==3) cl_-=.004f; d=smax(d,-(hypotf(q.x,q.z-.015f)-.122f),.015f); d=smin(d,cl_,.03f); } else d=smax(d,-nk,.02f);
  int m=k==0||k==1||k==2||k==4||k==5?pattern(q,al,side):TOP; if(!coll&&nk<.026f) m=TOPD; if(!bare_&&edge<.030f) m=TOPD; if(q.y<low[k]+.012f&&k!=0) m=TOPD; if((k==1||k==6)){ for(int s=0;s<2;s++) if(cap(p,SK.sh[s]+V(0,.03f,0)-SK.ad[s]*.02f,SK.sh[s]+SK.ad[s]*.35f,.140f,.17f)<0) m=TOPD; }
  if(q.z>0&&(k==7||k==9||k==3||k==8)&&fabsf(q.x)<(k==3?.030f:.009f)&&k!=8) m=TOPD; if(k==9&&fabsf(q.y-.34f)<.05f&&fabsf(q.x)>.04f) m=TOPD; if(k==7&&side&&fabsf(q.z)<.018f) m=TRIM;
  if(k==8&&q.z>0){ F w=.13f+.07f*ss(.22f,.02f,q.y); F e=max(fabsf(q.x)-w,fabsf(q.y-.10f)-.085f); if(fabsf(e)<.007f) m=TOPD; }
  u(h,d*.92f,m);
  if(k==5){ F rr=hypotf(q.x,q.z-.02f),y=q.y-.665f-.25f*q.z*(q.z<0?-.4f:-.6f); F c=max(fabsf(rr-.148f-.25f*(.03f-y)*.5f)-.010f,fabsf(y)-.034f)-.006f; if(q.z>0) c=max(c,-(fabsf(q.x)-.020f-max(0.f,-y)*.8f)); u(h,c*.8f,TOPD); if(q.z>0&&fabsf(q.x)<.020f&&q.y>.42f&&h.d==d*.92f) h.m=TOPD; if(q.z>0) for(int i=0;i<2;i++){ F y0=.46f+.075f*i; V b(q.x,q.y-y0,chest(q,o+.004f)); u(h,ell(b,V(.013f,.013f,.010f)),WHITE); } }
  if(k==8||k==3){ F b=ell(q-V(0,.655f,-.165f),V(.215f,.115f,.135f)); b=smax(b,-ell(q-V(0,.735f,-.115f),V(.150f,.100f,.115f)),.03f); u(h,b*.85f,ell(q-V(0,.735f,-.115f),V(.158f,.108f,.123f))<0?TOPD:TOP); }
  if(k==8) for(int s=-1;s<=1;s+=2){ V a0(s*.050f,.625f,0),a1(s*.056f,.47f,0); a0.z=.175f;a1.z=.222f; u(h,cap(q,a0,a1,.009f,.009f),WHITE); u(h,cap(q,a1,a1+V(0,-.02f,0),.012f,.012f),TOPD); }
  if(k==3) for(int i=0;i<4;i++){ F y0=.52f-.165f*i; V b(q.x-.0f,q.y-y0,chest(q,o+.004f)-(.10f*max(0.f,-q.y+.02f))); if(q.z>0) u(h,ell(b,V(.018f,.018f,.012f)),WHITE); }
  if(k==7||k==9){ V b(0,k==7?.60f:.62f,0); F z=.19f+o; u(h,cap(q,V(0,b.y,z),V(0,b.y-.045f,z+.012f),.011f,.008f),WHITE); }
  return h; }
// 0 shorts, 1 tights, 2 joggers, 3 short shorts, 4 long shorts, 5 the tights below shorts, 6 short tights, 7 capri, 8 trousers, 9 skirt
H botP(V p,int k){ H h{9,BOT}; V q=p-SK.hip; bool tight=k==1||k==5||k==6||k==7; const F end[]={.258f,.800f,.775f,.170f,.400f,.800f,.270f,.590f,.815f,.25f}; F e=end[k]; int m=BOT;
  F d=ell(q-V(0,.03f,0),tight?V(.232f,.165f,.185f)*LW:V(.245f,.17f,.205f)*LW); if(k==5) d=9;
  if(k==9){ F an=atan2f(q.x,q.z),t=cl((.10f-q.y)/.36f); F r=hypotf(q.x/1.14f,q.z); F w=mix(.200f,.335f,t)+.013f*cosf(an*16)*t; F s=max(r-w,max(q.y-.115f,-(q.y+e+.006f*cosf(an*16)))); s=max(s,-max(r-w+.020f,q.y+e-.07f)); if(q.y<-e+.030f) m=BOTD; u(h,s*.75f,m); u(h,d,BOT); for(int s2=0;s2<2;s2++){ F l=smax(leg(p,s2).d-.009f,-(q.y+.19f),.01f); u(h,l,BOTD);} return h; }
  F mark=0; for(int s=0;s<2;s++){ F sg=s?1:-1; F dx=q.x-sg*.115f,t=-q.y; F c; F r=0; if(tight) c=leg(p,s).d-.011f; else { F g=t/e; if(k==0) r=mix(.150f,.165f,g); if(k==3) r=mix(.150f,.170f,g); if(k==4) r=mix(.150f,.150f,g); if(k==2) r=mix(.150f,.106f,ss(0.f,.9f,g))+.006f*sinf(t*48)*ss(.25f,.6f,t); if(k==8) r=mix(.150f,.112f,g); if(k==2){ F cu=ss(e-.075f,e-.045f,t); r=mix(r,.080f,cu); } r*=LW; F cz=k==8||k==2?.012f*ss(.40f,.6f,t):0; c=hypotf(dx,q.z+cz)-r; c=max(c,q.y-.10f); }
    F cut=t-e; c=smax(c,cut,.016f); if(!tight){ c=smax(c,-(sg*p.x)+.008f-.06f*(1-ss(.10f,.19f,t)),.03f); F ir=k==2?.066f:k==8?.092f:r-.022f; c=smax(c,-max(hypotf(dx,q.z)-ir,-(cut+.05f)),.012f); }
    if(c<.02f&&cut>-(k==2?.050f:.028f)) mark=1; F out=sg*dx; if(!tight&&k!=8&&c<.01f&&out>.09f&&fabsf(q.z)<.030f) mark=2; if(tight&&out>.02f&&fabsf(q.z+.01f)<.020f&&c<.01f) mark=2; if(k==8&&c<.01f&&fabsf(dx)<.006f&&q.z>0&&t>.15f) mark=2; d=s==0?smin(d,c,.05f):smin(d,c,mix(.035f,.006f,ss(.10f,.16f,t))); }
  if(mark>0) m=BOTD; if(k==5){ d=smax(d,q.y+.10f,.01f); m=BOTD; if(-q.y>e-.028f) m=PDARK; } u(h,d*.95f,m); return h; }
// 1 belt bag, 2 running vest, 3 backpack
H bagP(V p,int k){ H h{9,BAG}; V q=TB.in(p); F t=chest(q,0);
  if(k==1){ F b=max(fabsf(t-.034f)-.010f,fabsf(q.y-.02f)-.026f)-.004f; u(h,b*.8f,BAGD); V c=q-V(.02f,.012f,.268f); F bb=box(c,V(.155f,.080f,.055f),.045f); u(h,bb,BAG); u(h,cap(q,V(-.09f,.045f,.322f),V(.12f,.045f,.322f),.007f,.007f),BAGD); u(h,box(q-V(.135f,.030f,.324f),V(.012f,.024f,.008f),.006f),WHITE); return h; }
  F s=slope(q,t,0); F shell=fabsf(s-.030f)-.010f; F ax=fabsf(q.x);
  if(k==2){ F w=q.z>0?max(fabsf(ax-.125f)-.072f,-(q.y-.17f)):max(ax-.185f,-(q.y-.17f)); F d=max(shell,max(w,q.y-.70f))-.006f; d=smax(d,-(len(V(q.x,q.y-.74f,q.z-.03f))-.15f),.02f); int m=BAG; if(q.z>0&&fabsf(q.y-.40f)<.010f) m=BAGD; if(max(w,q.y-.70f)>-.016f) m=BAGD; u(h,d*.8f,m); for(F y:{.31f,.52f}){ F c=max(fabsf(s-.036f)-.007f,max(ax-.07f,fabsf(q.y-y)-.011f)); if(q.z>0) u(h,c*.8f,BAGD); }
    for(int i=-1;i<=1;i+=2){ V b(i*.130f,.30f,.248f); u(h,cap(q,b+V(0,-.05f,0),b+V(0,.09f,-.01f),.040f,.036f),WHITE); u(h,cap(q,b+V(0,.13f,-.013f),b+V(0,.155f,-.016f),.020f,.014f),ACC); } }
  if(k==3){ F w=max(fabsf(ax-.135f)-.030f,-(q.y-.12f)); F d=max(shell,max(w,q.y-.74f))-.005f; u(h,d*.8f,BAGD); V c=q-V(0,.36f,-.315f); F b=box(c,V(.205f,.285f,.120f),.085f); int m=BAG; if(fabsf(c.y-.12f)<.007f) m=BAGD; u(h,b,m); F f=box(c-V(0,-.12f,-.115f),V(.145f,.105f,.045f),.035f); u(h,f,fabsf(c.y+.055f)<.006f?BAGD:BAG); u(h,hypotf(hypotf(q.x,q.y-.655f)-.045f,q.z+.30f)-.012f,BAGD); u(h,box(c-V(0,.19f,-.118f),V(.045f,.018f,.008f),.006f),WHITE); }
  return h; }
H armbag(V p,int s){ H h{9,BAGD}; V sh=SK.sh[s],ax=SK.ad[s]; V o=sh+ax*.135f; F al=dot(p-o,ax),r=len(p-o-ax*al); F b=max(fabsf(r-.128f)-.007f,fabsf(al)-.026f)-.004f; u(h,b,BAGD); V n=SK.an[s]; V sd=cross(ax,n); V c=p-o-n*.142f; u(h,box(V(dot(c,sd),dot(c,ax),dot(c,n)),V(.058f,.088f,.020f),.014f),BAG); u(h,box(V(dot(c,sd),dot(c,ax),dot(c,n)-.018f),V(.045f,.070f,.006f),.005f),GLASS); return h; }
H bracelet(V p,int s){ H h{9,JEWEL}; V ax=SK.ad[s],o=SK.wr[s]-ax*.012f; F al=dot(p-o,ax),r=len(p-o-ax*al); F an=atan2f(dot(p-o,V(0,0,1)),dot(p-o,SK.an[s])); u(h,hypotf(r-.062f*LW,al)-(.012f+.003f*cosf(an*14)),JEWEL); return h; }
H necklace(V p){ H h{9,JEWEL}; V q=TB.in(p); F s=slope(q,chest(q,0),0)-.012f; F r=len(V(q.x*.95f,q.y-.735f,q.z-.03f))-.190f; u(h,hypotf(s,r)-.0095f,JEWEL); V c(0,.735f-.150f,.0f); if(q.z>0){ F y=q.y-.545f; u(h,ell(V(q.x,y,s),V(.030f,.036f,.014f)),JEWEL);} return h; }
H wire(V p,bool cup){ H h{9,PDARK}; F d=9; for(int s=0;s<2;s++){ F k=s?1:-1; V a=HB.out(V(k*(cup?.50f:.405f),cup?-.17f:-.17f,.0f)*HS),b=TB.out(V(k*.10f,.52f,.255f)),c=TB.out(V(0,.36f,.262f)); d=min(d,min(cap(p,a,b,.0085f,.0085f),cap(p,b,c,.0085f,.0085f))); } V c=TB.out(V(0,.36f,.262f)),e=TB.out(V(.13f,.02f,.262f)); d=min(d,cap(p,c,e,.0085f,.0085f)); u(h,d,PDARK); u(h,ell(p-c,V(.018f,.022f,.014f)),PHONE); u(h,box(p-e-V(0,-.03f,0),V(.045f,.070f,.012f),.010f),PDARK); return h; }

struct Part{ const char*name; H(*f)(V); V lo,hi; F step; int kind; }; // kind: how it follows the bones
enum{K_EYES=100,K_HEAD=0,K_NECK,K_TOP,K_ARM0,K_ARM1,K_HAND0,K_HAND1,K_FORE0,K_FORE1,K_LEG0,K_LEG1,K_BOT,K_FOOT0,K_FOOT1,K_TAIL,K_SKIRT,K_WIRE,K_COAT};
// the body without clothes, for the soft shade in the corners
F bare(V p){ F d=min(headPart(p,P_SKIN).d,neck(p).d); V q=TB.in(p); d=min(d,trunk(q)); for(int s=0;s<2;s++){ d=min(d,min(arm(p,s).d,leg(p,s).d)); d=min(d,ell(FB[s].in(p)*(1/FS)-V(0,.15f,0),V(.16f,.16f,.5f))*FS); } return d; }
struct Wt{int b[4];F w[4];};
void add(Wt&o,int b,F w){ if(w<=.004f) return; for(int i=0;i<4;i++) if(o.w[i]>0&&o.b[i]==b){o.w[i]+=w;return;} int k=0; for(int i=1;i<4;i++) if(o.w[i]<o.w[k]) k=i; if(w>o.w[k]){o.b[k]=b;o.w[k]=w;} }
// from bone a over the half turned one to bone b
void bend(Wt&o,int a,int half,int b,F t,F w){ if(t<.5f){ add(o,a,(1-2*t)*w); add(o,half,2*t*w);} else { add(o,half,(2-2*t)*w); add(o,b,(2*t-1)*w);} }
Wt weigh(V p,int kind){ Wt o{{0,0,0,0},{0,0,0,0}}; V q=TB.in(p);
  auto body=[&](F w){ F t=ss(-.02f,.22f,q.y); add(o,HIP,(1-t)*w); add(o,TORSO,t*w); };
  auto legw=[&](int s,F w){ F t=SK.lh[s].y-p.y; F k=ss(-.09f,.15f,t); F kt=(SK.kn[s].y-p.y); if(k<1) bend(o,HIP,HIPH+s,THIGH+s,k,w); else { F t2=ss(-.085f,.085f,kt); bend(o,THIGH+s,KNEE+s,SHIN+s,t2,w);} };
  auto low=[&](F w){ F t=ss(-.03f,-.17f,q.y)*.7f; F x=ss(-.12f,.12f,q.x); body((1-t)*w); add(o,HIPH,t*(1-x)*w); add(o,HIPH+1,t*x*w); };
  switch(kind){
    case K_TAIL: { V z=HB.in(p)*(1/HS); F t=ss(.02f,.14f,len(V(fabsf(z.x)>.3f?0:z.x,z.y-.12f,z.z+.38f))-.05f); if(fabsf(z.x)>.3f) t=ss(-.12f,-.35f,z.y); else if(z.z>-.36f) t=0; add(o,HEADB,1-t); add(o,TAIL,t);} break;
    case K_SKIRT: { F t=ss(.08f,-.20f,p.y-SK.hip.y); F x=ss(-.16f,.16f,q.x); add(o,HIP,1-t); add(o,HIPH,t*(1-x)*.6f); add(o,HIPH+1,t*x*.6f); add(o,THIGH,t*(1-x)*.4f); add(o,THIGH+1,t*x*.4f);} break;
    case K_WIRE: { F t=ss(.50f,.95f,q.y); add(o,HEADB,t); body(1-t);} break;
    case K_HEAD: add(o,HEADB,1); break; case K_EYES: add(o,EYES,1); break;
    case K_NECK: { F t=ss(.66f,.84f,q.y); add(o,TORSO,1-t); add(o,HEADB,t); } break;
    case K_COAT: case K_TOP: { F tr=trunk(q); int s=q.x>0; F ar=cap(p,SK.sh[s],SK.wr[s],.09f,.09f); F al=dot(p-SK.sh[s],SK.ad[s]); F t=ss(-.075f,.075f,tr-ar)*ss(-.11f,.10f,al); if(t<=0) { if(kind==K_COAT) low(1); else body(1); } else if(t<.5f){ body(1-2*t); add(o,SHO+s,2*t);} else { add(o,SHO+s,2-2*t); bend(o,UPARM+s,ELBOW+s,FORE+s,ss(-.07f,.07f,al-UP),2*t-1);} } break;
    case K_ARM0: case K_ARM1: { int s=kind-K_ARM0; F al=dot(p-SK.sh[s],SK.ad[s]); F t=ss(-.10f,.09f,al); if(t<1) bend(o,TORSO,SHO+s,UPARM+s,t,1); else { F k=ss(-.07f,.07f,al-UP); bend(o,UPARM+s,ELBOW+s,FORE+s,k,1);} } break;
    case K_HAND0: case K_HAND1: { int s=kind-K_HAND0; F al=dot(p-SK.wr[s],SK.ad[s]); F t=ss(-.035f,.03f,al); add(o,FORE+s,1-t); add(o,HAND+s,t);} break;
    case K_FORE0: case K_FORE1: add(o,FORE+kind-K_FORE0,1); break;
    case K_LEG0: case K_LEG1: legw(kind-K_LEG0,1); break;
    case K_BOT: { F w=mix(.05f,.003f,ss(.03f,.12f,SK.hip.y-p.y)); F t=ss(-w,w,q.x); legw(0,1-t); legw(1,t);} break;
    case K_FOOT0: case K_FOOT1: add(o,FOOT+kind-K_FOOT0,1); break; }
  F sum=0; for(F w:o.w) sum+=w; for(F&w:o.w) w/=sum; return o; }
const V hl(-.80f,1.50f,-.95f),hh(.80f,3.10f,.98f);
#define P(...) [](V p){ __VA_ARGS__; }
#define HP(X) [](V p){ return inHead(p,[](V p){ return X; }); }
#define SIDES(name,call,l,h,step,kind) {name "0",[](V p){int s=0; return call;},V(-h.x,l.y,l.z),V(-l.x,h.y,h.z),step,kind##0},{name "1",[](V p){int s=1; return call;},l,h,step,kind##1}
#define HAIRS(K,st,kind) {"hair" #K,HP(hairD(p,K,false)),hl,hh,st,kind},{"hair" #K "u",HP(hairD(p,K,true)),hl,hh,st,kind}
#define TOPS(K,kind) {"top" #K,P(return topP(p,K)),V(-.86f,.80f,-.36f),V(.86f,1.98f,.36f),.0105f,kind}
#define BOTS(K,kind) {"bot" #K,P(return botP(p,K)),V(-.46f,.10f,-.42f),V(.46f,1.25f,.42f),.0105f,kind}
#define HATS(K,st) {"hat" #K,HP(hatD(p,K)),hl,hh,st,K_HEAD}
vector<Part> parts(){ V ll(-.05f,.06f,-.19f),lm(.32f,1.20f,.19f),ls(.32f,.42f,.19f),lt(.32f,.64f,.19f),al(.13f,1.0f,-.15f),am(.88f,1.80f,.15f),sl(-.02f,-.07f,-.20f),sm(.25f,.48f,.42f),fl(.55f,.80f,-.18f),fm(1.02f,1.3f,.18f); return {
  {"head0",P(brow_=.75f; return headPart(p,P_SKIN)),V(-.55f,1.70f,-.55f),V(.55f,2.85f,.60f),.0100f,K_HEAD},
  {"head1",P(brow_=1.30f; return headPart(p,P_SKIN)),V(-.55f,1.70f,-.55f),V(.55f,2.85f,.60f),.0100f,K_HEAD},
  {"head2",P(brow_=1; return headPart(p,P_SKIN)),V(-.55f,1.70f,-.55f),V(.55f,2.85f,.60f),.0100f,K_HEAD},
  {"eyes0",P(look_=.012f; return headPart(p,P_EYES)),V(-.30f,1.95f,.15f),V(.30f,2.52f,.56f),.0055f,K_EYES},
  {"eyes1",P(look_=-.052f; return headPart(p,P_EYES)),V(-.30f,1.95f,.15f),V(.30f,2.52f,.56f),.0055f,K_EYES},
  {"eyes2",P(look_=.076f; return headPart(p,P_EYES)),V(-.30f,1.95f,.15f),V(.30f,2.52f,.56f),.0055f,K_EYES},
  {"lash",HP(lashD(p)),V(-.36f,2.15f,.25f),V(.36f,2.50f,.50f),.0045f,K_HEAD},
  HAIRS(1,.012f,K_HEAD),HAIRS(2,.013f,K_TAIL),HAIRS(3,.012f,K_TAIL),HAIRS(4,.012f,K_HEAD),HAIRS(5,.015f,K_HEAD),HAIRS(6,.013f,K_HEAD),HAIRS(7,.012f,K_TAIL),
  {"beard1",HP(beardD(p,1)),V(-.50f,1.35f,-.1f),V(.50f,2.35f,.60f),.0095f,K_HEAD},
  {"beard2",HP(beardD(p,2)),V(-.25f,1.90f,.2f),V(.25f,2.25f,.60f),.0060f,K_HEAD},
  {"beard3",HP(beardD(p,3)),V(-.50f,1.70f,-.1f),V(.50f,2.35f,.60f),.0095f,K_HEAD},
  HATS(1,.0105f),HATS(2,.0110f),HATS(3,.0110f),HATS(4,.0125f),HATS(5,.0105f),HATS(6,.0105f),HATS(7,.0110f),HATS(8,.0110f),HATS(9,.0100f),
  {"phone0",P(hat=0;phone=1;return headPart(p,P_PHONE)),V(-.75f,1.95f,-.30f),V(.75f,3.05f,.25f),.0090f,K_HEAD},
  {"phone0u",P(hat=1;phone=1;return headPart(p,P_PHONE)),V(-.75f,1.95f,-.30f),V(.75f,3.05f,.25f),.0090f,K_HEAD},
  {"phone1",P(hat=0;phone=2;return headPart(p,P_PHONE)),V(-.60f,1.95f,-.15f),V(.60f,2.40f,.25f),.0060f,K_HEAD},
  {"phone3",P(hat=0;phone=3;return headPart(p,P_PHONE)),V(-.60f,1.95f,-.25f),V(.60f,2.45f,.25f),.0060f,K_HEAD},
  {"phone4",P(hat=0;phone=4;return headPart(p,P_PHONE)),V(-.60f,1.70f,-.75f),V(.60f,2.50f,.40f),.0075f,K_HEAD},
  {"phone5",P(hat=0;phone=5;return headPart(p,P_PHONE)),V(-.60f,1.85f,-.75f),V(.60f,2.50f,.25f),.0075f,K_HEAD},
  {"wire0",P(return wire(p,true)),V(-.68f,.92f,-.10f),V(.68f,2.20f,.40f),.0060f,K_WIRE},{"wire1",P(return wire(p,false)),V(-.68f,.92f,-.10f),V(.68f,2.20f,.40f),.0060f,K_WIRE},
  {"glass1",HP(glassD(p,1)),V(-.55f,2.05f,-.25f),V(.55f,2.50f,.60f),.0065f,K_HEAD},{"glass2",HP(glassD(p,2)),V(-.55f,2.05f,-.25f),V(.55f,2.50f,.60f),.0065f,K_HEAD},{"glass3",HP(glassD(p,3)),V(-.55f,2.05f,-.25f),V(.55f,2.50f,.60f),.0060f,K_HEAD},
  {"ring",HP(ringD(p)),V(-.52f,1.95f,-.08f),V(.52f,2.20f,.12f),.0045f,K_HEAD},
  {"neck",neck,V(-.2f,1.45f,-.2f),V(.2f,2.15f,.2f),.014f,K_NECK},
  {"trunk",trunkP,V(-.50f,.95f,-.30f),V(.50f,1.90f,.32f),.014f,K_TOP},
  TOPS(0,K_TOP),TOPS(1,K_TOP),TOPS(2,K_TOP),TOPS(3,K_COAT),TOPS(4,K_TOP),TOPS(5,K_TOP),TOPS(6,K_TOP),TOPS(7,K_TOP),TOPS(8,K_TOP),TOPS(9,K_TOP),
  SIDES("arm",arm(p,s),al,am,.0110f,K_ARM),
  SIDES("fist",hand(p,s,0),fl,fm,.0065f,K_HAND),
  {"sign0",P(return hand(p,0,1)),V(-1.05f,.80f,-.18f),V(-.55f,1.3f,.18f),.0065f,K_HAND0},
  {"watch",P(return watch(p,0)),V(-.80f,1.05f,-.12f),V(-.55f,1.35f,.12f),.0050f,K_FORE0},
  {"brac",P(return bracelet(p,0)),V(-.85f,1.0f,-.12f),V(-.55f,1.30f,.12f),.0045f,K_FORE0},
  {"neckl",necklace,V(-.28f,1.45f,-.28f),V(.28f,1.90f,.35f),.0055f,K_TOP},
  {"bag1",P(return bagP(p,1)),V(-.40f,.95f,-.32f),V(.40f,1.25f,.42f),.0085f,K_TOP},{"bag2",P(return bagP(p,2)),V(-.35f,1.15f,-.32f),V(.35f,1.95f,.42f),.0085f,K_TOP},{"bag3",P(return bagP(p,3)),V(-.35f,1.05f,-.60f),V(.35f,1.95f,.40f),.0095f,K_TOP},
  {"bag4",P(return armbag(p,0)),V(-.75f,1.25f,-.22f),V(-.20f,1.80f,.22f),.0065f,K_ARM0},
  SIDES("leg",leg(p,s),ll,lm,.0120f,K_LEG),
  SIDES("sock1",sock(p,s,1),ll,ls,.0070f,K_LEG),SIDES("sock2",sock(p,s,2),ll,lt,.0080f,K_LEG),
  BOTS(0,K_BOT),BOTS(1,K_BOT),BOTS(2,K_BOT),BOTS(3,K_BOT),BOTS(4,K_BOT),BOTS(5,K_BOT),BOTS(6,K_BOT),BOTS(7,K_BOT),BOTS(8,K_BOT),BOTS(9,K_SKIRT),
  SIDES("shoe0",(shoe=0,shoeP(p,s)),sl,sm,.0055f,K_FOOT),SIDES("shoe1",(shoe=1,shoeP(p,s)),sl,sm,.0055f,K_FOOT),SIDES("shoe2",(shoe=2,shoeP(p,s)),sl,sm,.0055f,K_FOOT),
}; }
#undef P
