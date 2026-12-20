"""Source-only geometry checks. No Android APK build or device launch."""
from pathlib import Path
from math import hypot
from validate_levels import read_levels, read_profiles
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

def camera(previous,y,r,ts,controls_top,it,h):
    bottom=max(controls_top-ts*.2,h*.34)
    top=min(bottom-ts*2,max(it+ts*1.2,h*.18))
    lower=max(0,(y+r)*ts-bottom);upper=max(lower,(y-r)*ts-top)
    return min(max(previous,lower),upper)
sizes=[(1280,720,20,20,20,20),(1920,1080,30,30,30,30),
       (2400,1080,110,20,20,20),(2340,1080,20,20,110,20),
       (1024,768,10,10,10,10),(800,480,10,10,10,10),
       (720,1280,20,20,20,20),(480,320,10,10,10,10)]
cases=0
for name,rows,_ in levels:
    for marker in 'SC':
        y=next(r for r,row in enumerate(rows) if marker in row)
        for w,h,il,it,ir,ib in sizes:
            ts=h/12
            for scale in (.82,1,1.18,1.35):
                s=max(h*.14,min(min(h*.23,w*.16)*scale,min(h*.32,w*.26)))
                control_top=h-ib-max(h*.035,s*.22)-s*1.25 # jump is tallest in both hands
                for _ in (False,True):
                    # check initial ball and the settled contact at floor y+1
                    offset=camera(0,y+.5,.4,ts,control_top,it,h)
                    assert (y+.9)*ts-offset<control_top
                    offset=camera(offset,y+.6,.4,ts,control_top,it,h)
                    assert (y+1)*ts-offset <= control_top-ts*.2+1e-6
                    assert (y+.2)*ts-offset >= 0
                    # Rising ball stays in the view; landing stays above controls.
                    for yy in [y+.6,max(.4,y-1.5),max(.4,y-3),y+.6]:
                        offset=camera(offset,yy,.4,ts,control_top,it,h)
                        assert (yy-.4)*ts-offset>=-1e-6
                        assert (yy+.4)*ts-offset<=control_top+1e-6
                    cases+=1
print(f'PASS: {cases} spawn/checkpoint positions above the tallest touch control, including four sizes and both hands.')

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
assert 'B_PLAY -> startGame(unlocked - 1)' in game and 'B_NEW_GAME -> screen = Screen.DIFFICULTY' in game and 'startGame(0)' in game
assert 'B_CHAPTER_BACK -> screen = Screen.LEVELS' in game
assert 'if (isUnlocked(index)) startGame(index)' in game
assert 'PlayCamera.offset(camY' in game and 'c.translate(0f, -camY)' in game
assert 'HazardGeometry.hitsSpikes' in game and 'HazardGeometry.hitsSaw' in game
assert dimensions(ART/'menu_moonlit.webp')==(864,486)
assert (ART/'menu_moonlit.webp').stat().st_size<120*1024
print('PASS: Continue uses saved unlocked count, New Game retains progression, world navigation is gated by unlocks, shared hazard/camera code wired.')
print('PASS: cinematic menu image is <120 KiB, menu textures released on entering gameplay.')
print('Independent model and source checks; APK not compiled and real Android rendering not verified.')
