"""Measure compact challenge pacing, rather than rewarding sheer map length."""
from statistics import mean
from validate_levels import read_levels,read_ground,decode,RATE
levels=read_levels();grounds=read_ground()
stats=[];total=0;longest=0;gaps=0
for world in range(6):
    group=levels[world*5:world*5+5]
    counts=[];risk_columns=width=springs=0
    for (_,rows,_),encoded in zip(group,grounds[world*5:world*5+5]):
        g=decode(encoded);w=len(rows[0]);width+=w;flat=''.join(rows)
        counts.append(sum(flat.count(ch) for ch in '^av'));springs+=flat.count('b')
        # A gap or trap column represents a visible challenge, including
        # spring setups rather than just steel spikes/saws.
        risky=[]
        for c in range(w):
            hole=any(z is None for z in g[c*RATE:(c+1)*RATE+1])
            risky.append(hole or any(row[c] in '^avb' for row in rows))
        risk_columns+=sum(risky)
        streak=0
        for obstacle in risky:
            streak=0 if obstacle else streak+1
            longest=max(longest,streak)
        gaps+=sum(a is not None and b is None for a,b in zip(g,g[1:]))
    density=100*risk_columns/width
    total+=sum(counts);stats.append((density,mean(counts),springs))
    print(f'World {world+1}: {sum(counts)} direct traps, {springs} springs, {density:.1f}% challenge columns.')
# Theme-specific pacing: water/air chapters emphasize gaps, enclosed
# industrial stages emphasize traps. Do not make all chapters identical.
assert total>=350 and gaps>=75 and longest<=35
assert stats[-1][0]>stats[0][0]*1.5
assert stats[-1][1]>2*stats[0][1]
assert stats[-1][2]>stats[0][2]
print(f'PASS: {total} traps and {gaps} gaps; longest stretch without horizontal hazard/gap/spring columns is {longest} tiles (versus 83 in the previous maps).')
print('Real player difficulty and pacing still require device playtesting.')
