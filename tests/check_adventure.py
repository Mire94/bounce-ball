"""Verify the new curve data is reproducible, varied, and prop bases are grounded."""
from pathlib import Path
import re,math
from validate_levels import read_levels,read_ground,read_profiles,read_splits,read_landmarks,validate
from design_levels import SEEDS,NAMES,THEMES,build,prop_sites,decode,surface,BOUNDS,RATE
ROOT=Path(__file__).resolve().parents[1];SRC=ROOT/'app/src/main/java/com/mire/bounce';ART=ROOT/'app/src/main/res/drawable-nodpi'
levels=read_levels();validate(levels)
curves=read_ground();roofs=read_profiles();gates=read_splits();landmarks=read_landmarks()
data=(SRC/'LevelDecorData.kt').read_text()
placed=[[tuple(float(v.rstrip('f')) for v in s) for s in re.findall(r'SceneryProp\(([^,]+), ([^,]+), (\d+), ([^)]+)\)',line)]
        for line in data.splitlines() if 'listOf(SceneryProp(' in line]
assert len(placed)==30
all_props=0;curve_segments=0
sequences=[]
for i,((name,rows,theme),land,roof,split,mark,props) in enumerate(zip(levels,curves,roofs,gates,landmarks,placed)):
    generated=build(i,SEEDS[i])
    assert generated[:5]==(rows,land,roof,split,mark) and (name,theme)==(NAMES[i],THEMES[i//5][0])
    sequences.append(tuple(generated[-1]))
    samples=decode(land);d=decode(roof[1:]);w=len(rows[0])
    grades=[None if a is None or b is None else (b-a)*RATE for a,b in zip(samples,samples[1:])]
    transitions=[abs(a-b) for a,b in zip(grades,grades[1:]) if a is not None and b is not None]
    # Continuously resolved, not 45-degree triangular tile faces.
    assert max(transitions)<.24,(name,max(transitions))
    assert max(grades[i] for i in range(len(grades)) if grades[i] is not None)>.25
    assert min(grades[i] for i in range(len(grades)) if grades[i] is not None)<-.25
    curve_segments+=sum(abs(g)>.03 for g in grades if g is not None)
    expected=prop_sites(i,rows,land,roof)
    assert props==[tuple(map(float,p)) for p in expected]
    assert len(props)>=8 and len({p[2] for p in props})==3
    for x,y,v,h in props:
        l,t,r,b,anchor=BOUNDS[i//5][int(v)]
        a=x-h*(anchor-l)/(b-t);z=x+h*(r-anchor)/(b-t)
        ys=[surface(samples,p/RATE) for p in range(math.floor(a*RATE),math.ceil(z*RATE)+1)]
        assert ys and all(q is not None for q in ys)
        # Quantized placements must seat the entire base into collision ground.
        assert max(ys)-.008<=y<=max(ys)+.075,(i,x,y,ys)
        assert y-min(ys)<=.32
        x0=max(0,math.floor(a-.20));x1=min(w,math.ceil(z+.20))
        y0=max(0,math.floor(y-h-.15));y1=min(len(rows),math.ceil(y+.1))
        assert not any(rows[rr][cc] in 'oCSG^avb=' for rr in range(y0,y1) for cc in range(x0,x1))
        assert max(d[x0*RATE:x1*RATE+1])<=y-h-.13
    all_props+=len(props)
assert len(set(sequences))==30
assert len(list(ART.glob('props_*.webp')))==6
decor=(SRC/'LevelDecor.kt').read_text()
game=(SRC/'GameView.kt').read_text()
assert 'PROP_ANCHORS[chapterOf(level)][prop.cell]' in decor
assert 'prop.floor * ts' in decor and 'ground = CurvedTerrain(CURVED_GROUND[index])' in game
assert 'ground.feet(x, HB)' in game and 'ground.blocks(x, y, HB, EPS)' in game
assert game.index('decor.draw(c, ts')<game.index('mapArt.drawCurvedGround(c, ground')
print(f'PASS: 30 reproducible independent seeded course sequences, {curve_segments} nonflat sampled segments, {all_props} alpha-anchored props with unobstructed support.')
print('PASS: the visual path, circle tangency and rolling grade share the sampled curve data.')
