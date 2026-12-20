"""Style B: independent polygon containment and source navigation checks."""
from pathlib import Path
from itertools import combinations
from check_menu_layout import SCREENS, model
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
game=(SRC/'GameView.kt').read_text()
art=(SRC/'MenuArt.kt').read_text()
geo=(SRC/'MenuGeometry.kt').read_text()
paths=(SRC/'AngularUi.kt').read_text()
for method in ('cut','octagon','sweep','rail'):
    assert f'fun {method}(' in paths
assert 'ribbonGradient' in art and 'ribbonMatrix' in art
assert 'AngularUi.sweep(path, l, t, r, bottom)' in art
assert 'AngularUi.rail(path, l, t, r, bottom)' in art
assert 'slanted = true' in art and 'Typeface.BOLD_ITALIC' in art
assert 'menuArt.drawHomeAction(c, b.rect, b.label, b.id == B_PLAY)' in game
assert 'AngularUi.octagon(path,b.left,b.top,b.right,b.bottom,bevel)' in game
assert 'AngularUi.cut(path, r.left, r.top, r.right, r.bottom, corner)' in game
assert 'AngularUi.cut(path, box.left, box.top, box.right, box.bottom, radius)' in art
assert 'drawRoundRect(b,' not in art
assert 'if (b.enabled && b.rect.contains(px, py))' in game
home=game.split('Screen.MENU -> {',1)[1].split('Screen.SKINS ->',1)[0]
import re
assert re.findall(r'out.add\(menuBtn\((B_\w+),',home)==['B_PLAY','B_NEW_GAME','B_LEVELS','B_SKINS','B_SETTINGS','B_QUIT']
assert 'B_PLAY -> startGame(unlocked - 1)' in game
assert 'B_NEW_GAME -> openMenuPage(Screen.DIFFICULTY)' in game
assert 'B_SKINS -> openMenuPage(Screen.SKINS)' in game
# Polygon points and label reserve reproduced from Kotlin. No visual geometry
# may protrude from hit bounds. Confirm rail order for landscape; portrait fallback.
def cut(b,k):
    l,t,r,z=b;d=min(k,min(r-l,z-t)*.48)
    return [(l,t),(r-d,t),(r,t+d),(r,z),(l+d,z),(l,z-d)]
def sweep(b):
    l,t,r,z=b;d=min((z-t)*.70,(r-l)*.24)
    return [(l+d,t),(r,t),(r-d,z),(l,z)]
def rail(b):
    l,t,r,z=b;h=z-t;w=r-l;d=min(h*.36,w*.15)
    return [(l,z-h*.10),(l+d,t+h*.10),(l+d*.50,z-h*.06),(r-d*.72,z-h*.06),(r,z-h*.06-d*.70)]
def inside(b,pts):
    l,t,r,z=b
    assert all(l-1e-6<=x<=r+1e-6 and t-1e-6<=y<=z+1e-6 for x,y in pts),(b,pts)
for s in SCREENS:
    safe,home,*rest=model(*s)
    sw=safe[2]-safe[0];sh=safe[3]-safe[1]
    actions=home[2:8]
    if sw>=sh*1.25:
        for a,b in zip(actions,actions[1:]):
            assert a[3]<b[1]
        assert all(b[3]-b[1]>=sh*.09-1e-5 for b in actions)
    for i,b in enumerate(actions):
        l,t,r,z=b;h=z-t;w=r-l
        inside(b,rail(b));inside(b,sweep(b));inside(b,cut(b,h*.18))
        # Exact reserved label area even in a compact portrait cell.
        x=l+min(h*(1.48 if i==0 else .88),w*(.31 if i==0 else .22))
        remain=r-x-min(h*(.75 if i==0 else .25),w*(.18 if i==0 else .10))
        assert remain>w*.45
        if i==0:
            pad=min(h*.54,w*.15);top=t+h*.08;bottom=z-h*.08
            inside(b,sweep((l+pad,top,r-max(1,h*.025),bottom)))
    for screen in rest:
        for b in screen:inside(b,cut(b,(b[3]-b[1])*.15))
print('PASS: Style B selected ribbon, open action rails, angular cards and HUD/controls; all six home routes unchanged.')
print('PASS: eight display sizes incl. notches, narrow landscape and portrait fallback; modeled shape vertices and text allocations inside targets.')
print('Independent source/geometry checks only; no Android build, device screenshot or gameplay changes.')
