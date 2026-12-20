"""Compact hand-authored levels: distinct traversal grammar and progression."""
from statistics import mean
from validate_levels import read_levels,read_ground,read_profiles,read_splits,validate
from design_levels import decode
from course_blueprints import BLUEPRINTS
levels=read_levels();validate(levels)
stats=[]
sequences=[body.split() for _,body in BLUEPRINTS]
assert len({tuple(s) for s in sequences})==30
assert len({tuple(t[0] if t[0] in 'UDGJPKTF' else '.' for t in s) for s in sequences})==30
forks=read_splits();profiles=read_profiles()
assert any(not s for s in forks) and any(len(s)>=2 for s in forks)
assert any(max(decode(p[1:]))==0 for p in profiles)
assert any(max(decode(p[1:]))>0 for p in profiles)
assert sum(any(t.startswith('P') for t in s) for s in sequences)>=5
assert sum(any(t.startswith('K') for t in s) for s in sequences)>=3
for world in range(6):
    group=levels[world*5:world*5+5]
    widths=[len(rows[0]) for _,rows,_ in group]
    traps=[sum(''.join(rows).count(ch) for ch in '^va') for _,rows,_ in group]
    elevation=[]
    for v in read_ground()[world*5:world*5+5]:
        ys=[y for y in decode(v) if y is not None]
        elevation.append(max(ys)-min(ys))
    branches=sum(map(len,forks[world*5:world*5+5]))
    stats.append((mean(widths),mean(traps),branches,mean(elevation)))
    print(f'World {world+1}: mean width {mean(widths):.1f}, mean hazards {mean(traps):.1f}, {branches} forks, mean elevation change {mean(elevation):.1f}')
assert all(b[0]>a[0] for a,b in zip(stats,stats[1:]))
assert stats[3][3]>stats[0][3]*2 and stats[-1][2]>stats[0][2]
assert sum(len(rows[0]) for _,rows,_ in levels)<5000
print('PASS: 30 unique blueprints, compact staged progression, distinct climbing, cavern, gap-island, spring-platform and branching courses.')
