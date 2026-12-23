"""Check fine roof surfaces and all actual ceiling ceiling trap mounts."""
from validate_levels import read_levels,read_profiles,read_ground,RATE
from design_levels import decode
count=0
for (name,rows,_),profile,land in zip(read_levels(),read_profiles(),read_ground()):
    depths=decode(profile[1:]);ground=decode(land)
    assert len(depths)==len(ground)==len(rows[0])*RATE+1
    count+=sum(a==0 and b>0 for a,b in zip(depths,depths[1:]))
    for r,row in enumerate(rows):
        for c,ch in enumerate(row):
            if ch in 'vh':assert depths[c*RATE:(c+1)*RATE+1]==[r]*(RATE+1),(name,c,r)
            elif ch!=' ' and ch not in '~!x':assert max(depths[c*RATE:(c+1)*RATE+1])<=r
    for y,z in zip(depths,ground):
        if z is not None and y>0:assert z-y>=2.5,(name,y,z)
print(f'PASS: {count} continuous fine-sampled tunnels; ceiling trap mounts intact and clearance throughout.')
