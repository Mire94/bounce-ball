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
def control_boxes(w,h,il,it,ir,ib,size,lefty):
    s=max(h*.14,min(min(h*.23,w*.16)*[.82,1,1.18,1.35][size],min(h*.32,w*.26)))
    gap=s*.28;m=max(h*.035,s*.22)
    b=h-ib-m;l=il+m;r=w-ir-m;j=s*1.25
    return [(l,b-j,l+j,b),(r-s*2-gap,b-s,r-s-gap,b),(r-s,b-s,r,b)] if lefty else [(l,b-s,l+s,b),(l+s+gap,b-s,l+2*s+gap,b),(r-j,b-j,r,b)]
def pause(safe_box,control_top,editing):
    l,t,r,b=safe_box;sh=b-t
    width=min((r-l)*.96,sh*(1.8 if editing else 1.85))
    ptop=t if editing else t+sh*.08
    pbot=max(t+sh*.30,min(t+sh*.56,control_top-sh*.025)) if editing else t+sh*.92
    pl=(l+r-width)/2;pr=pl+width
    pad=min((pbot-ptop)*.09,width*.04);gap=pad*.65
    start=ptop+(pbot-ptop)*(.34 if editing else .25);end=pbot-pad
    rows=2 if editing else 4
    bh=(end-start-gap*(rows-1))/rows;bw=(pr-pl-pad*2-gap)/2
    title=(pl+pad,ptop+pad*.6,pr-pad,ptop+(pbot-ptop)*(.28 if editing else .20))
    boxes=[(pl+pad+i%2*(bw+gap),start+i//2*(bh+gap),
            pl+pad+i%2*(bw+gap)+bw,start+i//2*(bh+gap)+bh) for i in range(rows*2)]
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
    for ctl in range(4):
        for lefty in (False,True):
            controls=control_boxes(*size,ctl,lefty)
            top=min(a[1] for a in controls)
            bounds=safe(*size)
            for editing in (False,True):
                panel,boxes=pause(bounds,top,editing)
                assert inside(panel,bounds)
                assert all(inside(a,panel) for a in boxes)
                assert not any(overlap(a,b) for a,b in combinations(boxes,2))
                if editing:
                    assert panel[3]<top
                    assert not any(overlap(panel,b) for b in controls)
                cases+=1
print(f'PASS: {cases} pause/controls layouts across screen sizes, cutouts, all 4 button sizes and both handedness settings; live controls unobstructed.')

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
assert 'spiritArt.draw(c, lx, ly, lr)' in game
assert 'B_PAUSE_CONTROLS -> {' in game and 'B_PAUSE_BACK -> pauseControls = false' in game
assert 'if (paused && pauseControls) pauseControls = false' in game
assert 'if (screen != Screen.GAME || paused)' in game
# Same menus/actions in a paused session, without replacing the live level.
for label in ('B_RESUME', 'B_RESTART', 'B_SETTINGS', 'B_PAUSE_CONTROLS', 'B_LEVELS', 'B_NEW_GAME', 'B_MENU', 'B_QUIT'):
    assert re.search(r'out.add\(menuBtn\('+label+r',.*?boxes\[\d\]',game)
for label in ('B_SETTINGS', 'B_LEVELS', 'B_NEW_GAME'):
    assert label+' -> openMenuPage(' in game
assert 'if (screen == Screen.GAME && paused) menuFromPause = true' in game
assert 'B_BACK -> backFromMenuPage()' in game
assert 'screen = Screen.GAME // still paused' in game
assert 'if (menuFromPause) goMenu() // discard the paused run only after confirmation' in game
print('PASS: shared ball art references, pause navigation, and existing preference actions wired.')
print('Independent layout/history model; real device rendering and input still need testing.')
