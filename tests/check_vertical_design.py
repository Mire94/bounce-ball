"""Source-only checks for the fixed vertical course authoring and difficulty curve."""
from pathlib import Path
from statistics import mean
import sys
from validate_levels import read_levels, read_profiles, read_splits, validate

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'scripts'))
from design_levels import RECIPES, NAMES, THEMES, build

levels=read_levels()
profiles=read_profiles()
splits=read_splits()
validate(levels)
for i,((name,rows,theme),profile,gates) in enumerate(zip(levels,profiles,splits)):
    assert (name,theme)==(NAMES[i],THEMES[i//5][0])
    assert (rows,profile,gates)==build(i,RECIPES[i]), (i+1,"fixed maps differ from authored recipe")

stats=[]
for i in range(6):
    world=levels[i*5:i*5+5]
    widths=[len(rows[0]) for _,rows,_ in world]
    traps=[sum(''.join(rows).count(ch) for ch in '^va') for _,rows,_ in world]
    gaps=[sum(c in '~!x' and (x==0 or rows[-1][x-1] not in '~!x')
              for x,c in enumerate(rows[-1])) for _,rows,_ in world]
    elevation=[]
    for _,rows,_ in world:
        # The main ground is the first continuous solid stack running down
        # to the bottom row, including the physical shallow/steep ramps.
        grounds=[next((y for y,ch in enumerate(col) if ch in '#/\\uUDd' and
                       all(c=='#' for c in col[y+1:])),None) for col in zip(*rows)]
        solid=[y for y in grounds if y is not None]
        elevation.append(max(solid)-min(solid))
    branches=sum(map(len,splits[i*5:i*5+5]))
    stats.append((mean(widths),mean(traps),mean(elevation),branches))
    print(f"World {i+1}: {len(world[0][1])} rows, mean width {mean(widths):.1f}, "
          f"mean direct traps {mean(traps):.1f}, ground height variation {mean(elevation):.1f}, "
          f"{branches} splits, {sum(gaps)} hazardous gaps")
assert all(b[0]>a[0] and b[1]>a[1] and b[3]>=a[3] for a,b in zip(stats,stats[1:])), stats
assert stats[-1][2]>stats[0][2]
print("PASS: exact authored data, chapter-by-chapter increase in mean length and direct hazards, nondecreasing split count.")
print("This verifies structural progression; individual difficulty and visual quality need human playtesting.")
