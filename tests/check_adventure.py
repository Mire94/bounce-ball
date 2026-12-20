"""Verify distinct landforms, safer physical edges, decor and saved identities."""
from pathlib import Path
import re
import sys
from collections import Counter
from validate_levels import read_levels, read_landmarks, read_profiles, read_splits, decode_depth

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ART=ROOT/'app/src/main/res/drawable-nodpi'
sys.path.insert(0,str(ROOT/'scripts'))
from design_levels import build, RECIPES, LANDMARKS, decor_sites, OVERLOOKS

levels=read_levels()
profiles=read_profiles()
spans=read_splits()
landmarks=read_landmarks()
assert len(landmarks)==30 and len({shape for _,shape in LANDMARKS})==30
props=ramps=chamfers=overlooks=shoulders=0
relative_positions=set()
for i,((name,rows,_),profile,gates,(x,floor)) in enumerate(zip(levels,profiles,spans,landmarks)):
    old,old_profile,old_gates=build(i,RECIPES[i],include_landscape=False)
    assert len(rows[0])==len(old[0])+10
    assert (rows,profile,gates)==build(i,RECIPES[i])
    assert x==LANDMARKS[i][0]
    assert floor==next(r for r,row in enumerate(old) if row[x-1]=='#')
    relative_positions.add(round(x/len(old[0]),1))
    shift=lambda col: col+(10 if col>=x else 0)
    # Ring order and each saved bit retain their exact original pickup
    # identity (all rows preserved and columns shifted monotonically).
    orig=[(r,shift(c)) for r,row in enumerate(old) for c,ch in enumerate(row) if ch=='o']
    assert orig==[(r,c) for r,row in enumerate(rows) for c,ch in enumerate(row) if ch=='o']
    for r,row in enumerate(old):
        for c,ch in enumerate(row):
            if ch in '^av~!xbCSG':
                assert rows[r][shift(c)]==ch,(i+1,c,r,ch)
            if ch=='#' and rows[r][shift(c)] in 'UD':
                chamfers+=1
    assert len(gates)==len(old_gates)
    # Signature terrain has continuous contact endpoints, even if a
    # separate optional one-way deck exists overhead.
    terrain='#/\\uUDd'
    left={'#':0,'/':1,'\\':0,'u':1,'U':.5,'D':0,'d':.5}
    right={'#':0,'/':0,'\\':1,'u':.5,'U':0,'D':.5,'d':1}
    y=floor
    for c in range(x,x+10):
        r=next(r for r in range(len(rows)) if rows[r][c] in terrain and all(row[c]=='#' for row in rows[r+1:]))
        ch=rows[r][c]
        assert r+left[ch]==y,(i+1,c,ch,y)
        y=r+right[ch]
        ramps+=ch!='#'
    assert y==floor
    overlooks+=any('=' in row[x:x+10] for row in rows)
    shifted=old_profile[:x*2]+'0'*20+old_profile[x*2:]
    assert all(decode_depth(a)<=decode_depth(b) for a,b in zip(profile,shifted))
    shoulders+=sum(a!=b for a,b in zip(profile,shifted))
    scene_props=decor_sites(i,rows,profile)
    assert len(scene_props)>=8 and len({variant for _,_,variant,_ in scene_props})==3
    assert all(b[0]-a[0]>=5 for a,b in zip(scene_props,scene_props[1:]))
    for px,py,v,h in scene_props:
        half=h*2/3
        assert not any(rows[k][c] in 'oCSG^avb'
               for c in range(max(0,int(px-half)),min(len(rows[0]),int(px+half)+1))
               for k in range(max(0,int(py-h)),min(len(rows),int(py+.07)+1)))
    props+=len(scene_props)
assert len(relative_positions)>=6
assert chamfers>=30 and shoulders>=120 and overlooks>=8
print(f'PASS: 30 different continuous 10-tile landforms, {ramps} new ramp tiles, '
      f'{chamfers} physical cliff/bridge chamfers, {overlooks} optional ledged routes, '
      f'{shoulders} refined roof samples; all old traps and rings preserve identity.')
# Verify six alpha atlases (normal and low pixel budgets).
files=sorted(ART.glob('props_*.webp'))
assert len(files)==6
for f in files:
    d=f.read_bytes()
    assert d[:4]==b'RIFF' and d[8:16]==b'WEBPVP8X' and d[20]&0x10
    assert (1+int.from_bytes(d[24:27],'little'),1+int.from_bytes(d[27:30],'little'))==(768,192)
assert sum(f.stat().st_size for f in files)<350*1024
decor=(SRC/'LevelDecor.kt').read_text()
game=(SRC/'GameView.kt').read_text()
assert set(re.findall(r'R.drawable.(props_[a-z]+)',decor))=={f.stem for f in files}
assert 'if (low) 2 else 1' in decor and 'if (scene == backdrop && sampled == low) return' in decor
assert game.index('decor.draw(c, ts')<game.index('mapArt.drawStrip(c,')
assert 'LANDMARKS[levelIndex].contains(x, y)' in game
assert 'decor.load(index)' in game and game.count('decor.clear()')==2
print(f'PASS: {props} static prop placements across 6 themed alpha atlases (18 variants); no overlapping gameplay markers; one live 576 KiB atlas, 144 KiB in Low.')
print('PASS: theme terrain effects limited to the new landmarks, scenery culled behind actual collision geometry.')
print('Source/model verification; not a real device visual or FPS test.')
