import json,datetime,os
from lib import ROOT,fn
rows=[('A','Sahil'),('B','Dev sayı'),('C','Renk blokları')]
L=[('Kosu','Koşu ekranı'),('Calar','Çalar'),('Kutuphane','Kütüphane'),('Ekle','Müzik ekle'),('Kulaklik','Kulaklık')]
b,n={},{}
for r,(d,t) in enumerate(rows):
    if not os.path.exists(ROOT+fn(d,'Kosu')+'.dc.html'): continue
    n['t'+d]={"x":0,"y":r*1300-280,"text":f"{d}: {t}","kind":"title1","maxW":2270}
    for i,(k,l) in enumerate(L):
        f=fn(d,k)+'.dc.html'
        if os.path.exists(ROOT+f): b[f]={"x":i*470,"y":r*1300,"w":390,"h":844,"title":f"{d} {l}","is_interactive":True,"radius":36}
n['tN']={"x":0,"y":-1580,"text":"A: Karakter, hava, gün ve hız","kind":"title1","maxW":2270}
for i,(f,l) in enumerate([('A-Karakter','A Karakter'),('A-Sahne','A Hava bilinmiyor'),('A-Sabah','A Sabah, yağmur, yürüyüş'),('A-Gunduz','A Gündüz, açık, depar'),('A-Kar','A Gün batımı, kar, koşu')]):
    b[f+'.dc.html']={"x":i*470,"y":-1300,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['tT']={"x":0,"y":-2880,"text":"A: Tema, tuş renkleri","kind":"title1","maxW":1800}
for i,(f,l) in enumerate([('A-Tema','A Tema ayarı'),('A-Gece','A Gece'),('A-Dolu','A Dolu renk')]):
    b[f+'.dc.html']={"x":i*470,"y":-2600,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['tF']={"x":0,"y":-4180,"text":"A: Tam ekran ve kilit","kind":"title1","maxW":1330}
for i,(f,l) in enumerate([('A-Tam','A Tam ekran, tuşlar gizli'),('A-TamTus','A Tam ekran, tuşlar açık'),('A-Kilit','A Tam ekran, kilitli')]):
    b[f+'.dc.html']={"x":i*470,"y":-3900,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['ornek']={"x":2360,"y":0,"w":340,"text":"Şarkı adları ve sayılar örnektir. Koşu ekranındaki mesafe ve süre sonraki aşamalar için ayrılan yeri gösterir. Her çerçeve kendi seçimini tutar."}
json.dump({"v":3,"createdOnFiles":{"v":1,"at":"2026-12-28T10:00:00Z"},"title":"kipmusic: dizayn yönleri","launch":{"view":"canvas"},"pages":[],"boards":b,"order":list(b),"notes":n,"designSystems":[]},open(ROOT+'canvas.json','w'),ensure_ascii=False,indent=1)
