"""Validate the committed Kotlin curve maps and run the C++ physics model."""
from pathlib import Path
import json,re,sys,subprocess,tempfile,math
ROOT=Path(__file__).resolve().parents[1]
SOURCE=ROOT/'app/src/main/java/com/mire/bounce/Levels.kt'
sys.path.insert(0,str(ROOT/'scripts'))
from design_levels import decode,RATE

def read_levels():
    return [(name,[json.loads(line) for line in re.findall(r'"(?:[^"\\]|\\.)*"',body)],int(theme))
            for name,body,theme in re.findall(r'LevelDef\("([^"]+)", arrayOf\((.*?)\), (\d+)(?:, Backdrop\.[A-Z_]+)?\)',SOURCE.read_text(),flags=re.S)]
def read_profiles():
    return re.findall(r'^\s*"(@[0-9A-Za-z+/]+)"',(SOURCE.parent/'TunnelProfiles.kt').read_text(),re.M)
def read_ground():
    return re.findall(r'^\s*"([0-9A-Za-z+/_]+)"',(SOURCE.parent/'CurvedGroundData.kt').read_text(),re.M)
def read_splits():
    return [[tuple(map(int,m)) for m in re.findall(r'SplitPassage\((\d+), (\d+), (\d+), (\d+)\)',line)]
            for line in (SOURCE.parent/'SplitPassages.kt').read_text().splitlines() if line.strip().startswith('listOf(')]
def read_landmarks():
    return [tuple(map(int,m)) for m in re.findall(r'Landmark\((\d+), (\d+)\)',(SOURCE.parent/'LevelDecorData.kt').read_text())]
def route_data(levels):
    return str(len(levels))+"\n"+"".join(name+"\n"+str(len(rows))+"\n"+"\n".join(rows)+"\n"+
        roof+"\n"+g+"\n"+str(len(splits))+" "+" ".join(" ".join(map(str,gate)) for gate in splits)+"\n"+
        " ".join(map(str,mark))+"\n" for (name,rows,_),roof,g,splits,mark in zip(levels,read_profiles(),read_ground(),read_splits(),read_landmarks()))
def support_center(profile,x,radius):
    """Uppermost circle tangent across the pickup width, as in CurvedTerrain."""
    supports=[]
    for k in range(max(0,math.floor((x-radius)*RATE)),min(len(profile)-2,math.floor((x+radius)*RATE))+1):
        left,right=profile[k:k+2]
        if left is None or right is None:continue
        slope=(right-left)*RATE
        start=k/RATE
        px=min(start+1/RATE,max(start,x-radius*slope/math.sqrt(1+slope*slope)))
        if abs(x-px)>=radius:continue
        supports.append(left+slope*(px-start)-math.sqrt(radius*radius-(x-px)**2))
    return min(supports,default=math.inf)

def validate(levels):
    profiles=read_profiles();ground=read_ground();splits=read_splits();marks=read_landmarks()
    assert len(levels)==len(profiles)==len(ground)==len(splits)==len(marks)==30
    assert len({n for n,_,_ in levels})==len(set(ground))==30
    ring_total=traps=tunnels=forks=gaps=raised=0
    for i,((name,rows,theme),roof,land,gates,mark) in enumerate(zip(levels,profiles,ground,splits,marks)):
        w=len(rows[0]);h=len(rows);d=decode(roof[1:]);g=decode(land)
        assert len(d)==len(g)==w*RATE+1 and max(d)<=h-3 and d[0]==d[-1]==0
        assert all(len(row)==w for row in rows)
        joined=''.join(rows)
        assert set(joined)<=set(' =^avhp~!xobCSG'),(name,'legacy terrain')
        assert all(joined.count(ch)==1 for ch in 'SCG')
        assert joined.count('o')==3*(5+i//5)
        # Compact individual blueprints with one checkpoint in the
        # playable interior. Earlier levels require more forgiving pacing.
        start=next(row.index('S') for row in rows if 'S' in row)
        checkpoint=next(row.index('C') for row in rows if 'C' in row)
        goal=next(row.index('G') for row in rows if 'G' in row)
        assert 90<=w<=({0:145,1:155,2:160,3:185,4:190,5:215}[i//5]),(name,w)
        assert .25<=(checkpoint-start)/(goal-start)<=.75,(name,'checkpoint pacing',checkpoint,w)
        ring_total+=joined.count('o');traps+=sum(joined.count(ch) for ch in '^vahp')
        roofs=sum(a==0 and b>0 for a,b in zip(d,d[1:]))
        tunnels+=roofs;forks+=len(gates)
        assert g[0] is not None and g[-1] is not None
        gaps+=sum(a is not None and b is None for a,b in zip(g,g[1:]))
        assert any(z is None for z in g)
        assert max(abs(a-b)*RATE for a,b in zip(g,g[1:]) if a is not None and b is not None)<=1.35
        assert all(3<=z<h-1 for z in g if z is not None)
        for r,row in enumerate(rows):
            for c,ch in enumerate(row):
                if ch==' ':continue
                rf=d[c*RATE:(c+1)*RATE+1];gf=g[c*RATE:(c+1)*RATE+1]
                if ch in 'vh':
                    assert max(abs(y-r) for y in rf)<=.002,(name,c,r,'ceiling spike')
                elif ch not in '~!x':
                    assert max(rf)<=r,(name,c,r,ch,'roof overlap')
                if ch=='o':
                    # Exact visible center used by GameView/physics. A ring
                    # may be above a platform or in a verified jumping arc.
                    limit=support_center(g,c+.5,.34)
                    center=min(r+.5,limit-.035)
                    assert r+.5-center<=.451,(name,c,r,'excessive vertical correction')
                    raised+=int(center<r+.5)
                    assert center<=limit-.034,(name,c,r,'ring into terrain')
                    assert center-.34>max(rf),(name,c,r,'ring into roof')
                    for rr in range(max(0,r-4),min(h,r+5)):
                        for cc in range(max(0,c-1),min(w,c+2)):
                            at=rows[rr][cc]
                            if at=='=' and abs(c-cc)<.85:
                                assert center+.34<=rr or center-.34>=rr+.65,(name,c,r,'ring inside deck')
                            if at in '^avhpb':
                                assert math.hypot(c-cc,center-rr-.5)>=1.049,(name,c,r,'ring overlaps hazard')
                            if at in '~!x' and cc==c:
                                assert center+.34<rr+.2,(name,c,r,'ring under liquid')
                if ch in 'SCG^abp':
                    assert (all(y is not None and abs(y-(r+1))<=.13 for y in gf) or
                            r+1<h and rows[r+1][c]=='='),(name,c,r,ch,'unmounted')
        for left,right,top,floor in gates:
            assert right-left>=5 and floor-top>=2
            assert rows[top][left]=='=' and rows[top][right-1]=='='
            # Physical one-way bridge over the independently usable valley.
            assert any(rows[top][c]=='=' for c in range(left,right))
            assert min(y for y in g[left*RATE:right*RATE+1] if y is not None)>=top+1.5
    assert ring_total==675
    print(f'PASS: {len(levels)} individually authored compact courses, {gaps} hazardous gaps, {tunnels} tunnels, {forks} alternate bridges.')
    print(f'PASS: {ring_total} individual rings and {traps} direct traps; hazards/checkpoints are mounted and rings have visible clearance.',flush=True)
    print(f'PASS: {ring_total} visible pickup centers clear terrain and tunnel roofs; {raised} rings lifted from authored tile centers.',flush=True)
def main():
    levels=read_levels();validate(levels)
    if '--routes' in sys.argv:
        with tempfile.TemporaryDirectory() as folder:
            checker=Path(folder)/'route_check'
            subprocess.run(['g++','-std=c++17','-O2',str(ROOT/'tests/route_check.cpp'),'-o',str(checker)],check=True)
            args=[str(checker),'--witnesses',str(ROOT/'tests/route_witnesses.txt')]
            if '--level' in sys.argv:args.append(sys.argv[sys.argv.index('--level')+1])
            subprocess.run(args,input=route_data(levels),text=True,check=True)
if __name__=='__main__':main()
