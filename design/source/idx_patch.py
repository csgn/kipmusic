i=open('index.py').read(); a="n['sample']="; assert i.count(a)==1
i=i.replace(a,"""for key,y,t,L in [('tA',-10400,'A: Calendar, gallery, memories',[('A-CalendarWeek','A Calendar, week'),('A-CalendarYear','A Calendar, year'),('A-Gallery','A Gallery (placeholder photos)'),('A-Photo','A Photo (placeholder)'),('A-Memory','A Run memory'),('A-Camera','A Real camera during a run (placeholder)'),('A-Capture','A Choice after capture')]),
 ('tB2',-11700,'A: Streak, awards, weekly recap, water',[('A-Awards','A Awards and streak'),('A-Week','A Weekly recap'),('A-Water','A Water'),('A-WaterReminder','A Water, reminder')]),
 ('tZ',-13000,'A: Album, tag, mood',[('A-Album','A Albums'),('A-Song','A Song, album and tag'),('A-Moods','A Moods'),('A-NewMood','A New mood')]),
 ('tO',-14300,'A: Podcast',[('A-PodRecord','A Recording on the run'),('A-Podcast','A Podcast'),('A-Episode','A Episode')]),
 ('tS',-15600,'A: Settings',[('A-Units','A Units'),('A-Time','A Time, place, daylight saving'),('A-Language','A Language')]),
 ('tI',-16900,'A: Light and break',[('A-DayLapse','A One day, sped up'),('A-Light9','A Morning light'),('A-Light16','A Late afternoon light'),('A-Break','A Break')])]:
    n[key]={"x":0,"y":y-280,"text":t,"kind":"title1","maxW":470*len(L)-80}
    for j,(f,l) in enumerate(L): b[f+'.dc.html']={"x":j*470,"y":y,"w":390,"h":844,"title":l,"is_interactive":True,"radius":36}
n['sample']=""",1)
open('index.py','w').write(i)
