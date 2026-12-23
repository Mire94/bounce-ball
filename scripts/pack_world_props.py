"""Pack nine original transparent prop cutouts per world into fixed-size atlases.
Run with a directory containing six source PNGs named forest.png, island.png,
village.png, mountain.png, city.png, rooftop.png. Art is generated separately;
this script only crops/resizes/repackages the existing transparent sprites.
"""
from pathlib import Path
from PIL import Image
import numpy as np
import json,sys

ROOT=Path(__file__).resolve().parents[1]
ART=ROOT/'app/src/main/res/drawable-nodpi'
THEMES=('forest','island','village','mountain','city','rooftop')
CW,CH=256,192

def borders(alpha,axis):
    counts=(alpha>=50).sum(axis=axis)
    length=len(counts)
    def pick(k):
        nominal=length*k/3
        # Find real transparent gutters rather than splitting a large sprite.
        start=max(1,int(nominal-length*.085));end=min(length-1,int(nominal+length*.085))
        return min(range(start,end),key=lambda i:float(counts[max(0,i-2):i+3].mean())+abs(i-nominal)*.065)
    return [0,pick(1),pick(2),length]

def pack(source,destination):
    img=Image.open(source).convert('RGBA'); alpha=np.asarray(img.getchannel('A'))
    y=borders(alpha,1)
    out=Image.new('RGBA',(CW*3,CH*3));bounds=[]
    for row in range(3):
        xx=borders(alpha[y[row]:y[row+1],:],0)
        for col in range(3):
            sprite=img.crop((xx[col],y[row],xx[col+1],y[row+1]))
            a=np.asarray(sprite.getchannel('A'))
            # Determine the visible alpha box; keep soft edges in the crop.
            ys,xs=np.nonzero(a>24)
            assert len(xs)>100,(source,row,col)
            box=(max(0,int(xs.min())-2),max(0,int(ys.min())-2),min(sprite.width,int(xs.max())+3),min(sprite.height,int(ys.max())+3))
            sprite=sprite.crop(box)
            sprite.thumbnail((CW-12,CH-12),Image.Resampling.LANCZOS)
            w,h=sprite.size;l=(CW-w)//2;t=CH-6-h
            out.paste(sprite,(col*CW+l,row*CH+t))
            a=np.asarray(sprite.getchannel('A'));ys,xs=np.nonzero(a>50)
            bottom=int(ys.max())+1
            footxs=xs[ys>=bottom-max(4,round(h*.10))]
            anchor=round(float(np.median(footxs))+l,1)
            bounds.append([l,t,l+w,t+h,anchor])
    out.save(destination,format='WEBP',quality=87,method=6,exact=True)
    return bounds

if __name__=='__main__':
    source=Path(sys.argv[1])
    bounds=[pack(source/(theme+'.png'),ART/('props_'+theme+'.webp')) for theme in THEMES]
    (ROOT/'scripts/prop_bounds.json').write_text(json.dumps(bounds,indent=2)+'\n')
    print('Packed',sum(len(x) for x in bounds),'transparent original props')
