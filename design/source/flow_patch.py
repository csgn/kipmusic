# the world keeps flowing behind the phone while a run is on
s=open('app.py').read()
def one(a,b,n=1):
    global s; assert s.count(a)==n,(s.count(a),a[:90]); s=s.replace(a,b)
one('if(st.place!=="beach")pn.pl=st.place;draw3(pn,c,e,SD)}','if(st.place!=="beach")pn.pl=st.place;if(st.active){pn.mv=this.dist;c.y+=this.bob()*(1-e)}draw3(pn,c,e,SD)}')
one('pen(g,V){const C=','''bob(){return this.anOn()&&this.v>1?2.2*Math.cos(4*Math.PI*this.ph):0}
// first-person view during a run: the same drawing as the camera move, scrolled by the distance run
flows(){const s=this.state;return !!s.active&&!s.cam&&this.isP(s.view)}
flow(){const R=this.root;if(!R||!R.querySelectorAll)return;const L=R.querySelectorAll("[data-flow]");if(!L.length)return;const st=this.state,V=this.sceneVals(),D=this.dist,t=this.tm,o=(f,d)=>-((D*f+t*d)%780),beach=st.place==="beach",sd={mx:+V.mx,my:+V.my,l0:o(.015,5),l1:o(.02,0),l2:o(beach?.09:.3,beach?8:0),l3:o(.32,0),l4:o(.32,0),l5:o(1,0),l6:o(1.4,0),l7:o(.76,0),l8:o(.87,0),eb:3.5+3.5*Math.sin(t*1.2),...(beach?{}:{B1:o(.02,0),B2:o(.09,8)})};
for(const cv of L){const r=Math.min(2,window.devicePixelRatio||1),w=+cv.dataset.w,h=+cv.dataset.h;if(cv.width!==w*r){cv.width=w*r;cv.height=h*r}const g=cv.getContext("2d");g.setTransform(r,0,0,r,r*+cv.dataset.x,r*+cv.dataset.y);g.lineCap=g.lineJoin="round";const pn=this.pen(g,V);pn.sx=+V.sunX;pn.sy=+V.sunY;pn.shA=+V.shA;pn.shB=+V.shB;pn.shO=+V.shO;pn.mv=D;if(!beach)pn.pl=st.place;const c=camAt(0,0);c.y+=this.bob();g.fillStyle=V.sky;g.fillRect(-60,-320,560,324);draw3(pn,c,0,sd)}}
pen(g,V){const C=''')
one('hasAp:!!s.ap,','wTy:s.view==="edit"||s.view==="foto"?this.side(s)==="front"?235:0:0,dFlow:this.flows()?"block":"none",hasAp:!!s.ap,')
one('componentDidUpdate(){','componentDidUpdate(){if(this.flows())this.flow();')
# the canvas lies over the still picture; rain and snow stay on top
CV=lambda w,h,x,y,st:'<canvas data-flow="1" data-w="%d" data-h="%d" data-x="%d" data-y="%d" aria-hidden="true" style="display: {{{{dFlow}}}}; position: absolute; width: %dpx; height: %dpx; %s"></canvas>'%(w,h,x,y,w,h,st)
one('''<g transform="translate(-24 190)"><use href="#{u}wg"></use></g></svg></sc-if>''','''<g transform="translate(-24 190)"><use href="#{u}wg"></use></g></svg>'''+CV(342,534,-24,190,'left: 0; top: 0')+'''<svg aria-hidden="true" width="342" height="534" viewBox="0 0 342 534" style="display: {{{{dFlow}}}}; position: absolute; left: 0; top: 0"><g transform="translate(-24 190)"><use href="#{u}wx"></use></g></svg></sc-if>''')
one("P=dbl2(pov(u,'@@')","P=dbl2(pov(u,'@@',True)")
one('[data-an=\"1\"] .hl{' if '[data-an=\\"1\\"] .hl{' in s else '[data-an="1"] .hl{','[data-an="1"] .lift{transition:transform .8s cubic-bezier(.3,.6,.2,1)}@keyframes rise{from{transform:translateY(-215px)}}[data-an="1"] .rise{animation:rise .9s cubic-bezier(.3,.6,.2,1) both}[data-an="1"] .hl{')
# the run camera is the phone's own camera: the drawn picture only stands in for it
_f='</div></sc-if></div>\n<div style="flex: none; height: 44px; margin-top: 4px; display: flex; justify-content: center; gap: 4px"><sc-for list="{{{{fTypes}}}}"'
one(_f,_f.replace('</sc-if></div>','</sc-if><div style="position: absolute; left: 12px; right: 12px; bottom: 12px; display: flex; justify-content: center; pointer-events: none"><span style="padding: 7px 14px; border-radius: 16px; background: rgba(0,0,0,.72); font-size: 14px; line-height: 18px; font-weight: 600; text-align: center">Placeholder. The phone camera opens here.</span></div></div>',1))
# the run camera is the phone's own camera: the drawn picture only stands in for it
import re
_n=len(re.findall(r'<img src="\{+fImg\}+" alt="" style="([^"]*); object-fit: cover">',s)); assert _n==1,_n
s=re.sub(r'<img src="\{+fImg\}+" alt="" style="([^"]*); object-fit: cover">',lambda m:'<span aria-hidden="true" style="'+m[1]+'; background: {{{{fImg}}}} center/cover"></span>',s)
one('fImg:s.lastF?PIMG[0]:PIMG[1]','fImg:"url("+(s.lastF?PIMG[0]:PIMG[1])+")"')
open('app.py','w').write(s)
# raising the phone: the horizon slides up and out of the selfie picture
e=open('selfie.py').read(); a='''<use href="#{H('zs')}"></use><use href="#{u}wx"></use>'''; assert e.count(a)==1
open('selfie.py','w').write(e.replace(a,'''<g class="rise"><use href="#{H('zs')}"></use></g><use href="#{u}wx"></use>'''))
e=open('scene2.py').read()
a='if((this.svg||this.svgs.size)&&this.anOn()){'; assert e.count(a)==1; e=e.replace(a,'const fw=this.flows&&this.flows();if((this.svg||this.svgs.size||fw)&&this.anOn()){')
a='this.tm+=dt;this.paint()}'; assert e.count(a)==1; e=e.replace(a,'this.tm+=dt;this.paint();if(fw)this.flow()}'); open('scene2.py','w').write(e)
