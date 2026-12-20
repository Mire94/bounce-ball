"""Offline compiler of thirty hand-authored course blueprints and ring cells.
The APK ships frozen, sampled layouts. Rebuilding reproduces the same terrain,
roofs, interactive objects, alternate paths and grounded props.
"""
from pathlib import Path
import math,json,random

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
RATE=8
ALPHABET='0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/'
NAMES=[
 'Moonfern Meadow','Briar Run','Willow Basin','Ancient Canopy','Grove of Echoes',
 'Shellglass Bay','Driftwood Dunes','Pearl Inlet','Tidebreaker Cove','Azure Bluff',
 'Harvest Lane','Winding Millroad','Lantern Orchard','Bellstone Hollow','Twilight Market',
 'Snowberry Rise','Frostbite Basin','Cloudstep Pass','Crystal Ravine','Avalanche Crown',
 'Neon Underpass','Ironworks Loop','Railway Overlook','Metro Chasm','Copper Circuit',
 'Gale Garden','Antenna Alley','Skybridge Run','Stormline Heights','Celestial Summit']
THEMES=[(0,'FOREST'),(5,'ISLAND'),(4,'VILLAGE'),(2,'MOUNTAIN'),(1,'CITY'),(3,'ROOFTOP')]
from course_blueprints import BLUEPRINTS
# Original sprite pixels: crop to alpha bounds and use art's base centroid,
# not the center of its padded cell. Kept as a single source for art/tests.
BOUNDS=[
 [(6,58,256,185,131),(0,7,256,186,127.5),(0,8,251,183,124.5)],
 [(50,3,244,187,105.5),(8,77,235,187,120),(5,55,247,185,128)],
 [(22,53,234,189,128),(28,11,186,189,100),(5,75,248,189,124)],
 [(7,49,256,185,131.5),(0,9,207,186,99.5),(2,15,239,186,120)],
 [(9,92,252,188,130),(69,4,188,187,111),(28,31,224,187,91.5)],
 [(29,68,217,181,123),(40,5,223,183,131),(41,64,221,182,120.5)]]

def encode(heights):
    out=[]
    for y in heights:
        if y is None: out.append('___'); continue
        n=round(y*512)
        assert 0<=n<262144
        out.append(ALPHABET[n//4096]+ALPHABET[n//64%64]+ALPHABET[n%64])
    return ''.join(out)

def decode(encoded):
    return [None if a=='_' else (ALPHABET.index(a)*4096+ALPHABET.index(b)*64+ALPHABET.index(c))/512
            for a,b,c in zip(encoded[::3],encoded[1::3],encoded[2::3])]

class Course:
    """A small offline compiler for the individually authored blueprints."""
    def __init__(self,i):
        self.i=i;self.world=i//5
        self.h=44+self.world*4
        self.y=round(self.h*.66)+((i%5)-2)
        self.samples=[float(self.y)];self.roof=[0.]
        self.columns=[];self.gates=[];self.landmark=None
        self.sequence=[]
        self.flat(6)
        self.put(1,self.y-1,'S')

    @property
    def x(self):return len(self.columns)

    def extend(self,n,values):
        assert len(values)==n*RATE
        self.samples.extend(values);self.roof.extend([0.]*(n*RATE))
        self.columns.extend([[' ']*self.h for _ in range(n)])

    def put(self,x,r,ch):
        assert 0<=x<self.x and 0<=r<self.h and self.columns[x][r]==' ',(self.i,x,r,ch)
        self.columns[x][r]=ch

    def flat(self,n):
        a=self.x;self.extend(n,[float(self.y)]*(n*RATE));return a

    def strip(self,pattern):
        a=self.flat(len(pattern))
        for k,ch in enumerate(pattern):
            if ch in '^abC':self.put(a+k,self.y-1,ch)
            else:assert ch in '.v',ch
        return a

    def ease(self,amount,n=None):
        start=self.y;end=start-amount
        assert 5<=end<=self.h-4,(self.i,start,end)
        n=n or max(4,math.ceil(abs(amount)*2.05))
        self.extend(n,[start+(end-start)*(.5-.5*math.cos(math.pi*k/(n*RATE))) for k in range(1,n*RATE+1)])
        self.y=end

    def tunnel(self,pattern):
        a=self.strip(pattern);b=self.x
        clearance=5 if self.world<2 else 4
        shoulder=min(4,len(pattern)//3)
        for j in range((b-a)*RATE+1):
            t=min(1,j/(shoulder*RATE),((b-a)*RATE-j)/(shoulder*RATE))
            self.roof[a*RATE+j]=(self.samples[a*RATE+j]-clearance)*(.5-.5*math.cos(math.pi*t))
        for k,ch in enumerate(pattern):
            if ch=='v':
                assert shoulder<=k<len(pattern)-shoulder,(self.i,pattern,k)
                self.put(a+k,self.y-clearance,'v')

    def gap(self,n,kind,raise_by=0,spring=False,platform=False):
        # A short dedicated spring runway or a rounded launch lip.
        if spring:self.strip('..b.')
        else:self.flat(1)
        old=self.y;new=old-raise_by;x=self.x
        assert 5<=new<=self.h-4
        for j in range(7):
            self.samples[x*RATE-6+j]=old+.28*(1-math.cos(math.pi*j/12))
        self.extend(n,[None]*(n*RATE-1)+[new+.28])
        for col in range(x,self.x):
            for r in range(max(old,new)+2,self.h):self.put(col,r,kind)
        if platform:
            # Real floating landing islands above the liquid/void. There is
            # no hidden ground to rescue a missed jump.
            if n>=8 and not spring:
                for col in (*range(x+1,x+3),*range(x+n-3,x+n-1)):
                    self.put(col,old-1,'=')
            else:
                top=new if spring else old-1
                for col in range(x+2,x+n-2):self.put(col,top,'=')
        self.y=new
        a=self.flat(2)
        for j in range(7):
            self.samples[a*RATE+j]=new+.28*(1-math.sin(math.pi*j/12))

    def fork(self,depth,pattern,style,upper):
        # Lower route drops into an actual valley. A one-way upper deck
        # offers a distinct path; some decks have a gap or a stepped approach.
        a=self.flat(4);rim=self.y
        self.ease(-depth)
        mid=self.strip(pattern)
        self.ease(depth)
        right=self.x
        self.flat(3)
        left=a+4;top=rim-2
        steps=3 if style=='steps' else 2
        for c in range(a,a+steps):self.put(c,rim-1,'=')
        hole=left+5
        for c in range(left,right):
            if style=='broken' and hole<=c<hole+2:continue
            self.put(c,top,'=')
        for offset,ch in enumerate(upper):
            if ch in '^a':
                col=right-len(upper)+offset
                assert self.columns[col][top]=='='
                self.put(col,top-1,ch)
        self.gates.append((left,right,top,rim+depth))

    def vary_ground(self):
        # Small terrain undulations in free, uncovered ground. Leave the
        # exact collision seats, rounded gap lips and vault clearances intact.
        c=0;blocked=set()
        for k,col in enumerate(self.columns):
            if any(ch in '=^avbCSG' for ch in col):blocked.update(range(max(0,k-1),min(self.x,k+2)))
            if any(z is None for z in self.samples[k*RATE:(k+1)*RATE+1]):blocked.update(range(max(0,k-2),min(self.x,k+3)))
            if max(self.roof[k*RATE:(k+1)*RATE+1])>0:blocked.add(k)
        blocked.update(range(0,5));blocked.update(range(self.x-4,self.x))
        while c<self.x:
            a=c;base=self.samples[c*RATE]
            while c<self.x and c not in blocked and base is not None and all(z is not None and abs(z-base)<.001 for z in self.samples[c*RATE:(c+1)*RATE+1]):c+=1
            if c==a:c+=1;continue
            while c-a>=3:
                n=min(5,c-a)
                if c-a-n in (1,2):n=c-a
                amp=(.30+.07*((a+self.i)%4))*(-1 if (a+self.i)%2 else 1)
                for j in range(1,n*RATE):
                    self.samples[a*RATE+j]=base+amp*(.5-.5*math.cos(2*math.pi*j/(n*RATE)))
                a+=n

    def finish(self,ring_cells):
        self.flat(5);self.put(self.x-3,self.y-1,'G')
        self.vary_ground()
        if self.landmark is None:self.landmark=(6,round(self.samples[6*RATE]))
        for c,r in ring_cells:self.put(c,r,'o')
        rows=[''.join(c[r] for c in self.columns) for r in range(self.h)]
        # Existing album bit counts and unlocks survive. A given saved bit
        # now represents the matching slot of the redesigned level.
        legacy=sorted(r*self.x+c for c,r in sorted(ring_cells)[:5+self.world])
        return rows,encode(self.samples),'@'+encode(self.roof),self.gates,self.landmark,self.sequence,legacy

def build(i,seed=0,ring_cells=None):
    import re
    from ring_placements import RING_CELLS
    c=Course(i)
    assert BLUEPRINTS[i][0]==NAMES[i]
    for token in BLUEPRINTS[i][1].split():
        c.sequence.append(token)
        if token[0] in 'UD':
            if c.landmark is None:c.landmark=(c.x,c.y)
            c.ease(int(token[1:])*(1 if token[0]=='U' else -1))
        elif token[0] in 'GJPK':
            m=re.fullmatch(r'[GJPK](\d+)([wxl])([+-]\d+)?',token)
            assert m,token
            n,material,rise=m.groups();c.gap(int(n),{'w':'~','x':'x','l':'!'}[material],int(rise or 0),token[0] in 'JK',token[0] in 'PK')
        elif token.startswith('T:'):c.tunnel(token[2:])
        elif token.startswith('F'):
            depth,pattern,style,upper=token[1:].split(':')
            c.fork(int(depth),pattern,style,upper)
        else:c.strip(token)
    return c.finish(RING_CELLS[i] if ring_cells is None else ring_cells)

def surface(samples,x):
    k=int(x*RATE)
    if k<0 or k+1>=len(samples) or samples[k] is None or samples[k+1] is None:return None
    return samples[k]+(samples[k+1]-samples[k])*(x*RATE-k)

def prop_sites(i,rows,ground,roof):
    rng=random.Random(i*173+521)
    samples=decode(ground); ceiling=decode(roof[1:]); w=len(rows[0]); out=[]
    sizes=((1.1,2.0,2.4),(2.65,1.1,1.4),(1.3,1.9,1.35),(1.5,2.5,1.65),(1.0,2.25,1.4),(1.2,1.95,1.35))[i//5]
    next_x=2.5+rng.random()
    for c in range(2,w-2):
        if c+1<next_x:continue
        # Try alternate sizes and anchor offsets on curved ground. A broad
        # tree may need a flatter shoulder than a little stone or fern.
        options=[(len(out)+i+j)%3 for j in range(3)]
        options.sort(key=lambda k:sum(p[2]==k for p in out))
        found=False
        offsets=[.26,.47,.68,.81]
        rng.shuffle(offsets)
        for cell in options:
            for scale in (1.,.83,.70):
                height=round(sizes[cell]*rng.uniform(.88,1.04)*scale,3)
                l,t,r,b,anchor=BOUNDS[i//5][cell]
                for off in offsets:
                    x=round(c+off,3)
                    if x<next_x:continue
                    left=x-height*(anchor-l)/(b-t);right=x+height*(r-anchor)/(b-t)
                    points=[surface(samples,p/RATE) for p in range(math.floor(left*RATE),math.ceil(right*RATE)+1)]
                    if not points or any(y is None for y in points):continue
                    if max(points)-min(points)>.265:continue
                    y=max(points)
                    x0=max(0,math.floor(left-.2));x1=min(w,math.ceil(right+.2))
                    r0=max(0,math.floor(y-height-.15));r1=min(len(rows),math.ceil(y+.1))
                    if any(rows[rr][cc] in 'oCSG^avb=' for rr in range(r0,r1) for cc in range(x0,x1)):continue
                    if max(ceiling[x0*RATE:x1*RATE+1])>y-height-.18:continue
                    y=round(y+.035,4)
                    out.append((round(x,3),y,cell,round(height,3)))
                    next_x=x+rng.uniform(4.5,7.5)
                    found=True
                    break
                if found:break
            if found:break
    return out

SEEDS=[0]*30

def main(seeds=None, planning=False):
    seeds=SEEDS if seeds is None else seeds
    levels=[];grounds=[];roofs=[];splits=[];marks=[];props=[];ring_ids=[]
    for i,seed in enumerate(seeds):
        rows,ground,roof,gates,landmark,sequence,original=build(i,seed,ring_cells=[] if planning else None)
        ring_ids.append("    intArrayOf("+", ".join(map(str,original))+"),")
        palette,back=THEMES[i//5]
        levels.append('    LevelDef('+json.dumps(NAMES[i])+', arrayOf(\n'+',\n'.join('        '+json.dumps(row) for row in rows)+'\n    ), '+str(palette)+', Backdrop.'+back+'),')
        grounds.append('    '+json.dumps(ground)+', // '+NAMES[i])
        roofs.append('    '+json.dumps(roof)+', // '+NAMES[i])
        splits.append('    listOf('+', '.join('SplitPassage(%d, %d, %d, %d)'%g for g in gates)+'),')
        marks.append('    Landmark(%d, %d),'%landmark)
        decor=prop_sites(i,rows,ground,roof)
        props.append('    listOf('+', '.join('SceneryProp(%.3ff, %.4ff, %d, %.3ff)'%p for p in decor)+'),')
        print(f'{i+1:2d} {NAMES[i]:20} {len(rows[0]):3d} columns, {sum(row.count(ch) for ch in "^av" for row in rows):2d} traps, {len(gates)} forks, {len(decor)} props')
    (SRC/'OriginalRingIds.kt').write_text('package com.mire.bounce\n\n/** Established album slots, preserving progress across redesigned maps. */\ninternal val ORIGINAL_RING_IDS = listOf(\n'+'\n'.join(ring_ids)+'\n)\n')
    (SRC/'Levels.kt').write_text('''package com.mire.bounce

class LevelDef(val name: String, val rows: Array<String>, val theme: Int = 0, val backdrop: Backdrop = Backdrop.FOREST) {
    val ringTotal = rows.sumOf { it.count { ch -> ch == 'o' } }
}
// Hand-authored offline blueprints. Grid stores interactive markers and one-way decks;
// solid terrain and roof are exclusively the sampled curve profiles.
val LEVELS: List<LevelDef> = listOf(
'''+ '\n'.join(levels)+'\n)\n')
    (SRC/'CurvedGroundData.kt').write_text('package com.mire.bounce\n\n/** Precalculated 1/8-tile terrain heights. */\ninternal val CURVED_GROUND = listOf(\n'+'\n'.join(grounds)+'\n)\n')
    (SRC/'TunnelProfiles.kt').write_text('package com.mire.bounce\n\ninternal val TUNNEL_PROFILES = listOf(\n'+'\n'.join(roofs)+'\n)\n')
    (SRC/'SplitPassages.kt').write_text('package com.mire.bounce\n\ninternal data class SplitPassage(val left: Int, val right: Int, val top: Int, val floor: Int)\ninternal val SPLIT_PASSAGES = listOf(\n'+'\n'.join(splits)+'\n)\n')
    (SRC/'LevelDecorData.kt').write_text('''package com.mire.bounce

internal data class SceneryProp(val x: Float, val floor: Float, val cell: Int, val height: Float)
internal data class Landmark(val start: Int, val floor: Int) {
    fun contains(x: Float, y: Float): Boolean = x >= start + 1f && x < start + 9f &&
        y >= floor - 5.2f && y <= floor + 1.2f
}
internal val LANDMARKS = listOf(
'''+ '\n'.join(marks)+'\n)\ninternal val LEVEL_PROPS = listOf(\n'+'\n'.join(props)+'\n)\n')
    (SRC/'PropAnchors.kt').write_text('package com.mire.bounce\n\ninternal data class PropAnchor(val left: Int, val top: Int, val right: Int, val bottom: Int, val anchor: Float)\ninternal val PROP_ANCHORS = listOf(\n'+ '\n'.join('    listOf('+', '.join('PropAnchor(%d, %d, %d, %d, %.1ff)'%b for b in part)+'),' for part in BOUNDS)+'\n)\n')
if __name__=='__main__':
    import sys
    main(planning='--plan' in sys.argv)
