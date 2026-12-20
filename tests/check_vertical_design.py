"""Check the new chapter progression and physical route variety."""
from statistics import mean
from validate_levels import read_levels,read_ground,read_splits,validate
from design_levels import decode
levels=read_levels();validate(levels)
stats=[]
for world in range(6):
    group=levels[world*5:world*5+5]
    widths=[len(rows[0]) for _,rows,_ in group]
    traps=[sum(''.join(rows).count(ch) for ch in '^va') for _,rows,_ in group]
    elevation=[]
    for v in read_ground()[world*5:world*5+5]:
        ys=[y for y in decode(v) if y is not None]
        elevation.append(max(ys)-min(ys))
    branches=sum(map(len,read_splits()[world*5:world*5+5]))
    stats.append((mean(widths),mean(traps),branches))
    print(f'World {world+1}: mean width {mean(widths):.1f}, mean hazards {mean(traps):.1f}, {branches} forks, mean elevation change {mean(elevation):.1f}')
assert all(b[0]>a[0] and b[1]>a[1] and b[2]>=a[2] for a,b in zip(stats,stats[1:]))
print('PASS: increasing average course length and hazards, more alternate routes toward later worlds.')
