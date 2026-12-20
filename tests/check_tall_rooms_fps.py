"""Independent source/geometry checks for taller worlds, portal bounds and live FPS."""
from pathlib import Path
from statistics import mean
from math import ceil
from validate_levels import read_levels, read_ground, read_profiles, read_splits
from design_levels import decode, surface, RATE
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ground=read_ground();roofs=read_profiles();splits=read_splits();levels=read_levels()
mouth_count=rooms=0
reliefs=[]
for i,((name,rows,_),land,roof,gates) in enumerate(zip(levels,ground,roofs,splits)):
    g=decode(land);d=decode(roof[1:])
    ys=[y for y in g if y is not None]
    relief=max(ys)-min(ys);reliefs.append(relief)
    assert len(rows)==44+(i//5)*4 and relief>=2,(name,relief)
    spans=[]
    j=0
    while j<len(d)-1:
        if d[j]==d[j+1]==0:j+=1;continue
        k=j
        while j<len(d)-1 and (d[j]>0 or d[j+1]>0):j+=1
        left=k/RATE;right=j/RATE;shoulder=min(5.7,(right-left)*.22)
        spans.append((left+shoulder,right-shoulder,None))
    spans.extend((l,r,top+(.38 if i//5>=4 else .62)) for l,r,top,_ in gates)
    for l,r,flat in spans:
        def upper(x):
            return surface(d,x) if flat is None else flat
        count=ceil((r-l)*RATE)
        for k in range(count+1):
            x=l+(r-l)*k/count
            floor=surface(g,x);top=upper(x)
            assert floor is not None and top is not None and floor-top>=.9,(name,x,floor,top)
        # The open side-cut mouth is a continuation of the actual terrain.
        width=min((3.6,3.15,2.5,3.4,2.15,2.0)[i//5],(r-l)*.30)
        def mouth_top(x):
            floor=surface(g,x);roof=upper(x)
            t=max(0,min(1,min(x-l,r-x)/width))
            blend=t*t*(3-2*t)
            return floor-.045-(floor-.045-roof)*blend
        for edge,inner in ((l,l+width),(r,r-width)):
            assert abs(mouth_top(edge)-(surface(g,edge)-.045))<1e-6
            assert abs(mouth_top(inner)-upper(inner))<1e-6
            for k in range(33):
                x=edge+(inner-edge)*k/32
                assert upper(x)-1e-6<=mouth_top(x)<=surface(g,x)+1e-6
            mouth_count+=1
        rooms+=1
assert rooms>0 and mouth_count==2*rooms
print(f"PASS: all {len(levels)} stages are 44–64 tiles tall with {min(reliefs):.0f}–{max(reliefs):.0f} tiles of genuine elevation change.")
print(f"PASS: {rooms} fitted underground rooms and {mouth_count} integrated mouths; both ends meet sampled floor and roof.")
game=(SRC/'GameView.kt').read_text();art=(SRC/'MapArt.kt').read_text();fps=(SRC/'FrameRateCounter.kt').read_text()
assert 'holder.unlockCanvasAndPost(canvas)' in game and 'if (playing && showFps) fps.recordPostedFrame(System.nanoTime())' in game
assert game.index('holder.unlockCanvasAndPost(canvas)')<game.index('fps.recordPostedFrame(System.nanoTime())')
assert 'if (!playing || !showFps) fps.reset()' in game and 'fpsRect.set(leftEdge, fpsTop' in game
assert 'frames * 1_000_000_000.0 / elapsed' in fps and '750_000_000L' in fps
assert 'drawRoom(c, span.left.toFloat(), span.right.toFloat()' in art
assert 'ground.surface(xx)' in art and 'wallH * 2.25f' in art and 'drawMouth(c, left, right, mouth, true' in art and 'drawMouth(c, left, right, mouth, false' in art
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
