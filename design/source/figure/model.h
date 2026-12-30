// The figure cut into parts that can be worn, all in one pose with the arms out.
#pragma once
#include "shapes.h"
enum Bone{HIP,TORSO,HEADB,UPARM,ELBOW=5,FORE=7,HAND=9,THIGH=11,KNEE=13,SHIN=15,FOOT=17,HIPH=19,SHO=21,EYES=23,BONES=24};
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
H neck(V p){ H h{9,SKIN}; V q=TB.in(p); u(h,cap(q,V(0,.50f,0),V(0,.92f,.03f),.108f,.104f),SKIN); return h; }
// the bare upper body, for tops that show it and for soft shade on it
F trunk(V q){ V t(q.x/1.36f,q.y,q.z-.01f); F d=cap(t,V(0,.10f,0),V(0,.52f,.0f),.165f*LW,.174f*LW); d=smin(d,ell(t-V(0,.46f,.03f),V(.178f,.168f,.178f)*LW),.10f); return d*.85f; }
H arm(V p,int s){ H h{9,SKIN}; F d=smin(cap(p,SK.sh[s],SK.el[s],.082f*LW,.066f*LW),cap(p,SK.el[s],SK.wr[s],.070f*LW,.050f*LW),.03f); u(h,d,SKIN); return h; }
H hand(V p,int s,int shape){ Arm a=R[s]; a.hand=shape; H h=handD(a,s?-1:1,p); F d=smin(h.d,cap(p,SK.el[s]+SK.ad[s]*.27f,SK.wr[s],.050f*LW,.050f*LW),.02f); h.d=d; h.m=SKIN; return h; }
H watch(V p,int s){ H h{9,BLACK}; V ax=SK.ad[s],o=SK.wr[s]-ax*.055f; F al=dot(p-o,ax),r=len(p-o-ax*al); F st=hypotf(max(fabsf(al)-.022f,0.f),max(fabsf(r-.060f*LW)-.004f,0.f))-.008f; u(h,st,BLACK); B3 b=frame(o,ax,SK.an[s]); V q=b.in(p); u(h,box(q-V(0,.072f*LW,0),V(.040f,.016f,.042f),.014f),PDARK); u(h,box(q-V(0,.086f*LW,0),V(.031f,.005f,.033f),.004f),ACC); return h; }
H leg(V p,int s){ H h{9,SKIN}; const Leg&l=L[s]; F d=cap(p,l.hip,l.knee,.112f*LW,.082f*LW); d=smin(d,cap(p,l.knee,l.ank,.080f*LW,.058f*LW),.03f); V cf=mix(l.knee,l.ank,.32f)+V(0,0,-.028f); B3 cb=frame(cf,V(0,-1,0),V(0,0,-1)); d=smin(d,ell(cb.in(p),V(.072f,.070f,.15f)*LW),.05f); u(h,d,SKIN); return h; }
H sock(V p,int s){ H h{9,SOCK}; const Leg&l=L[s]; V s1=mix(l.knee,l.ank,.62f); F al=dot(p-s1,V(0,-1,0)); F so=cap(p,s1,l.ank,.073f*LW,.066f*LW); so=smax(so,-al,.02f); int m=SOCK; if(al>.03f&&al<.055f) m=ACC; so+=.0022f*sinf(al*260)*(al<.028f?1:0); u(h,so,m); return h; }
H shoeP(V p,int s){ H a=shoeD(FB[s].in(p)*(1/FS),s?1:-1); a.d*=FS; return a; }
H tee(V p){ H h{9,TOP}; V q=TB.in(p); V t(q.x/1.36f,q.y,q.z-.01f); F d=cap(t,V(0,.10f,0),V(0,.52f,.0f),.176f*LW,.185f*LW); d=smin(d,ell(t-V(0,.46f,.03f),V(.19f,.18f,.19f)*LW),.10f); d*=.85f; F shd=q.y-(.70f-.42f*fabsf(q.x)); d=smax(d,shd*.8f,.10f);
  int edge=0; F inn=9; for(int s=0;s<2;s++){ V sh=SK.sh[s],m=mix(sh,SK.el[s],.74f); F sl=cap(p,sh,m,.116f*LW,.116f*LW); F cut=dot(p-m,SK.ad[s]); sl=smax(sl,cut,.018f); d=smin(d,sl,.09f); inn=min(inn,cap(p,m-SK.ad[s]*.05f,m+SK.ad[s]*.2f,.096f*LW,.100f*LW)); if(cap(p,sh,m+SK.ad[s]*.1f,.15f,.15f)<0&&cut>-.030f) edge=1; }
  F bot=-(q.y+.055f-.02f*cosf(q.x*9)); d=smax(d,bot,.02f); F ib=max(cap(t,V(0,-.2f,0),V(0,.0f,0),.158f*LW,.158f*LW)*.85f,q.y-.02f); d=max(d,-ib); d=smax(d,-inn,.012f);
  F nk=len(V(q.x,(q.y-.74f)*1.05f,q.z-.05f))-.142f; F dd=smax(d,-nk,.02f); int m=TOP; if(fabsf(q.y-.27f)<.030f&&fabsf(q.x)<.265f) m=TRIM; if(nk<.026f||edge) m=99; u(h,dd,m); return h; }
H shorts(V p){ H h{9,BOT}; V q2=p-SK.hip; F d=ell(q2-V(0,.03f,0),V(.245f,.17f,.205f)*LW); int m=BOT; F cutm=-9; for(int s=0;s<2;s++){ V k=mix(L[s].hip,L[s].knee,.60f); V ax(0,-1,0); F c=cap(p,L[s].hip,k,.150f*LW,.165f*LW); F cut=dot(p-k,ax); c=smax(c,cut,.018f); F inn=cap(p,L[s].hip,k+ax*.1f,.125f*LW,.140f*LW); c=smax(c,-(s?1:-1)*p.x+.008f-.05f*(1-ss(.10f,.19f,SK.hip.y-p.y)),.03f); c=smax(c,-max(inn,-(cut+.05f)),.012f); if(c<.02f&&cut>-.030f) cutm=1; V sd=p-L[s].hip; F out=(s?1:-1)*sd.x; if(c<.01f&&out>.095f&&fabsf(sd.z)<.032f) cutm=2; d=s==0?smin(d,c,.05f):smin(d,c,mix(.035f,.006f,ss(.10f,.16f,SK.hip.y-p.y)));} if(cutm>0) m=98; u(h,d,m); return h; }

struct Part{ const char*name; H(*f)(V); V lo,hi; F step; int kind; }; // kind: how it follows the bones
enum{K_EYES=100,K_HEAD=0,K_NECK,K_TOP,K_ARM0,K_ARM1,K_HAND0,K_HAND1,K_FORE0,K_FORE1,K_LEG0,K_LEG1,K_BOT,K_FOOT0,K_FOOT1};
// the body without clothes, for the soft shade in the corners
F bare(V p){ F d=min(headPart(p,P_SKIN).d,neck(p).d); V q=TB.in(p); d=min(d,trunk(q)); for(int s=0;s<2;s++){ d=min(d,min(arm(p,s).d,leg(p,s).d)); d=min(d,ell(FB[s].in(p)*(1/FS)-V(0,.15f,0),V(.16f,.16f,.5f))*FS); } return d; }
struct Wt{int b[4];F w[4];};
void add(Wt&o,int b,F w){ if(w<=.004f) return; for(int i=0;i<4;i++) if(o.w[i]>0&&o.b[i]==b){o.w[i]+=w;return;} int k=0; for(int i=1;i<4;i++) if(o.w[i]<o.w[k]) k=i; if(w>o.w[k]){o.b[k]=b;o.w[k]=w;} }
// from bone a over the half turned one to bone b
void bend(Wt&o,int a,int half,int b,F t,F w){ if(t<.5f){ add(o,a,(1-2*t)*w); add(o,half,2*t*w);} else { add(o,half,(2-2*t)*w); add(o,b,(2*t-1)*w);} }
Wt weigh(V p,int kind){ Wt o{{0,0,0,0},{0,0,0,0}}; V q=TB.in(p);
  auto body=[&](F w){ F t=ss(-.02f,.22f,q.y); add(o,HIP,(1-t)*w); add(o,TORSO,t*w); };
  auto legw=[&](int s,F w){ F t=SK.lh[s].y-p.y; F k=ss(-.09f,.15f,t); F kt=(SK.kn[s].y-p.y); if(k<1) bend(o,HIP,HIPH+s,THIGH+s,k,w); else { F t2=ss(-.085f,.085f,kt); bend(o,THIGH+s,KNEE+s,SHIN+s,t2,w);} };
  switch(kind){
    case K_HEAD: add(o,HEADB,1); break; case K_EYES: add(o,EYES,1); break;
    case K_NECK: { F t=ss(.66f,.84f,q.y); add(o,TORSO,1-t); add(o,HEADB,t); } break;
    case K_TOP: { F tr=trunk(q); int s=q.x>0; F ar=cap(p,SK.sh[s],SK.wr[s],.09f,.09f); F al=dot(p-SK.sh[s],SK.ad[s]); F t=ss(-.075f,.075f,tr-ar)*ss(-.11f,.10f,al); if(t<=0) body(1); else if(t<.5f){ body(1-2*t); add(o,SHO+s,2*t);} else { add(o,SHO+s,2-2*t); add(o,UPARM+s,2*t-1);} } break;
    case K_ARM0: case K_ARM1: { int s=kind-K_ARM0; F al=dot(p-SK.sh[s],SK.ad[s]); F t=ss(-.10f,.09f,al); if(t<1) bend(o,TORSO,SHO+s,UPARM+s,t,1); else { F k=ss(-.07f,.07f,al-UP); bend(o,UPARM+s,ELBOW+s,FORE+s,k,1);} } break;
    case K_HAND0: case K_HAND1: { int s=kind-K_HAND0; F al=dot(p-SK.wr[s],SK.ad[s]); F t=ss(-.035f,.03f,al); add(o,FORE+s,1-t); add(o,HAND+s,t);} break;
    case K_FORE0: case K_FORE1: add(o,FORE+kind-K_FORE0,1); break;
    case K_LEG0: case K_LEG1: legw(kind-K_LEG0,1); break;
    case K_BOT: { F t=ss(-.05f,.05f,q.x); legw(0,1-t); legw(1,t);} break;
    case K_FOOT0: case K_FOOT1: add(o,FOOT+kind-K_FOOT0,1); break; }
  F sum=0; for(F w:o.w) sum+=w; for(F&w:o.w) w/=sum; return o; }
V hl(-.62f,1.55f,-.80f),hh(.62f,3.05f,.95f);
vector<Part> parts(){ return {
  {"head",[](V p){return headPart(p,P_SKIN);},V(-.55f,1.70f,-.55f),V(.55f,2.85f,.60f),.0105f,K_HEAD},
  {"eyes0",[](V p){look_=.012f;return headPart(p,P_EYES);},V(-.30f,1.95f,.15f),V(.30f,2.52f,.56f),.0055f,K_EYES},
  {"eyes1",[](V p){look_=-.052f;return headPart(p,P_EYES);},V(-.30f,1.95f,.15f),V(.30f,2.52f,.56f),.0055f,K_EYES},
  {"hair1c",[](V p){hat=1;hairt=0;return headPart(p,P_HAIR);},V(-.55f,1.70f,-.60f),V(.55f,2.95f,.60f),.013f,K_HEAD},
  {"hat1",[](V p){hat=1;return headPart(p,P_HAT);},V(-.60f,2.2f,-.62f),V(.60f,3.0f,.98f),.0105f,K_HEAD},
  {"phone0c",[](V p){hat=1;phone=1;return headPart(p,P_PHONE);},V(-.75f,1.95f,-.30f),V(.75f,3.05f,.25f),.009f,K_HEAD},
  {"neck",neck,V(-.2f,1.45f,-.2f),V(.2f,2.15f,.2f),.014f,K_NECK},
  {"top0",tee,V(-.65f,.95f,-.30f),V(.65f,1.90f,.32f),.011f,K_TOP},
  {"arm0",[](V p){return arm(p,0);},V(-.85f,1.0f,-.15f),V(-.15f,1.75f,.15f),.011f,K_ARM0},
  {"arm1",[](V p){return arm(p,1);},V(.15f,1.0f,-.15f),V(.85f,1.75f,.15f),.011f,K_ARM1},
  {"fist0",[](V p){return hand(p,0,0);},V(-1.0f,.85f,-.18f),V(-.55f,1.3f,.18f),.0065f,K_HAND0},
  {"fist1",[](V p){return hand(p,1,0);},V(.55f,.85f,-.18f),V(1.0f,1.3f,.18f),.0065f,K_HAND1},
  {"sign0",[](V p){return hand(p,0,1);},V(-1.05f,.80f,-.18f),V(-.55f,1.3f,.18f),.0065f,K_HAND0},
  {"watch",[](V p){return watch(p,0);},V(-.80f,1.05f,-.12f),V(-.55f,1.35f,.12f),.005f,K_FORE0},
  {"leg0",[](V p){return leg(p,0);},V(-.27f,.10f,-.16f),V(.03f,1.17f,.16f),.012f,K_LEG0},
  {"leg1",[](V p){return leg(p,1);},V(-.03f,.10f,-.16f),V(.27f,1.17f,.16f),.012f,K_LEG1},
  {"sock10",[](V p){return sock(p,0);},V(-.22f,.07f,-.1f),V(-.01f,.36f,.1f),.007f,K_LEG0},
  {"sock11",[](V p){return sock(p,1);},V(.01f,.07f,-.1f),V(.22f,.36f,.1f),.007f,K_LEG1},
  {"bot0",shorts,V(-.32f,.72f,-.25f),V(.32f,1.25f,.25f),.0105f,K_BOT},
  {"shoe00",[](V p){shoe=0;return shoeP(p,0);},V(-.25f,-.02f,-.18f),V(.02f,.32f,.42f),.0052f,K_FOOT0},
  {"shoe01",[](V p){shoe=0;return shoeP(p,1);},V(-.02f,-.02f,-.18f),V(.25f,.32f,.42f),.0052f,K_FOOT1},
}; }
