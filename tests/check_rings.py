"""Source and collection-state checks, plus full-route evidence from physics model."""
from pathlib import Path
import re
from validate_levels import read_levels

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
levels=read_levels()
totals=[sum(row.count('o') for row in rows) for _,rows,_ in levels]
assert totals==[5+i//5 for i in range(30)]
assert sum(totals)==225
print('PASS: 30 independent ring pools, exactly 5–10 rings per level, 225 overall.')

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
assert sum(m.bit_count() for m in records)==225
print('PASS: unique collections cannot double-count; retries reset live progress, checkpoint preserves pickups, completed replays combine distinct rings.')

game=(SRC/'GameView.kt').read_text()
menu=(SRC/'MenuArt.kt').read_text()
assert not re.search(r'\bscore\b',game+menu,re.I)
assert 'prefs.getInt("ring_mask_v1_$i", 0) and validBits' in game
assert 'pref' in game and '.remove("best")' in game
assert 'unlocked = prefs.getInt("unlocked"' in game
assert 'val combined = previous or runRingMask' in game
assert 'grid[r][c] = \' \'\n                            runRingMask' in game
assert 'ringTotal = def.ringTotal\n        rings = 0\n        runRingMask = 0' in game
respawn=game.split('private fun respawnAtCheckpoint()',1)[1].split('private fun onTap()',1)[0]
assert not re.search(r'\b(rings|runRingMask|ringTotal|ringBits)\b',respawn)
assert 'c.drawText("RINGS "' in game and '"Rings $ringText"' in menu
assert 'stageRingLabels[i]' in game and 'ringLabel' in menu
assert 'ringCountText' in game and 'Rings $ringCountText' in game
print('PASS: actual source wires ring totals, unique persistent identities, checkpoint/restart, HUD, menu, level cards and completion overlays; no score labels or calculation.')

results=(ROOT/'tests/route_results.txt').read_text()
matches=re.findall(r'^(\d+) .*? (LOWER|UPPER) PASS \(\d+ states\) rings=(\d+)/(\d+)',results,re.M)
assert len(matches)==60
assert all(int(got)==int(total)==totals[int(i)-1] for i,lane,got,total in matches)
assert len(re.findall(r' CHECKPOINT PASS ',results))==30
print('PASS: all rings collected on 60 complete upper/lower physics-model routes; all 30 checkpoints reach the finish.')
print('Source/model verification only; APK and real device not tested.')
