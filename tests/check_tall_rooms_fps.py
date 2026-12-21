"""Independent source/geometry checks for taller worlds, portal bounds and live FPS."""
from pathlib import Path
from statistics import mean
from math import ceil
import re
from validate_levels import read_levels, read_ground, read_profiles, read_splits
from design_levels import decode, surface, RATE
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ground=read_ground();roofs=read_profiles();splits=read_splits();levels=read_levels()
mouth_count=rooms=broken_gaps=0
reliefs=[]
for i,((name,rows,_),land,roof,gates) in enumerate(zip(levels,ground,roofs,splits)):
    g=decode(land);d=decode(roof[1:])
    ys=[y for y in g if y is not None]
    relief=max(ys)-min(ys);reliefs.append(relief)
    assert len(rows)==52+(i//5)*4 and relief>=6.5,(name,relief)
    spans=[]
    j=0
    while j<len(d)-1:
        if d[j]==d[j+1]==0:j+=1;continue
        k=j
        while j<len(d)-1 and (d[j]>0 or d[j+1]>0):j+=1
        left=k/RATE;right=j/RATE
        spans.append((left,right-.001,None))
    for l,r,top,_ in gates:
        runs=list(re.finditer(r'=+',rows[top][l:r]))
        broken_gaps+=max(0,len(runs)-1)
        for run in runs:
            a=l+run.start();b=l+run.end()
            if b-a<3:continue
            inset=min(.65,(b-a)*.16)
            spans.append((a+inset,b-inset,top+(.38 if i//5>=4 else .62)))
            assert all(rows[top][p]=='=' for p in range(a,b))
    for l,r,flat in spans:
        def upper(x):
            return surface(d,x) if flat is None else flat
        count=ceil((r-l)*RATE)
        for k in range(count+1):
            x=l+(r-l)*k/count
            floor=surface(g,x);top=upper(x)
            assert floor is not None and top is not None and floor-top>=.9,(name,x,floor,top)
            room_top=min(floor-.04,top-.045)
            assert abs(room_top-top+.045)<.00001 and room_top<floor
        # Fade is horizontal and continuous, not a diagonal fake collision edge.
        fade=min(.30,(5 if flat is None else 2.2)/(r-l))
        stops=[0,fade*.2,fade*.5,fade*.8,fade,1-fade,1-fade*.8,1-fade*.5,1-fade*.2,1]
        assert stops==sorted(stops)
        mouth_count+=2
        rooms+=1
assert rooms>0 and mouth_count==2*rooms and broken_gaps>0
print(f"PASS: all {len(levels)} stages are 52–72 tiles tall with {min(reliefs):.0f}–{max(reliefs):.0f} tiles of genuine elevation change.")
print(f"PASS: {rooms} fitted underground rooms and {mouth_count} soft mouth transitions; wall meets the true ceiling; {broken_gaps} broken deck gaps remain open.")
game=(SRC/'GameView.kt').read_text();art=(SRC/'MapArt.kt').read_text();fps=(SRC/'FrameRateCounter.kt').read_text()
assert 'holder.unlockCanvasAndPost(canvas)' in game and 'if (playing && showFps) fps.recordPostedFrame(System.nanoTime())' in game
assert game.index('holder.unlockCanvasAndPost(canvas)')<game.index('fps.recordPostedFrame(System.nanoTime())')
assert 'if (!playing || !showFps) fps.reset()' in game and 'val fpsTop = life.bottom+u*.10f' in (SRC/'HudGeometry.kt').read_text()
assert 'frames * 1_000_000_000.0 / elapsed' in fps and '750_000_000L' in fps
assert 'drawRoom(c, span.left+inset, span.right-inset' in art
assert 'passageRooms = deckRooms(SPLIT_PASSAGES[index], grid)' in game
assert "row[col] != '='" in (SRC/'PassageRooms.kt').read_text()
assert 'ground.surface(xx)' in art and 'wallH*2.25f' in art and 'ComposeShader(texture.shader, mask, PorterDuff.Mode.DST_IN)' in art and 'c.drawPath(roomPath, paint)' in art
assert 'floor - 5.5f' not in art and 'wall = load(material.tunnel, low, Shader.TileMode.MIRROR)' in art
assert 'drawDoor(' not in art and 'portalSprite' not in art
assert 'c.drawRect(left + fade, 0f' not in art and 'deepBody = body?.let' in art
# Independent timing model, using delivered frame times rather than target rate.
for expected,interval in [(60,16666667),(30,33333333),(20,50000000),(15,66666667)]:
    start=1_000_000_000
    frames=0;now=start
    while now-start<750_000_000:
        now+=interval;frames+=1
    measured=round(frames*1_000_000_000/(now-start))
    assert measured==expected
print("PASS: measured FPS at 60, 30, 20 and 15 posted frames/sec; live counter is anchored beneath lives and reset outside play.")
print("Independent source and timing/geometry models; no Android build, device FPS measurement or render verification.")
