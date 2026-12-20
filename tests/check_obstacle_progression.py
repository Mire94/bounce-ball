"""Verify the authored tighter challenge curve without moving saved ring identities."""
from pathlib import Path
from fractions import Fraction
from statistics import mean
import sys
import re
from validate_levels import read_levels, read_profiles, read_splits

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'scripts'))
from design_levels import build, RECIPES, TIGHT_OBSTACLES, LANDMARKS

levels=read_levels()
density=[]
close_pairs=[]
old_total=new_total=0
for i,((name,rows,_),profile,gates) in enumerate(zip(levels,read_profiles(),read_splits())):
    before,old_profile,old_gates=build(i,RECIPES[i],include_tight=False)
    assert profile==old_profile and gates==old_gates
    # Only previously empty cells may change. This preserves ring
    # coordinates/order, terrain shapes, pits, springs, spawn and checkpoint.
    diffs=[(c,r,y) for r,(old,new) in enumerate(zip(before,rows))
           for c,(x,y) in enumerate(zip(old,new)) if x!=y]
    seam=LANDMARKS[i][0]
    assert set(diffs)=={(c+(10 if c>=seam else 0),r,ch) for c,r,ch in TIGHT_OBSTACLES[i]}
    assert all(before[r][c]==' ' and ch in '^av' for c,r,ch in diffs)
    assert len(diffs)>=2
    floor_add=sum(ch in '^a' for _,_,ch in diffs)
    assert floor_add>=len(diffs)*.60
    old_n=sum(''.join(before).count(ch) for ch in '^av')
    n=sum(''.join(rows).count(ch) for ch in '^av')
    assert n==old_n+len(diffs)
    old_total+=old_n;new_total+=n
    density.append(Fraction(n,len(rows[0])))
    # Count pairs of floor obstacles with at most one clear tile between.
    # Limit adjacent spikes/saws to two in the early worlds, three later.
    close_pairs.append(sum(ch in '^a' and any(x in '^a' for x in row[max(0,c-2):c])
                           for row in rows for c,ch in enumerate(row)))
    for row in rows:
        assert all(len(s)<=(2 if i<10 else 3) for s in re.findall(r'[\^a]+',row)), (i+1,"floor cluster")
        assert all(len(s)<=(2 if i<10 else 3) for s in re.findall(r'v+',row)), (i+1,"ceiling cluster")
assert all(b>a for a,b in zip(density,density[1:])), density
assert old_total==408 and new_total==790
counts=[sum(close_pairs[i:i+5]) for i in range(0,30,5)]
assert all(b>a for a,b in zip(counts,counts[1:]))
print(f'PASS: {old_total} -> {new_total} direct traps, +{new_total-old_total}; trap density strictly increases at every stage.')
for i in range(0,30,5):
    print(f'World {i//5+1}: {100*float(density[i]):.1f}–{100*float(density[i+4]):.1f} traps per 100 columns, {counts[i//5]} close floor pairs.')
print('PASS: tighter hazards remain on their original shifted mounts; no excessive continuous hazard strips.')
print('Structural difficulty metrics, not measured human play difficulty.')
