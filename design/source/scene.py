CSS='''.w{animation:sl linear infinite}@keyframes sl{to{transform:translateX(-780px)}}
.w1{animation-duration:90s}.w2{animation-duration:26s}.w3{animation-duration:9s}.w4{animation-duration:2.8s}
.eb{animation:eb 5s ease-in-out infinite alternate}@keyframes eb{to{transform:translateY(7px)}}
.gl{animation:gl 1.6s ease-in-out infinite alternate}@keyframes gl{to{opacity:.45}}
.j{animation:.706s linear infinite}.f{animation-delay:-.353s}
.bob{animation-name:bob}@keyframes bob{0%,50%,100%{transform:translateY(1px)}15%,65%{transform:translateY(3px)}38%,88%{transform:translateY(-7px)}}
.th{animation-name:th}@keyframes th{0%,100%{transform:rotate(-30deg)}15%{transform:rotate(-5deg)}35%{transform:rotate(26deg)}50%{transform:rotate(18deg)}65%{transform:rotate(-14deg)}80%{transform:rotate(-50deg)}92%{transform:rotate(-43deg)}}
.kn{animation-name:kn}@keyframes kn{0%,100%{transform:rotate(14deg)}15%{transform:rotate(30deg)}35%{transform:rotate(16deg)}50%{transform:rotate(78deg)}65%{transform:rotate(112deg)}80%{transform:rotate(84deg)}92%{transform:rotate(34deg)}}
.an{animation-name:an}@keyframes an{0%,100%{transform:rotate(4deg)}15%{transform:rotate(-25deg)}35%{transform:rotate(14deg)}60%{transform:rotate(22deg)}85%{transform:rotate(-6deg)}}
.ar{animation-name:ar;animation-timing-function:ease-in-out}@keyframes ar{0%,100%{transform:rotate(46deg)}48%{transform:rotate(-34deg)}}
.el{animation-name:el;animation-timing-function:ease-in-out}@keyframes el{0%,100%{transform:rotate(-78deg)}48%{transform:rotate(-104deg)}}
.bob{transform:translateY(-6px)}.th{transform:rotate(-43deg)}.kn{transform:rotate(34deg)}.th.f{transform:rotate(22deg)}.kn.f{transform:rotate(45deg)}.an.f{transform:rotate(16deg)}.ar{transform:rotate(35deg)}.el{transform:rotate(-82deg)}.ar.f{transform:rotate(-28deg)}.el.f{transform:rotate(-102deg)}
.stop .j{animation:none;transform:none}.stop .ar{transform:rotate(6deg)}.stop .el{transform:rotate(-18deg)}.stop .w,.stop .eb,.stop .gl{animation-play-state:paused}
@media (prefers-reduced-motion:reduce){.w,.eb,.gl,.j{animation:none}}'''
SK,SD,SH,SHD,BL,BD='#D79A6C','#96613F','#FF7A59','#C2512F','#6E97FF','#4465BD'
def ln(y2,w,c,y1=0): return f'<line x1="0" y1="{y1}" x2="0" y2="{y2}" stroke="{c}" stroke-width="{w}" stroke-linecap="round"></line>'
def leg(sk,sho,shoe,f):
    return f'<g class="j th{f}">{ln(40,13,sk)}{ln(20,19,sho)}<g transform="translate(0 40)"><g class="j kn{f}">{ln(38,10,sk)}{ln(36,10,shoe,31)}<g transform="translate(0 38)"><g class="j an{f}"><path d="M-7 -4H4C8 0 14 1 18 3Q21 5 20 9H-7Q-9 2 -7 -4Z" fill="{shoe}"></path><path d="M-8 8H20" stroke="{BL}" stroke-width="3" stroke-linecap="round"></path></g></g></g></g></g>'
def arm(sk,sl,f):
    return f'<g transform="translate(0 -47)"><g class="j ar{f}">{ln(25,9,sk)}{ln(12,13,sl)}<g transform="translate(0 25)"><g class="j el{f}">{ln(21,8,sk)}<circle cx="0" cy="24" r="5.500" fill="{sk}"></circle></g></g></g></g>'
# near arm swings against the near leg, so the near arm uses the undelayed cycle that starts swung back
runner=f'''<g transform="translate(190 303) scale(1.12) translate(-190 -303)"><ellipse cx="190" cy="304" rx="42" ry="5" fill="#000000" opacity=".45"></ellipse><g transform="translate(185 217)"><g class="j bob"><g transform="rotate(9)">{arm(SD,SHD,' f')}</g>{leg(SD,BD,'#B9BEC9',' f')}{leg(SK,BL,'#FFFFFF','')}<g transform="rotate(9)"><path d="M-10 4L-12 -44Q-11 -56 0 -56Q12 -56 13 -43L10 4Q0 8 -10 4Z" fill="{SH}"></path><path d="M-11.500 -27L12 -27" stroke="#FFFFFF" stroke-width="4"></path><path d="M1 -54L4 -66" stroke="{SK}" stroke-width="9" stroke-linecap="round"></path><g transform="translate(-1 6)"><path d="M-6 -77Q-6 -91 6 -91Q18 -91 18 -78L21 -73L18 -71Q18 -62 9 -62Q-6 -62 -6 -77Z" fill="{SK}"></path><path d="M-8 -78Q-8 -95 6 -95Q19 -95 19 -82L30 -80Q31 -77 28 -77L-8 -77Z" fill="#FFFFFF"></path><path d="M2 -74Q0 -90 6 -98" fill="none" stroke="{BL}" stroke-width="4" stroke-linecap="round"></path><circle cx="2" cy="-73" r="6.500" fill="{BL}"></circle></g>{arm(SK,SH,'')}</g></g></g></g>'''
def twice(s): return s+f'<g transform="translate(780 0)">{s}</g>'
def wave(y,p,h,c,w,n=780,dash=''):
    d=f'M0 {y}'+''.join(f'q{p/4:g} {-h} {p/2:g} 0t{p/2:g} 0' for _ in range(int(n*2/p)))
    return f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round"{dash}></path>'
hills='<path d="M0 170L40 158Q90 132 150 150Q190 160 230 170ZM430 170Q500 140 560 146Q620 152 690 170Z" fill="#0C1B33"></path><g fill="#FFD9A0"><circle cx="96" cy="156" r="1.500"></circle><circle cx="110" cy="160" r="1.500"></circle><circle cx="136" cy="158" r="1.500"></circle><circle cx="540" cy="158" r="1.500"></circle><circle cx="566" cy="161" r="1.500"></circle><circle cx="602" cy="163" r="1.500"></circle></g>'
def palm(x,y,s): return f'<g transform="translate({x} {y}) scale({s})"><path d="M0 0Q-4 -50 14 -104" fill="none" stroke="#3A2C2A" stroke-width="8" stroke-linecap="round"></path><g fill="none" stroke="#1F6B57" stroke-width="8" stroke-linecap="round"><path d="M14 -104Q-14 -126 -36 -100"></path><path d="M14 -104Q-4 -142 -30 -136"></path><path d="M14 -104Q24 -144 50 -138"></path><path d="M14 -104Q44 -124 62 -96"></path><path d="M14 -104Q34 -104 42 -78"></path></g></g>'
sand='<g fill="#7A6E80"><circle cx="60" cy="316" r="2.500"></circle><circle cx="210" cy="332" r="3"></circle><circle cx="430" cy="312" r="2"></circle><circle cx="560" cy="340" r="3"></circle><circle cx="700" cy="320" r="2.500"></circle></g><g stroke="#352E3A" stroke-width="4" stroke-linecap="round"><path d="M20 326h34M150 312h22M300 340h46M480 324h30M620 314h20M730 338h30"></path></g><path d="M350 318l4 -9 4 9 9 1 -7 6 2 9 -8 -5 -8 5 2 -9 -7 -6z" fill="#FF9C7E"></path><path d="M640 334a10 10 0 0 1 20 0z" fill="#F3E3D3"></path>'
def scene(view,h):
    foam='M0 266'+'q32.500 -13 65 0t65 0'*12+'V300H0Z'
    return f'''<svg class="{{{{cls}}}}" role="img" aria-label="Character running on the beach at night" width="390" height="{h}" viewBox="{view}" preserveAspectRatio="xMidYMid slice" style="display: block; position: absolute; inset: 0"><rect x="0" y="-60" width="390" height="500" fill="#000000"></rect>
<g fill="#FFFFFF" opacity=".7"><circle cx="38" cy="96" r="1.300"></circle><circle cx="92" cy="30" r="1.500"></circle><circle cx="150" cy="70" r="1.200"></circle><circle cx="248" cy="22" r="1.400"></circle><circle cx="300" cy="104" r="1.200"></circle><circle cx="356" cy="56" r="1.500"></circle></g>
<path d="M30 110Q195 -10 360 110" fill="none" stroke="#3B4150" stroke-width="2" stroke-dasharray="1 9" stroke-linecap="round"></path><g style="transform: translate({{{{mx}}}}px, {{{{my}}}}px)"><circle cx="0" cy="0" r="21" fill="#FFF3D6"></circle></g>
<g class="w w1">{twice(hills)}</g><rect x="0" y="169" width="390" height="120" fill="#0D2C54"></rect><rect x="0" y="196" width="390" height="90" fill="#114070"></rect><rect x="0" y="230" width="390" height="60" fill="#17568F"></rect>
<g style="transform: translate({{{{mx}}}}px, 0px)"><g class="gl" stroke="#A9C6E8" stroke-width="3" stroke-linecap="round"><path d="M-20 176h40M-13 186h26M-24 197h20M4 197h17M-10 210h24M-18 224h12M2 224h14M-7 240h16"></path></g></g>
<g class="w w2">{wave(205,130,5,'#2C74B4',2.5)}{wave(236,97.5,7,'#4C97D6',3)}</g>
<rect x="0" y="282" width="390" height="160" fill="#453C4A"></rect><g class="eb"><g class="w w3"><path d="{foam}" fill="#EAF4FF" transform="translate(0 6)"></path><path d="{foam}" fill="#332D3B" transform="translate(0 15)"></path></g></g><rect x="0" y="296" width="390" height="150" fill="#453C4A"></rect>
<g class="w w3">{twice(palm(120,300,1.15)+palm(560,302,.95))}</g><g class="w w4">{twice(sand)}</g>{runner}</svg>'''
