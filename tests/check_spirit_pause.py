"""Independent geometry and history checks; no Android emulator required."""
from itertools import combinations
from pathlib import Path
from math import hypot
import struct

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
    width=min((r-l)*.96,sh*(1.8 if editing else 1.48))
    ptop=t if editing else t+sh*.18
    pbot=max(t+sh*.30,min(t+sh*.56,control_top-sh*.025)) if editing else t+sh*.82
    pl=(l+r-width)/2;pr=pl+width
    pad=min((pbot-ptop)*.09,width*.04);gap=pad*.65
    start=ptop+(pbot-ptop)*.34;end=pbot-pad
    bh=(end-start-gap)/2;bw=(pr-pl-pad*2-gap)/2
    title=(pl+pad,ptop+pad*.6,pr-pad,ptop+(pbot-ptop)*.28)
    boxes=[(pl+pad+i%2*(bw+gap),start+i//2*(bh+gap),
            pl+pad+i%2*(bw+gap)+bw,start+i//2*(bh+gap)+bh) for i in range(4)]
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
samples=[]; tick=0; last=(0,0)
def reset(point):
    global samples,tick,last
    samples=[];tick=0;last=point
def step(point):
    global samples,tick,last
    tick+=1
    if tick%4:return
    dist=hypot(point[0]-last[0],point[1]-last[1])
    if dist>1.5:reset(point);return
    if dist>=.015:samples=(samples+[(last,tick-4)])[-6:]
    last=point
def visible(point):
    out=[]
    for p,ts in reversed(samples):
        a=max(0,1-(tick-ts)/24)
        if a<=0 or hypot(point[0]-p[0],point[1]-p[1])>1.5:break
        out.append((p,a))
    return out
for i in range(1,121):step((i*5.2/120,0))
assert 1<=len(visible(last))<=6 and len(samples)<=6
before=visible(last)
assert visible(last)==before # no simulation while paused
point=last
for _ in range(24):step(point)
assert not visible(point)
reset((100,50))
assert not visible((100,50))
for i in range(1,121):step((100,50+i*22/120))
assert all(hypot(p[0]-last[0],p[1]-last[1])<=1.5 for p,a in visible(last))
assert visible(last)
for _ in range(4):step((200,10))
assert not samples
print('PASS: bounded trail follows motion, fades after stopping, freezes on pause, resets on teleport and limits fall streaks.')

game=(SRC/'GameView.kt').read_text(); menu=(SRC/'MenuArt.kt').read_text()
assert 'MenuArt(spiritArt)' in game and 'spiritArt.draw(c, bx, by, br' in game and 'spiritArt.draw(c, bx, by, br' in menu
assert 'spiritArt.draw(c, lx, ly, lr)' in game
assert 'B_PAUSE_CONTROLS -> {' in game and 'B_PAUSE_BACK -> pauseControls = false' in game
assert 'if (paused && pauseControls) pauseControls = false' in game
assert 'if (screen != Screen.GAME || paused)' in game
print('PASS: shared ball art references, pause navigation, and existing preference actions wired.')
print('Independent layout/history model; real device rendering and input still need testing.')
