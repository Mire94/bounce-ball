"""The all-level remake must have distinct terrain geometries and long decks."""
from statistics import mean
from validate_levels import read_levels,read_ground,read_profiles,read_splits,validate
from design_levels import decode,RATE
from course_blueprints import BLUEPRINTS
import re
levels=read_levels();validate(levels)
sequences=[body.split() for _,body in BLUEPRINTS]
assert len({tuple(s) for s in sequences})==30
assert len({tuple(t[0] if t[0] in 'QHUDGJPKTFVR' else '.' for t in s) for s in sequences})==30
forks=read_splits();profiles=read_profiles()
assert any(not s for s in forks) and sum(bool(s) for s in forks)>=15
assert any(max(decode(p[1:]))==0 for p in profiles)
assert any(max(decode(p[1:]))>0 for p in profiles)
assert sum(any(t.startswith('P') for t in s) for s in sequences)>=5
assert sum(any(t.startswith('K') for t in s) for s in sequences)>=3
long_decks=0
for i,((name,rows,_),encoded,tokens) in enumerate(zip(levels,read_ground(),sequences)):
    y=[z for z in decode(encoded) if z is not None]
    assert max(y)-min(y)>=6.5,(name,'insufficient relief')
    curve=[t for t in tokens if t[0] in 'QHVR']
    assert curve and any(int(t[1:].split(':')[0])>=3 for t in curve)
    if 15<=i<20:assert max(y)-min(y)>=10,(name,'mountain relief')
    assert any('p' in row for row in rows)
    long_decks+=sum(len(m)>=4 for row in rows for m in re.findall(r'=+',row))
    print(f'{i+1:02d} {name}: {len(rows)} rows, {max(y)-min(y):.1f} tiles relief, {len(curve)} pronounced bowls/crests.')
assert long_decks>=30
assert sum(len(rows[0]) for _,rows,_ in levels)<5000
print(f'PASS: 30 distinct course sequences, {long_decks} deck runs at least four tiles long; all stages have pronounced elevation.')
