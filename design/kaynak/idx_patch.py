i=open('index.py').read(); a="n['ornek']="; assert i.count(a)==1
i=i.replace(a,"""for key,y,t,L in [('tA',-10400,'A: Takvim, galeri, anılar',[('A-TakvimHafta','A Takvim, hafta'),('A-TakvimYil','A Takvim, yıl'),('A-Galeri','A Galeri (temsili fotoğraflar)'),('A-Foto','A Fotoğraf (temsili)'),('A-Ani','A Koşu anısı'),('A-Kamera','A Koşuda gerçek kamera (temsili)'),('A-Cekim','A Çekimden sonra seçim')]),
 ('tB2',-11700,'A: Seri, başarımlar, haftanın özeti, su',[('A-Basarim','A Başarımlar ve seri'),('A-Hafta','A Haftanın özeti'),('A-Su','A Su'),('A-SuHatirlat','A Su, hatırlatıcı')]),
 ('tZ',-13000,'A: Albüm, etiket, kip',[('A-Album','A Albümler'),('A-Sarki','A Şarkı, albüm ve etiket'),('A-Kip','A Kipler'),('A-YeniKip','A Yeni kip')]),
 ('tO',-14300,'A: Podcast',[('A-PodKayit','A Koşarken kayıt'),('A-Podcast','A Podcast'),('A-Bolum','A Bölüm')]),
 ('tS',-15600,'A: Ayarlar',[('A-Birim','A Ölçü birimleri'),('A-Saat','A Saat, konum, yaz saati'),('A-Dil','A Dil')]),
 ('tI',-16900,'A: Işık ve nefes molası',[('A-GunAkisi','A Bir gün, hızlandırılmış'),('A-Isik9','A Sabah ışığı'),('A-Isik16','A Akşamüstü ışığı'),('A-Mola','A Nefes molası')])]:
    n[key]={"x":0,"y":y-280,"text":t,"kind":"title1","maxW":470*len(L)-80}
    for j,(f,l) in enumerate(L): b[f+'.dc.html']={"x":j*470,"y":y,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['ornek']=""",1)
open('index.py','w').write(i)
