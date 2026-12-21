"""Generate an inspectable source-map atlas; this is NOT an Android screenshot.
Requires Pillow. Uses the exact compiled profiles, markers, themes and decks.
"""
from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tests'))
from validate_levels import read_levels,read_ground,read_profiles,decode,RATE,support_center
W,CW,CH=1920,920,174
pad=24
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def f(size,b=False): return ImageFont.truetype(bold if b else font,size)
themes=['FOREST','ISLAND','VILLAGE','MOUNTAIN','CITY','ROOFTOP']
accents=['#a3d077','#7eded2','#f8d096','#b5e2f6','#ffbb61','#6be6ef']
fills=['#44523b','#6d634c','#73553d','#506374','#4a535b','#354b62']
bg='#111c27'; panel='#182633'; text='#e9f1f8';dim='#93aab9'
levels=read_levels();gs=read_ground();rs=read_profiles()
im=Image.new('RGB',(W,142+CH*15+pad),bg);d=ImageDraw.Draw(im)
d.text((pad,15),'BOUNCE SPIRIT  /  FULL COURSE ATLAS',font=f(46,True),fill=text)
d.text((pad,77),'Exact source geometry · 30 new courses · six themed worlds · schematic, not a gameplay screenshot',font=f(23),fill=dim)
for i,((name,rows,_),g,r) in enumerate(zip(levels,gs,rs)):
    g=decode(g);roof=decode(r[1:]);w=len(rows[0]);world=i//5
    x=pad+(i%2)*(CW+24);y=130+(i//2)*CH
    d.rounded_rectangle((x,y,x+CW,y+CH-10),radius=10,fill=panel)
    d.text((x+12,y+7),f'{i+1:02d}  {name}',font=f(20,True),fill=text)
    d.text((x+CW-14,y+10),themes[world],font=f(16,True),fill=accents[world],anchor='ra')
    top=y+42;bottom=y+CH-28; left=x+10;right=x+CW-10
    vals=[q for q in g if q is not None];mn=min(vals)-4;mx=max(vals)+2
    sx=(right-left)/w;sy=(bottom-top)/(mx-mn)
    X=lambda q:left+q*sx
    Y=lambda q:max(top,min(bottom,top+(q-mn)*sy))
    start=0
    while start<len(g)-1:
        if g[start] is None or g[start+1] is None:start+=1;continue
        a=start
        while start<len(g)-1 and g[start] is not None and g[start+1] is not None:start+=1
        line=[(X(k/RATE),Y(g[k])) for k in range(a,start+1)]
        d.polygon(line+[(line[-1][0],bottom),(line[0][0],bottom)],fill=fills[world])
        d.line(line,fill=accents[world],width=2)
    j=0
    while j<len(roof)-1:
        if roof[j]==roof[j+1]==0:j+=1;continue
        a=j
        while j<len(roof)-1 and (roof[j]>0 or roof[j+1]>0):j+=1
        line=[(X(k/RATE),Y(roof[k])) for k in range(a,j+1)]
        d.polygon([(line[0][0],top)]+line+[(line[-1][0],top)],fill=fills[world])
        d.line(line,fill=accents[world],width=1)
    for r,row in enumerate(rows):
        for c,ch in enumerate(row):
            xx=X(c+.5);yy=Y(r+.5)
            if ch=='=':d.line((X(c),Y(r),X(c+1),Y(r)),fill='#d5dde2',width=3)
            elif ch in '~!x' and r>0 and rows[r-1][c]!=ch:d.rectangle((X(c),Y(r+.35),X(c+1),bottom),fill={'~':'#257d9b','!':'#bc6538','x':'#263540'}[ch])
            elif ch=='o':
                yy=Y(min(r+.5,support_center(g,c+.5,.34)-.035))
                d.ellipse((xx-1.6,yy-1.6,xx+1.6,yy+1.6),outline='#ffda73')
            elif ch in '^avhp':d.rectangle((xx-1.3,yy-2.8,xx+1.3,yy+2.8),fill='#f58a89')
            elif ch in 'SCGb':d.ellipse((xx-2.4,yy-2.4,xx+2.4,yy+2.4),fill={'S':'#7bbdff','C':'#edb970','G':'#88edb2','b':'#f3f0cb'}[ch])
    d.text((x+12,bottom+3),f'{w} tiles  •  {max(vals)-min(vals):.1f} tile relief',fill=dim,font=f(13))
    d.text((x+CW-12,bottom+3),'gold: rings  •  red: traps  •  white: decks',fill=dim,font=f(13),anchor='ra')
im.save(ROOT/'docs/level-layout-atlas.png',optimize=True)
