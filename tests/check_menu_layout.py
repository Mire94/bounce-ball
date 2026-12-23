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
        rail=min(sw*.47,sh*1.10)/sw
        gap=sh*.03/sw
        subLeft=rail*.06;subRight=rail*.83
        home=[box(0,.025,rail,.225),box(0,.235,rail,.318),box(0,.336,rail,.447),
              box(subLeft,.453,subRight,.546),box(subLeft,.552,subRight,.645),
              box(subLeft,.651,subRight,.744),box(subLeft,.750,subRight,.843),
              box(subLeft,.849,subRight,.942),box(0,.952,rail,.995),box(rail+gap,.02,1,.98)]
        options=[box((0,.515)[i%2],.165+(i//2)*.135,
                     (0,.515)[i%2]+.485,.165+(i//2)*.135+.119) for i in range(9)]
    else:
        home=[box(0,.015,1,.19),box(0,.425,1,.485),box(0,.51,1,.635),
              box(0,.66,.485,.735),box(.515,.66,1,.735),box(0,.75,.485,.825),
              box(.515,.75,1,.825),box(.25,.84,.75,.915),
              box(0,.945,1,.99),box(0,.20,1,.405)]
        options=[box(0,.153+i*.077,1,.153+i*.077+.068) for i in range(9)]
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
    assert len(screens[0])==10 and len(screens[1])==10 and len(screens[2])==7 and len(screens[3])==7 and len(screens[4])==5 and len(screens[5])==2 and len(screens[6])==7
    print(f"PASS {size[0]}x{size[1]}: Home, Settings, Difficulty, Reset confirmation, Worlds, Stages and Skins fit with no overlapping boxes.")
print("Independent geometry model only; Android rendering has not been tested.")
