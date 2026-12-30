// Draws the figure with the engine, once for each line "pose(0 selfie,1 run) yaw parts,..." of the jobs.
// usage: show figure.bin jobs.txt palettes.bin out.rgba w h
#include <filament/Engine.h>
#include <filament/Renderer.h>
#include <filament/Scene.h>
#include <filament/View.h>
#include <filament/Viewport.h>
#include <filament/Camera.h>
#include <filament/Material.h>
#include <filament/MaterialInstance.h>
#include <filament/RenderableManager.h>
#include <filament/LightManager.h>
#include <filament/VertexBuffer.h>
#include <filament/IndexBuffer.h>
#include <filament/SwapChain.h>
#include <filament/ColorGrading.h>
#include <filament/ToneMapper.h>
#include <filament/Skybox.h>
#include <utils/EntityManager.h>
#include <math/mat4.h>
#include <math/quat.h>
#include <fstream>
#include <sstream>
#include <iostream>
#include <unistd.h>
#include <backend/PixelBufferDescriptor.h>
#include "model.h"
using namespace filament; using namespace filament::math; using utils::EntityManager;
vector<char> file(const char*n){ ifstream f(n,ios::binary); return vector<char>((istreambuf_iterator<char>(f)),{}); }
float3 f3(V a){return {a.x,a.y,a.z};}
mat3f axes(V z,V y){ B3 b=frame(V(),z,y); return mat3f{f3(b.x),f3(b.y),f3(b.z)}; }
mat4f place(mat3f r,V to,V from,float s=1){ return mat4f::translation(f3(to))*mat4f(r)*mat4f::scaling(s)*mat4f::translation(-f3(from)); }
mat3f half_(mat3f a,mat3f b){ return mat3f(slerp(a.toQuaternion(),b.toQuaternion(),.5f)); }
struct Posed{ V hip; mat3f HR,TR,HEAD; V hd; V sh[2],el[2],wr[2],dir[2],nor[2]; V lh[2],kn[2],ak[2]; V ff[2],fu[2]; float reach[2]={1,1}; float tail=0; };
void bones(const Posed&p,mat4f*M){ mat3f I; auto B=[&](V z,V y){return transpose(axes(z,y));}; V tb0=SK.hip;
  M[HIP]=place(p.HR,p.hip,SK.hip); M[TORSO]=place(p.TR,p.hip,SK.hip); V neck0=TB.out(V(0,.745f,.02f)); float3 nk=(M[TORSO]*float4(f3(neck0),1)).xyz; V N(nk.x,nk.y,nk.z); M[HEADB]=place(p.HEAD,N,neck0); M[EYES]=M[HEADB]; M[TAIL]=M[HEADB]*mat4f::translation(f3(HB.out(V(0,.12f,-.38f)*HS)))*mat4f::rotation(p.tail,float3{1,0,0})*mat4f::translation(-f3(HB.out(V(0,.12f,-.38f)*HS)));
  for(int s=0;s<2;s++){ V pole=SK.an[s]; auto seg=[&](V d,V n){ return axes(d,n)*B(SK.ad[s],pole); }; V u=nrm(p.el[s]-p.sh[s]),f=nrm(p.wr[s]-p.el[s]); V n=nrm(cross(cross(u,f),u)); if(len(cross(u,f))<.05f) n=p.nor[s];
    // the back of the elbow keeps to one side, so nothing twists
    V hinge=nrm(cross(f,u)); mat3f ru=seg(u,-n),rf=seg(f,nrm(cross(hinge,f))*1.f); { V a=nrm(cross(u,hinge)); ru=seg(u,a); V b=nrm(p.nor[s]-f*dot(p.nor[s],f)); rf=seg(f,b);} mat3f rh=seg(p.dir[s],p.nor[s]);
    M[UPARM+s]=place(ru,p.sh[s],SK.sh[s]); M[SHO+s]=place(half_(p.TR,ru),p.sh[s],SK.sh[s]); M[FORE+s]=place(rf,p.el[s],SK.el[s]); M[ELBOW+s]=place(half_(ru,rf),p.el[s],SK.el[s]); M[HAND+s]=place(rh,p.wr[s],SK.wr[s]); if(p.reach[s]!=1){ mat3f ax=axes(SK.ad[s],pole); mat3f st=ax*mat3f(float3{1,1,p.reach[s]})*transpose(ax); M[FORE+s]=mat4f::translation(f3(p.el[s]))*mat4f(rf*st)*mat4f::translation(-f3(SK.el[s])); }
    V t=nrm(p.kn[s]-p.lh[s]),c=nrm(p.ak[s]-p.kn[s]); V side=nrm(cross(t,c)); if(len(cross(t,c))<.05f) side=V(1,0,0); if(side.x<0) side=-side; auto lg=[&](V d){ return axes(d,nrm(cross(side,d)))*B(V(0,-1,0),nrm(cross(V(1,0,0),V(0,-1,0)))); }; mat3f a=lg(t),b=lg(c);
    M[THIGH+s]=place(a,p.lh[s],SK.lh[s]); M[HIPH+s]=place(half_(p.HR,a),p.lh[s],SK.lh[s]); M[SHIN+s]=place(b,p.kn[s],SK.kn[s]); M[KNEE+s]=place(half_(a,b),p.kn[s],SK.kn[s]); M[FOOT+s]=place(axes(p.ff[s],p.fu[s]),p.ak[s],SK.ak[s]); }
}
Posed pose(int kind){ Posed p; V hip=SK.hip; B3 T;
  if(kind==0){ for(int s=0;s<2;s++){F k=s?1:-1; p.lh[s]=hip+V(k*.115f,0,0); p.ak[s]=V(k*.165f,AH+.004f,s?.0f:.05f); p.kn[s]=(p.lh[s]+p.ak[s])*.5f+V(k*.012f,.0f,.035f); p.ff[s]=V(k*.34f,0,1); p.fu[s]=V(0,1,0);} T=frame(hip+V(0,.06f,0),V(.03f,-.02f,1),V(.02f,1,0)); auto t=[&](V a){return T.out(a);};
    p.sh[0]=t(V(-.2805f,.52f,0));p.el[0]=t(V(-.43f,.27f,.06f));p.wr[0]=t(V(-.52f,.55f,.20f));p.dir[0]=nrm(V(-.10f,1,.10f));p.nor[0]=V(0,.1f,-1);
    p.sh[1]=t(V(.2805f,.52f,0));p.el[1]=t(V(.55f,.46f,.16f));p.wr[1]=t(V(1.02f,.62f,1.30f));p.dir[1]=nrm(p.wr[1]-p.el[1]);p.nor[1]=V(0,1,-.2f);
    F hy=.12f,hp=.02f,hr=-.07f; p.HEAD=axes(V(sinf(hy),-hp,cosf(hy)),V(sinf(hr),cosf(hr),0)); p.HR=mat3f(); }
  else { hip.y+=.08f; V td=nrm(V(0,1,.17f)); p.lh[1]=hip+V(.115f,0,.02f);p.lh[0]=hip+V(-.115f,0,-.01f); p.kn[1]=p.lh[1]+nrm(V(0,-.72f,.62f))*.43f;p.ak[1]=p.kn[1]+nrm(V(0,-.96f,.05f))*.43f;p.ff[1]=V(.05f,.16f,1);p.fu[1]=V(0,1,-.16f);
    p.kn[0]=p.lh[0]+nrm(V(0,-.93f,-.36f))*.43f;p.ak[0]=p.kn[0]+nrm(V(0,-.10f,-1))*.43f;p.ff[0]=V(0,-1,-.12f);p.fu[0]=V(0,-.12f,1); T=frame(hip+V(0,.06f,.01f),V(0,-.17f,1),td); auto t=[&](V a){return T.out(a);};
    p.sh[0]=t(V(-.2805f,.52f,.03f));p.el[0]=t(V(-.35f,.25f,.13f));p.wr[0]=t(V(-.27f,.38f,.38f));p.dir[0]=nrm(V(.18f,.45f,.9f));p.nor[0]=nrm(V(-1,.1f,.2f));p.sh[1]=t(V(.2805f,.52f,-.03f));p.el[1]=t(V(.36f,.34f,-.28f));p.wr[1]=t(V(.33f,.10f,-.07f));p.dir[1]=nrm(V(-.05f,-.35f,.9f));p.nor[1]=nrm(V(1,.1f,0));
    p.HEAD=axes(V(0,0,1),V(0,1,.05f)); p.HR=axes(V(0,-.08f,1),V(0,1,.08f)); }
  for(int s=0;s<2;s++){ p.el[s]=p.sh[s]+nrm(p.el[s]-p.sh[s])*UP; F q=len(p.wr[s]-p.el[s]); p.reach[s]=q>.5f?q/FO:1; if(p.reach[s]==1) p.wr[s]=p.el[s]+nrm(p.wr[s]-p.el[s])*FO; }
  p.hip=hip; p.TR=mat3f{f3(T.x),f3(T.y),f3(T.z)}; return p; }
int main(int c,char**a){ bind(); int W=atoi(a[5]),H_=atoi(a[6]); set_terminate([]{puts("terminate");abort();});
  Engine*e=Engine::Builder().backend(getenv("GLES")?Engine::Backend::OPENGL:Engine::Backend::VULKAN).build(); if(!e){puts("no engine");return 1;} SwapChain*sc=e->createSwapChain(W,H_,SwapChain::CONFIG_TRANSPARENT|SwapChain::CONFIG_READABLE); Renderer*r=e->createRenderer(); Scene*S=e->createScene(); View*v=e->createView(); auto&em=EntityManager::get();
  auto mat=[&](const char*n){ auto*b=new vector<char>(file(n)); return Material::Builder().package(b->data(),b->size()).build(*e); }; Material*fm=mat("figure.filamat"),*gm=mat("ground.filamat"),*cm=mat("contact.filamat"); MaterialInstance*fi=fm->createInstance();
  static mat4f M[BONES]; map<string,utils::Entity> all; auto&rm=e->getRenderableManager(); vector<char> d=file(a[1]); const char*q=d.data()+4; auto I=[&]{int x;memcpy(&x,q,4);q+=4;return x;}; int n=I();
  for(int k=0;k<n;k++){ string nm(q); q+=12; int nv=I(),ni=I(); const char*vd=q; q+=nv*28; const char*id=q; q+=(ni+(ni&1))*2;
    VertexBuffer*vb=VertexBuffer::Builder().vertexCount(nv).bufferCount(1).attribute(VertexAttribute::POSITION,0,VertexBuffer::AttributeType::SHORT4,0,28).normalized(VertexAttribute::POSITION).attribute(VertexAttribute::TANGENTS,0,VertexBuffer::AttributeType::SHORT4,8,28).normalized(VertexAttribute::TANGENTS).attribute(VertexAttribute::COLOR,0,VertexBuffer::AttributeType::UBYTE4,16,28).normalized(VertexAttribute::COLOR).attribute(VertexAttribute::BONE_INDICES,0,VertexBuffer::AttributeType::UBYTE4,20,28).attribute(VertexAttribute::BONE_WEIGHTS,0,VertexBuffer::AttributeType::UBYTE4,24,28).normalized(VertexAttribute::BONE_WEIGHTS).build(*e); vb->setBufferAt(*e,0,{vd,(size_t)nv*28});
    IndexBuffer*ib=IndexBuffer::Builder().indexCount(ni).bufferType(IndexBuffer::IndexType::USHORT).build(*e); ib->setBuffer(*e,{id,(size_t)ni*2}); auto en=em.create(); RenderableManager::Builder(1).geometry(0,RenderableManager::PrimitiveType::TRIANGLES,vb,ib).material(0,fi).boundingBox({{0,1.5,0},{3,2,3}}).culling(false).castShadows(true).receiveShadows(true).skinning(BONES,M).build(*e,en); all[nm]=en; }
  // ground
  static float gv[]={-6,0,-6,-6,0,6,6,0,6,6,0,-6}; static uint16_t gi[]={0,1,2,0,2,3}; static int16_t gt[16]; for(int i=0;i<4;i++){ gt[i*4]=-23170;gt[i*4+3]=23170; } auto*gb=VertexBuffer::Builder().vertexCount(4).bufferCount(2).attribute(VertexAttribute::POSITION,0,VertexBuffer::AttributeType::FLOAT3).attribute(VertexAttribute::TANGENTS,1,VertexBuffer::AttributeType::SHORT4).normalized(VertexAttribute::TANGENTS).build(*e); gb->setBufferAt(*e,0,{gv,sizeof gv}); gb->setBufferAt(*e,1,{gt,sizeof gt}); auto*gx=IndexBuffer::Builder().indexCount(6).bufferType(IndexBuffer::IndexType::USHORT).build(*e); gx->setBuffer(*e,{gi,sizeof gi});
  MaterialInstance*g1=gm->createInstance(),*g2=cm->createInstance(); g1->setParameter("strength",.30f); int pr=6; for(auto*m:{g2,g1}){ auto en=em.create(); RenderableManager::Builder(1).geometry(0,RenderableManager::PrimitiveType::TRIANGLES,gb,gx).material(0,m).boundingBox({{0,0,0},{6,.01,6}}).castShadows(false).receiveShadows(true).priority(pr++).build(*e,en); S->addEntity(en); }
  auto ce=em.create(); Camera*cam=e->createCamera(ce); auto lt=em.create(); LightManager::ShadowOptions so; so.mapSize=2048; so.shadowFar=0; so.constantBias=.002f; so.normalBias=.6f; so.stable=false; LightManager::Builder(LightManager::Type::DIRECTIONAL).direction({0,-1,0}).color({1,1,1}).intensity(100000).castShadows(true).shadowOptions(so).build(*e,lt); S->addEntity(lt);
  v->setScene(S); v->setCamera(cam); v->setViewport({0,0,(uint32_t)W,(uint32_t)H_}); v->setBlendMode(BlendMode::TRANSLUCENT); LinearToneMapper tm; v->setColorGrading(ColorGrading::Builder().toneMapper(&tm).build(*e)); v->setMultiSampleAntiAliasingOptions({true,4}); v->setAntiAliasing(AntiAliasing::NONE); v->setDithering(Dithering::NONE); v->setShadowType(ShadowType::PCF); r->setClearOptions({{0,0,0,0},0,true,true});
  ifstream jobs(a[2]); vector<char> pals=file(a[3]); ofstream out(a[4],ios::binary); int kind,job=0; float turn; string want;
  while(jobs>>kind>>turn>>want){ fi->setParameter("tone",float3{1,1,1}); fi->setParameter("palette",(const float4*)pals.data()+80*job++,80); Posed p=pose(kind); bones(p,M); for(auto&m:M) m=m*mat4f::scaling(3.5f);
    for(auto&x:all) S->remove(x.second); stringstream ws(want); string nm; while(getline(ws,nm,',')){ auto f=all.find(nm); if(f==all.end()){ printf("no part %s\n",nm.c_str()); continue; } S->addEntity(f->second); rm.setBones(rm.getInstance(f->second),M,BONES,0); }
    g1->setParameter("middle",float3{p.hip.x,p.hip.z,1.35f}); float4 ft[2]; for(int s=0;s<2;s++){ B3 b=frame(V(),p.ff[s],p.fu[s]); V o=p.ak[s]-b.y*(.38f*FS)+b.z*(.235f*FS); ft[s]={o.x,o.z,0,.62f*(1-ss(.0f,.30f,o.y))}; } g2->setParameter("feet",ft,2);
    F yaw=(kind?-1.40f:.12f)+turn,pit=kind?.06f:.24f,dist=kind?9:5.2f,span=kind?3.75f:3.3f; V tg(kind?0:.02f,kind?1.40f:1.42f,0); V cd(sinf(yaw)*cosf(pit),sinf(pit),cosf(yaw)*cosf(pit)); V fw=-cd,rt=nrm(cross(fw,V(0,1,0))),up=cross(rt,fw); V l=nrm(V(kind?-.42f:-.72f,.70f,.95f)); V LL=nrm(rt*l.x+up*l.y+cd*l.z);
    V ro=tg+cd*dist; cam->lookAt(f3(ro),f3(tg)); cam->setProjection(2*atan(span/2/dist)*180/M_PI,double(W)/H_,.3,20); V sd=nrm(rt*(-l.x)*1.f+up*.45f-cd*.5f); fi->setParameter("side",float3{sd.x,sd.y,sd.z}); auto&lm=e->getLightManager(); lm.setDirection(lm.getInstance(lt),-f3(LL));
    vector<uint8_t> px(W*H_*4); for(int i=0;i<2;i++){ while(!r->beginFrame(sc)); r->render(v); if(i==1) r->readPixels(0,0,W,H_,backend::PixelBufferDescriptor(px.data(),px.size(),backend::PixelDataFormat::RGBA,backend::PixelDataType::UBYTE)); r->endFrame(); e->flushAndWait(); } out.write((char*)px.data(),px.size()); }
  out.close(); puts("ok"); fflush(stdout); _exit(0); }
