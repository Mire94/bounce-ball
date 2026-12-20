"""Author the 30 fixed courses, not a runtime level generator.

Each line is an intentionally composed route. Changes regenerate the committed
Kotlin tile maps, quarter-tile roof contours and split-passage metadata.
No random seeds, runtime generation or game-build dependency.
"""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/mire/bounce'
DIGITS = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'
NAMES = [
'Thornwood Hollow','Flooded Grove','Rootstone Ruins','Hanging Gardens','Emberwood Crossing',
'Dune Serpents','Tidal Tunnels','Coastal Switchback','Coral Platforms','Sunset Ramparts',
'Old Mill Shafts','Terrace Staircase','Village Storm Drain','Lanternstone Drop','Kiln Chimneys',
'Obsidian Teeth','Alpine Labyrinth','Glacier Pass','Viper Valley','Ridgeline Fault',
'Boiling Canal','Subway Catacombs','Harbour Wreck','Sawtooth Heights','Foundry Gauntlet',
'Skyline Locks','Tower Breach','Overlook Crossing','Summit of Towers','The Final Spire']
THEMES = [(0,'FOREST'),(5,'ISLAND'),(4,'VILLAGE'),(2,'MOUNTAIN'),(1,'CITY'),(3,'ROOFTOP')]

# Exact (column, row) pickups, one set per level. Every ring is reachable by
# both proven upper/lower courses, spacing increases with course length.
RING_PLACEMENTS = [
    ((4, 12), (15, 11), (43, 11), (62, 9), (79, 7)), # 1
    ((4, 12), (21, 9), (45, 11), (60, 11), (82, 10)), # 2
    ((4, 12), (21, 8), (35, 10), (64, 11), (81, 8)), # 3
    ((4, 12), (31, 10), (51, 13), (74, 10), (95, 11)), # 4
    ((4, 12), (25, 10), (50, 11), (68, 11), (89, 9)), # 5
    ((4, 13), (22, 14), (34, 14), (59, 14), (74, 8), (95, 10)), # 6
    ((4, 13), (21, 10), (37, 12), (60, 13), (76, 14), (95, 9)), # 7
    ((4, 13), (17, 10), (43, 11), (57, 11), (74, 12), (89, 7)), # 8
    ((4, 13), (26, 10), (51, 10), (66, 12), (86, 11), (107, 11)), # 9
    ((4, 13), (24, 8), (44, 9), (64, 9), (81, 11), (104, 7)), # 10
    ((4, 14), (24, 14), (47, 14), (62, 11), (92, 13), (100, 12), (123, 13)), # 11
    ((4, 14), (19, 11), (29, 11), (50, 11), (65, 11), (83, 10), (96, 10)), # 12
    ((4, 14), (19, 13), (44, 14), (54, 14), (79, 11), (99, 11), (116, 13)), # 13
    ((4, 14), (17, 12), (43, 14), (61, 15), (81, 9), (96, 13), (119, 13)), # 14
    ((4, 14), (24, 10), (42, 11), (68, 11), (84, 8), (107, 8), (124, 11)), # 15
    ((4, 15), (18, 11), (33, 10), (49, 11), (68, 12), (80, 13), (95, 9), (110, 11)), # 16
    ((4, 15), (21, 15), (38, 13), (53, 12), (72, 10), (86, 15), (110, 14), (123, 15)), # 17
    ((4, 15), (22, 11), (41, 10), (57, 14), (75, 14), (93, 11), (113, 10), (128, 11)), # 18
    ((4, 15), (21, 10), (44, 9), (57, 12), (78, 12), (95, 9), (119, 9), (134, 9)), # 19
    ((4, 15), (24, 9), (45, 8), (63, 13), (82, 13), (100, 15), (121, 15), (141, 11)), # 20
    ((4, 16), (22, 16), (36, 16), (55, 15), (74, 13), (92, 10), (111, 9), (126, 10), (142, 10)), # 21
    ((4, 16), (18, 12), (34, 11), (52, 12), (71, 14), (83, 14), (101, 13), (116, 12), (131, 12)), # 22
    ((4, 16), (21, 14), (37, 13), (63, 12), (70, 13), (87, 13), (97, 15), (121, 15), (137, 16)), # 23
    ((4, 16), (18, 11), (40, 10), (56, 12), (73, 13), (89, 9), (115, 8), (127, 9), (142, 9)), # 24
    ((4, 16), (23, 16), (37, 16), (65, 12), (82, 14), (110, 11), (118, 11), (145, 12), (160, 12)), # 25
    ((4, 17), (20, 15), (30, 15), (46, 14), (65, 15), (80, 15), (95, 11), (113, 10), (125, 12), (141, 12)), # 26
    ((4, 17), (20, 13), (42, 12), (53, 15), (68, 16), (87, 18), (99, 13), (119, 12), (131, 13), (147, 13)), # 27
    ((4, 17), (31, 16), (36, 14), (51, 11), (67, 12), (82, 15), (105, 14), (117, 11), (129, 13), (145, 13)), # 28
    ((4, 17), (18, 12), (36, 11), (49, 14), (72, 9), (85, 10), (94, 12), (120, 12), (133, 15), (149, 15)), # 29
    ((4, 17), (23, 13), (43, 12), (60, 13), (83, 17), (98, 13), (120, 12), (132, 10), (154, 10), (173, 10)), # 30
]

# f: plateau with hazards, r/u: steep/gentle elevation change, p: jump pit,
# j: spring-assisted high crossing, t: roofed passage, s: true upper/lower fork,
# k: checkpoint. Positive rises go UP; negative changes go DOWN.
# Each recipe is independent and has its own sequence, not a shuffled template.
RECIPES = [
' u1 f6:^ s9:4:0 f6:a k r2 t17:4:^ p2:0:x f6:^ ',
' r2 p2:-1:~ f7:^ s10:4:0 k u-1 t18:4:a r2 f7:^ ',
' f7:a r3 t18:4:^v r-2 s10:4:1 k p2:0:x u1 f8:^a ',
' u2 s11:4:1 f6:^ r-2 p3:-1:~ k j3:2:~ t19:4:^v f7:a ',
' r3 f7:^ p3:-1:! r-1 s12:4:1 k t19:3:a r2 f10:^a ',
' u-2 t19:4:^v s10:4:1 p3:0:~ k r4 f8:a p2:0:x f7:^ ',
' f8:^ r2 t20:3:^v r-2 s11:4:2 k p3:-1:~ j3:3:~ f9:^a ',
' r3 s12:4:2 p3:-1:x u-1 k t20:4:av j3:3:~ f9:a^ ',
' p3:0:~ j3:3:~ s12:5:2 k r-3 t21:3:^v u2 p3:0:x f10:^a ',
' r4 f9:a^ t21:3:^v s13:5:2 k p4:-2:~ j3:4:~ f10:a^ ',
' t20:4:a s11:4:2 r3 p3:0:x k u-2 s9:4:1 t20:3:^v f8:a ',
' r4 p3:-1:x s12:5:2 k t21:3:^v r-2 j3:3:! f11:^a ',
' f8:a t21:3:av p3:0:~ s12:5:2 k r3 s10:4:2 u-2 f10:^a ',
' u2 s12:5:2 r-3 t22:3:^v k j3:4:x p4:-2:x s10:4:2 f8:a ',
' r4 t23:3:^v p3:-1:! s13:5:3 k j3:3:! s11:4:2 r-3 f11:^a ',
' r4 s13:5:3 f10:^a p4:-2:x k t23:3:^v j3:4:x r-2 f11:a^ ',
' t21:3:^v u2 s12:5:3 j3:3:x k r-4 p4:-1:x s12:5:2 f10:^a ',
' j3:4:x s14:5:3 r-3 t23:3:av k p4:-2:x r5 s11:4:3 f12:a^ ',
' r5 f10:a^ s13:5:3 p4:-2:x t22:3:^v k j3:3:x s12:5:3 f12:^a ',
' u2 j3:4:x s14:5:3 r-4 t24:3:^v k p4:-2:x s13:5:3 j3:4:x f11:a^ ',
' t22:3:^v s13:5:3 p3:0:! r3 k j3:3:! s13:5:3 p4:-2:! f7:^a p2:0:! f6:^ ',
' r4 s14:5:3 t24:3:^v p4:-2:x k s13:5:3 r3 p3:-1:x f13:a^a ',
' f10:^a p4:-1:~ j3:4:~ s14:5:3 k t24:3:av r-3 s13:5:3 f13:^a^ ',
' r5 s15:5:4 p4:-2:x t24:3:^v k j3:4:x s14:5:3 p3:0:x f13:a^a ',
' t23:3:av s14:5:4 j3:4:! p4:-2:! k r2 s14:5:4 t23:3:^v p3:0:! f13:^a^ ',
' r4 p4:-2:x s14:5:4 t24:3:^v k j3:4:x s14:5:4 p3:-1:x f14:a^a ',
' j3:4:x s15:5:4 r-3 t24:3:av k p4:-2:x r5 s15:5:4 p3:0:x f14:^a^ ',
' s15:5:4 r4 t25:3:^v p4:-2:x k s15:5:4 j3:4:x p4:-2:x f14:a^a ',
' r5 s15:5:4 p4:-2:x j3:4:x k t25:3:^v r-3 s15:5:4 p4:-2:x f14:^a^ ',
' j3:4:x s16:5:4 r-2 t25:3:^v p4:-2:x k r4 s16:5:4 j3:3:x t25:3:av f14:a^a ',
]

class Course:
    def __init__(self, index):
        self.rank=index+1
        self.h=17+index//5  # progressively taller worlds; 17..22 rows
        self.floor=self.h-4
        self.columns=[]; self.arches=[]; self.splits=[]
        self.flat(6,{1:'S',4:'o'})
    @property
    def x(self): return len(self.columns)
    def add(self, surface=None, symbol='#', liquid=None):
        col=[' ']*self.h
        if surface is not None:
            assert 3<=surface<self.h-1,(self.rank,self.x,surface)
            for r in range(surface,self.h): col[r]=symbol if r==surface else '#'
        if liquid:
            row,ch=liquid
            for r in range(row,self.h): col[r]=ch
        self.columns.append(col)
    def put(self,c,r,ch):
        assert 0<=c<self.x and 0<=r<self.h and self.columns[c][r]==' ',(self.rank,c,r,ch,self.columns[c][r])
        self.columns[c][r]=ch
    def flat(self,n,markers=None):
        a=self.x
        for _ in range(n):self.add(self.floor)
        for i,ch in (markers or {}).items():self.put(a+i,self.floor-1,ch)
        return a
    def plateau(self,n,pattern):
        a=self.flat(n)
        if pattern:
            for i,ch in enumerate(pattern):
                c=a+int((i+1)*n/(len(pattern)+1))
                self.put(c,self.floor-1,ch)
                self.put(c,self.floor-3,'o')
        else:self.put(a+n//2,self.floor-2,'o')
        # Preserve the organic terrain outside the big climbs: vary flat
        # stretches with gentle, collision-matched hollows and small hills.
        empty=lambda x: self.columns[x][self.floor-1]==' ' and self.columns[x][self.floor-2]==' '
        starts=[c for c in range(a,a+n-1) if empty(c) and empty(c+1)]
        humps=[c for c in range(a,a+n-3) if all(empty(x) for x in range(c,c+4))]
        if humps and (self.rank+a)%3==0:
            c=humps[(self.rank+a)%len(humps)]
            for off,ch in enumerate('uUDd'):self.put(c+off,self.floor-1,ch)
        elif starts:
            c=starts[(self.rank+a)%len(starts)]
            for off,ch in enumerate('DU'):self.columns[c+off][self.floor]=ch
    def rise(self,amount,shallow):
        # Clamp late cumulative climbs to retain space for overhead obstacles;
        # never shrink the world on screen or change jump strength.
        limit=8 if self.rank<=10 else 7
        amount=max(0,min(amount,self.floor-limit)) if amount>0 else max(amount,self.floor-(self.h-3))
        # Correct signed bound: rising moves floor upward, descending downward.
        if amount==0:return self.flat(2)
        for _ in range(abs(amount)):
            if amount>0:
                self.floor-=1
                if shallow:
                    self.add(self.floor,'u');self.add(self.floor,'U')
                else:self.add(self.floor,'/')
            else:
                if shallow:
                    self.add(self.floor,'D');self.add(self.floor,'d')
                else:self.add(self.floor,'\\')
                self.floor+=1
    def pit(self,gap,rise,ch,spring=False):
        rise=min(rise,self.floor-7) if rise>0 else max(rise,self.floor-(self.h-3))
        old=self.floor
        # Runway before the gap. Spring is at the last edge tile.
        a=self.flat(4,{3:'b'} if spring else {})
        if not spring:self.put(a+1,self.floor-2,'o')
        # For long launches, a floating rescue deck makes a second, more
        # precise route available without changing the jump mechanics.
        left=self.x
        below=min(self.h-1,max(old,old-rise)+1)
        for _ in range(gap):self.add(liquid=(below,ch))
        if spring and gap>=3:
            self.put(left+1,old-2,'=')
            self.put(left+1,old-3,'o')
        self.floor-=rise
        self.flat(4,{2:'o'})
    def tunnel(self,n,clear,pattern):
        a=self.flat(n)
        # Deep enough for a recognizable low ceiling, with feathered 4-tile
        # shoulders and actual capped clearance. Ceiling hazards on level mounts.
        depth=self.floor-clear
        assert depth>=3,(self.rank,a,depth)
        self.arches.append((a,n,depth))
        for i,ch in enumerate(pattern):
            c=a+5+int(i*(n-10)/max(1,len(pattern)-1))
            if ch=='v':self.put(c,depth,'v')
            else:
                self.put(c,self.floor-1,ch)
                self.put(c,self.floor-2,'o')
        if len(pattern)==1:self.put(a+n-6,self.floor-2,'o')
        # In the later worlds, alternating hazards inside the vault make
        # tunnel runs a timing challenge instead of another flat corridor.
        if self.rank>=6:
            c=a+n//2
            self.put(c,self.floor-1,'a' if self.rank%2==0 else '^')
        if self.rank>=21 and n>=22:
            # The two end hazards are at a+5 and a+n-5; keep a full
            # jump's distance between Saw/Spike groups where possible.
            self.put(a+8,self.floor-1,'^')
        # Portal hollows are gentle enough to roll over, and the actual
        # hazard mounts remain flat, so the artwork matches collision.
        c=a+2 if (a+self.rank)%2 else a+n-3
        if all(self.columns[x][self.floor-1]==' ' for x in (c,c+1)):
            for off,ch in enumerate('DU'):self.columns[c+off][self.floor]=ch

    def fork(self,n,rise,rank):
        # A true physical stone bridge above a roll-through tunnel. Two
        # staggered one-way entry decks make the elevated route optional.
        F=self.floor;rise=min(rise,F-3);top=F-rise
        entry=8;left=self.x+entry;right=left+n
        a=self.flat(entry+n+5)
        for c in range(a+1,a+5):self.put(c,F-2,'=')
        if rise>=5:
            for c in range(a+4,left):self.put(c,F-3,'=')
        else:
            for c in range(a+5,left):self.put(c,F-2,'=')
        self.put(a+2,F-3,'o')
        self.put(a+6,F-4 if rise>=5 else F-3,'o')
        for c in range(left,right):
            self.put(c,top,'#')
            # stepped masonry haunches outside the clear central vault;
            # both playable routes retain separate collision solids.
            if c in (left,left+1,right-2,right-1) and rise>=5:self.put(c,top+1,'#')
        # Lower lane has its own traps, rings and ceiling-mounted spikes.
        self.put(left+2,F-1,'^' if rank<3 else 'a')
        self.put(left+3,F-2,'o')
        self.put(right-3,F-1,'a' if rank%2 else '^')
        if rank>=2 and rise>=4:
            self.put(left+n//2,top+1,'v')
        # Break up the repeating silhouettes: some bridges climb over a
        # raised ridge; others have a rolling stone hump down in the vault.
        # These are physical ramps, not a decoration over square collision.
        style=(self.rank+len(self.splits))%3
        ridge=rank>=2 and top>=4 and style!=0
        mid=left+n//2
        self.put(left+2,top-1,'o')
        if ridge:
            self.put(left+3,top-1,'/')
            for c in range(left+4,mid+1):
                self.put(c,top-1,'#')
            self.put(mid+1,top-1,'\\')
        if rank>=1:self.put(mid,top-2 if ridge else top-1,'^' if rank<3 else 'a')
        if rank>=4:self.put(right-3,top-1,'^')
        if rank>=3 and rise>=5 and style!=1 and n>=12:
            for offset,ch in enumerate('uUDd'):
                self.put(left+4+offset,F-1,ch)
        self.put(right-2,top-2,'o')
        self.put(right+2,F-2,'o')
        # Later courses require a controlled landing when leaving the
        # upper route; lower-route players can see this trap in advance.
        if self.rank>=16:self.put(right+3,F-1,'^' if self.rank%2==0 else 'a')
        self.splits.append((left,right,top,F))
    def end(self):
        self.flat(6,{3:'G'})
        return [''.join(col[r] for col in self.columns) for r in range(self.h)]
    def profile(self):
        d=[0]*(self.x*2+1)
        for a,n,depth in self.arches:
            # A natural arch shoulder, eased through several intermediate
            # depths. Exact flat mounts in the central tunnel.
            for j in range(n*2+1):
                t=min(j,n*2-j,8)/8
                ease=t*t*(3-2*t)
                d[a*2+j]=round(depth*4*ease)
        assert max(d)<len(DIGITS),(self.rank,max(d))
        return ''.join(DIGITS[v] for v in d)

def build(i,recipe):
    g=Course(i)
    for token in recipe.split():
        op=token[0]
        parts=token[1:].split(':')
        n=int(parts[0]) if parts[0] else 0
        if op=='f':g.plateau(n,parts[1] if len(parts)>1 else '')
        elif op in 'ru':g.rise(n,op=='u')
        elif op in 'pj':g.pit(n,int(parts[1]),parts[2],op=='j')
        elif op=='t':g.tunnel(n,int(parts[1]),parts[2])
        elif op=='s':g.fork(n,int(parts[1]),int(parts[2]))
        elif op=='k':g.flat(5,{2:'C'})
        else:raise ValueError(token)
    rows=g.end()
    # Preserve the original obstacle geometry: the old ring markers helped
    # space terrain during authoring, but only the explicit set ships.
    rows=[list(row.replace('o',' ')) for row in rows]
    for c,r in RING_PLACEMENTS[i]:
        assert rows[r][c]==' ', (i+1,c,r)
        rows[r][c]='o'
    return [''.join(row) for row in rows],g.profile(),g.splits

def main():
    maps=[];profiles=[];splits=[]
    for i,recipe in enumerate(RECIPES):
        rows,profile,spans=build(i,recipe)
        palette,theme=THEMES[i//5]
        maps.append('    // %02d — %s\n    LevelDef(%s, arrayOf(\n%s\n    ), %d, Backdrop.%s),'%(i+1,NAMES[i],json.dumps(NAMES[i]),',\n'.join('        '+json.dumps(row) for row in rows),palette,theme))
        profiles.append('    "%s", // %02d %s'%(profile,i+1,NAMES[i]))
        splits.append('    listOf('+', '.join('SplitPassage(%d, %d, %d, %d)'%s for s in spans)+'), // %02d'%(i+1))
        print(f'{i+1:02d} {NAMES[i]:24s} {len(rows[0]):3d} x {len(rows)}  forks={len(spans)}')
    (SRC/'Levels.kt').write_text('''package com.mire.bounce

class LevelDef(
    val name: String,
    val rows: Array<String>,
    val theme: Int = 0,
    val backdrop: Backdrop = Backdrop.FOREST
) {
    val ringTotal: Int = rows.sumOf { row -> row.count { it == 'o' } }
}

// Fixed authored courses (17–22 rows); regenerated by scripts/design_levels.py.
// # terrain / rising ramp \\ falling ramp = one-way ledge
// u,U shallow rising; D,d shallow falling. ^ floor/v ceiling spikes, a saw.
// ~ water ! lava x pit b spring o ring C checkpoint S start G goal.
// Layout, roof and split-passage art share the same authored coordinates.
val LEVELS: List<LevelDef> = listOf(
'''+ '\n'.join(maps)+'\n)\n')
    (SRC/'TunnelProfiles.kt').write_text('''package com.mire.bounce

/** Half-tile samples, quarter-tile depths: 0–9, A–Z, a–z (0–61). */
internal val TUNNEL_PROFILES = listOf(
'''+ '\n'.join(profiles)+'\n)\n')
    (SRC/'SplitPassages.kt').write_text('''package com.mire.bounce

/** A traversable solid bridge with a separate lower passage. The tile grid
 * provides both collision surfaces; this metadata only locates the themed
 * recessed arch and the route-validation gate. */
internal data class SplitPassage(val left: Int, val right: Int, val top: Int, val floor: Int)
internal val SPLIT_PASSAGES = listOf(
'''+ '\n'.join(splits)+'\n)\n')

if __name__=='__main__':main()
