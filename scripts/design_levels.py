"""Seeded offline world generator for an entirely new curved-terrain campaign.
The APK ships frozen layouts, not uncontrolled runtime randomness. Rebuilding
this file reproduces all thirty courses, markers, routes and prop anchors.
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
# Unique chapter-specific terrain grammars: no previous course or grid reused.
# Every sequence has a fork, a roof tunnel and a gap; each is permuted and
# parameterized independently. Extra branches and gaps appear further along.
COURSES=[
 'hill fork bowl tunnel gap roll traps',
 'roll tunnel hill gap fork traps bowl',
 'bowl gap wave fork tunnel hill traps',
 'hill spring tunnel bowl fork roll traps',
 'wave fork traps gap hill tunnel bowl spring',
 'dunes gap fork tunnel bowl roll traps',
 'bowl tunnel gap dunes spring fork traps',
 'dunes spring wave fork gap tunnel traps',
 'gap roll tunnel dunes fork spring hill traps',
 'wave gap fork tunnel dunes spring bowl traps',
 'terrace fork traps tunnel hill gap roll spring',
 'hill tunnel terrace fork spring gap traps bowl',
 'terrace bowl gap fork roll tunnel spring traps',
 'roll fork terrace tunnel gap hill fork traps',
 'terrace spring fork gap tunnel bowl traps fork',
 'climb bowl tunnel fork gap ridge traps spring',
 'ridge gap fork wave spring tunnel traps climb',
 'bowl spring ridge tunnel fork gap traps fork',
 'climb ridge gap fork tunnel bowl spring traps fork',
 'ridge fork spring tunnel climb gap traps fork bowl',
 'ramp fork tunnel gap terrace traps fork spring ramp',
 'terrace tunnel ramp fork gap spring traps fork bowl',
 'ramp gap tunnel fork wave traps spring fork terrace',
 'fork ramp spring tunnel gap terrace traps fork tunnel',
 'ramp fork traps gap tunnel spring fork terrace ramp',
 'ridge spring fork gap tunnel ramp fork traps wave',
 'ramp gap terrace fork spring tunnel ridge fork traps',
 'wave fork tunnel spring ramp gap fork terrace traps',
 'ridge fork gap tunnel ramp spring fork gap traps',
 'climb spring fork tunnel ridge gap fork traps tunnel']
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
    def __init__(self,i,seed=0):
        self.i=i; self.rank=i+1; self.world=i//5
        self.h=44+self.world*4
        self.y=round(self.h*.66)+((i%5)-2)
        self.rng=random.Random(731901+i*7919+seed*101)
        self.samples=[float(self.y)];self.roof=[0.]
        self.columns=[];self.gates=[];self.pads=[];self.landmark=None
        self.sequence=[]
        self.flat(6)
        self.put(1,self.y-1,'S')
        self.pads.append((3,self.y-1))
    @property
    def x(self): return len(self.columns)
    def extend(self,n,values):
        assert len(values)==n*RATE
        self.samples.extend(values)
        self.roof.extend([0.]*(n*RATE))
        self.columns.extend([[' ']*self.h for _ in range(n)])
    def put(self,x,r,ch):
        assert 0<=x<self.x and 0<=r<self.h and self.columns[x][r]==' ',(self.i,x,r,ch)
        self.columns[x][r]=ch
    def flat(self,n,pad=False):
        a=self.x
        self.extend(n,[float(self.y)]*(n*RATE))
        if pad:self.pads.append((a+n//2,self.y-1))
        return a
    def ease(self,n,end):
        end=max(8,min(self.h-4,int(end)))
        n=max(n,math.ceil(abs(end-self.y)*1.85))
        start=self.y
        vals=[start+(end-start)*(.5-.5*math.cos(math.pi*k/(n*RATE))) for k in range(1,n*RATE+1)]
        self.extend(n,vals);self.y=end
    def wave(self,kind):
        a=self.x; base=self.y; rng=self.rng
        magnitude={'hill':8,'bowl':8,'roll':5,'wave':7,'dunes':7,'terrace':8,'ridge':10,'climb':12,'ramp':9}[kind]
        d=magnitude+self.world+rng.randrange(3)
        if kind in ('bowl','dunes'): d=-d
        # vary valley and ridge direction according to the available vertical space
        if base-d<8 or base-d>self.h-4:d=-d
        target=max(8,min(self.h-4,base-d))
        up=rng.randint(5,9)+self.world//2
        if kind in ('climb','ramp','terrace'):
            self.ease(up,target)
            self.flat(rng.randint(2,4))
            if kind=='terrace':
                self.ease(rng.randint(4,7),base if rng.random()<.5 else max(8,min(self.h-4,target-(2 if d>0 else -2))))
            else:
                # distinct winding ridgeline or sustained rise
                self.ease(rng.randint(4,7),max(8,min(self.h-4,target+(2 if d>0 else -2))))
        else:
            self.ease(up,target)
            if kind in ('dunes','ridge','wave'):
                self.ease(rng.randint(6,10),max(8,min(self.h-4,base+(3 if d>0 else -3))))
                self.ease(rng.randint(5,8),base)
            else:self.ease(rng.randint(4,9),base)
        if self.landmark is None and self.x-a>=10:self.landmark=(a,base)
    def trap_run(self,n=None):
        rng=self.rng
        n=n or rng.randint(10,14)+self.world*2
        a=self.flat(n)
        # Separate danger groups with room to land and jump again.
        count=0
        pos=a+2
        while pos<a+n-2:
            self.put(pos,self.y-1,'a' if rng.random()<.32+self.world*.065 else '^')
            count+=1
            if self.world>=3 and rng.random()<.28 and pos+1<a+n-2:
                self.put(pos+1,self.y-1,'^');count+=1
            pos+=rng.randint(4,6) if self.world<3 else rng.randint(4,5)
        return count
    def gap(self,spring=False):
        rng=self.rng;old=self.y
        a=self.flat(4)
        length=rng.randint(2,3) if self.world<2 else rng.randint(3,4)
        if spring:length=rng.randint(3,5)
        new=max(8,min(self.h-4,old+rng.choice([-1,0,0,1] if not spring else [-2,-1,0,1])))
        if spring:self.put(a+2,old-1,'b')
        x=self.x
        # A rounded cliff lip rolls down toward the opening instead of
        # ending in a rigid rectangular corner. Landing side eases back up.
        lip=6
        for j in range(lip+1):
            self.samples[x*RATE-lip+j]=old+.28*(1-math.cos(math.pi*j/(2*lip)))
        self.extend(length,[None]*(length*RATE-1)+[new+.28])
        liquid='~' if self.world==1 or (self.world in (0,2) and rng.random()<.35) else ('!' if self.world>=4 and rng.random()<.45 else 'x')
        for c in range(x,self.x):
            for r in range(min(self.h-1,max(old,new)+2),self.h):self.put(c,r,liquid)
        if spring and length>=4:
            # Optional catch deck, reachable with a normal jump as well.
            for c in range(x+1,x+length-1):self.put(c,old-1,'=')
        self.y=new
        landing=self.flat(5)
        for j in range(lip+1):
            self.samples[landing*RATE+j]=new+.28*(1-math.sin(math.pi*j/(2*lip)))
    def tunnel(self):
        rng=self.rng;a=self.x;base=self.y
        self.flat(7)
        change=rng.randint(3,5)+self.world//2
        target=base+change if (self.i+len(self.gates))%3!=1 else base-change
        target=max(8,min(self.h-4,target))
        if abs(target-base)<3:target=max(8,min(self.h-4,base-change))
        self.ease(8,target)
        y=self.y
        mid=self.flat(rng.randint(7,10))
        self.ease(8,base)
        self.flat(7)
        end=self.x
        # The roof follows the local rolling floor. Portals taper up
        # into the open sky; the interior retains a roomy, curved vault.
        clearance=5 if self.world<2 else 4
        depth=y-clearance
        shoulder=6*RATE
        for k in range((end-a)*RATE+1):
            t=min(1,k/shoulder,((end-a)*RATE-k)/shoulder)
            floor=self.samples[a*RATE+k]
            self.roof[a*RATE+k]=max(0.,floor-clearance)*(.5-.5*math.cos(math.pi*t))
        self.put(mid+1,y-1,'a' if self.world>=2 else '^')
        if self.world>=1:self.put(mid+4,depth,'v')
        if self.world>=3:self.put(mid+5,y-1,'^')
    def fork(self):
        rng=self.rng;a=self.x;base=self.y; self.flat(7)
        valley=min(self.h-4,base+rng.randint(4,7)+self.world//2)
        if valley-base<3:
            # Raise the whole approach before a deeper valley.
            self.ease(8,base-4);base=self.y;a=self.x;self.flat(7)
            valley=min(self.h-4,base+rng.randint(4,6)+self.world//2)
        self.ease(5,valley)
        mid=self.flat(rng.randint(5,9)+self.world//2)
        self.ease(5,base)
        self.flat(5)
        end=self.x
        # Several physical branch archetypes: staggered stepping stones,
        # broad boardwalk, lower parallel path and broken aerial bridge.
        form=(self.i+len(self.gates)*2)%4
        upperY=base-2 if form==2 else base-3
        if form==1:
            for c in range(a+1,a+3): self.put(c,base-1,'=')
            for c in range(a+3,a+6): self.put(c,base-2,'=')
        elif form==2:
            for c in range(a+1,a+5): self.put(c,base-1,'=')
        else:
            for c in range(a+1,a+5):self.put(c,base-2,'=')
        left=a+7; right=end-5
        broken = {right-6} if form==3 and self.world>=2 else set()
        for c in range(left,right):
            if c not in broken:self.put(c,upperY,'=')
        # a distinct upper path; later worlds require a jump over its own hazard.
        # The lower valley is independently playable.
        self.put(mid+1,valley-1,'^' if self.world<2 else 'a')
        if self.world>=2:
            self.put(right-3,upperY-1,'^')
        if self.world>=4:
            self.put(mid+4,valley-1,'^')
        self.gates.append((left,right,upperY,valley))
    def undulate(self):
        """Local rolls between set pieces; preserve marker seats and cliff lips."""
        rng=random.Random(91271+self.i*211)
        blocked=set()
        for c,col in enumerate(self.columns):
            if any(ch in 'SCG^avbo=' for ch in col):
                blocked.update(range(max(0,c-1),min(self.x,c+2)))
        # Avoid the first and last few tiles and keep spring/gap landings predictable.
        for c in range(self.x):
            if any(z is None for z in self.samples[c*RATE:(c+1)*RATE+1]):
                blocked.update(range(max(0,c-2),min(self.x,c+3)))
        blocked.update(range(0,3))
        blocked.update(range(self.x-4,self.x))
        c=0
        while c<self.x:
            a=c
            base=self.samples[c*RATE]
            while c<self.x and c not in blocked and base is not None and all(
                z is not None and abs(z-base)<.001 for z in self.samples[c*RATE:(c+1)*RATE+1]):
                c+=1
            if c==a:
                c+=1
                continue
            # Each roll begins/ends horizontally, with no sharp tile corner.
            while c-a>=3:
                n=min(c-a,rng.randint(3,6))
                if c-a-n in (1,2):n=c-a
                amplitude=rng.uniform(.25,.58)*rng.choice((-1,1))
                # Don't push into the ceiling or outside the world.
                if base+amplitude<8 or base+amplitude>self.h-3:amplitude=-amplitude
                for j in range(1,n*RATE):
                    self.samples[a*RATE+j]=base+amplitude*(.5-.5*math.cos(2*math.pi*j/(n*RATE)))
                a+=n

    def extra_rings(self, chosen):
        """Spread the new pickups along the common route, not exclusive forks."""
        candidates=[]
        for c in range(6,self.x-5):
            if any(left-8<=c<=right+6 for left,right,_,_ in self.gates):continue
            if any(any(ch in '^avb=SCG' for ch in self.columns[k]) for k in range(c-3,c+4)):continue
            window=self.samples[(c-3)*RATE:(c+4)*RATE+1]
            if any(z is None for z in window):continue
            z=self.samples[c*RATE+RATE//2]
            r=round(z-1)
            if not 0<=r<self.h or self.columns[c][r]!=' ':continue
            local=self.samples[c*RATE:(c+1)*RATE+1]
            if abs(r+.5-(z-.4))>.29 or max(abs(b-a)*RATE for a,b in zip(local,local[1:]))>.66:continue
            if max(self.roof[c*RATE:(c+1)*RATE+1])>r-.2:continue
            candidates.append((c,r))
        known=[c for c,r in chosen]
        for _ in range(2*len(chosen)):
            assert candidates,(self.i,'not enough safe pickup sites')
            c,r=max(candidates,key=lambda p:(min(abs(p[0]-k) for k in known),-abs(self.samples[p[0]*RATE+RATE//2]-(p[1]+1))))
            self.put(c,r,'o')
            known.append(c)
            candidates=[p for p in candidates if abs(p[0]-c)>=2]

    def finish(self):
        self.flat(6)
        self.put(self.x-3,self.y-1,'G')
        # Pick pickups at deliberately safe common route pads. Evenly distributed
        # across each course; no required ring exclusively on either fork.
        need=5+self.world
        choices=[(c,r) for c,r in self.pads if self.columns[c][r]==' ']
        assert len(choices)>=need,(self.i,len(choices),need)
        chosen=[choices[round(j*(len(choices)-1)/(need-1))] for j in range(need)]
        for c,r in chosen:self.put(c,r,'o')
        # Individual challenges on quiet flats and near rounded crests.
        # Never replace a required pickup, mount traps within a steep slope,
        # or put an obstacle against an approach/exit or another tight group.
        candidates=[]
        for c in range(7,self.x-7):
            samples=self.samples[c*RATE:(c+1)*RATE+1]
            if any(z is None for z in samples):continue
            base=round(sum(samples)/len(samples))
            if max(abs(z-base) for z in samples)>.12:continue
            if max(self.roof[(c-1)*RATE:(c+2)*RATE])>base-4.1:continue
            if any(self.columns[k][r] in 'oCSG^avb='
                for k in range(c-3,c+4) for r in range(max(0,base-5),min(self.h,base+2))):continue
            if any(z is None for z in self.samples[(c-2)*RATE:(c+3)*RATE+1]):continue
            candidates.append((c,base-1))
        self.rng.shuffle(candidates)
        extra=3+self.world
        used=[]
        for c,r in candidates:
            if len(used)>=extra:break
            if any(abs(c-other)<5 for other in used):continue
            self.put(c,r,'a' if self.rng.random()<.37 else '^')
            used.append(c)
        self.undulate()
        self.extra_rings(chosen)
        rows=[''.join(c[r] for c in self.columns) for r in range(self.h)]
        original=sorted(r*self.x+c for c,r in chosen)
        return rows,encode(self.samples),'@'+encode(self.roof),self.gates,self.landmark,self.sequence,original

def build_pilot(i):
    """Hand-authored prototypes: opening lesson, coastal fork, and mountain climb."""
    c=Course(i)
    c.sequence=['hand-authored pilot']
    rings=list(c.pads)
    def pad(length, picks=(), hazards=()):
        x=c.flat(length)
        for k in picks:
            rings.append((x+k,c.y-1))
        for k,ch in hazards:
            c.put(x+k,c.y-1,ch)
        return x
    def rise(length,amount):
        c.ease(length,c.y-amount)
    def vault(a,b,clearance):
        # Eight-tile shoulders expose the actual entry and exit, not a door.
        for k in range((b-a)*RATE+1):
            t=min(1,k/(8*RATE),((b-a)*RATE-k)/(8*RATE))
            x=a*RATE+k
            c.roof[x]=(c.samples[x]-clearance)*(.5-.5*math.cos(math.pi*t))
    def fork(depth, length, broken=False):
        a=c.x; rim=c.y
        pad(5)
        rise(8,-depth)
        pocket=pad(length)
        if broken:c.landmark=(pocket-1,c.y)
        rise(8,depth)
        pad(3)
        left=a+5; right=c.x-3; deck=rim-2
        # Steps are visible from the approach; pass-through decks allow a
        # missed upper jump to drop onto the safe lower route.
        for x in range(a+1,a+4):c.put(x,rim-1,'=')
        hole=left+7
        for x in range(left,right):
            if not broken or not hole<=x<hole+3:c.put(x,deck,'=')
        c.gates.append((left,right,deck,rim+depth))
    def gap(length, kind, change=0):
        left=c.y; right=left+change; x=c.x
        for j in range(7):
            c.samples[x*RATE-6+j]=left+.28*(1-math.cos(math.pi*j/12))
        c.extend(length,[None]*(length*RATE-1)+[right+.28])
        for col in range(x,c.x):
            for row in range(max(left,right)+2,c.h):
                c.put(col,row,kind)
        c.y=right
        start=pad(5)
        for j in range(7):
            c.samples[start*RATE+j]=right+.28*(1-math.sin(math.pi*j/12))
    def save_point():
        pad(6,(4,),((1,'C'),))

    if i==0: # The first jump is visible; each landing leads to the next cue.
        pad(3,(1,))
        c.landmark=(c.x,c.y)
        rise(6,2)
        pad(6,(0,4))
        rise(6,-2)
        pad(8,(1,6),((4,'^'),))
        save_point()
        fork(3,4)
        pad(6,(1,4))
        a=c.x
        pad(14,(2,7,11),((9,'a'),))
        vault(a,c.x,5)
        pad(4,(1,))
        gap(2,'~')
        pad(8,(1,6),((4,'^'),))
    elif i==6: # Shelter or broken boardwalk, then two short surf crossings.
        pad(6,(1,4))
        c.landmark=(c.x,c.y)
        rise(6,-2)
        pad(6,(0,3))
        a=c.x
        pad(14,(1,5,10))
        vault(a,c.x,6)
        pad(8,(1,7),((4,'^'),))
        fork(4,6,broken=True)
        save_point()
        pad(4,(1,))
        gap(3,'~',-1)
        pad(8,(1,6),((4,'a'),))
        gap(2,'~')
        rise(6,3)
        pad(13,(0,3,8,11),((6,'^'),))
    else: # Step up short shelves, then land precisely before the next trap.
        pad(5,(1,3))
        c.landmark=(c.x,c.y)
        rise(7,3)
        pad(8,(1,4,6))
        rise(7,3)
        pad(10,(0,5,8),((3,'^'),))
        a=c.x
        pad(14,(1,6,11),((8,'a'),))
        vault(a,c.x,6)
        save_point()
        rise(7,3)
        pad(5,(0,3))
        fork(3,5)
        pad(9,(1,6),((4,'^'),))
        rise(7,3)
        pad(8,(1,5),((3,'^'),))
        gap(3,'x',-1)
        pad(15,(0,3,7,10,13),((5,'a'),(11,'^')))
    pad(5)
    c.put(c.x-3,c.y-1,'G')
    assert len(rings)==3*(5+c.world),(i,len(rings))
    assert len(set(rings))==len(rings)
    for x,y in rings:
        c.put(x,y,'o')
    rows=[''.join(col[r] for col in c.columns) for r in range(c.h)]
    # Preserve the album's original low bits and the same number of total
    # slots. A redesigned ring represents the same saved slot, not a reset.
    legacy=sorted(y*c.x+x for x,y in rings[:5+c.world])
    return rows,encode(c.samples),'@'+encode(c.roof),c.gates,c.landmark,c.sequence,legacy


def build(i,seed=0):
    if i in (0,6,15):return build_pilot(i)
    c=Course(i,seed)
    seq=COURSES[i].split()
    rng=c.rng
    # The unique chapter grammar is seeded, then parameters are selected
    # independently. Extra trap sections progress with i, at different points.
    extra=1+i//6
    for _ in range(extra):
        seq.insert(rng.randrange(1,len(seq)+1),'traps')
    checkpoint=rng.randint(max(2,len(seq)//2-1),min(len(seq)-2,len(seq)//2+2))
    for j,kind in enumerate(seq):
        c.sequence.append(kind)
        if kind in ('hill','bowl','roll','wave','dunes','terrace','ridge','climb','ramp'):c.wave(kind)
        elif kind=='traps':c.trap_run()
        elif kind=='fork':c.fork()
        elif kind=='tunnel':c.tunnel()
        elif kind=='gap':c.gap()
        elif kind=='spring':c.gap(True)
        # Intentional pacing: safe pad between distinct set pieces, sized by
        # theme and seed; gives rings and props real ground to sit on.
        a=c.flat(rng.randint(3,5),pad=True)
        if j==checkpoint:
            c.put(a,c.y-1,'C')
    return c.finish()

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
                height=sizes[cell]*rng.uniform(.88,1.04)*scale
                l,t,r,b,anchor=BOUNDS[i//5][cell]
                for off in offsets:
                    x=c+off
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

SEEDS=[2]+[0]*29

def main(seeds=None):
    seeds=SEEDS if seeds is None else seeds
    levels=[];grounds=[];roofs=[];splits=[];marks=[];props=[];ring_ids=[]
    for i,seed in enumerate(seeds):
        rows,ground,roof,gates,landmark,sequence,original=build(i,seed)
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
    (SRC/'OriginalRingIds.kt').write_text('package com.mire.bounce\n\n/** Original pickup cells in legacy bit order, preserving completed albums. */\ninternal val ORIGINAL_RING_IDS = listOf(\n'+'\n'.join(ring_ids)+'\n)\n')
    (SRC/'Levels.kt').write_text('''package com.mire.bounce

class LevelDef(val name: String, val rows: Array<String>, val theme: Int = 0, val backdrop: Backdrop = Backdrop.FOREST) {
    val ringTotal = rows.sumOf { it.count { ch -> ch == 'o' } }
}
// Seeded offline courses. Grid stores interactive markers and one-way decks;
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
if __name__=='__main__':main()
