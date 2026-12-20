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
        rail=min(sw*.46,sh*1.05)/sw
        gap=sh*.06/sw
        home=[box(0,.025,rail,.20),box(0,.205,rail,.31),box(0,.37,rail,.51),
              box(0,.535,rail,.655),box(0,.68,(rail-gap*.42)/2,.79),
              box((rail+gap*.42)/2,.68,rail,.79),box(0,.81,(rail-gap*.42)/2,.91),box((rail+gap*.42)/2,.81,rail,.91),
              box(0,.94,rail,.995),box(rail+gap,.02,1,.98)]
        options=[box((.035,.52)[i%2],.18+(i//2)*.166,
                     (.035,.52)[i%2]+.445,.18+(i//2)*.166+.145) for i in range(8)]
    else:
        home=[box(0,.005,1,.12),box(0,.13,1,.395),box(0,.41,1,.49),
              box(0,.52,1,.64),box(0,.66,1,.76),box(0,.78,.485,.86),
              box(.515,.78,1,.86),box(0,.88,.485,.95),box(.515,.88,1,.95),box(0,.965,1,.997)]
        options=[box(.015,.17+i*.084,.985,.17+i*.084+.073) for i in range(8)]
    chapter_cols=3 if landscape else 2;chapter_rows=6//chapter_cols
    gx=.024;gy=.028
    cw=(1-gx*(chapter_cols-1))/chapter_cols;ch=(.66-gy*(chapter_rows-1))/chapter_rows
    chapters=[]
    for i in range(6):
        x=i%chapter_cols*(cw+gx);y=.17+i//chapter_cols*(ch+gy)
        chapters.append(box(x,y,x+cw,y+ch))
    skin_ch=(.62-gy*(chapter_rows-1))/chapter_rows
    skins=[]
    for i in range(6):
        x=i%chapter_cols*(cw+gx);y=.21+i//chapter_cols*(skin_ch+gy)
        skins.append(box(x,y,x+cw,y+skin_ch))
    banner=box(0,.17,1,.53 if landscape else .35)
    cols=5 if landscape else 2;rows=(5+cols-1)//cols
    sy=.57 if landscape else .38
    swd=(1-gx*(cols-1))/cols;shd=(.83-sy-gy*(rows-1))/rows
    cards=[]
    for i in range(5):
        x=i%cols*(swd+gx);y=sy+i//cols*(shd+gy)
        cards.append(box(x,y,x+swd,y+shd))
    back_width=min(sw*.4,sh*.72)
    back=((l+r)/2-back_width/2,t+sh*.865,(l+r)/2+back_width/2,t+sh*.99)
    if landscape:
        difficulty=[box((.035,.52)[i%2],.22+(i//2)*.30,
                        (.035,.52)[i%2]+.445,.22+(i//2)*.30+.255) for i in range(4)]
    else:
        difficulty=[box(.035,.18+i*.163,.965,.18+i*.163+.14) for i in range(4)]
    reset=[box(.12,.66,.475,.83),box(.525,.66,.88,.83)] if landscape else [box(.075,.64,.925,.76),box(.075,.79,.925,.91)]
    return (l,t,r,b),home,options+[back],chapters+[back],[banner]+cards+[back],difficulty+[back],reset,skins+[back]

def check(bounds, boxes):
    l,t,r,b=bounds
    for x,y,x2,y2 in boxes:
        assert x2>x and y2>y and x>=l-0.01 and y>=t-0.01 and x2<=r+0.01 and y2<=b+0.01
    for a,z in combinations(boxes,2):
        assert not(a[0]<z[2]-.01 and a[2]>z[0]+.01 and a[1]<z[3]-.01 and a[3]>z[1]+.01), (a,z)

for size in SCREENS:
    bounds,*screens=model(*size)
    for boxes in screens: check(bounds,boxes)
    assert len(screens[0])==10 and len(screens[1])==9 and len(screens[2])==7 and len(screens[3])==7 and len(screens[4])==5 and len(screens[5])==2 and len(screens[6])==7
    print(f"PASS {size[0]}x{size[1]}: Home, Settings, Difficulty, Reset confirmation, Worlds, Stages and Skins fit with no overlapping boxes.")
print("Independent geometry model only; Android rendering has not been tested.")
