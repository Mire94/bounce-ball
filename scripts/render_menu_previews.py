"""Source-based UI previews; no Android build, no captured device frames.
Uses the existing game backgrounds, sprite and terrain, with the Canvas layout
mirrored in Pillow so menu design can be reviewed before a release.
"""
from pathlib import Path
import math, sys
from PIL import Image, ImageDraw, ImageFont, ImageOps
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tests'))
from validate_levels import read_levels, read_ground, decode, RATE
from check_menu_layout import model
W,H=1000,563
ASSET=ROOT/'app/src/main/res/drawable-nodpi'
OUT=ROOT/'docs'
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
OLD=dict(navy='#071123', panel='#132743', border='#3d6897', ivory='#ecf8ff', muted='#a0bfda', azure='#70dfff', gold='#ffce76', danger='#5b2930')
NEW=dict(navy='#08111b', panel='#142431', border='#48778b', ivory='#ecf8ff', muted='#a7c1cd', azure='#63e4fb', gold='#ffce76', danger='#5b2930')
def f(n,b=False,it=False):return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf' if it and b else '/usr/share/fonts/truetype/dejavu/DejaVuSans-Oblique.ttf' if it else bold if b else font,max(1,round(n)))
def label(d, value, x,y,n,color,b=False, width=999,anchor='lm',it=False):
    ft=f(n,b,it)
    length=d.textlength(value,font=ft)
    if length>width:ft=f(n*width/length,b,it)
    d.text((x,y),value,font=ft,fill=color,anchor=anchor)
def center(b):l,t,r,z=b;return (l+r)/2,(t+z)/2
def rr(d,b,r,fill,outline=None,stroke=1):d.rounded_rectangle(tuple(round(v) for v in b),radius=max(1,round(r)),fill=fill,outline=outline,width=stroke)
def load(name):return Image.open(ASSET/(name+'.webp')).convert('RGBA')
def cover(im, size):return ImageOps.fit(im,size,Image.Resampling.LANCZOS)
def bitmap(im,name,b):
    l,t,r,z=map(round,b);im.alpha_composite(cover(load(name),(r-l,z-t)),(l,t))
def orb(im,name,x,y,r,glow=True):
    if glow:
        layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
        for i in range(20,0,-1):
            g=r*(1+i/20*1.0);d.ellipse((x-g,y-g,x+g,y+g),fill=(40,160,255,round(4+(20-i)*2.4)))
        im.alpha_composite(layer)
    ball=load(name).resize((round(2*r),round(2*r)),Image.Resampling.LANCZOS)
    im.alpha_composite(ball,(round(x-r),round(y-r)))
def bg(p):
    im=Image.new('RGBA',(W,H));d=ImageDraw.Draw(im)
    a=(8,17,27);z=(18,40,53) if p is NEW else (13,32,65)
    for y in range(H):
        u=1-abs(y/H-.5)*2;rgb=tuple(round(a[i]*(1-u)+z[i]*u)for i in range(3))
        d.line((0,y,W,y),fill=rgb+(255,))
    return im
def icon(d,k,x,y,s,ink):
    a=max(1,round(s*.19))
    if k=='play':d.polygon([(x-s*.56,y-s),(x+s,y),(x-s*.56,y+s)],fill=ink)
    elif k=='levels':
        for j in range(2):
            for i in range(2):rr(d,(x-s+i*s,y-s+j*s,x-s+i*s+s*.78,y-s+j*s+s*.78),s*.1,ink)
    elif k=='skins':
        d.ellipse((x-s*.91,y-s*.91,x+s*.91,y+s*.91),outline=ink,width=a)
        d.line((x-s*.7,y+s*.38,x+s*.73,y-s*.29),fill=ink,width=a)
    elif k=='settings':
        for j,v in enumerate((-.63,0,.63)):
            d.line((x-s,y+s*v,x+s,y+s*v),fill=ink,width=a)
            q=x+s*(-.28,.36,-.21)[j]
            d.ellipse((q-s*.25,y+s*v-s*.25,q+s*.25,y+s*v+s*.25),fill=ink)
    elif k in ('restart','danger'):
        d.arc((x-s*.85,y-s*.85,x+s*.85,y+s*.85),-90,200,fill=ink,width=a)
        d.line((x-s*.8,y-s,x-s*.8,y-s*.38,x-s*.15,y-s*.38),fill=ink,width=a)
    elif k=='quit':
        d.rectangle((x-s,y-s,x+s*.18,y+s),outline=ink,width=a)
        d.line((x-s*.15,y,x+s,y,x+s*.5,y-s*.49),fill=ink,width=a)
        d.line((x+s,y,x+s*.5,y+s*.49),fill=ink,width=a)
    else:
        d.line((x+s,y,x-s,y,x-s*.32,y-s*.66),fill=ink,width=a)
        d.line((x-s,y,x-s*.32,y+s*.66),fill=ink,width=a)
def cut_pts(b,bevel,octagon=False):
    l,t,r,z=b;g=min(bevel,min(r-l,z-t)*.48)
    if octagon:return [(l+g,t),(r-g,t),(r,t+g),(r,z-g),(r-g,z),(l+g,z),(l,z-g),(l,t+g)]
    return [(l,t),(r-g,t),(r,t+g),(r,z),(l+g,z),(l,z-g)]
def cut(d,b,bevel,fill,outline=None,stroke=1,octagon=False):
    pts=cut_pts(b,bevel,octagon);d.polygon(pts,fill=fill)
    if outline:d.line(pts+[pts[0]],fill=outline,width=max(1,round(stroke)))
def sweep(b):
    l,t,r,z=b;g=min((z-t)*.7,(r-l)*.24)
    return [(l+g,t),(r,t),(r-g,z),(l,z)]
def rail(im,b,col,fill):
    l,t,r,z=b;h=z-t;w=r-l;ins=max(1,h*.012);l+=ins;r-=ins;t+=h*.055;z-=ins
    layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
    d.polygon(sweep((l,t,r,z)),fill=fill)
    hh=z-t;ww=r-l;g=min(hh*.36,ww*.15)
    d.line([(l,z-hh*.10),(l+g,t+hh*.10)],fill=col,width=max(1,round(h*.020)))
    d.line([(l+g*.5,z-hh*.06),(r-g*.72,z-hh*.06),(r,z-hh*.06-g*.70)],fill=col,width=max(1,round(h*.020)))
    im.alpha_composite(layer)
def ribbon(im,b):
    l,t,r,z=b;h=z-t;w=r-l;pad=min(h*.54,w*.15);tt=t+h*.08;bb=z-h*.08;ll=l+pad;rr_=r-max(1,h*.025)
    d=ImageDraw.Draw(im);sw=max(1,round(h*.045));slash=min(h*.48,w*.12)
    for x in (l+sw,l+sw+pad*.43):d.line((x,bb,x+slash,tt),fill=NEW['azure'],width=sw)
    # Vertical cyan gradient clipped to the exact swept ribbon.
    mask=Image.new('L',im.size);ImageDraw.Draw(mask).polygon(sweep((ll,tt,rr_,bb)),fill=255)
    g=Image.new('RGBA',im.size);gd=ImageDraw.Draw(g);stops=((0,(196,250,255)),(.45,(98,231,255)),(1,(32,182,223)))
    for y in range(max(0,round(tt)),min(H,round(bb)+1)):
        f_=max(0,min(1,(y-tt)/(bb-tt)))
        for (a,v),(q,k) in zip(stops,stops[1:]):
            if f_<=q:
                u=(f_-a)/(q-a);c=tuple(round(v[i]*(1-u)+k[i]*u) for i in range(3));break
        gd.line((ll,y,rr_,y),fill=c+(255,))
    im.paste(g,(0,0),mask)
    d=ImageDraw.Draw(im);x=ll+min((bb-tt)*.7,(rr_-ll)*.24)
    d.line((x,tt+1,rr_-1,tt+1),fill='#d7faff',width=1)
def button(im,b,label_,kind,p=NEW,home=False):
    l,t,r,z=b;h=z-t;w=r-l;cx,cy=center(b)
    primary=kind=='play';danger=kind=='danger'
    ink=p['navy'] if primary else '#ffc2b4' if danger else p['ivory']
    if primary:ribbon(im,b)
    else:rail(im,b,(255,119,92,255) if danger else (117,217,232,199) if home else (112,182,200,184),
              (59,27,34,69) if danger else (17,34,48,36) if home else (20,38,50,68))
    d=ImageDraw.Draw(im)
    if home:
        x=l+min(h*(1.48 if primary else .88),w*(.31 if primary else .22))
        label(d,label_,x,cy,h*.48,ink,True,width=r-x-min(h*(.75 if primary else .25),w*(.18 if primary else .10)),it=True)
    else:
        icon(d,kind,l+min(h*(1.05 if primary else .55),w*.28),cy,h*.17,ink)
        x=l+min(h*(1.43 if primary else .9),w*.4)
        label(d,label_,x,cy,h*(.42 if primary else .34),ink,True,width=max(1,r-x-min(h*.4,w*.14)),it=True)
def setting(im,b,key,val,p=NEW):
    l,t,r,z=b;h=z-t;w=r-l;cx,cy=center(b)
    if val is None:
        button(im,b,key,'danger');return
    rail(im,b,(112,182,200,184),(20,38,50,68))
    d=ImageDraw.Draw(im);toggle=isinstance(val,bool);available=max(1,w-h*1.05)
    label(d,key,l+h*.42,cy,h*.35,p['ivory'],width=max(1,w-h*1.66) if toggle else available*.52)
    if toggle:
        right=r-h*.20;left=right-h*.95
        cut(d,(left,cy-h*.20,right,cy+h*.20),h*.13,'#21576a' if val else '#1e303d',p['azure'] if val else p['border'])
        x=right-h*.20 if val else left+h*.20;q=h*.105
        d.polygon([(x,cy-q),(x+q,cy),(x,cy+q),(x-q,cy)],fill=p['azure'] if val else p['muted'])
        label(d,'ON' if val else 'OFF',left+h*.36 if val else right-h*.36,cy,h*.21,p['azure'] if val else p['muted'],True,width=h*.47,anchor='mm')
    else:
        label(d,val,r-h*.52,cy,h*.30,p['azure'],width=available*.46,anchor='rm')
        x=r-h*.23;v=h*.10;d.line((x-v*.35,cy-v,x+v*.45,cy,x-v*.35,cy+v),fill=p['muted'],width=2)
def coordinates():
    return model(W,H,14,14,14,14)
def home():
    p=NEW;im=bg(p);safe,boxes,*_=coordinates()
    title,progress,play,*_=boxes;hero=boxes[-1];l,t,r,z=hero;h=z-t;w=r-l
    bitmap(im,'menu_moonlit',(0,0,W,H))
    shade=Image.new('RGBA',im.size);draw=ImageDraw.Draw(shade)
    stops=[(0,255),(.33,240),(.53,144),(1,24)]
    for x in range(W):
        u=x/W
        for (l0,a),(r0,b) in zip(stops,stops[1:]):
            if u<=r0:
                v=round(a+(b-a)*(u-l0)/(r0-l0));break
        draw.line((x,0,x,H),fill=(8,17,27,v))
    im.alpha_composite(shade)
    orb(im,'spirit_ball',l+w*.54,t+h*.53,min(h,w)*.205)
    d=ImageDraw.Draw(im);l,t,r,z=title;h=z-t;w=r-l
    label(d,'BOUNCE',l,t+h*.27,h*.52,p['ivory'],True,w)
    label(d,'SPIRIT',l,t+h*.74,h*.55,p['azure'],True,w)
    l,t,r,z=progress;h=z-t
    label(d,'Levels 1 / 30',l,t+h*.23,h*.43,p['muted'])
    label(d,'Rings 0 / 675',l,t+h*.77,h*.43,p['gold'])
    act=[('Continue','play'),('New Game','restart'),('Levels','levels'),('Skins','skins'),('Settings','settings'),('Quit','quit')]
    for i,(name,k) in enumerate(act): button(im,boxes[i+2],name,k,p,True)
    l,t,r,z=boxes[-2];label(ImageDraw.Draw(im),'Made by Mire',l,(t+z)/2,(z-t)*.49,p['muted'])
    return im
def section(title,sub=None):
    im=bg(NEW);safe,*_=coordinates();l,t,r,z=safe;sh=z-t;sw=r-l
    d=ImageDraw.Draw(im)
    label(d,title,l,t+sh*.066,sh*.105,NEW['ivory'],True)
    y=t+sh*.135;unit=sh*.013
    d.rectangle((l,y,r-unit*2,y+max(1,sh*.003)),fill=NEW['border'])
    d.rectangle((l,y,l+sw*.12,y+max(1,sh*.005)),fill=NEW['azure'])
    d.line((r-unit*2,y,r,y-unit),fill=NEW['azure'],width=max(1,round(sh*.003)))
    if sub:label(d,sub,l,t+sh*.177,sh*.040,NEW['muted'])
    return im
def settings():
    im=section('Settings');_,_,opts,*_=coordinates()
    rows=[('Music',True),('Sound effects',True),('FPS counter',True),('Button size','Medium'),('Layout','Right-handed'),
          ('Graphics','Auto'),('Unlock all levels',False),('Unlock all skins',False),('Reset progress',None)]
    for b,(k,v) in zip(opts,rows):setting(im,b,k,v)
    button(im,opts[-1],'Back','back')
    return im
world_names=['Enchanted Forest','Island Coast','Lantern Village','Mountain Peaks','Steel City','Skyline Rooftops']
world_art=['bg_forest','bg_island','bg_village','bg_mountain','bg_city','bg_rooftop']
world_colors=['#8ee8ae','#49e7e9','#ffc57e','#b7d7ff','#ffd08a','#90b8ff']
skin_names=['Blue Spirit','Tide Pearl','Lantern Heart','Frost Quartz','Foundry Core','Skyline Pulse']
skin_art=['spirit_ball','skin_island','skin_village','skin_mountain','skin_city','skin_rooftop']
skin_colors=['#70ddff','#99ffce','#ffd38c','#c5edff','#ffca72','#d2a0ff']
def worlds():
    im=section('Select world');safe,_,_,cards,*_=coordinates()
    l,t,r,z=safe;label(ImageDraw.Draw(im),'1 / 30 unlocked',r,t+(z-t)*.075,(z-t)*.038,NEW['muted'],anchor='rm')
    for i,b in enumerate(cards[:6]):
        l,t,r,z=b;h=z-t;w=r-l
        layer=Image.new('RGBA',im.size);bitmap(layer,world_art[i],b)
        d=ImageDraw.Draw(layer)
        # Alpha scrim matches source's bottom-focused gradient.
        shade=Image.new('RGBA',im.size);sd=ImageDraw.Draw(shade)
        for y in range(round(t),round(z)):
            f_=max(0,(y-t)/h);alpha=max(0,min(238,round(238*f_**1.8)))
            sd.line((l,y,r,y),fill=(8,18,36,alpha))
        layer.alpha_composite(shade)
        mask=Image.new('L',im.size);ImageDraw.Draw(mask).polygon(cut_pts(b,h*.12),fill=255)
        im.paste(layer,(0,0),mask);d=ImageDraw.Draw(im);pts=cut_pts(b,h*.12);d.line(pts+[pts[0]],fill=world_colors[i],width=2)
        pad=h*.13
        label(d,f'Levels {i*5+1}–{i*5+5}',l+pad,t+h*.57,h*.11,world_colors[i],True,w-pad*2)
        label(d,world_names[i],l+pad,t+h*.72,h*.15,NEW['ivory'],True,w-pad*2)
        label(d,('1' if i==0 else '0')+' / 5 unlocked',l+pad,t+h*.88,h*.105,NEW['muted'],width=w-pad*2)
    button(im,cards[-1],'Back','back')
    return im
def skins():
    im=section('Ball skins','Collect every ring in a world to unlock its skin.')
    cards=coordinates()[-1]
    for i,b in enumerate(cards[:6]):
        l,t,r,z=b;h=z-t;w=r-l;d=ImageDraw.Draw(im)
        cut(d,b,min(h,w)*.13,NEW['panel'] if i==0 else NEW['navy'],skin_colors[i] if i==0 else NEW['border'],2 if i==0 else 1)
        br=min(h*.34,w*.205);bx=l+br+min(h,w)*.07;by=(t+z)/2
        orb(im,skin_art[i],bx,by,br,False)
        d=ImageDraw.Draw(im);x=bx+br+min(h,w)*.07;right=r-min(h,w)*.07;available=right-x
        label(d,skin_names[i],x,t+h*.23,h*.17,NEW['ivory'],True,available)
        label(d,'Default skin' if i==0 else world_names[i],x,t+h*.42,h*.125,skin_colors[i],width=available)
        if i:
            label(d,f'0/{75+i*15} rings',x,t+h*.61,h*.12,NEW['gold'],width=available)
            cut(d,(x,t+h*.72,right,t+h*.757),h*.013,NEW['border'])
        label(d,'Equipped' if i==0 else 'Locked',x,t+h*(.68 if i==0 else .88),h*.11,skin_colors[i] if i==0 else NEW['muted'],True,available)
    button(im,cards[-1],'Back','back')
    return im
def play_scene():
    im=cover(load('bg_forest'),(W,H));d=ImageDraw.Draw(im)
    # Level 1 actual sampled route slice; preview camera offset is illustrative.
    name,rows,_=read_levels()[0]; g=decode(read_ground()[0]);ts=H/12
    camx=5.2; top=26.3
    X=lambda q:(q-camx)*ts
    Y=lambda q:(q-top)*ts
    mask=Image.new('L',(W,H));md=ImageDraw.Draw(mask);lines=[]
    start=0
    while start<len(g)-1:
        if g[start] is None or g[start+1] is None:start+=1;continue
        a=start
        while start<len(g)-1 and g[start] is not None and g[start+1] is not None:start+=1
        line=[(X(k/RATE),Y(g[k])) for k in range(a,start+1) if -4<=X(k/RATE)<=W+8]
        if len(line)>1:
            md.polygon(line+[(line[-1][0],H),(line[0][0],H)],fill=255);lines.append(line)
    body=load('mat_forest_body');tex=Image.new('RGBA',(W,H))
    sz=round(ts*4);body=body.resize((sz,sz),Image.Resampling.LANCZOS)
    for y in range(0,H,sz):
        for x in range(0,W,sz):tex.alpha_composite(body,(x,y))
    im.paste(tex,(0,0),mask);d=ImageDraw.Draw(im)
    for line in lines:d.line(line,fill='#709a3e',width=5);d.line(line,fill='#a6c66c',width=2)
    for row,sites in enumerate(rows):
        for col,ch in enumerate(sites):
            x,y=X(col+.5),Y(row+.5)
            if -10<x<W+10 and 0<y<H and ch=='o':
                rr_=ts*.31;d.ellipse((x-rr_,y-rr_,x+rr_,y+rr_),outline='#fff0a9',width=5)
                d.ellipse((x-rr_+2,y-rr_+2,x+rr_-2,y+rr_-2),outline='#e29b35',width=2)
    ballx=11.;i=round(ballx*RATE);bally=g[i]-.42
    orb(im,'spirit_ball',X(ballx),Y(bally),ts*.4,False)
    return im
def gameplay(paused=False):
    im=play_scene();p=NEW;ts=H/12;m=max(ts*.18,H*.02);left=14+m;top=14+m;right=W-14-m;ph=ts*.86
    layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
    def chip(b):cut(d,b,ph*.22,(10,21,32,218),(123,211,232,160))
    pause=(right-ph,top,right,top+ph);ring=(pause[0]-m-ts*2.3,top,pause[0]-m,top+ph)
    life=(left,top,left+ts*1.65,top+ph);fps=(left,life[3]+m*.47,life[2],life[3]+m*.47+ts*.38)
    cx=(life[2]+ring[0])/2;stage=(cx-ts*1.65,top,cx+ts*1.65,top+ph)
    for b in (life,fps,stage,ring,pause):chip(b)
    im.alpha_composite(layer)
    orb(im,'spirit_ball',left+ph*.25*1.65,top+ph/2,ph*.25,False)
    d=ImageDraw.Draw(im)
    label(d,'×3',life[2]-(life[2]-life[0])*.33,top+ph/2,ts*.36,'white',True,anchor='mm')
    label(d,'60 FPS',*center(fps),ts*.23,p['muted'],True,anchor='mm')
    label(d,'LEVEL 1/30',*center(stage),ts*.32,'white',True,anchor='mm')
    rx=ring[0]+ph*.17*1.8;ry=top+ph*.39;ra=ph*.17
    d.ellipse((rx-ra,ry-ra,rx+ra,ry+ra),outline=p['gold'],width=3)
    label(d,'3/15',ring[0]+(ring[2]-ring[0])*.65,ry,ts*.32,p['gold'],True,anchor='mm')
    a=ring[0]+(ring[2]-ring[0])*.12;b=ring[2]-(ring[2]-ring[0])*.12;y=ring[3]-ph*.22
    d.polygon(sweep((a,y,b,y+ph*.075)),fill='#384c55');d.polygon(sweep((a,y,a+(b-a)*.2,y+ph*.075)),fill=p['gold'])
    cx,cy=center(pause);bw=ph*.10;g=ph*.075;bh=ph*.37
    cut(d,(cx-g-bw,cy-bh/2,cx-g,cy+bh/2),bw*.28,p['ivory']);cut(d,(cx+g,cy-bh/2,cx+g+bw,cy+bh/2),bw*.28,p['ivory'])
    if not paused:
        layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
        s=min(H*.23,W*.16);gap=s*.28;edge=max(H*.035,s*.22)+14;bottom=H-edge;j=s*1.25
        for i,b in enumerate(((edge,bottom-s,edge+s,bottom),(edge+s+gap,bottom-s,edge+2*s+gap,bottom),(W-edge-j,bottom-j,W-edge,bottom))):
            cx,cy=center(b);r=(b[2]-b[0])/2
            cut(d,b,(b[3]-b[1])*(.25 if i==2 else .20),(10,21,32,175),(160,229,244,165),3,True)
            l,t,r_,z=b;hh=z-t;ww=r_-l;a=hh*.19
            d.line((cx-ww*.16,t+hh*.055,cx+ww*.16,t+hh*.055),fill=(96,210,237,200),width=2)
            sw=max(2,round(hh*.05))
            if i==0:d.line([(cx+a*.40,cy-a),(cx-a*.58,cy),(cx+a*.40,cy+a)],fill=(245,250,255,235),width=sw)
            elif i==1:d.line([(cx-a*.40,cy-a),(cx+a*.58,cy),(cx-a*.40,cy+a)],fill=(245,250,255,235),width=sw)
            else:
                d.line([(cx-a,cy+a*.35),(cx,cy-a*.70),(cx+a,cy+a*.35)],fill=(245,250,255,235),width=sw)
                d.line([(cx-a,cy-a*.19),(cx,cy-a*1.24),(cx+a,cy-a*.19)],fill=(245,250,255,235),width=sw)
            if i==2:label(d,'JUMP',cx,cy+a*1.15,r*.34,p['muted'],True,anchor='mm')
        im.alpha_composite(layer)
    else:
        im.alpha_composite(Image.new('RGBA',im.size,(7,17,32,160)))
        safe,*_=coordinates();l,t,r,z=safe;sh=z-t;w=min((r-l)*.94,sh*1.38);pt=t+sh*.11;pb=t+sh*.89;pl=(l+r-w)/2;pr=pl+w;h=pb-pt
        pad=min(h*.08,w*.045);gap=pad*.65;ll=pl+pad;rr_=pr-pad;ty=pt+pad*.6;tb=pt+h*.27;start=pt+h*.33;bh=(pb-pad-start-gap*2)/3;bw=(rr_-ll-gap)/2
        d=ImageDraw.Draw(im);cut(d,(pl,pt,pr,pb),h*.065,p['navy'],p['border'],2)
        d.rectangle((pl+w*.09,pt,pl+w*.30,pt+max(1,h*.008)),fill=p['azure'])
        label(d,'Paused',(pl+pr)/2,ty+(tb-ty)*.36,(tb-ty)*.55,p['ivory'],True,anchor='mm')
        label(d,'Level 1 · Rootline Ravine',(pl+pr)/2,ty+(tb-ty)*.85,(tb-ty)*.23,p['muted'],anchor='mm')
        button(im,(ll,start,rr_,start+bh),'Resume','play',p)
        for i,(name,k) in enumerate((('Restart level','restart'),('Settings','settings'),('Main menu','back'),('Quit','quit'))):
            x=ll+i%2*(bw+gap);y=start+(1+i//2)*(bh+gap)
            button(im,(x,y,x+bw,y+bh),name,k,p)
    return im
def sheet(file,title,subtitle,items,cols=2):
    pad=24;head=100;caption=38;g=20;rows=math.ceil(len(items)/cols)
    out=Image.new('RGB',(pad*2+cols*W+(cols-1)*g,head+rows*(H+caption)+(rows-1)*g+pad),'#101c25');d=ImageDraw.Draw(out)
    label(d,title,pad,28,34,'#ecf8ff',True)
    label(d,subtitle,pad,68,20,'#a7c1cd')
    for i,(name,img) in enumerate(items):
        x=pad+i%cols*(W+g);y=head+i//cols*(H+caption+g)
        label(d,name,x,y+16,21,'#75e3f7',True)
        out.paste(img.convert('RGB'),(x,y+caption))
    out.save(OUT/file,quality=89,subsampling=0,optimize=True)
if __name__=='__main__':
    sheet('style-b-menus.jpg','BOUNCE SPIRIT / ANGLED UI','Source-based previews · existing game artwork · not Android screenshots',
        [('Main menu',home()),('Settings',settings()),('World selection',worlds()),('Skin selection',skins())])
    sheet('style-b-gameplay.jpg','BOUNCE SPIRIT / ANGLED IN-GAME UI','Source-based preview · Level 1 sample scene · not Android screenshots',
        [('HUD and controls',gameplay()),('Pause menu',gameplay(True))])
