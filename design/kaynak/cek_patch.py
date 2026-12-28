# after a shot the runner decides: into the memory, only the gallery, or gone
s=open('app.py').read()
def one(a,b,n=1):
    global s; assert s.count(a)==n,(s.count(a),a[:90]); s=s.replace(a,b)
one('const add=()=>{const q=this.state;this.setState({pics:(q.pics||0)+1,lastF:this.side(q)==="front"})};','const add=()=>{const q=this.state;this.setState({rev:{v:!!q.vid,f:this.side(q)==="front"},fMsg:""})};')
one('goFoto:()=>this.view("foto",null,{','isRev:!!s.rev,noRev:!s.rev,rvT:s.rev&&s.rev.v?"Video çekildi":"Fotoğraf çekildi",rvA:!!s.active,rvG:s.active?"Galeride kalsın":"Galeriye kaydet",rvYes:()=>this.keep("Anıya eklendi"),rvGal:()=>this.keep("Galeriye kaydedildi"),rvDel:()=>this.setState({rev:null,fMsg:"Silindi"}),goFoto:()=>this.view("foto",null,{fMsg:"",rev:null,')
one('fClose:()=>{clearInterval(this.rc);','fClose:()=>{clearInterval(this.rc);if(this.state.rev)this.keep("");')
one('fNote:s.rec?s.active?"Bu koşunun anısı":"Galeri":s.active?"Bu koşunun anısına eklenir":"Galeriye eklenir"','fNote:s.rev?s.active?"Anıya eklensin mi?":"Kaydedilsin mi?":s.fMsg?s.fMsg:s.rec?"Video":"Çekince sorulur"')
one('goHome(){','keep(m){const q=this.state;if(q.rev)this.setState({pics:(q.pics||0)+1,lastF:q.rev.f,rev:null,fMsg:m})}\ngoHome(){')
one('flow(){const R=this.root;','flow(){if(this.state.rev)return;const R=this.root;')
a='<div style="flex: none; height: 44px; margin-top: 4px; display: flex; justify-content: center; gap: 4px"><sc-for list="{{{{fTypes}}}}"'
b='<div style="flex: none; height: 92px; padding: 0 24px; display: grid; grid-template-columns: 1fr 76px 1fr; align-items: center"><a href="A-Galeri.dc.html"'
assert s.count(a)==1 and s.count(b)==1
i=s.index(a); j=s.index('</button></div></div></sc-if>',s.index(b))+len('</button></div>')
s=s[:i]+'<sc-if value="{{{{noRev}}}}" hint-placeholder-val="{{{{ true }}}}"><div>'+s[i:j]+'</div></sc-if><sc-if value="{{{{isRev}}}}" hint-placeholder-val="{{{{ false }}}}"><div class="in" role="group" aria-label="Çekilen görüntü" style="flex: none; padding: 8px 18px 0"><div role="status" style="text-align: center; font-size: 16px; line-height: 20px; font-weight: 700; margin-bottom: 8px">{{{{rvT}}}}</div><sc-if value="{{{{rvA}}}}" hint-placeholder-val="{{{{ true }}}}"><button onClick="{{{{rvYes}}}}" style="width: 100%; height: 54px; margin-bottom: 8px; border-radius: 27px; background: {{{{acc}}}}; color: {{{{accFg}}}}; text-align: center; font-size: 18px; font-weight: 700">Anıya ekle</button></sc-if><div style="display: flex; gap: 8px"><button onClick="{{{{rvGal}}}}" style="flex: 1; height: 48px; border-radius: 24px; background: {G}; text-align: center; font-size: 16px; font-weight: 700">{{{{rvG}}}}</button><button onClick="{{{{rvDel}}}}" style="flex: none; width: 104px; height: 48px; border-radius: 24px; background: {G}; display: flex; align-items: center; justify-content: center; gap: 7px; font-size: 16px; font-weight: 700">[[trash 20 currentColor]]Sil</button></div></div></sc-if>'+s[j:]
c="('A-Kamera','Koşuda kamera',"; assert s.count(c)==1
s=s.replace(c,"""('A-Cekim','Çekimden sonra seçim','view:"foto",time:"day",wx:"clear",place:"forest",pics:1,lastF:true,rev:{v:false,f:true}','{}'),\n"""+c)
open('app.py','w').write(s)
