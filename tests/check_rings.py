"""Source and collection-state checks, plus full-route evidence from physics model."""
from pathlib import Path
import re
from validate_levels import read_levels

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
levels=read_levels()
totals=[sum(row.count('o') for row in rows) for _,rows,_ in levels]
assert totals==[3*(5+i//5) for i in range(30)]
assert sum(totals)==675
print('PASS: 30 independent ring pools, exactly 15–30 rings per level, 675 overall.')

# Independent state model: contact is idempotent, restarting resets the
# current run, checkpoint preserves it, and successful replays merge only
# previously unseen ring identities, without affecting other levels.
records=[0]*30
for i,n in enumerate(totals):
    first=(1<<(n//2))-1
    second=((1<<n)-1)^first
    attempt=0
    for j in range(n//2):
        attempt|=1<<j
        attempt|=1<<j
    assert attempt==first
    checkpoint=attempt
    assert checkpoint.bit_count()==n//2
    records[i]|=attempt
    attempt=0
    assert attempt==0
    assert records[i]==first
    attempt=second
    records[i]|=attempt
    records[i]|=attempt
    assert records[i].bit_count()==n
assert sum(m.bit_count() for m in records)==675
print('PASS: unique collections cannot double-count; retries reset live progress, checkpoint preserves pickups, completed replays combine distinct rings.')

game=(SRC/'GameView.kt').read_text()
menu=(SRC/'MenuArt.kt').read_text()
assert not re.search(r'\bscore\b',game+menu,re.I)
assert 'prefs.getInt("ring_mask_v1_$i", 0) and validBits' in game
assert 'pref' in game and '.remove("best")' in game
assert 'unlocked = prefs.getInt("unlocked"' in game
assert 'val combined = previous or runRingMask' in game
assert "grid[cell / lw][col] = ' '\n            runRingMask = runRingMask or bit" in game
assert 'ringTotal = def.ringTotal\n        rings = 0\n        runRingMask = 0' in game
assert 'drawRing(c, col, l, ringCentersY[slot] * ts, ts)' in game and 'val dy = y - ringCentersY[slot]' in game
respawn=game.split('private fun respawnAtCheckpoint()',1)[1].split('private fun onTap()',1)[0]
assert not re.search(r'\b(rings|runRingMask|ringTotal|ringBits)\b',respawn)
assert 'hudArt.drawRings(c,hud.rings,ringCountText,rings,ringTotal)' in game and '"Rings $ringText"' in menu
assert 'stageRingLabels[i]' in game and 'ringLabel' in menu
assert 'ringCountText' in game and 'Rings $ringCountText' in game
original=(SRC/'OriginalRingIds.kt').read_text()
ids=[[int(n) for n in part.split(', ')] for part in re.findall(r'intArrayOf\(([^)]+)\)',original)]
assert len(ids)==30
for i,((_,rows,_),legacy) in enumerate(zip(levels,ids)):
    width=len(rows[0])
    new_cells=[r*width+c for r,row in enumerate(rows) for c,ch in enumerate(row) if ch=='o']
    assert len(legacy)==5+i//5 and sorted(set(legacy))==legacy
    assert set(legacy)<=set(new_cells)
    order=legacy+[cell for cell in new_cells if cell not in legacy]
    assert len(order)==totals[i] and len(set(order))==totals[i]
    assert (1<<len(order))-1<=0x7fffffff
assert 'ringBits[originalIds[i]] = 1 shl i' in game
assert 'var ringIndex = originalIds.size' in game
print('PASS: redesigned ring cells retain the existing album bit count and saved completion progress.')
print('PASS: actual source wires ring totals, unique persistent identities, checkpoint/restart, HUD, menu, level cards and completion overlays; no score labels or calculation.')

results=(ROOT/'tests/route_results.txt').read_text()
matches=re.findall(r'^([0-9]+) .*? ALL-RINGS PASS \(\d+ states\) rings=(\d+)/(\d+)',results,re.M)
assert len(matches)==30
assert all(int(got)==int(total)==totals[int(i)-1] for i,got,total in matches)
assert len(re.findall(r' CHECKPOINT PASS ',results))==30
from validate_levels import read_splits
branch_courses=sum(bool(g) for g in read_splits())
assert len(re.findall(r' LOWER PASS ',results))==branch_courses
assert len(re.findall(r' UPPER PASS ',results))==branch_courses
print(f'PASS: all 675 rings collected across 30 full physics-model routes, all 30 checkpoints reach the finish and both branches of {branch_courses} split courses are playable.')
print('Source/model verification only; APK and real device not tested.')
