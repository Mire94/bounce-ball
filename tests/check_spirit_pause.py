"""Independent geometry and history checks; no Android emulator required."""
from itertools import combinations
from pathlib import Path
from math import hypot
import struct
import re

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ART=ROOT/'app/src/main/res/drawable-nodpi/spirit_ball.webp'
d=ART.read_bytes()
assert d[:4]==b'RIFF' and d[8:16]==b'WEBPVP8X'
assert struct.unpack_from('<I',d,4)[0]+8==len(d)
assert d[20] & 0x10
assert [1+int.from_bytes(d[i:i+3],'little') for i in (24,27)]==[256,256]
assert len(d)<48*1024
print(f'PASS: alpha orb sprite, {len(d)/1024:.1f} KiB compressed; 256 KiB decoded (ARGB).')

def safe(w,h,il,it,ir,ib):
    l,t,r,b=il,it,w-ir,h-ib
    margin=min(r-l,b-t)*.044
    return l+margin,t+margin,r-margin,b-margin
def pause(safe_box):
    l,t,r,b=safe_box;sh=b-t
    width=min((r-l)*.94,sh*1.38)
    ptop=t+sh*.11; pbot=t+sh*.89
    pl=(l+r-width)/2;pr=pl+width
    pad=min((pbot-ptop)*.08,width*.045);gap=pad*.65
    left=pl+pad;right=pr-pad
    start=ptop+(pbot-ptop)*.33;end=pbot-pad
    bh=(end-start-gap*2)/3;bw=(right-left-gap)/2
    title=(left,ptop+pad*.6,right,ptop+(pbot-ptop)*.27)
    boxes=[(left,start,right,start+bh)]
    for i in range(4):
        x=left+i%2*(bw+gap);y=start+(1+i//2)*(bh+gap)
        boxes.append((x,y,x+bw,y+bh))
    return (pl,ptop,pr,pbot),[title]+boxes
def inside(a,b):
    return a[2]>a[0] and a[3]>a[1] and a[0]>=b[0]-1e-6 and a[1]>=b[1]-1e-6 and a[2]<=b[2]+1e-6 and a[3]<=b[3]+1e-6
def overlap(a,b):
    return a[0]<b[2]-1e-6 and a[2]>b[0]+1e-6 and a[1]<b[3]-1e-6 and a[3]>b[1]+1e-6

sizes=[(1280,720,20,20,20,20),(1920,1080,30,30,30,30),
       (2400,1080,110,20,20,20),(2340,1080,20,20,110,20),
       (1024,768,10,10,10,10),(800,480,10,10,10,10),
       (720,1280,20,20,20,20),(480,320,10,10,10,10)]
cases=0
for size in sizes:
    bounds=safe(*size)
    panel,boxes=pause(bounds)
    assert len(boxes)==6 and inside(panel,bounds)
    assert all(inside(a,panel) for a in boxes)
    assert not any(overlap(a,b) for a,b in combinations(boxes,2))
    assert boxes[1][2]-boxes[1][0]>2*(boxes[2][2]-boxes[2][0])
    assert all(b[3]-b[1]>=size[1]*.095 for b in boxes[1:])
    cases+=1
print(f'PASS: {cases} compact pause menu layouts across screen sizes and cutouts; full-width Resume and four equally sized secondary buttons.')

# Equivalent bounded history model: positions advance solely in playing steps.
trail_code=(SRC/'SpiritTrail.kt').read_text()
art_code=(SRC/'SpiritArt.kt').read_text()
capacity=int(re.search(r'const val CAPACITY = (\d+)',trail_code)[1])
sample_steps=int(re.search(r'const val SAMPLE_STEPS = (\d+)',trail_code)[1])
max_age=capacity*sample_steps
max_distance=float(re.search(r'const val MAX_DISTANCE = ([\d.]+)f',trail_code)[1])
samples=[]; tick=0; last=(0,0)
def reset(point):
    global samples,tick,last
    samples=[];tick=0;last=point
def step(point):
    global samples,tick,last
    tick+=1
    if tick%sample_steps:return
    dist=hypot(point[0]-last[0],point[1]-last[1])
    if dist>max_distance:reset(point);return
    if dist>=.01:samples=(samples+[(last,tick-sample_steps)])[-capacity:]
    last=point
def centerline(point, history):
    points=[point];distance=[0];last_unit=None;opacity=0
    for (tx,ty),strength in history:
        dx=tx-points[-1][0];dy=ty-points[-1][1];d=hypot(dx,dy)
        if strength<=0:break
        if d<.008:continue
        ux,uy=dx/d,dy/d
        if last_unit is not None and ux*last_unit[0]+uy*last_unit[1]<-.25:break
        remaining=max_distance-distance[-1]
        if remaining<=.001:break
        used=min(d,remaining)
        points.append((points[-1][0]+ux*used,points[-1][1]+uy*used))
        distance.append(distance[-1]+used)
        if len(points)==2:opacity=strength
        last_unit=(ux,uy)
        if used<d:break
    return points,distance,opacity
def visible(point):
    return centerline(point,[(p,max(0,1-(tick-ts)/max_age)) for p,ts in reversed(samples)])
for i in range(1,121):step((i*5.2/120,0))
points,dist,opacity=visible(last)
assert 1.0<dist[-1]<max_distance and 1<len(points)<=capacity+1 and len(samples)<=capacity
before=visible(last)
assert visible(last)==before # no simulation while paused
point=last
for _ in range(max_age):step(point)
assert len(visible(point)[0])==1
reset((100,50))
assert len(visible((100,50))[0])==1
for i in range(1,121):step((100,50+i*22/120))
assert abs(visible(last)[1][-1]-max_distance)<1e-6
for _ in range(sample_steps):step((200,10))
assert not samples
print('PASS: bounded wind follows motion, fades after stopping, freezes on pause, resets on teleport and limits curved fall streaks.')

# Full-width head, monotonic taper, symmetric normals and tip closure for
# horizontal, climbing, falling and twisting centerlines. Width is relative
# to the exact same HB radius used to draw the orb and resolve collision.
radius=.4
curves=[[(0,0),(-.3,0),(-.8,0),(-1.4,0)],
        [(0,0),(0,-.4),(0,-1),(0,-3)],
        [(0,0),(-.2,.1),(-.5,.4),(-1,.6),(-1.5,.6)],
        [(0,0),(.3,.15),(.65,.5),(1,.8),(1.5,.85)]]
for curve in curves:
    points,dist,_=centerline(curve[0],[(p,1) for p in curve[1:]])
    width=[radius*(1-(d/dist[-1])**2) for d in dist]
    assert abs(width[0]*2-2*radius)<1e-6 and abs(width[-1])<1e-6
    assert all(a>=b for a,b in zip(width,width[1:]))
    for i,(x,y) in enumerate(points):
        a=points[max(0,i-1)];b=points[min(len(points)-1,i+1)]
        dx=b[0]-a[0];dy=b[1]-a[1];d=hypot(dx,dy)
        nx,ny=-dy/d,dx/d
        assert abs(hypot(nx,ny)-1)<1e-6
        edges=((x+nx*width[i],y+ny*width[i]),(x-nx*width[i],y-ny*width[i]))
        assert abs(hypot(edges[0][0]-edges[1][0],edges[0][1]-edges[1][1])-width[i]*2)<1e-6
    assert dist[-1]<=max_distance+1e-6
points,_,_=centerline((0,0),[((-.3,0),1),((.2,0),1),((.7,0),1)])
assert len(points)==2,"sharp reversal must stop the older wake"
assert 'radius, 0f, 1f, 0f' in art_code and 'radius * (1f - u * u)' in art_code
assert 'windPath.quadTo' in art_code and 'if (!low) {' in art_code
print('PASS: wind root equals the ball diameter, curved edges taper to a point, sharp reversals do not fold; 4 paths Smooth / 2 Low.')
# Only trail paint opacity is reduced, not sprite opacity or trail shape.
factors = [float(v) for v in re.findall(r'paint.alpha = \(255f \* ([\d.]+)f \* wakeFade\)',art_code)]
assert factors == [0.72,0.65]
assert 'paint.shader = null\n        paint.alpha = 255' in art_code
print('PASS: wind body opacity reduced 28%, highlights reduced 35%, paint opacity restored after drawing.')

game=(SRC/'GameView.kt').read_text(); menu=(SRC/'MenuArt.kt').read_text()
assert 'MenuArt(spiritArt, context.resources)' in game and 'spiritArt.draw(c, bx, by, br' in game and 'spiritArt.draw(c, bx, by, br' in menu
assert 'hudArt.drawLife(c,hud.life,' in game and 'spiritArt.draw(c,x,y,radius,skin=skin)' in (SRC/'HudArt.kt').read_text()
assert 'B_PAUSE_CONTROLS' not in game and 'B_PAUSE_BACK' not in game and 'pauseControls' not in game
assert 'if (paused) resumeGame()' in game
assert 'if (screen != Screen.GAME || paused)' in game
# Exactly five pause actions; controls remain editable in the shared Settings page.
paused_buttons=game.split('private fun currentButtons()',1)[1].split('cachedButtons = out',1)[0]
assert re.findall(r'out.add\(menuBtn\((B_\w+),.*?boxes\[\d\]',paused_buttons)==['B_RESUME','B_RESTART','B_SETTINGS','B_MENU','B_QUIT']
settings=game.split('Screen.SETTINGS -> {',1)[1].split('Screen.RESET_CONFIRM ->',1)[0]
assert 'menuBtn(B_CTL,' in settings and 'menuBtn(B_HAND,' in settings
for label in ('B_SETTINGS', 'B_LEVELS', 'B_NEW_GAME'):
    assert label+' -> openMenuPage(' in game
assert 'if (screen == Screen.GAME && paused) menuFromPause = true' in game
assert 'B_BACK -> backFromMenuPage()' in game
assert 'screen = Screen.GAME // still paused' in game
assert 'if (menuFromPause) goMenu() // discard the paused run only after confirmation' in game
print('PASS: shared ball art references, pause navigation, and existing preference actions wired.')
print('Independent layout/history model; real device rendering and input still need testing.')
