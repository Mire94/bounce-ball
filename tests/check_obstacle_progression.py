"""New maps: track true hazard density by chapter, not the deleted old recipes."""
from statistics import mean
from validate_levels import read_levels
levels=read_levels()
stats=[];total=0
for world in range(6):
    group=levels[world*5:world*5+5]
    counts=[sum(''.join(rows).count(ch) for ch in '^av') for _,rows,_ in group]
    width=sum(len(rows[0]) for _,rows,_ in group)
    density=sum(counts)*100/width
    total+=sum(counts)
    stats.append(density)
    print(f'World {world+1}: {sum(counts)} direct hazards, {density:.1f} per 100 columns, {min(counts)}–{max(counts)} per stage.')
assert total>=790
assert all(a<b for a,b in zip(stats,stats[1:])),stats
assert max(sum(row.count(ch) for row in levels[0][1] for ch in '^av'),1)<sum(row.count(ch) for row in levels[-1][1] for ch in '^av')
print(f'PASS: {total} traps in the new campaign; chapter-level density increases.')
print('Real player difficulty and pacing still require device playtesting.')
