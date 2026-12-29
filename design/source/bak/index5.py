import json,datetime,os
from lib import ROOT,fn
rows=[('A','Beach'),('B','Giant number'),('C','Colour blocks')]
L=[('Run','Run screen'),('Player','Player'),('Library','Library'),('Add','Add music'),('Headphones','Headphones')]
b,n={},{}
for r,(d,t) in enumerate(rows):
    if not os.path.exists(ROOT+fn(d,'Run')+'.dc.html'): continue
    n['t'+d]={"x":0,"y":r*1300-280,"text":f"{d}: {t}","kind":"title1","maxW":2270}
    for i,(k,l) in enumerate(L):
        f=fn(d,k)+'.dc.html'
        if os.path.exists(ROOT+f): b[f]={"x":i*470,"y":r*1300,"w":390,"h":844,"title":f"{d} {l}","is_interactive":True,"radius":36}
n['tN']={"x":0,"y":-1580,"text":"A: Character, weather, light and speed","kind":"title1","maxW":2270}
for i,(f,l) in enumerate([('A-Character','A Character'),('A-Scene','A Weather unknown'),('A-Morning','A Morning, rain, walk'),('A-Day','A Day, clear, sprint'),('A-Snow','A Sunset, snow, run')]):
    b[f+'.dc.html']={"x":i*470,"y":-1300,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['tT']={"x":0,"y":-2880,"text":"A: Theme, button colors","kind":"title1","maxW":1800}
for i,(f,l) in enumerate([('A-Theme','A Theme settings'),('A-Night','A Night'),('A-Solid','A Solid color')]):
    b[f+'.dc.html']={"x":i*470,"y":-2600,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['tF']={"x":0,"y":-4180,"text":"A: Full screen and lock","kind":"title1","maxW":1330}
for i,(f,l) in enumerate([('A-Full','A Full screen, buttons hidden'),('A-FullButtons','A Full screen, buttons shown'),('A-Lock','A Full screen, locked')]):
    b[f+'.dc.html']={"x":i*470,"y":-3900,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['sample']={"x":2360,"y":0,"w":340,"text":"Song names and numbers are samples. Distance and time on the run screen show the space kept for later phases. Each frame keeps its own choices."}
json.dump({"v":3,"createdOnFiles":{"v":1,"at":"2026-12-28T10:00:00Z"},"title":"kipmusic: design directions","launch":{"view":"canvas"},"pages":[],"boards":b,"order":list(b),"notes":n,"designSystems":[]},open(ROOT+'canvas.json','w'),ensure_ascii=False,indent=1)
