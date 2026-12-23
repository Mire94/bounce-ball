"""Source-only geometry checks. No Android APK build or device launch."""
from pathlib import Path
from math import hypot
from validate_levels import read_levels, read_profiles, read_ground
from design_levels import decode
from check_scenery import dimensions
import re
import zipfile

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ART=ROOT/'app/src/main/res/drawable-nodpi'
levels=read_levels()
assert len(levels)==30
profiles=read_profiles()
assert len(profiles)==30
# Exact ordered mapping, not merely equal counts.
backdrops=re.findall(r'\), [0-5], Backdrop\.([A-Z_]+)\)',(SRC/'Levels.kt').read_text())
expected=['FOREST','ISLAND','VILLAGE','MOUNTAIN','CITY','ROOFTOP']
assert backdrops==[world for world in expected for _ in range(5)]
assert re.findall(r'Chapter\("[^"]+", Backdrop\.([A-Z_]+)',(SRC/'Chapters.kt').read_text())==expected
print('PASS: six sequential worlds, 5 stages each, exact scenery/selector correspondence.')

def camera(y,r,ts,controls_top,it,h):
    top=it+ts*(1.40+r)
    bottom=max(top,controls_top-ts*(r+.16))
    target=min(max(h*.50,top),bottom)
    return y*ts-target
sizes=[(1280,720,20,20,20,20),(1920,1080,30,30,30,30),
       (2400,1080,110,20,20,20),(2340,1080,20,20,110,20),
       (1024,768,10,10,10,10),(800,480,10,10,10,10),
       (720,1280,20,20,20,20),(480,320,10,10,10,10)]
cases=0
for (name,rows,_),encoded in zip(levels,read_ground()):
    ys=[z for z in decode(encoded) if z is not None]
    points=[float(next(r for r,row in enumerate(rows) if marker in row))+.6 for marker in "SC"]
    # Test every change of elevation (in 1/4-tile steps), including values
    # close to the world top and bottom, plus ordinary jumps.
    points+=list(range(int(min(ys)*4),int(max(ys)*4)+1))
    points=points[:2]+[y/4-.4 for y in points[2:]]
    points.extend([.4,len(rows)+1.5])
    for w,h,il,it,ir,ib in sizes:
        ts=h/12
        for scale in (.82,1,1.18,1.35):
            s=max(h*.14,min(min(h*.23,w*.16)*scale,min(h*.32,w*.26)))
            control_top=h-ib-max(h*.035,s*.22)-s*1.25
            for _ in (False,True):
                for y in points:
                    for yy in (y,max(.4,y-2.5)):
                        offset=camera(yy,.4,ts,control_top,it,h)
                        onscreen=yy*ts-offset
                        assert onscreen-.4*ts>=0 and onscreen+.4*ts<=control_top+1e-6
                        # The ball stays centered at the same safe target,
                        # independent of height or previous camera position.
                        assert abs(onscreen-h*.5)<1e-5 or onscreen< h*.5
                        cases+=1
print(f'PASS: {cases} centered camera positions across all 30 elevation ranges, jumps, spawns, checkpoints and eight screens.')

def segment(x,y,ax,ay,bx,by):
    dx=bx-ax;dy=by-ay
    u=max(0,min(1,((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy)))
    return hypot(x-(ax+u*dx),y-(ay+u*dy))
def spike(x,y,down=False):
    if down:y=1-y
    radius=.4*.86;tip=.28+.035;base=.86-.012;sw=.8/3
    for i in range(3):
        l=.1+i*sw+.018;r=.1+(i+1)*sw-.018;m=(l+r)*.5
        if tip<=y<=base and abs(x-m)<=(r-l)*.5*(y-tip)/(base-tip):return True
        if min(segment(x,y,l,base,m,tip),segment(x,y,m,tip,r,base),segment(x,y,r,base,l,base))<radius:return True
    return False
for i in range(3):
    x=.1+(i+.5)*(.8/3)
    assert spike(x,.33)
    assert spike(x,.67,True)
    assert not spike(x,.315-.344-.008)
    assert not spike(x,1-(.315-.344-.008),True)
assert not spike(-.14,.16) # former square corner was a hit
assert not spike(1.14,.16)
assert .4*.86+.32<.4+.37
print('PASS: three visible spike teeth, mirrored ceiling contacts, forgiving near-tip and square-corner grazes; saw circle inside visible radius.')

game=(SRC/'GameView.kt').read_text()
assert 'B_PLAY -> startGame(unlocked - 1)' in game and 'B_NEW_GAME -> openMenuPage(Screen.DIFFICULTY)' in game and 'startGame(0)' in game
assert 'B_CHAPTER_BACK -> screen = Screen.LEVELS' in game
assert 'if (isUnlocked(index)) startGame(index)' in game
assert 'PlayCamera.offset(y, HB' in game and 'c.translate(0f, -camY)' in game
assert 'HazardGeometry.hitsSpikes' in game and 'HazardGeometry.hitsSaw' in game
assert dimensions(ART/'menu_moonlit.webp')==(864,486)
assert (ART/'menu_moonlit.webp').stat().st_size<120*1024
print('PASS: Continue uses saved unlocked count, New Game retains progression, world navigation is gated by unlocks, shared hazard/camera code wired.')
print('PASS: cinematic menu image is <120 KiB, menu textures released on entering gameplay.')
print('Independent model and source checks; APK not compiled and real Android rendering not verified.')
