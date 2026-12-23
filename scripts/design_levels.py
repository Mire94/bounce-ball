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
THEMES=[(0,'FOREST'),(5,'ISLAND'),(4,'VILLAGE'),(2,'MOUNTAIN'),(1,'CITY'),(3,'ROOFTOP')]
from course_blueprints import BLUEPRINTS
NAMES=[name for name, _ in BLUEPRINTS]
# Atlas geometry is computed once by pack_world_props.py. Each world has
# nine different original cutouts; cells are 256x192 in a 3x3 atlas.
BOUNDS=json.loads((ROOT/'scripts/prop_bounds.json').read_text())
CONTACTS=json.loads((ROOT/'scripts/prop_contacts.json').read_text())
# Broad foundations and wooden/metal legs need flatter seats than roots or rock.
ORGANIC=({0,1,2,4,6,7,8},{0,3,4,6,7,8},{3},{0,1,2,6,8},set(),{4})
SINK=.026
# Each stage deliberately features its own larger scenic landmark.
HERO_CELLS=((0,8,4,3,5),(3,1,7,2,6),(1,6,7,8,2),(0,2,5,1,7),(4,0,1,7,6),(4,1,5,8,3))
PROP_SIZES=((2.2,1.25,1.2,1.7,2.5,1.9,1.0,2.0,2.5),
            (2.9,2.3,1.5,1.25,1.3,2.3,2.2,2.55,1.2),
            (1.0,3.2,2.4,1.25,1.45,1.55,1.85,2.4,2.0),
            (1.75,2.6,2.75,1.9,2.1,1.55,1.1,2.5,1.3),
            (1.9,2.1,1.8,1.6,.65,1.7,2.45,1.7,1.9),
            (2.1,2.8,1.3,2.15,1.35,2.0,1.3,1.3,2.2))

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
        self.h=52+self.world*4
        self.y=round(self.h*.59)+((i%5)-2)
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
            if ch in '^abCp':self.put(a+k,self.y-1,ch)
            else:assert ch in '.vh',ch
        return a

    def ease(self,amount,n=None):
        start=self.y;end=start-amount
        assert 5<=end<=self.h-4,(self.i,start,end)
        n=n or max(4,math.ceil(abs(amount)*1.34))
        self.extend(n,[start+(end-start)*(.5-.5*math.cos(math.pi*k/(n*RATE))) for k in range(1,n*RATE+1)])
        self.y=end

    def tunnel(self,pattern):
        a=self.strip(pattern);b=self.x
        clearance=5 if self.world<2 else 4
        shoulder=min(3,len(pattern)//3)
        for j in range((b-a)*RATE+1):
            t=min(1,j/(shoulder*RATE),((b-a)*RATE-j)/(shoulder*RATE))
            self.roof[a*RATE+j]=(self.samples[a*RATE+j]-clearance)*(.5-.5*math.cos(math.pi*t))
        for k,ch in enumerate(pattern):
            if ch in 'vh':
                assert shoulder<=k<len(pattern)-shoulder,(self.i,pattern,k)
                self.put(a+k,self.y-clearance,ch)

    def rolling(self, heights):
        # Continuous linked crests and troughs, not small triangle bumps.
        for j, amount in enumerate(heights):
            self.ease(amount if j % 2 == 0 else -amount)
        self.ease(sum(a if j % 2 else -a for j,a in enumerate(heights)))

    def vault(self, depth, entry, center, exit):
        # A single real underground chamber with a rolling entrance and
        # exit. The collision roof follows the curved terrain, never a box.
        a=self.strip(entry); self.ease(-depth)
        mid=self.strip(center); self.ease(depth); end=self.strip(exit)
        b=self.x; shoulder=min(3,len(entry)-1,len(exit)-1)
        clearance=5 if self.world<2 else 4
        for j in range((b-a)*RATE+1):
            t=min(1,j/(shoulder*RATE),((b-a)*RATE-j)/(shoulder*RATE))
            self.roof[a*RATE+j]=(self.samples[a*RATE+j]-clearance)*(.5-.5*math.cos(math.pi*t))
        floor=round(self.samples[mid*RATE])
        for k,ch in enumerate(center):
            if ch in 'vh':self.put(mid+k,floor-clearance,ch)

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
            top=new if spring else old-1
            # Broad, low-profile shelf: one long deck rather than isolated blocks.
            for col in range(x+2,x+n-1):self.put(col,top,'=')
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
            if ch in '^ap':
                col=right-len(upper)+offset
                assert self.columns[col][top]=='='
                self.put(col,top-1,ch)
        self.gates.append((left,right,top,rim+depth))

    def vary_ground(self):
        # Small terrain undulations in free, uncovered ground. Leave the
        # exact collision seats, rounded gap lips and vault clearances intact.
        c=0;blocked=set()
        for k,col in enumerate(self.columns):
            if any(ch in '=^avhpbCSG' for ch in col):blocked.update(range(max(0,k-1),min(self.x,k+2)))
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
        elif token.startswith('R'):
            if c.landmark is None:c.landmark=(c.x,c.y)
            c.rolling([int(a) for a in token[1:].split(':')])
        elif token.startswith('V'):
            depth,entry,center,exit=token[1:].split(':')
            if c.landmark is None:c.landmark=(c.x,c.y)
            c.vault(int(depth),entry,center,exit)
        elif token[0] in 'QH':
            depth,pattern=token[1:].split(':')
            amount=int(depth)*(1 if token[0]=='H' else -1)
            if c.landmark is None:c.landmark=(c.x,c.y)
            c.ease(amount);c.strip(pattern);c.ease(-amount)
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

def foot_requirements(world,cell,x,height,samples,deck=None):
    l,t,r,b,anchor=BOUNDS[world][cell]
    factor=height/(b-t)
    required=[]
    for px,py in CONTACTS[world][cell]:
        wx=x+(px-anchor)*factor
        support=deck if deck is not None else surface(samples,wx)
        if support is None:return []
        required.append(support+(b-py)*factor)
    return required

def prop_sites(i,rows,ground,roof):
    # Every bounding box is tested against authored geometry, visible ring
    # positions, hazards and other props. A prop is not a collision object.
    rng=random.Random(i*173+7451)
    samples=decode(ground);ceiling=decode(roof[1:]);w=len(rows[0]);out=[]
    world=i//5;sizes=PROP_SIZES[world];hero=HERO_CELLS[world][i%5]
    blocked=[]
    def fit(x,cell,height,hero_prop=False,deck=None):
        l,t,r,b,anchor=BOUNDS[world][cell]
        left=x-height*(anchor-l)/(b-t);right=x+height*(r-anchor)/(b-t)
        if left<2 or right>w-2:return False
        if any(left<hi+.35 and right>lo-.35 for lo,hi in blocked):return False
        if deck is None:
            points=[surface(samples,p/RATE) for p in range(math.floor(left*RATE),math.ceil(right*RATE)+1)]
            if not points or any(y is None for y in points):return False
            if max(points)-min(points)>(.34 if cell in ORGANIC[world] else .17):return False
        else:
            if not all(rows[deck][p]=='=' for p in range(math.floor(left),math.ceil(right))):return False
            if any(surface(samples,p/RATE) is not None and surface(samples,p/RATE)<deck+1 for p in range(math.floor(left*RATE),math.ceil(right*RATE)+1)):return False
        required=foot_requirements(world,cell,x,height,samples,deck)
        if not required:return False
        if max(required)-min(required)>(.25 if cell in ORGANIC[world] else .13):return False
        y=max(required)+SINK
        x0=max(0,math.floor(left-.28));x1=min(w,math.ceil(right+.28))
        r0=max(0,math.floor(y-height-.60));r1=min(len(rows),math.ceil(y+.16))
        if any(rows[rr][cc] in 'oCSG^avhpb=' and not (rr==deck and rows[rr][cc]=='=') for rr in range(r0,r1) for cc in range(x0,x1)):return False
        if max(ceiling[x0*RATE:x1*RATE+1])>y-height-.25:return False
        # Shade grounded props only where they are actually under a roof or a
        # solid deck run. Outdoor props keep their original opaque cutouts.
        roof_here=surface(ceiling,x) or 0
        covered=roof_here>0 and roof_here<=y-height
        if deck is None and not covered:
            # A deck only shades scenery when it covers the entire footprint.
            covered=any(all(rows[rr][cc]=='=' for cc in range(math.floor(left),math.ceil(right)))
                        for rr in range(max(0,math.floor(y-height-9)),max(0,math.floor(y-height-.5))))
        y=round(y,4)
        out.append((round(x,3),y,cell,round(height,3),-1 if deck is None else deck,int(covered)))
        blocked.append((left,right))
        return True
    # Reserve a stage-defining landmark first, preferably near the first
    # third of the journey. Only use a compact fallback if space demands it.
    positions=sorted([c+off for c in range(3,w-4) for off in (.3,.55,.8)],key=lambda x:abs(x-w*.28))
    found=False
    for factor in (1.30,1.15,1.,.85,.72,.58):
        height=round(sizes[hero]*factor,3)
        for x in positions:
            if fit(x,hero,height,True):
                found=True;break
        if found:break
    assert found,(i,'no landmark seat')
    # Avoid repeating adjacent sprites. Prioritize underused artwork, with a
    # stable per-level seed so each scene reproduces exactly.
    counts=[0]*9;counts[hero]=1;next_x=3.4
    # A few small props also sit directly on the top of long decks. Never
    # place them on a bridge edge, in the air, or in ring/hazard space.
    import re
    for deck,row in enumerate(rows):
        for run in re.finditer(r'=+',row):
            if run.end()-run.start()<5:continue
            options=sorted(range(9),key=lambda k:(counts[k],sizes[k]))
            for cell in options:
                x=round((run.start()+run.end())*.5,3)
                if fit(x,cell,round(min(1.45,sizes[cell])*.85,3),deck=deck):
                    counts[cell]+=1;break
    for c in range(3,w-2):
        if c+1<next_x:continue
        options=list(range(9));rng.shuffle(options)
        options.sort(key=lambda k:(counts[k],k==hero))
        offsets=[.26,.47,.68,.81];rng.shuffle(offsets)
        found=False
        for cell in options:
            if counts[cell]>=4:continue
            for scale in (1.,.83,.70,.58):
                height=round(sizes[cell]*rng.uniform(.90,1.05)*scale,3)
                for off in offsets:
                    x=round(c+off,3)
                    if x<next_x:continue
                    if fit(x,cell,height):
                        counts[cell]+=1
                        next_x=x+rng.uniform(3.8,6.2)
                        found=True;break
                if found:break
            if found:break
    return sorted(out)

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
        props.append('    listOf('+', '.join('SceneryProp(%.3ff, %.4ff, %d, %.3ff, %d, %d)'%p for p in decor)+'),')
        print(f'{i+1:2d} {NAMES[i]:20} {len(rows[0]):3d} columns, {sum(row.count(ch) for ch in "^avhp" for row in rows):2d} traps, {len(gates)} forks, {len(decor)} props')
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

internal data class SceneryProp(val x: Float, val floor: Float, val cell: Int, val height: Float, val deck: Int, val covered: Int)
internal data class Landmark(val start: Int, val floor: Int) {
    fun contains(x: Float, y: Float): Boolean = x >= start + 1f && x < start + 9f &&
        y >= floor - 5.2f && y <= floor + 1.2f
}
internal val LANDMARKS = listOf(
'''+ '\n'.join(marks)+'\n)\ninternal val LEVEL_PROPS = listOf(\n'+'\n'.join(props)+'\n)\n')
    (SRC/'PropAnchors.kt').write_text('package com.mire.bounce\n\ninternal data class PropAnchor(val left: Int, val top: Int, val right: Int, val bottom: Int, val anchor: Float, val footLeft: Float, val footRight: Float)\ninternal val PROP_ANCHORS = listOf(\n'+ '\n'.join('    listOf('+', '.join('PropAnchor(%d, %d, %d, %d, %.1ff, %.1ff, %.1ff)'%(*b,min(x for x,_ in CONTACTS[i][j]),max(x for x,_ in CONTACTS[i][j])) for j,b in enumerate(part))+'),' for i,part in enumerate(BOUNDS))+'\n)\n')
if __name__=='__main__':
    import sys
    main(planning='--plan' in sys.argv)
