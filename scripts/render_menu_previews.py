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
NEW=dict(navy='#08111b', panel='#142431', border='#314d5b', ivory='#ecf8ff', muted='#a7c1cd', azure='#75e3f7', gold='#ffce76', danger='#5b2930')
def f(n,b=False):return ImageFont.truetype(bold if b else font,max(1,round(n)))
def label(d, value, x,y,n,color,b=False, width=999,anchor='lm'):
    ft=f(n,b)
    length=d.textlength(value,font=ft)
    if length>width:ft=f(n*width/length,b)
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
def button(im,b,label_,kind,p,utility=False):
    d=ImageDraw.Draw(im);l,t,r,z=b;h=z-t;w=r-l;cx,cy=center(b)
    primary=kind=='play';quiet=kind in ('quit','back');danger=kind=='danger'
    fill=p['azure'] if primary else p['danger'] if danger else '#0d1b26' if quiet and p is NEW else p['navy'] if quiet else p['panel']
    ink=p['navy'] if primary else '#ffcec6' if danger else p['ivory']
    rr(d,b,h*(.18 if p is NEW else .22),fill,p['border'] if p is NEW and not primary else None)
    if utility:
        label(d,label_,cx,cy,h*.32,ink,width=w*.86,anchor='mm')
    else:
        icon(d,kind,l+h*.44,cy,h*.18,ink)
        label(d,label_,l+h*.81,cy,h*(.4 if primary else .32),ink,True,width=max(1,w-h*.99))
def setting(im,b,key,val,p):
    d=ImageDraw.Draw(im);l,t,r,z=b;h=z-t;w=r-l;cx,cy=center(b)
    if val is None:
        button(im,b,key,'danger',p);return
    rr(d,b,h*(.18 if p is NEW else .22),p['panel'],p['border'] if p is NEW else None)
    toggle=isinstance(val,bool)
    label(d,key,l+h*.23,cy,h*.32,p['ivory'],width=(w-h*.95)*(.90 if toggle and p is NEW else .52))
    if toggle:
        right=r-h*.24;left=right-h*.70
        rr(d,(left,cy-h*.19,right,cy+h*.19),h*.19,p['azure'] if val else p['border'])
        x=right-h*.19 if val else left+h*.19;q=h*.145
        d.ellipse((x-q,cy-q,x+q,cy+q),fill=p['navy'] if val else p['muted'])
    else:
        label(d,val,r-h*.53,cy,h*.29,p['azure'],width=(w-h*.95)*.48,anchor='rm')
        x=r-h*.25;s=h*.10;d.line((x-s*.35,cy-s,x+s*.45,cy,x-s*.35,cy+s),fill=p['muted'],width=2)
def coordinates(old):
    safe,*screens=model(W,H,14,14,14,14);l,t,r,b=safe;sw=r-l;sh=b-t
    def box(x,y,x2,y2):return(l+x*sw,t+y*sh,l+x2*sw,t+y2*sh)
    if old:
        rail=min(sw*.46,sh*1.05)/sw;gap=sh*.06/sw
        home=[box(0,.025,rail,.20),box(0,.205,rail,.31),box(0,.37,rail,.51),box(0,.535,rail,.655),
              box(0,.68,(rail-gap*.42)/2,.79),box((rail+gap*.42)/2,.68,rail,.79),box(0,.81,(rail-gap*.42)/2,.91),
              box((rail+gap*.42)/2,.81,rail,.91),box(0,.94,rail,.995),box(rail+gap,.02,1,.98)]
        opts=[box((.035,.52)[i%2],.18+(i//2)*.166,(.035,.52)[i%2]+.445,.18+(i//2)*.166+.145) for i in range(8)]+[screens[1][-1]]
    else:home=screens[0];opts=screens[1]
    return safe,home,opts
def home(old):
    p=OLD if old else NEW;im=bg(p);safe,boxes,_=coordinates(old)
    title,progress,play,*_=boxes;hero=boxes[-1];l,t,r,z=hero;h=z-t;w=r-l
    if old:
        bitmap(im,'menu_moonlit',hero)
    else:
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
    orb(im,'spirit_ball',l+w*.56,t+h*.53,min(h,w)*.185)
    d=ImageDraw.Draw(im);l,t,r,z=title;h=z-t;w=r-l
    if old:label(d,'Bounce Ball',l,(t+z)/2,h*.67,p['ivory'],True,w)
    else:
        label(d,'Bounce',l,t+h*.27,h*.48,p['ivory'],True,w)
        label(d,'Spirit',l,t+h*.74,h*.55,p['azure'],True,w)
    l,t,r,z=progress;h=z-t
    label(d,'Levels 1 / 30',l,t+h*(.25 if old else .23),h*(.34 if old else .43),p['muted'])
    label(d,'Rings 0 / 675',l,t+h*(.74 if old else .77),h*(.34 if old else .43),p['gold'])
    if old: act=[('Continue','play'),('New Game','restart'),('Levels','levels'),('Settings','settings'),('Skins','skins'),('Quit','quit')]
    else: act=[('Continue','play'),('Levels','levels'),('Skins','skins'),('New Game','restart'),('Settings','settings'),('Quit','quit')]
    for i,(name,k) in enumerate(act): button(im,boxes[i+2],name,k,p,not old and i>=3)
    l,t,r,z=boxes[-2];label(ImageDraw.Draw(im),'Made by Mire',l,(t+z)/2,(z-t)*.49,p['muted'])
    return im
def settings(old):
    p=OLD if old else NEW;im=bg(p);safe,_,opts=coordinates(old);l,t,r,z=safe;sh=z-t
    d=ImageDraw.Draw(im)
    label(d,'Settings',l,t+sh*.066,sh*.105,p['ivory'],True)
    d.rectangle((l,t+sh*.135,r,t+sh*.139),fill=p['border'])
    rows=[('Music',True),('Sound effects',True),('FPS counter',True),('Button size','Medium'),('Layout','Right-handed')]
    rows+= [('Unlock all',False),('Graphics','Auto')] if old else [('Graphics','Auto'),('Unlock all levels',False),('Unlock all skins',False)]
    rows+=[('Reset progress',None)]
    for b,(k,v) in zip(opts,rows):setting(im,b,k,v,p)
    button(im,opts[-1],'Back','back',p)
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
    def chip(b):rr(d,b,ph*.27,(10,21,32,218),(155,197,217,105))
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
    rr(d,(a,y,b,y+ph*.075),ph*.0375,'#384c55');rr(d,(a,y,a+(b-a)*.2,y+ph*.075),ph*.0375,p['gold'])
    cx,cy=center(pause);bw=ph*.10;g=ph*.075;bh=ph*.37
    rr(d,(cx-g-bw,cy-bh/2,cx-g,cy+bh/2),bw*.35,p['ivory']);rr(d,(cx+g,cy-bh/2,cx+g+bw,cy+bh/2),bw*.35,p['ivory'])
    if not paused:
        layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
        s=min(H*.23,W*.16);gap=s*.28;edge=max(H*.035,s*.22)+14;bottom=H-edge;j=s*1.25
        for i,b in enumerate(((edge,bottom-s,edge+s,bottom),(edge+s+gap,bottom-s,edge+2*s+gap,bottom),(W-edge-j,bottom-j,W-edge,bottom))):
            cx,cy=center(b);r=(b[2]-b[0])/2
            rr(d,b,r if i==2 else s*.28,(10,21,32,175),(210,225,255,120),3)
            a=r*.40
            if i==0:pts=[(cx-a,cy),(cx+a*.75,cy-a),(cx+a*.75,cy+a)]
            elif i==1:pts=[(cx+a,cy),(cx-a*.75,cy-a),(cx-a*.75,cy+a)]
            else:pts=[(cx,cy-a*1.05),(cx-a,cy+a*.35),(cx+a,cy+a*.35)]
            d.polygon(pts,fill=(245,250,255,235))
            if i==2:label(d,'JUMP',cx,cy+a*1.15,r*.34,p['muted'],True,anchor='mm')
        im.alpha_composite(layer)
    else:
        im.alpha_composite(Image.new('RGBA',im.size,(7,17,32,160)))
        safe,*_=coordinates(False);l,t,r,z=safe;sh=z-t;w=min((r-l)*.94,sh*1.38);pt=t+sh*.11;pb=t+sh*.89;pl=(l+r-w)/2;pr=pl+w;h=pb-pt
        pad=min(h*.08,w*.045);gap=pad*.65;ll=pl+pad;rr_=pr-pad;ty=pt+pad*.6;tb=pt+h*.27;start=pt+h*.33;bh=(pb-pad-start-gap*2)/3;bw=(rr_-ll-gap)/2
        d=ImageDraw.Draw(im);rr(d,(pl,pt,pr,pb),h*.045,p['navy'],p['border'],2)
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
sheet('menu-comparison.jpg','BOUNCE SPIRIT / MENU COMPARISON','Source-based interface previews · original artwork · not Android screenshots',
      [('Before · Main menu',home(True)),('After · Main menu',home(False)),('Before · Settings',settings(True)),('After · Settings',settings(False))])
sheet('gameplay-ui.jpg','BOUNCE SPIRIT / IN-GAME UI','Source-based design preview · Level 1 sample scene · not Android screenshots',
      [('New HUD',gameplay()),('New pause menu',gameplay(True))])
