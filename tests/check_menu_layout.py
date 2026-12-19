"""Independent model of the responsive menu geometry; no Android dependency."""
from itertools import combinations

SCREENS = [(1280,720,20,20,20,20), (1920,1080,30,30,30,30),
           (2400,1080,110,20,20,20), (2340,1080,20,20,110,20),
           (1024,768,10,10,10,10), (800,480,10,10,10,10),
           (720,1280,20,20,20,20), (480,320,10,10,10,10)]

def model(w,h,il,it,ir,ib):
    l,t,r,b = min(il,w*.2),min(it,h*.2),w-min(ir,w*.2),h-min(ib,h*.2)
    margin=min(r-l,b-t)*.044
    l,t,r,b=l+margin,t+margin,r-margin,b-margin
    sw,sh=r-l,b-t
    def box(x,y,x2,y2): return (l+x*sw,t+y*sh,l+x2*sw,t+y2*sh)
    landscape=sw>=sh*1.25
    if landscape:
        rail=min(sw*.435,sh*.95)/sw
        gap=sh*.052/sw
        scene=rail+gap
        home=[box(0,.025,rail,.355),box(0,.4,rail,.56),
              box(0,.585,(rail-gap*.45)/2,.725),
              box((rail+gap*.45)/2,.585,rail,.725),
              box(0,.75,rail,.865),box(0,.916,rail,.99),
              box(scene,0,1,.744),box(scene,.775,1,.99)]
        options=[box((.035,.52)[i%2],.20+(i//2)*.195,
                     (.035,.52)[i%2]+.445,.20+(i//2)*.195+.15) for i in range(8)]
    else:
        home=[box(0,0,1,.17),box(0,.19,1,.46),box(0,.48,1,.603),
              box(0,.625,1,.735),box(0,.75,.485,.844),box(.515,.75,1,.844),
              box(0,.86,1,.939),box(0,.95,1,.997)]
        options=[box(.015,.18+i*.101,.985,.18+i*.101+.087) for i in range(8)]
    count=30
    cols=10 if sw/sh>=1.65 else 8 if sw/sh>=1.25 else 5
    rows=(count+cols-1)//cols
    cell=min(sw/cols,sh*.65/rows); gap=cell*.105
    first_x=(l+r)/2-cols*cell/2
    first_y=t+sh*.175+(sh*.65-rows*cell)/2
    cards=[]
    for i in range(count):
        x=first_x+i%cols*cell; y=first_y+i//cols*cell
        cards.append((x+gap/2,y+gap/2,x+cell-gap/2,y+cell-gap/2))
    back_width=min(sw*.4,sh*.72)
    cards.append(((l+r)/2-back_width/2,t+sh*.865,(l+r)/2+back_width/2,t+sh*.99))
    return (l,t,r,b),home,options,cards

def check(bounds, boxes):
    l,t,r,b=bounds
    for x,y,x2,y2 in boxes:
        assert x2>x and y2>y and x>=l-0.01 and y>=t-0.01 and x2<=r+0.01 and y2<=b+0.01
    for a,z in combinations(boxes,2):
        assert not(a[0]<z[2]-.01 and a[2]>z[0]+.01 and a[1]<z[3]-.01 and a[3]>z[1]+.01), (a,z)

for size in SCREENS:
    bounds,*screens=model(*size)
    for boxes in screens: check(bounds,boxes)
    assert len(screens[1])==8 and len(screens[2])==31
    print(f"PASS {size[0]}x{size[1]}: Home, Settings, Level selection fit with no overlapping boxes.")
print("Independent geometry model only; Android rendering has not been tested.")
