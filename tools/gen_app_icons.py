"""يرسم الأيقونات البديلة الثمانية (الأصلية لا تتغير) (432px) من نفس شكل اللوجو. التشغيل من جذر المشروع."""
import random, math, shutil, os
from playwright.sync_api import sync_playwright
R=random.Random(7)
CR="M224.2 152.6A63.5 63.5 0 1 0 278.5 207.8A39 39 0 0 1 224.2 152.6Z"
ST="M258 153L262.47 164.85L275.12 165.44L265.23 173.35L268.58 185.56L258 178.6L247.42 185.56L250.77 173.35L240.88 165.44L253.53 164.85Z"
def inside():
    while True:
        x,y=R.uniform(150,280),R.uniform(150,280)
        if math.hypot(x-215,y-215.5)<63.5 and math.hypot(x-254.8,y-176.8)>39: return x,y
def grad(i,cols,x2=1,y2=1): return f'<linearGradient id="{i}" x1="0" y1="0" x2="{x2}" y2="{y2}">'+''.join(f'<stop offset="{n/(len(cols)-1)}" stop-color="{c}"/>' for n,c in enumerate(cols))+'</linearGradient>'
def shape(fill,extra=''): return f'<path d="{CR}" fill="{fill}" {extra}/><path d="{ST}" fill="{fill}" {extra}/>'
def R_h(x,y): return 38+int(x+y)%9
def fur():
    o=shape('#c99a3f')
    for x,y in sorted((inside() for _ in range(2600)),key=lambda p:p[1]):
        a=math.atan2(y-215,x-215)+R.uniform(-.5,.5); l=R.uniform(6,12); h=R_h(x,y)
        o+=f'<path d="M{x:.1f} {y:.1f}q{math.cos(a)*l*.6:.1f} {math.sin(a)*l*.3:.1f} {math.cos(a)*l:.1f} {math.sin(a)*l+2:.1f}" stroke="hsl({h},82%,{R.randint(55,86)}%)" stroke-width="1.1" fill="none" stroke-linecap="round"/>'
    for _ in range(260):
        x,y=R.uniform(246,270),R.uniform(159,181); o+=f'<path d="M258 171L{x:.1f} {y:.1f}" stroke="hsl(45,100%,{R.randint(55,85)}%)" stroke-width=".8" opacity=".8"/>'
    return '#24805c','#0c3d2c',o
def satin():
    s=''.join(f'<rect x="{120+i*15}" y="100" width="15" height="240" fill="url(#r{i%3})" transform="rotate(38 215 215)"/>' for i in range(-3,16))
    d=grad('r0',['#8d0f4a','#ff6fae','#b0145e'],1,0)+grad('r1',['#a06a00','#ffe08a','#b98208'],1,0)+grad('r2',['#06607a','#6fe6f2','#08728c'],1,0)
    return '#3a0a2a','#12040f',f'<defs>{d}<clipPath id="c"><path d="{CR}"/><path d="{ST}"/></clipPath></defs><g clip-path="url(#c)">{s}<path d="M150 235Q190 160 280 150V175Q200 190 165 260Z" fill="#fff" opacity=".35"/></g>'+shape('none','stroke="#fff" stroke-opacity=".5"')
def gold():
    d=grad('g',['#fff6c2','#e6a817','#7a4b00','#ffd95a','#a86e05'])
    drips=''.join(f'<path d="M{x-4} {y}Q{x-2} {y+l*.6} {x-5} {y+l}a5.5 5.5 0 1 0 10 0Q{x+2} {y+l*.6} {x+4} {y}Z" fill="url(#g)"/>' for x,y,l in ((184,264,14),(209,274,22),(236,271,11)))
    return '#2b2b30','#050506',f'<defs>{d}</defs>'+shape('url(#g)')+drips+'<path d="M163 205Q166 250 205 268" stroke="#fff" stroke-width="5" fill="none" stroke-linecap="round" opacity=".7"/>'
def holo():
    d=grad('h',['#7dffea','#8aa8ff','#e58bff','#ffb3c7','#fff59a','#7dffea'])
    return '#14163a','#04050f',f'<defs>{d}</defs>'+''.join(shape('none',f'stroke="url(#h)" stroke-width="1.6" opacity="{.6-i*.15}" transform="translate({-i*5} {i*4})"') for i in (3,2,1))+shape('url(#h)','stroke="#fff" stroke-width="1.5"')+f'<ellipse cx="185" cy="210" rx="12" ry="34" fill="#fff" opacity=".45" transform="rotate(20 185 210)"/>'
def stitch():
    o=shape('#8c5a2b')
    cols=['#ff5a4f','#ffc247','#2fbf8f','#3f8efc','#fff1d0']
    for gx in range(150,282,6):
        for gy in range(150,282,6):
            x,y=gx+3,gy+3
            cr=math.hypot(x-215,y-215.5)<62 and math.hypot(x-254.8,y-176.8)>40
            star=math.hypot(x-258,y-171)<11
            if cr or star:
                c='#ffd23f' if star else cols[int(math.hypot(x-254.8,y-176.8)//11)%5]
                o+=f'<path d="M{gx+1} {gy+1}l4 4M{gx+5} {gy+1}l-4 4" stroke="{c}" stroke-width="2.2" stroke-linecap="round"/>'
    return '#e9dcc0','#bfa878',o+shape('none','stroke="#5a3617" stroke-width="2" stroke-dasharray="5 4"')
def neon():
    o=''.join(shape('none',f'stroke="{c}" stroke-width="{w}" opacity="{a}" stroke-linejoin="round"') for c,w,a in (('#ff2bd6',16,.15),('#ff2bd6',9,.35),('#ff6be4',4.5,1),('#fff',1.5,1)))
    return '#1c1240','#06040f',o
def crystal():
    g={}
    n=11; 
    for i in range(n+1):
        for j in range(n+1): g[i,j]=(145+i*13+R.uniform(-5,5),145+j*13+R.uniform(-5,5))
    t=''
    for i in range(n):
        for j in range(n):
            for tri in (((i,j),(i+1,j),(i,j+1)),((i+1,j),(i+1,j+1),(i,j+1))):
                t+='<path d="M'+'L'.join(f'{g[k][0]:.1f} {g[k][1]:.1f}' for k in tri)+f'Z" fill="hsl({R.randint(165,215)},85%,{R.randint(35,88)}%)" stroke="#fff" stroke-width=".5"/>'
    return '#0d3b4f','#031018',f'<defs><clipPath id="c"><path d="{CR}"/><path d="{ST}"/></clipPath></defs><g clip-path="url(#c)">{t}</g>'+shape('none','stroke="#e8ffff" stroke-width="2"')
def jelly():
    d=grad('j',['#d8ff6b','#35d07f','#067a5b'],0,1)
    bub=''.join(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{R.uniform(1,4):.1f}" fill="#fff" opacity=".4"/>' for x,y in (inside() for _ in range(38)))
    return '#ff8fb8','#b92d68',f'<defs>{d}</defs><ellipse cx="215" cy="286" rx="55" ry="7" fill="#000" opacity=".22"/>'+shape('url(#j)','stroke="#eaffd0" stroke-width="2.5"')+bub+'<path d="M166 194Q174 170 196 160" stroke="#fff" stroke-width="9" fill="none" stroke-linecap="round" opacity=".75"/>'
res='app/src/main/res/drawable-nodpi'; www='app/src/main/assets/www/images/icons'
os.makedirs(www,exist_ok=True)
with sync_playwright() as p:
    b=p.chromium.launch(); pg=b.new_page(viewport={'width':432,'height':432})
    for i,f in zip((8,2,3,4,5,6,7,1),(fur,satin,gold,holo,stitch,neon,crystal,jelly)):
        a,z,art=f()
        pg.set_content(f'<style>body{{margin:0}}</style><svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108"><defs><radialGradient id="bg"><stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{z}"/></radialGradient></defs><rect width="108" height="108" fill="url(#bg)"/><g transform="translate(54 54) scale(.4) translate(-215 -215)">{art}</g></svg>')
        pg.screenshot(path=f'{res}/aic_{i}.png'); shutil.copy(f'{res}/aic_{i}.png',f'{www}/aic_{i}.png')
    b.close()
