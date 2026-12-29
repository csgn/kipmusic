s=open('bak/selfie2.py').read()
def line(start,new):
    global s
    assert s.count('\n'+start)==1,(s.count('\n'+start),start)
    i=s.index('\n'+start)+1; j=s.index('\n',i); s=s[:i]+new+s[j:]
def one(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a[:60]); s=s.replace(a,b)
# legs: weight on one leg, the other knee relaxed outwards
i=s.index("legs=''\n"); j=s.index('def arm('); 
s=s[:i]+'''legs=''
for hip,kn,an,turn in (((-6,2),(-22,36),(-20,72),20),((8,2),(9,42),(9,77),-5)):
    P=lambda q:f'{q[0]} {q[1]}'
    mid=(hip[0]+(kn[0]-hip[0])*.62,hip[1]+(kn[1]-hip[1])*.62)
    full=f'M{P(hip)}Q{P(kn)} {P(an)}' if turn>0 else f'M{P(hip)}L{P(kn)}L{P(an)}'
    legs+=l(full,11,sk)+l(f'M{P(hip)}L{P(mid)}',15.5,bot,'dShort')+l(full,12.5,bot,'dTight')+l(full,16,bot,'dJog')
    legs+=f'<g transform="translate({an[0]} {an[1]}) rotate({turn})"><path d="M-8 0Q-9 -8 0 -8Q9 -8 8 0L9.500 20Q8.500 31 0 31Q-8.500 31 -9.500 20Z" fill="#DCE3EE"></path><path d="M-7 0Q-8 -7 0 -7Q8 -7 7 0L8 18Q7.500 27 0 27Q-7.500 27 -8 18Z" style="fill: {H("shoe")}"></path><path d="M-4 4H4M-4 10H4" stroke="#1B1412" stroke-opacity=".35" stroke-width="2" stroke-linecap="round"></path></g>'
'''+s[j:]
i=s.index("down=arm("); j=s.index('body=f')
s=s[:i]+'''# free hand: victory sign next to the cheek
hand=l('M-33 -69L-37.500 -83',4.200,sk)+l('M-30 -69.500L-28 -84',4.200,sk)+l('M-28 -64L-26 -68.500',3.600,sk)+f'<ellipse cx="-31.500" cy="-64" rx="5.800" ry="6.600" style="fill: {sk}"></ellipse>'+l('M-34 -65Q-30.500 -67.500 -27.500 -64',1.3,sD)
free=arm('M-14 -50L-35 -32L-32 -60',('M-14 -50L-27.500 -39','M-14 -50L-35 -32L-32.500 -55'),hand)
# the arm that holds the phone: shoulder, elbow, forearm growing towards the lens
from math import hypot
def taper(S,E,X,r,width,t1,cap):
    def unit(a,b): n=hypot(b[0]-a[0],b[1]-a[1]); return ((b[0]-a[0])/n,(b[1]-a[1])/n)
    u,v=unit(S,E),unit(E,X); a=(E[0]-u[0]*r,E[1]-u[1]*r); b=(E[0]+v[0]*r,E[1]+v[1]*r)
    pts=[S,((S[0]+a[0])/2,(S[1]+a[1])/2)]
    pts+=[((1-t)**2*a[0]+2*t*(1-t)*E[0]+t*t*b[0],(1-t)**2*a[1]+2*t*(1-t)*E[1]+t*t*b[1]) for t in [k/8 for k in range(9)]]
    pts+=[(b[0]+(X[0]-b[0])*k/8,b[1]+(X[1]-b[1])*k/8) for k in range(1,9)]
    L=[0]
    for p0,p1 in zip(pts,pts[1:]): L.append(L[-1]+hypot(p1[0]-p0[0],p1[1]-p0[1]))
    end=L[-1]*t1; q=[]
    for k in range(25):
        d=end*k/24; m=max(1,next((n for n,x in enumerate(L) if x>=d),len(L)-1)); f=(d-L[m-1])/(L[m]-L[m-1])
        q.append((pts[m-1][0]+(pts[m][0]-pts[m-1][0])*f,pts[m-1][1]+(pts[m][1]-pts[m-1][1])*f,d/L[-1]))
    up,dn=[],[]
    for k,(x,y,t) in enumerate(q):
        c=unit(q[max(0,k-1)],q[min(24,k+1)]); w=width(t)/2
        up.append((x+c[1]*w,y-c[0]*w)); dn.append((x-c[1]*w,y+c[0]*w))
    f=lambda z:f'{z[0]:.1f} {z[1]:.1f}'; e=(q[-1][0]+c[0]*cap,q[-1][1]+c[1]*cap); R=width(0)/2
    shape='M'+'L'.join(f(z) for z in up)+f'Q{f(e)} {f(dn[-1])}L'+'L'.join(f(z) for z in dn[-2::-1])+f'A{R:.1f} {R:.1f} 0 0 1 {f(up[0])}Z'
    return shape,f'M{f(up[-1])}Q{f(e)} {f(dn[-1])}'
bulge=lambda t:max(0,1-abs(t-.52)/.2)
W=lambda t:17+19*t**1.35+3*bulge(t)
S,E,X=(188,160),(244,188),(372,92)
skin,_=taper(S,E,X,20,W,1,0)
short,cuff=taper(S,E,X,20,lambda t:W(t)+3+10*t,.165,4)
lng,_=taper(S,E,X,20,lambda t:W(t)+4+3*t,1,0)
hold=p(skin,sk)+f'<path d="M243 179Q249 183 255 178" fill="none" stroke-width="2" stroke-linecap="round" style="stroke: {sD}"></path>'+p(short,top,'dSleeve')+l(cuff,2.4,tD,'dSleeve')+p(lng,top,'dLong')+l('M239 178Q246 184 255 178M243 187Q249 189 255 184',2,tD,'dLong')
'''+s[j:]
one('''<ellipse cx="-5.500" cy="-78" rx="1.700" ry="2.400" fill="#1B1412"></ellipse>''','''<ellipse cx="-5.500" cy="-78" rx="2.700" ry="3.100" fill="#FFFFFF"></ellipse><ellipse cx="-5.500" cy="-77.800" rx="1.800" ry="2.400" fill="#1B1412"></ellipse><circle cx="-4.900" cy="-78.900" r=".6" fill="#FFFFFF"></circle>''')
one('''<ellipse cx="5.500" cy="-78" rx="1.700" ry="2.400" fill="#1B1412"></ellipse>''','''<ellipse cx="5.500" cy="-78" rx="2.700" ry="3.100" fill="#FFFFFF"></ellipse><ellipse cx="5.500" cy="-77.800" rx="1.800" ry="2.400" fill="#1B1412"></ellipse><circle cx="6.100" cy="-78.900" r=".6" fill="#FFFFFF"></circle>''')
one('<ellipse cx="0" cy="96" rx="34" ry="16"','<ellipse cx="-3" cy="96" rx="36" ry="16"')
one('{legs+down+neck+body}','{legs}<g transform="translate(2 0) rotate(-5)">{neck+body+free}</g>')
one('width="480" height="720" viewBox="-60 -70 120 180" style="','width="480" height="720" viewBox="-60 -70 120 180" style="overflow: visible; ')
s=s.replace('<g transform="translate({CX} 278) scale(2.15)">','<g transform="translate({CX-4} 278) scale(2.15) rotate(9 0 -58)">')
i=s.index("grid='"); j=s.index('\n',i)
s=s[:i]+'''grid='<svg aria-hidden="true" width="342" height="424" viewBox="0 0 342 424" style="position: absolute; left: 0; top: 0; pointer-events: none"><path d="M114 0V424M228 0V424M0 141.500H342M0 282.500H342" stroke="#FFFFFF" stroke-opacity=".28" stroke-width="1"></path></svg>\''''+s[j:]
one('width: 342px; height: 280px; overflow: hidden"><div style="','width: {w}px; height: {h}px; overflow: hidden"><div style="position: absolute; left: 0; top: 0; width: 342px; height: 280px; transform-origin: 0 0; transform: translate({tx}px, {ty}px) scale({k})"><div style="')
one('{head}</div></div>','{head}</div></div></div>')
one('width="342" height="280" viewBox="0 0 342 280" style="display: block; position: absolute; left: 0; top: 0">{use(\'translate(-24 84)\')}','width="342" height="424" viewBox="0 0 342 424" style="display: block; position: absolute; left: 0; top: 0">{use(\'translate(-24 130)\')}')
i=s.index('def cam(u):'); t=s[i:]
b0=t.index('<div role="img" aria-label="Front'); b1=t.index('{grid}</sc-if>',b0); inner=t[b0:b1]
s=s[:i]+"def selfie(u,w,h,tx,ty,k):\n    use=lambda t:f'<g transform=\"{t}\"><use href=\"#{u}wg\"></use></g>'\n    return f'''"+inner+"'''\n"+t[:b0]+'{selfie(u,342,408,-101,-5,1.45)}'+t[b1:]
s=s.replace('M114 0V424M228 0V424M0 141.500H342M0 282.500H342','M114 0V408M228 0V408M0 136H342M0 272H342').replace('height="424" viewBox="0 0 342 424"','height="408" viewBox="0 0 342 408"')
open('selfie.py','w').write(s)
