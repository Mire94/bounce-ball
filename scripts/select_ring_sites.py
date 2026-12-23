"""Select authored ring slots from proven traversal traces.

Usage:
1. python scripts/design_levels.py --plan  (temporary ring-free maps)
2. Generate route_data via tests/validate_levels.py and run the model with
   --plan and --plan-lower; capture both outputs.
3. python scripts/select_ring_sites.py upper-plan.txt lower-plan.txt
4. python scripts/design_levels.py; python tests/validate_levels.py --routes
Never commit the temporary ring-free maps.
The planner emits non-overlapping, visibly clear sites actually touched by
its successful control trace (tests/route_check.cpp --plan / --plan-lower).
The result is checked in, never regenerated at runtime.
"""
from collections import Counter
from course_blueprints import BLUEPRINTS
from pathlib import Path
import re,sys

ROOT=Path(__file__).resolve().parents[1]
# These levels emphasize the lower route; other fork courses reward the
# upper path. Both paths are independently tested for completion.
LOWER_FOCUS={3,5,10,11,15,17,20,23,25,27,29}

def parse(path):
    sites={};proofs={}
    for line in Path(path).read_text().splitlines():
        if line.startswith('SITES '):
            _,i,*values=line.split()
            sites[int(i)]=[(int(c),int(r),k,int(s)) for c,r,k,s in (v.split(',') for v in values)]
        else:
            m=re.match(r'(\d+) .*? ALL-RINGS PASS .*?ticks=(\d+) route=(\d+)',line)
            if m:proofs[int(m[1])]=(int(m[2]),m[3])
    return sites,proofs

def select(sites,total,level):
    sites=[p for p in sites if p[0]>=3]
    xs={p[0] for p in sites};assert len(xs)>=total*2
    left=min(xs);right=max(xs)
    chosen=[];counts=Counter()
    # A comfortable rhythm along the full course, with reserved pickup
    # clusters on high platforms and actual jumps. Avoid same-column rings.
    deck_quota=min(total//4,len({p[0] for p in sites if p[2]=='d'})//3)
    air_quota=min(total//3,len({p[0] for p in sites if p[2]=='a'})//3)
    for j in range(total):
        target=left+(right-left)*(j+.40)/(total-.20)
        prefer=('d' if counts['d']<deck_quota and j%4==2 else
            'a' if counts['a']<air_quota and j%3==1 else 'g')
        def score(p):
            x,r,k,cost=p
            category=(0 if k==prefer else 2.3)
            # Prefer normal rolling rings on safe flats; airborne rings only
            # when the actual control trace passed that location.
            return abs(x-target)+category+cost/1200
        available=[p for p in sites if all(abs(p[0]-q[0])>=2 for q in chosen)]
        assert available,(level,j)
        p=min(available,key=score)
        chosen.append(p);counts[p[2]]+=1
    return sorted(chosen),counts

def main(upper,lower):
    us,up=parse(upper);ls,lp=parse(lower)
    out=[];witnesses=[];counts=Counter()
    for i in range(1,31):
        sites,proofs=(ls,lp) if i in LOWER_FOCUS else (us,up)
        chosen,kind=select(sites[i],3*(5+(i-1)//5),i)
        out.append('    '+repr([(c,r) for c,r,_,_ in chosen])+',')
        ticks,route=proofs[i];witnesses.append(f'{i} A {ticks} {route}')
        counts.update(kind)
    for i,(_,body) in enumerate(BLUEPRINTS,1):
        if not any(t.startswith('F') for t in body.split()):continue
        for lane,proof in [('U',up[i]),('L',lp[i])]:
            witnesses.append(f'{i} {lane} {proof[0]} {proof[1]}')
    (ROOT/'scripts/ring_placements.py').write_text('"""Explicit, physics-trace-checked ring cells for the 30 blueprints."""\nRING_CELLS = [\n'+'\n'.join(out)+'\n]\n')
    (ROOT/'tests/route_witnesses.txt').write_text('\n'.join(witnesses)+'\n')
    print('Selected ring categories:',dict(counts))

if __name__=='__main__':main(*sys.argv[1:])
