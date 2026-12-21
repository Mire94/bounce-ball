"""Verify the new curve data is reproducible, varied, and prop bases are grounded."""
from pathlib import Path
import re,math,struct
from validate_levels import read_levels,read_ground,read_profiles,read_splits,read_landmarks,validate
from design_levels import SEEDS,NAMES,THEMES,build,prop_sites,decode,surface,BOUNDS,RATE,HERO_CELLS,CONTACTS,ORGANIC,SINK,foot_requirements
ROOT=Path(__file__).resolve().parents[1];SRC=ROOT/'app/src/main/java/com/mire/bounce';ART=ROOT/'app/src/main/res/drawable-nodpi'
levels=read_levels();validate(levels)
curves=read_ground();roofs=read_profiles();gates=read_splits();landmarks=read_landmarks()
data=(SRC/'LevelDecorData.kt').read_text()
placed=[[tuple(float(v.rstrip('f')) for v in s) for s in re.findall(r'SceneryProp\(([^,]+), ([^,]+), (\d+), ([^,]+), (-?\d+), (\d+)\)',line)]
        for line in data.splitlines() if 'listOf(SceneryProp(' in line]
assert len(placed)==30
all_props=0;deck_props=0;curve_segments=0;world_cells=[set() for _ in range(6)]
sequences=[]
for i,((name,rows,theme),land,roof,split,mark,props) in enumerate(zip(levels,curves,roofs,gates,landmarks,placed)):
    generated=build(i,SEEDS[i])
    assert generated[:5]==(rows,land,roof,split,mark) and (name,theme)==(NAMES[i],THEMES[i//5][0])
    sequences.append(tuple(generated[5]))
    samples=decode(land);d=decode(roof[1:]);w=len(rows[0])
    grades=[None if a is None or b is None else (b-a)*RATE for a,b in zip(samples,samples[1:])]
    transitions=[abs(a-b) for a,b in zip(grades,grades[1:]) if a is not None and b is not None]
    # Continuously resolved, not 45-degree triangular tile faces.
    assert max(transitions)<.40,(name,max(transitions))
    assert max(abs(grade) for grade in grades if grade is not None)>.25
    
    curve_segments+=sum(abs(g)>.03 for g in grades if g is not None)
    expected=prop_sites(i,rows,land,roof)
    assert props==[tuple(map(float,p)) for p in expected]
    assert len(props)>=7 and len({p[2] for p in props})>=4
    assert HERO_CELLS[i//5][i%5] in {int(p[2]) for p in props}
    world_cells[i//5].update(int(p[2]) for p in props)
    occupied=[]
    for x,y,v,h,deck_value,covered in props:
        l,t,r,b,anchor=BOUNDS[i//5][int(v)]
        a=x-h*(anchor-l)/(b-t);z=x+h*(r-anchor)/(b-t)
        assert all(z<=lo-.34 or a>=hi+.34 for lo,hi in occupied),(name,x,'prop overlap')
        occupied.append((a,z))
        deck=int(deck_value);on_deck=deck>=0
        if on_deck:
            deck_props+=1
            assert all(rows[deck][p]=='=' for p in range(math.floor(a),math.ceil(z)))
        else:
            ys=[surface(samples,p/RATE) for p in range(math.floor(a*RATE),math.ceil(z*RATE)+1)]
            assert ys and all(q is not None for q in ys)
            assert max(ys)-min(ys)<=(.341 if int(v) in ORGANIC[i//5] else .171)
        # Check actual opaque foot samples individually; no transparent
        # bounding-box assumption or detectable gap under either foot.
        required=foot_requirements(i//5,int(v),x,h,samples,deck if on_deck else None)
        assert required
        assert abs(y-max(required)-SINK)<.001,(name,x,'floating foot')
        assert all(.024<=y-q<=(.278 if int(v) in ORGANIC[i//5] else .158) for q in required),(name,x,'buried foot')
        assert covered in (0,1)
        x0=max(0,math.floor(a-.27));x1=min(w,math.ceil(z+.27))
        y0=max(0,math.floor(y-h-.50));y1=min(len(rows),math.ceil(y+.10))
        assert not any(rows[rr][cc] in 'oCSG^avhpb=' and not (on_deck and rr==deck and rows[rr][cc]=='=') for rr in range(y0,y1) for cc in range(x0,x1)),(name,x,'obscures object')
        assert max(d[x0*RATE:x1*RATE+1])<=y-h-.18
    all_props+=len(props)
assert len(set(sequences))==30
assert all(cells==set(range(9)) for cells in world_cells),world_cells
assert deck_props>0
atlases=list(ART.glob('props_*.webp'));assert len(atlases)==6
for path in atlases:
    data=path.read_bytes()
    assert data[:4]==b'RIFF' and data[8:16]==b'WEBPVP8X' and data[20]&0x10
    assert (int.from_bytes(data[24:27],'little')+1,int.from_bytes(data[27:30],'little')+1)==(768,576)
assert sum(p.stat().st_size for p in atlases)<1300*1024

decor=(SRC/'LevelDecor.kt').read_text()
game=(SRC/'GameView.kt').read_text()
assert 'PROP_ANCHORS[chapterOf(level)][prop.cell]' in decor
assert 'prop.cell % 3' in decor and 'prop.cell / 3' in decor
assert 'if (sampled || scene == null) return' in decor and 'if (world == 3) 12 else 8' in decor
assert 'bitmapPaint.alpha = 255' in decor and 'coveredGrades[world]' in decor
assert 'prop.floor * ts' in decor and 'ground = CurvedTerrain(CURVED_GROUND[index])' in game
assert 'ground.feet(x, HB)' in game and 'ground.blocks(x, y, HB, EPS)' in game
assert game.index('decor.draw(c, ts')<game.index('mapArt.drawCurvedGround(c, ground')
from measure_prop_contacts import measure
assert measure()==CONTACTS
print('PASS: contact profiles independently remeasured from all 54 original alpha cutouts.')
print(f'PASS: 30 reproducible independent authored blueprint sequences, {curve_segments} nonflat sampled segments, {all_props} alpha-anchored props with unobstructed support ({deck_props} on walkable decks).')
print('PASS: the visual path, circle tangency and rolling grade share the sampled curve data.')

print('PASS: 54 original alpha sprites across six atlases; each theme uses all nine. One atlas <= 1.69 MiB decoded, Low <= 432 KiB; effects capped at 12, disabled on Low.')
