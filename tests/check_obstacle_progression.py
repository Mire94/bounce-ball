"""Challenge pacing includes steep curves, not only lethal tile markers."""
from statistics import mean
from validate_levels import read_levels,read_ground,decode,RATE
levels=read_levels();grounds=read_ground()
stats=[];total=0;longest=0;gaps=0
for world in range(6):
    counts=[];fractions=[];springs=0
    for (_,rows,_),encoded in zip(levels[world*5:world*5+5],grounds[world*5:world*5+5]):
        g=decode(encoded);w=len(rows[0]);flat=''.join(rows)
        counts.append(sum(flat.count(ch) for ch in '^avhp'));springs+=flat.count('b')
        risky=[]
        for c in range(w):
            segment=g[c*RATE:(c+1)*RATE+1]
            steep=max((abs(a-b)*RATE for a,b in zip(segment,segment[1:]) if a is not None and b is not None),default=0)>=.45
            risky.append(steep or any(z is None for z in segment) or any(row[c] in '^avhpb' for row in rows))
        fractions.append(sum(risky)/w)
        streak=0
        for obstacle in risky:
            streak=0 if obstacle else streak+1
            longest=max(longest,streak)
        gaps+=sum(a is not None and b is None for a,b in zip(g,g[1:]))
    total+=sum(counts);stats.append((mean(fractions),sum(counts),springs))
    print(f'World {world+1}: {sum(counts)} direct traps, {springs} springs, {100*mean(fractions):.1f}% curve/hazard/gap columns.')
assert total>=240 and gaps>=95 and longest<=12
assert all(density>.50 for density,_,_ in stats)
assert stats[4][1]>stats[0][1] and stats[-1][2]>stats[0][2]
print(f'PASS: {total} traps, {gaps} gaps; longest level-ground challenge-free stretch {longest} tiles.')
print('The source physics model checks traversability; device pacing still needs playtesting.')
