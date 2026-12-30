// Turns the parts of the figure into triangles. usage: mesh out.bin [name...]
#include "model.h"
#include <unordered_map>
#include <set>
#include <cstdint>
#include <functional>
extern "C" size_t meshopt_simplify(unsigned*,const unsigned*,size_t,const float*,size_t,size_t,size_t,float,unsigned,float*);
extern "C" void meshopt_optimizeVertexCache(unsigned*,const unsigned*,size_t,size_t);
const F SCALE=3.5f;
struct Vx{ V p,n; int m; F ao; Wt w; };
struct Mesh{ vector<Vx> v; vector<unsigned> i; };
template<class T> void par(int n,T f){ atomic<int> k{0}; vector<thread> t; for(int a=0;a<4;a++) t.emplace_back([&]{int i; while((i=k++)<n) f(i);}); for(auto&x:t) x.join(); }
Mesh build(const Part&P){
  exact=true; const F s=P.step; int nx=(P.hi.x-P.lo.x)/s+2,ny=(P.hi.y-P.lo.y)/s+2,nz=(P.hi.z-P.lo.z)/s+2; vector<F> g((size_t)nx*ny*nz); auto id=[&](int x,int y,int z){return ((size_t)z*ny+y)*nx+x;}; auto at=[&](int x,int y,int z){return P.lo+V(x,y,z)*s;};
  P.f(P.lo); // sets the kind of the part before the threads start
  par(nz,[&](int z){ for(int y=0;y<ny;y++) for(int x=0;x<nx;x++) g[id(x,y,z)]=P.f(at(x,y,z)).d; });
  auto grad=[&](V p,F e){ return nrm(V(P.f(p+V(e,0,0)).d-P.f(p-V(e,0,0)).d,P.f(p+V(0,e,0)).d-P.f(p-V(0,e,0)).d,P.f(p+V(0,0,e)).d-P.f(p-V(0,0,e)).d)); };
  auto stick=[&](V p,int n){ V o=p; for(int i=0;i<n;i++){ F d=P.f(p).d; if(fabsf(d)<1e-5f) break; p=p-grad(p,.0015f)*cl(d,-s*.6f,s*.6f); } return len(p-o)>s*1.2f?o:p; };
  // surface nets: a point for each cell that the surface passes through
  unordered_map<size_t,int> cell; vector<V> pos; vector<size_t> cid; 
  for(int z=0;z<nz-1;z++) for(int y=0;y<ny-1;y++) for(int x=0;x<nx-1;x++){ int in=0; F c[8]; for(int k=0;k<8;k++){ c[k]=g[id(x+(k&1),y+(k>>1&1),z+(k>>2))]; in+=c[k]<0; } if(in==0||in==8) continue; V a; int n=0; for(int e=0;e<8;e++) for(int b=1;b<8;b<<=1) if(!(e&b)){ F p=c[e],q=c[e|b]; if((p<0)!=(q<0)){ F t=p/(p-q); V u(e&1,e>>1&1,e>>2),w((e|b)&1,(e|b)>>1&1,(e|b)>>2); a=a+u+(w-u)*t; n++; } } cell[id(x,y,z)]=pos.size(); pos.push_back(at(x,y,z)+a*(s/n)); }
  par(pos.size()/256+1,[&](int b){ for(size_t i=b*256;i<min(pos.size(),(size_t)(b+1)*256);i++) pos[i]=stick(pos[i],5); });
  vector<int> tri; auto quad=[&](int a,int b,int c,int d,bool f){ if(f) swap(b,d); if(len(pos[a]-pos[c])<len(pos[b]-pos[d])){ for(int k:{a,b,c,a,c,d}) tri.push_back(k);} else for(int k:{b,c,d,b,d,a}) tri.push_back(k); };
  for(int z=1;z<nz-1;z++) for(int y=1;y<ny-1;y++) for(int x=1;x<nx-1;x++){ bool a=g[id(x,y,z)]<0; if(a!=(g[id(x+1,y,z)]<0)) quad(cell[id(x,y-1,z-1)],cell[id(x,y,z-1)],cell[id(x,y,z)],cell[id(x,y-1,z)],!a); if(a!=(g[id(x,y+1,z)]<0)) quad(cell[id(x-1,y,z-1)],cell[id(x-1,y,z)],cell[id(x,y,z)],cell[id(x,y,z-1)],!a); if(a!=(g[id(x,y,z+1)]<0)) quad(cell[id(x-1,y-1,z)],cell[id(x,y-1,z)],cell[id(x,y,z)],cell[id(x-1,y,z)],!a); }
  vector<int> mat(pos.size()); auto label=[&](V p){ return P.f(p).m; }; par(pos.size()/256+1,[&](int b){ for(size_t i=b*256;i<min(pos.size(),(size_t)(b+1)*256);i++) mat[i]=label(pos[i]); });
  auto key=[](int a,int b){ return ((uint64_t)min(a,b)<<32)|max(a,b); };
  // finer triangles where a thin painted line passes between the points
  for(int pass=0;pass<2;pass++){ unordered_map<uint64_t,int> mid; vector<pair<int,int>> ed; { set<uint64_t> seen; for(size_t t=0;t<tri.size();t+=3) for(int e=0;e<3;e++){ int a=tri[t+e],b=tri[t+(e+1)%3]; if(seen.insert(key(a,b)).second) ed.push_back({min(a,b),max(a,b)}); } }
    vector<char> cut(ed.size(),0); par(ed.size()/256+1,[&](int k){ for(size_t i=k*256;i<min(ed.size(),(size_t)(k+1)*256);i++){ int a=ed[i].first,b=ed[i].second; int ch=0,last=mat[a]; for(int q=1;q<5;q++){ int m=label(mix(pos[a],pos[b],q/5.f)); ch+=m!=last; last=m; } ch+=last!=mat[b]; cut[i]=ch>1; } });
    int n=0; for(size_t i=0;i<ed.size();i++) if(cut[i]){ V p=stick((pos[ed[i].first]+pos[ed[i].second])*.5f,3); mid[key(ed[i].first,ed[i].second)]=pos.size(); pos.push_back(p); mat.push_back(label(p)); n++; } if(!n) break;
    vector<int> out; for(size_t t=0;t<tri.size();t+=3){ int v[3]={tri[t],tri[t+1],tri[t+2]},m[3],c=0; for(int e=0;e<3;e++){ auto f=mid.find(key(v[e],v[(e+1)%3])); m[e]=f==mid.end()?-1:f->second; c+=m[e]>=0; }
      auto T=[&](int a,int b,int d){ out.push_back(a);out.push_back(b);out.push_back(d); }; if(c==0) T(v[0],v[1],v[2]); else if(c==3){ T(v[0],m[0],m[2]);T(m[0],v[1],m[1]);T(m[2],m[1],v[2]);T(m[0],m[1],m[2]); } else for(int e=0;e<3;e++){ int a=v[e],b=v[(e+1)%3],d=v[(e+2)%3],x=m[e],y=m[(e+1)%3]; if(c==1&&x>=0){ T(a,x,d);T(x,b,d); } if(c==2&&x>=0&&y>=0){ T(x,b,y);T(a,x,y);T(a,y,d); } } } tri.swap(out); }
  // cut along the lines where the colour changes
  unordered_map<uint64_t,int> cuts; vector<int> T; vector<int> TM; auto cutp=[&](int a,int b){ auto k=key(a,b); auto f=cuts.find(k); if(f!=cuts.end()) return f->second; int lo=min(a,b),hi=max(a,b); F t0=0,t1=1; for(int i=0;i<12;i++){ F t=(t0+t1)/2; if(label(mix(pos[lo],pos[hi],t))==mat[lo]) t0=t; else t1=t; } int n=pos.size(); pos.push_back(stick(mix(pos[lo],pos[hi],cl((t0+t1)/2,.02f,.98f)),2)); return cuts[k]=n; };
  auto put=[&](int a,int b,int c,int m){ T.push_back(a);T.push_back(b);T.push_back(c);TM.push_back(m); };
  for(size_t t=0;t<tri.size();t+=3){ int v[3]={tri[t],tri[t+1],tri[t+2]}; int a=mat[v[0]],b=mat[v[1]],c=mat[v[2]]; if(a==b&&b==c){ put(v[0],v[1],v[2],a); continue; } if(a!=b&&b!=c&&a!=c){ int x=cutp(v[0],v[1]),y=cutp(v[1],v[2]),z=cutp(v[2],v[0]); int o=pos.size(); pos.push_back((pos[x]+pos[y]+pos[z])*(1/3.f)); put(v[0],x,o,a);put(v[0],o,z,a);put(v[1],y,o,b);put(v[1],o,x,b);put(v[2],z,o,c);put(v[2],o,y,c); continue; }
    int k=b==c?0:a==c?1:2; int p=v[k],q=v[(k+1)%3],r=v[(k+2)%3]; int x=cutp(p,q),y=cutp(p,r); put(p,x,y,mat[p]); put(x,q,r,mat[q]); put(x,r,y,mat[q]); }
  // points, one for each colour that meets there
  Mesh M; unordered_map<uint64_t,int> uq; vector<V> to; vector<int> cnt; for(size_t t=0;t<T.size();t+=3){ int m=TM[t/3]; V c=(pos[T[t]]+pos[T[t+1]]+pos[T[t+2]])*(1/3.f); if(len(cross(pos[T[t+1]]-pos[T[t]],pos[T[t+2]]-pos[T[t]]))<1e-12f) continue; for(int e=0;e<3;e++){ uint64_t k=((uint64_t)T[t+e]<<8)|m; auto f=uq.find(k); int i; if(f==uq.end()){ i=uq[k]=M.v.size(); Vx x; x.p=pos[T[t+e]]; x.m=m; M.v.push_back(x); to.push_back(V()); cnt.push_back(0);} else i=f->second; to[i]=to[i]+c; cnt[i]++; M.i.push_back(i); } }
  vector<unsigned> o(M.i.size()); F err; size_t n=meshopt_simplify(o.data(),M.i.data(),M.i.size(),&M.v[0].p.x,M.v.size(),sizeof(Vx),0,(strcmp(P.name,"hat2")==0?.0035f:strncmp(P.name,"phone",5)==0?.0007f:P.step<.007f?.0012f:.0018f)/max(P.hi.x-P.lo.x,max(P.hi.y-P.lo.y,P.hi.z-P.lo.z)),0,&err); o.resize(n);
  meshopt_optimizeVertexCache(o.data(),o.data(),n,M.v.size()); vector<int> re(M.v.size(),-1); Mesh R_; vector<V> c2; for(unsigned&i:o){ if(re[i]<0){ re[i]=R_.v.size(); R_.v.push_back(M.v[i]); c2.push_back(to[i]*(1.f/cnt[i])); } i=re[i]; } R_.i=o;
  par(R_.v.size()/64+1,[&](int b){ for(size_t i=b*64;i<min(R_.v.size(),(size_t)(b+1)*64);i++){ Vx&x=R_.v[i]; V in=c2[i]-x.p; x.n=grad(x.p+in*min(1.f,.003f/max(len(in),1e-6f)),.0016f); F ao=0,w=1; for(int k=1;k<=5;k++){ F t=.022f*k*k*.6f+.01f; V q=x.p+x.n*t; ao+=(t-min(t,min(P.f(q).d,bare(q))))*w; w*=.62f; } x.ao=cl(1-2.6f*ao); x.w=weigh(x.p,P.kind); } });
  return R_; }
template<class T> void wr(FILE*f,T v){ fwrite(&v,sizeof v,1,f); }
int main(int c,char**a){ bind(); FILE*f=fopen(a[1],"wb"); fwrite("KFG1",1,4,f); vector<Part> ps; for(auto&p:parts()){ bool ok=c<3; for(int i=2;i<c;i++) ok|=string(a[i])==p.name; if(ok) ps.push_back(p);} wr<int>(f,ps.size()); size_t tv=0,ti=0;
  for(auto&P:ps){ Mesh m=build(P); printf("%-9s %6zu points %6zu triangles\n",P.name,m.v.size(),m.i.size()/3); fflush(stdout); if(m.v.size()>65535){puts("too many"); m.v.resize(3); m.i={0,1,2};} tv+=m.v.size();ti+=m.i.size(); char nm[12]={0}; strncpy(nm,P.name,11); fwrite(nm,1,12,f); wr<int>(f,m.v.size()); wr<int>(f,m.i.size());
    for(auto&v:m.v){ auto q=[&](F x){return (int16_t)lrintf(cl(x/SCALE,-1,1)*32767);}; wr(f,q(v.p.x));wr(f,q(v.p.y));wr(f,q(v.p.z));wr<int16_t>(f,32767);
      // the normal as a rotation that takes z to it
      V n=v.n; F w=1+n.z; F Q[4]={-n.y,n.x,0,w}; if(w<1e-4f){Q[0]=1;Q[1]=0;Q[2]=0;Q[3]=0;} F l=sqrtf(Q[0]*Q[0]+Q[1]*Q[1]+Q[2]*Q[2]+Q[3]*Q[3]); for(F&x:Q) x/=l; if(Q[3]<1/32767.f){Q[3]=1/32767.f;} for(F x:Q) wr<int16_t>(f,lrintf(x*32767));
      int mt=v.m==99?26:v.m==98?27:v.m; wr<uint8_t>(f,mt); wr<uint8_t>(f,lrintf(v.ao*255)); wr<uint8_t>(f,0); wr<uint8_t>(f,255); int W[4],s=0,k=0; for(int i=0;i<4;i++){ wr<uint8_t>(f,v.w.w[i]>0?v.w.b[i]:0); W[i]=lrintf(v.w.w[i]*255); s+=W[i]; if(W[i]>W[k])k=i; } W[k]+=255-s; for(int x:W) wr<uint8_t>(f,x); }
    for(unsigned i:m.i) wr<uint16_t>(f,i); if(m.i.size()&1) wr<uint16_t>(f,0); }
  fclose(f); printf("%zu points %zu triangles\n",tv,ti/3); }
