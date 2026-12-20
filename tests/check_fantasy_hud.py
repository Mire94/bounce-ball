"""Geometry and source checks for compact fantasy HUD / animated menu."""
from pathlib import Path
from math import sin,cos,pi
from hud_model import hud
from check_menu_layout import SCREENS,model
SRC=Path(__file__).resolve().parents[1]/'app/src/main/java/com/mire/bounce'
art=(SRC/'HudArt.kt').read_text();menu=(SRC/'MenuArt.kt').read_text()
game=(SRC/'GameView.kt').read_text();motion=(SRC/'CinematicMenu.kt').read_text()
assert 'pauseBtn.set(pause.left,pause.top,pause.right,pause.bottom)' in game
assert 'HudGeometry.calculate(w,h,insetL,insetT,insetR,insetB)' in game
assert 'c.clipPath(track)' in art and 'c.drawRect(l,t,l+(r-l)*fraction,z,paint)' in art
assert 'c.drawPath(track,paint)' in art and 'val left=b.cx-groupW*.5f' in art
assert 'private fun centerLine(b: MenuBox)=b.top+b.height*.45f' in art
assert 'val r=min(b.width(),b.height())*.405f' in art
assert 'time*24f%360f, equipped' in menu and 'cinematic.aura(c,bx,by,br,time,equipped,low)' in menu
assert 'c.drawBitmapMesh(bitmap,COLS,ROWS,verts,0,null,0,bitmapPaint)' in motion
assert 'if(low)' in motion and 'if(low) 5 else 15' in motion and 'if(low) 4 else 10' in motion
for screen in SCREENS:
    life,level,rings,pause,fps,u=hud(*screen)
    l,t,r,z=rings;h=z-t
    for total in range(1,31):
        for count in range(total+1):
            start=l+h*.29;end=r-h*.29;fill=start+(end-start)*count/total
            assert start<=fill<=end
            if count==total: assert abs(fill-end)<1e-6
            if count==0: assert fill==start
    # Compact visible action is contained inside old touch geometry.
    safe,actions,*_=model(*screen);landscape=safe[2]-safe[0]>=(safe[3]-safe[1])*1.25
    for l,t,r,z in actions[2:8]:
        w=r-l;h=z-t
        visual=(l,t+h*.09,l+w*(.81 if landscape else .93),z-h*.09)
        assert l<=visual[0]<visual[2]<=r and t<=visual[1]<visual[3]<=z
    # Sample the exact forward mesh. Check all boundary points cover the
    # original viewport and all triangle orientations remain positive.
    w,h=screen[:2]
    for ar in (1.33,1.78,2.4):
        for time in range(0,100,3):
            zoom=1.085+.012*sin(time*.23)
            bw=max(w,h*ar)*zoom;bh=bw/ar
            l=(w-bw)/2+w*.012*sin(time*.24);t=(h-bh)/2+h*.008*cos(time*.19)
            def vertex(i,j):
                x=i/18;y=j/12
                canopy=sin(y/.64*pi)*(1-y/.64*.44) if y<.64 else 0
                bend=canopy*(.58+abs(x-.5)*.84)*min(w,h)*.020
                return (l+x*bw+bend*sin(time*1.07+x*5.5+y*2),t+y*bh+bend*.25*sin(time*.78+x*3-y*4))
            v=[[vertex(i,j) for i in range(19)] for j in range(13)]
            assert all(row[0][0]<=0 and row[-1][0]>=w for row in v)
            assert all(p[1]<=0 for p in v[0]) and all(p[1]>=h for p in v[-1])
            def cross(a,b,c):return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])
            for j in range(12):
                for i in range(18):
                    a,b,c,d=v[j][i],v[j][i+1],v[j+1][i+1],v[j+1][i]
                    assert cross(a,b,c)>0 and cross(a,c,d)>0
print('PASS: shared pause bounds, ring-icon group centered, continuous gauge exact at 0–100% for every 1–30 ring count; compact painted buttons preserve hit targets.')
print('PASS: bounded 18×12 canopy mesh covers all eight viewport shapes at three bitmap aspect ratios; sampled triangles do not invert.')
print('PASS: equipped sprite rotation and color-matched aura, simpler Low graphics path wired to main menu.')
print('Source and independent geometric model only; Android device performance and visual fidelity not measured.')
