"""Source-based fantasy HUD and cinematic menu previews using original assets.
This is a Pillow illustration, not an Android screenshot or recorded gameplay."""
from render_menu_previews import *
from hud_model import hud
from functools import lru_cache
from PIL import ImageFilter

@lru_cache(maxsize=8)
def asset(name): return load(name)

def forest(time):
    src=asset('menu_moonlit')
    z=1.085+.012*math.sin(time*.23)
    scale=max(W/src.width,H/src.height)*z
    bw,bh=src.width*scale,src.height*scale
    l=(W-bw)/2+W*.012*math.sin(time*.24)
    t=(H-bh)/2+H*.008*math.cos(time*.19)
    # The preview inversely samples the bounded mesh used by Canvas.
    def point(x,y):
        u=(x-l)/bw;v=(y-t)/bh
        weight=(math.sin(v/.64*math.pi)*(1-v/.64*.44) if 0<v<.64 else 0)*(.58+abs(u-.5)*.84)
        bend=weight*min(W,H)*.02
        dx=bend*math.sin(time*1.07+u*5.5+v*2)
        dy=bend*.25*math.sin(time*.78+u*3-v*4)
        return ((x-l-dx)/scale,(y-t-dy)/scale)
    mesh=[]
    for j in range(12):
        for i in range(18):
            x,y,r,b=round(i*W/18),round(j*H/12),round((i+1)*W/18),round((j+1)*H/12)
            mesh.append(((x,y,r,b),point(x,y)+point(x,b)+point(r,b)+point(r,y)))
    return src.transform((W,H),Image.Transform.MESH,mesh,Image.Resampling.BICUBIC)

def cinematic(time=1.7):
    im=forest(time);_,boxes,*_=coordinates()
    title,progress,play,*_=boxes;l,t,r,b=boxes[-1];w=r-l;h=b-t
    layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
    for i in range(15):
        phase=i*2.399963;drift=(time*.012+i*.173)%1
        x=l+w*(.12+.76*((i*.618034)%1))+w*.017*math.sin(time*.38+phase)
        y=b-h*(.10+.76*drift);rr_=min(w,h)*(.0015+i%3*.00055)
        a=round(82*math.sin(drift*math.pi)*(.65+.35*math.sin(time*.8+phase)))
        d.ellipse((x-rr_,y-rr_,x+rr_,y+rr_),fill=(172,239,213,a))
    im.alpha_composite(layer)
    shade=Image.new('RGBA',im.size);d=ImageDraw.Draw(shade)
    stops=[(0,255),(.33,240),(.53,144),(1,24)]
    for x in range(W):
        for (aa,a),(bb,bb_) in zip(stops,stops[1:]):
            if x/W<=bb:
                v=round(a+(bb_-a)*(x/W-aa)/(bb-aa));break
        d.line((x,0,x,H),fill=(8,17,27,v))
    im.alpha_composite(shade)
    br=min(w,h)*.205;bx=l+w*.54;by=t+h*(.55-.037*math.sin(time*1.16))
    glow=Image.new('RGBA',im.size);d=ImageDraw.Draw(glow)
    pulse=1+.065*math.sin(time*1.8);radius=br*1.76*pulse
    for i in range(48,0,-1):
        q=radius*i/48
        a=round(121*(1-i/48)**1.4)
        d.ellipse((bx-q,by-q,bx+q,by+q),fill=(112,221,255,a))
    im.alpha_composite(glow)
    wisps=Image.new('RGBA',im.size);d=ImageDraw.Draw(wisps)
    angle=time*13
    for rad,lo,hi in [(1.18,12,116),(1.25,205,287)]:
        rect=(bx-br*rad,by-br*(rad-.06),bx+br*rad,by+br*(rad-.06))
        d.arc(rect,lo+angle,hi+angle,fill=(41,155,255,88),width=max(1,round(br*.06)))
        d.arc(rect,lo+16+angle,hi-12+angle,fill=(123,239,255,194),width=max(1,round(br*.014)))
    for i in range(10):
        a=time*(.36+i%3*.055)+i*2.399963
        rr_=br*(1.05+i%4*.085+.045*math.sin(time*1.5+i))
        x=bx+rr_*math.cos(a);y=by+rr_*math.sin(a);sr=br*(.014+i%3*.008)
        d.ellipse((x-sr,y-sr,x+sr,y+sr),fill=(123,239,255,round(115+65*math.sin(time*1.3+i*2))))
    im.alpha_composite(wisps)
    ball=asset('spirit_ball').resize((round(br*2),round(br*2)),Image.Resampling.LANCZOS).rotate(-time*24,resample=Image.Resampling.BICUBIC)
    im.alpha_composite(ball,(round(bx-br),round(by-br)))
    d=ImageDraw.Draw(im);l,t,r,b=title;h=b-t;w=r-l
    label(d,'BOUNCE',l,t+h*.27,h*.52,NEW['ivory'],True,w)
    label(d,'SPIRIT',l,t+h*.74,h*.55,NEW['azure'],True,w)
    l,t,r,b=progress;h=b-t
    label(d,'Levels 1 / 30',l,t+h*.23,h*.43,NEW['muted'])
    label(d,'Rings 0 / 675',l,t+h*.77,h*.43,NEW['gold'])
    for bounds,(name,kind) in zip(boxes[2:8],[('Continue','play'),('New Game','restart'),('Levels','levels'),('Skins','skins'),('Settings','settings'),('Quit','quit')]):
        l,t,r,b=bounds;dy=(b-t)*.09
        button(im,(l,t+dy,l+(r-l)*.81,b-dy),name,kind,NEW,True)
    l,t,r,b=boxes[-2];label(ImageDraw.Draw(im),'Made by Mire',l,(t+b)/2,(b-t)*.49,NEW['muted'])
    return im

GOLD='#dcba75';PALE='#ffe6af';PEARL='#fff5dd'
def serif(d,txt,x,y,sz,color=PEARL,width=999,anchor='mm'):
    font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf',max(1,round(sz)))
    length=d.textlength(txt,font=font)
    if length>width:font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf',max(1,round(sz*width/length)))
    d.text((x,y),txt,fill=color,font=font,anchor=anchor)
def relic(b,ins):
    l,t,r,z=b;l+=ins;t+=ins;r-=ins;z-=ins
    h=z-t;cy=(t+z)/2;q=min(h*.32,(r-l)*.24)
    pts=[(l+q,t),(r-q,t)]
    def curve(a,b,c):
        start=pts[-1]
        for i in range(1,11):
            u=i/10;v=1-u
            pts.append(tuple(v**3*start[j]+3*v*v*u*a[j]+3*v*u*u*b[j]+u**3*c[j] for j in (0,1)))
    curve((r-q*.3,t),(r-q*.58,cy-q*.35),(r,cy))
    curve((r-q*.58,cy+q*.35),(r-q*.3,z),(r-q,z))
    pts.append((l+q,z))
    curve((l+q*.3,z),(l+q*.58,cy+q*.35),(l,cy))
    curve((l+q*.58,cy-q*.35),(l+q*.3,t),(l+q,t))
    return pts
def diamond(d,x,y,q,color=GOLD):d.polygon([(x,y-q),(x+q*.72,y),(x,y+q),(x-q*.72,y)],fill=color)
def plaque(im,b):
    l,t,r,z=b;h=z-t;cy=(t+z)/2;sw=max(1,h*.025)
    overlay=Image.new('RGBA',im.size);d=ImageDraw.Draw(overlay)
    pts=relic(b,sw*.7);d.polygon(pts,fill=(11,26,32,224));d.line(pts+[pts[0]],fill='#99764d',width=max(1,round(sw*1.5)))
    pts=relic(b,h*.065+sw*.6);d.line(pts+[pts[0]],fill=(220,186,117,154),width=1)
    for x in [l+h*.11,r-h*.11]:diamond(d,x,cy,h*.06)
    im.alpha_composite(overlay)
def fantasy_hud():
    im=play_scene();life,level,rings,pause,fps,u=hud(W,H,14,14,14,14)
    for b in (life,level,rings,pause,fps):plaque(im,b)
    ph=u*.86;cx,cy=center(life);y=life[1]+ph*.45;r=ph*.23;x=cx-ph*.29
    d=ImageDraw.Draw(im);q=r+ph*.042
    d.ellipse((x-q,y-q,x+q,y+q),outline='#70ddff',width=1)
    orb(im,'spirit_ball',x,y,r,False);d=ImageDraw.Draw(im)
    serif(d,'×3',cx+ph*.28,y,ph*.43,width=(life[2]-life[0])*.43)
    cx,cy=center(level);serif(d,'LEVEL 1/30',cx,y,ph*.37,width=level[2]-level[0]-ph*.5);diamond(d,cx,level[1]+ph*.78,ph*.045)
    serif(d,'60 FPS',*center(fps),u*.36*.55,'#b7c5b6')
    l,t,r,z=rings;cx,cy=center(rings);icon_r=ph*.17;gap=ph*.11
    ft=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf',round(ph*.4))
    count='3/15';tw=d.textlength(count,font=ft);left=cx-(2*icon_r+gap+tw)/2;rx=left+icon_r
    bb=(rx-icon_r,y-icon_r,rx+icon_r,y+icon_r)
    d.ellipse(bb,outline='#8c682f',width=max(2,round(ph*.09)));d.ellipse(bb,outline=PALE,width=max(1,round(ph*.046)))
    d.arc(bb,195,285,fill=PEARL,width=1)
    serif(d,count,left+icon_r*2+gap,y,ph*.40,PALE,anchor='lm')
    # Fill one continuous track, clipped to its precise outline.
    a,b=l+ph*.29,r-ph*.29;top=t+ph*.74;bottom=t+ph*.84
    track=(a,top,b,bottom);rr(d,track,(bottom-top)/2,'#44382a')
    mask=Image.new('L',im.size);md=ImageDraw.Draw(mask);rr(md,track,(bottom-top)/2,255)
    md.rectangle((a+(b-a)*.2,top,b+2,bottom),fill=0)
    im.paste(PALE,(0,0,W,H),mask);d=ImageDraw.Draw(im);rr(d,track,(bottom-top)/2,None,'#bc9656')
    cx,cy=center(pause);bw=ph*.08;dist=ph*.078;half=ph*.17
    rr(d,(cx-dist-bw,y-half,cx-dist,y+half),bw*.35,PEARL);rr(d,(cx+dist,y-half,cx+dist+bw,y+half),bw*.35,PEARL)
    s=min(H*.23,W*.16);gap=s*.28;edge=max(H*.035,s*.22)+14;bottom=H-edge;j=s*1.25
    layer=Image.new('RGBA',im.size);d=ImageDraw.Draw(layer)
    for i,b in enumerate(((edge,bottom-s,edge+s,bottom),(edge+s+gap,bottom-s,edge+2*s+gap,bottom),(W-edge-j,bottom-j,W-edge,bottom))):
        x,y=center(b);rad=min(b[2]-b[0],b[3]-b[1])*.405
        for k in range(round(rad),0,-1):
            p=k/rad;color=(round(9+(1-p)*35),round(20+(1-p)*47),round(27+(1-p)*53),205)
            d.ellipse((x-k,y-k,x+k,y+k),fill=color)
        for frac,col,sw in [(.96,GOLD,.037),(.84,'#b7a177',.013)]:
            q=rad*frac;d.ellipse((x-q,y-q,x+q,y+q),outline=col,width=max(1,round(rad*sw)))
        for a in range(4):
            angle=a*math.pi/2;diamond(d,x+rad*.88*math.cos(angle),y+rad*.88*math.sin(angle),rad*.065)
        sw=max(2,round(rad*.08))
        if i<2:
            direction=1 if i==0 else -1
            d.line([(x+rad*.20*direction,y-rad*.36),(x-rad*.25*direction,y),(x+rad*.20*direction,y+rad*.36)],fill=PEARL,width=sw,joint='curve')
        else:
            d.line([(x-rad*.36,y+rad*.02),(x,y-rad*.36),(x+rad*.36,y+rad*.02)],fill=PEARL,width=sw,joint='curve')
            d.line([(x-rad*.26,y+rad*.20),(x,y-rad*.07),(x+rad*.26,y+rad*.20)],fill=PEARL,width=sw,joint='curve')
            serif(d,'JUMP',x,y+rad*.51,rad*.23)
    im.alpha_composite(layer)
    return im
if __name__=='__main__':
    sheet('fantasy-cinematic.jpg','BOUNCE SPIRIT / FANTASY HUD','Source-based previews · original artwork · not Android screenshots',
          [('Cinematic main menu',cinematic()),('Aligned relic HUD and compact controls',fantasy_hud())])
    # Short illustrative animation, no captured device frames.
    frames=[cinematic(i/6).convert('RGB').resize((500,282),Image.Resampling.LANCZOS) for i in range(30)]
    frames[0].save(OUT/'cinematic-menu.webp',save_all=True,append_images=frames[1:],duration=167,loop=0,quality=72,method=4)
