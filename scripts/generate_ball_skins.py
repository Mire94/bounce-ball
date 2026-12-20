"""Original procedural sphere sprites for Bounce Ball (Pillow + NumPy).
No source sprites are modified. Five distinct materials share a 256px circle.
The lighting and material textures are baked offline; Android only draws bitmaps.
"""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[1]
ART=ROOT/'app/src/main/res/drawable-nodpi'
SIZE=512
p=(np.arange(SIZE)+.5-SIZE/2)/(SIZE/2-1)
x,y=np.meshgrid(p,p)
rr=x*x+y*y
valid=rr<=1
z=np.sqrt(np.clip(1-rr,0,1))
u=np.arctan2(x,z)
v=np.arcsin(np.clip(y,-1,1))
rng=np.random.default_rng(719)
noise=rng.random((SIZE,SIZE))
# Smooth deterministic procedural detail (continues around the sphere).
marble=(np.sin(18*u+7*v+2*np.sin(9*v))+np.sin(24*v-9*u)+np.cos(33*u+12*v)) / 3
grain=.025*(noise-.5)
def rgb(a):return np.array(a,dtype=np.float32)/255
def mix(a,b,t):return np.asarray(a)*(1-t[...,None])+np.asarray(b)*t[...,None]
def smooth(a,b,t):
    q=np.clip((t-a)/(b-a),0,1)
    return q*q*(3-2*q)
def band(t,w,soft=.025):
    return 1-smooth(w,w+soft,np.abs(t))
def paint(base,target,mask):
    return mix(base,rgb(target),np.clip(mask,0,1))
def flat(c):return np.broadcast_to(rgb(c),(SIZE,SIZE,3)).copy()
def dots(points,radius):
    out=np.zeros((SIZE,SIZE))
    for a,b in points:
        out=np.maximum(out,1-smooth(radius,radius+.015,np.hypot(x-a,y-b)))
    return out
# Oriented image-space sphere light, not a simple flat recolor.
light=np.array([-.52,-.64,.56]);light/=np.linalg.norm(light)
half=light+np.array([0,0,1]);half/=np.linalg.norm(half)
diffuse=np.clip(x*light[0]+y*light[1]+z*light[2],0,1)
spec=np.clip(x*half[0]+y*half[1]+z*half[2],0,1)
gloss=np.power(spec,90)
broad=np.power(spec,11)
fresnel=(1-z)**2.1
rim=smooth(.91,.985,np.sqrt(rr))
def finish(name,base,emission,edge,shine=.75,metal=.0):
    shading=.44+.66*diffuse
    color=base*shading[...,None]+emission
    color=color*(1-metal*.20)+metal*.20*np.stack([diffuse]*3,axis=-1)*base
    color+=rgb((232,249,255))*((gloss*shine+broad*.12)[...,None])
    color=paint(color,edge,np.clip(fresnel*.30+rim*.42,0,.7))
    # A narrow jewel-like silhouette and soft specular reflection.
    lip=band(np.sqrt(rr)-.976,.009,.012)
    color+=rgb(edge)*lip[...,None]*.23
    shine_spot=np.exp(-((x+.49)**2/.04+(y+.62)**2/.008))
    color+=rgb((255,255,255))*shine_spot[...,None]*.45
    color=np.clip(color+grain[...,None],0,1)
    alpha=np.clip((1-np.sqrt(rr))*(SIZE/2),0,1)
    raw=np.dstack([color,alpha])
    im=Image.fromarray(np.uint8(np.round(raw*255)),mode='RGBA')
    im=im.resize((256,256),Image.Resampling.LANCZOS)
    im.save(ART/('skin_'+name+'.webp'),format='WEBP',lossless=False,quality=91,method=6)
    return im

def island():
    # Teal sea glass and curling white/sandy wave ribbons.
    flow=4.3*u+7.5*v+2.0*np.sin(4.4*u-2.8*v)+.67*np.sin(9*v+2*u)
    water=(np.sin(flow)+1)/2
    base=mix(flat((5,79,89)),rgb((41,209,165)),smooth(.05,.92,water))
    base=paint(base,(3,118,127),.28*(marble+.5))
    foam=band(np.sin(flow+.4),.10,.12)*(smooth(-.55,.9,np.cos(flow+1)))
    base=paint(base,(172,255,222),foam*.85)
    sand=band(np.sin(flow*.49+1.3),.09,.075)*smooth(-.3,.65,np.cos(3*u+v))
    base=paint(base,(248,224,157),sand*.88)
    tiny=dots([(-.57,.24),(.50,-.44),(.22,.45),(-.36,-.10),(.66,.23)],.034)
    emission=rgb((65,192,151))*(.08+.24*foam)[...,None]+rgb((188,255,227))*tiny[...,None]*.38
    return finish('island',base,emission,(143,255,208),.81)

def village():
    # Convex amber glass lantern with hammered copper structural ribs.
    flame=(np.sin(6*u+3*v+np.sin(5*v))+1)/2
    base=mix(flat((95,31,16)),rgb((247,144,35)),smooth(.05,.98,flame))
    base=paint(base,(255,205,81),np.exp(-3*(x*x+(y-.18)**2))*.68)
    ribs=band(np.sin(4.6*u+.36*np.sin(3*v)),.10,.075)
    belts=np.maximum(band(np.abs(v)-.61,.08,.06),band(np.abs(v)-1.05,.053,.06))
    copper=np.maximum(ribs,belts)
    base=paint(base,(82,36,23),copper)
    fine=band(np.sin(4.6*u+.36*np.sin(3*v)-.09),.035,.025)
    base=paint(base,(220,136,73),fine*.90)
    base=paint(base,(235,162,88),band(np.abs(v)-.66,.025,.02))
    rivets=dots([(-.55,-.54),(0,-.58),(.55,-.54),(-.55,.54),(0,.58),(.55,.54)],.035)
    base=paint(base,(249,205,126),rivets)
    emission=rgb((255,127,21))*(.13+.42*(1-copper)*flame)[...,None]
    return finish('village',base,emission,(255,199,99),.72,.14)

def mountain():
    # Crystal facets with irregular, sharp junctions rather than a colored clone.
    pts=np.array([[-.73,-.37],[-.33,-.75],[.12,-.79],[.58,-.54],[-.7,.20],
        [-.23,-.18],[.27,-.33],[.68,.04],[-.34,.33],[.19,.25],[.60,.50],
        [-.65,.67],[-.05,.78],[.35,.78]])
    # Voronoi facets expressed in projected spherical coordinates.
    X=u/1.42;Y=v/1.36
    ds=np.stack([(X-a)**2+(Y-b)**2 for a,b in pts])
    order=np.argsort(ds,axis=0);first=order[0];second=order[1]
    colors=np.array([(67,154,203),(208,248,255),(117,185,231),(54,102,163),
        (105,181,223),(224,254,255),(78,160,218),(49,104,174),
        (131,212,244),(178,242,254),(102,166,219),(60,126,190),
        (140,213,239),(70,140,205)],dtype=float)/255
    base=colors[first]
    d1=np.take_along_axis(ds,first[None],axis=0)[0]
    d2=np.take_along_axis(ds,second[None],axis=0)[0]
    lines=1-smooth(.007,.025,d2-d1)
    base=paint(base,(231,252,255),lines*.80)
    frost=(np.sin(40*u+21*v+1.5*np.sin(17*v))*.5+.5)**15
    base=paint(base,(200,248,255),frost*.22)
    emission=rgb((151,222,255))*(lines*.19+.06)[...,None]
    return finish('mountain',base,emission,(204,248,255),.9,.05)

def city():
    # Gunmetal panels, brass rivets and amber industrial power bands.
    base=mix(flat((47,56,63)),rgb((177,196,206)),smooth(.0,1.0,(np.sin(5*u+3*v)+1)/2)*.60)
    brush=(np.sin(168*v+4*np.sin(20*u))+.7*np.sin(93*v-14*u))*.018
    base=np.clip(base+brush[...,None],0,1)
    seam=np.maximum(band(np.sin(4*u+.18*np.sin(2*v)),.055,.055),band(np.abs(v)-.67,.045,.045))
    base=paint(base,(18,25,33),seam*.95)
    strip=np.maximum(band(v-.36-.16*np.sin(2.6*u),.075,.035),band(v+.39+.12*np.sin(3.1*u),.052,.025))
    segments=smooth(-.18,.15,np.sin(12*u+.2))
    amber=strip*segments
    base=paint(base,(26,29,30),strip*.88)
    base=paint(base,(251,171,38),amber*.96)
    rivets=dots([(-.55,-.48),(0,-.60),(.55,-.48),(-.56,.49),(0,.60),(.56,.49)],.043)
    slots=dots([(-.55,-.48),(0,-.60),(.55,-.48),(-.56,.49),(0,.60),(.56,.49)],.018)
    base=paint(base,(205,217,220),rivets)
    base=paint(base,(48,52,55),slots)
    emission=rgb((255,173,31))*amber[...,None]*.44
    return finish('city',base,emission,(205,222,229),.80,.7)

def rooftop():
    # Dark blue/purple carbon shell, violet and cyan illuminated circuits.
    weave=(np.sin(60*u+63*v)*np.sin(59*u-61*v)+1)/2
    base=mix(flat((17,16,43)),rgb((60,49,101)),.55*weave+.2*(marble+1))
    # Offset angular paths wrap the sphere with digital-looking steps.
    def zig(a):return 2/np.pi*np.arcsin(np.sin(a))
    cyan=band(v-.23-.19*zig(4.6*u+.4),.036,.030)
    cyan=np.maximum(cyan,band(v+.57+.16*zig(5.3*u+.9),.028,.023))
    pink=band(v+.09-.22*zig(4.6*u+2.75),.038,.035)
    pink=np.maximum(pink,band(v-.66+.15*zig(5.3*u+1.5),.03,.025))
    joints=band(np.sin(8*u),.025,.06)*(cyan*.65+pink*.65)
    base=paint(base,(27,71,83),np.clip(cyan*1.8,0,1))
    base=paint(base,(84,30,101),np.clip(pink*1.8,0,1))
    base=paint(base,(51,249,255),cyan)
    base=paint(base,(245,96,230),pink)
    emission=rgb((40,235,255))*cyan[...,None]*.75+rgb((248,65,203))*pink[...,None]*.72+rgb((255,255,255))*joints[...,None]*.30
    return finish('rooftop',base,emission,(161,131,255),.65,.22)

def main():
    results=[island(),village(),mountain(),city(),rooftop()]
    # Inspectable asset sheet, not a screenshot or mock-up of the UI.
    sprites=[Image.open(ART/'spirit_ball.webp').convert('RGBA')]+results
    names=['Blue Spirit','Tide Pearl','Lantern Heart','Frost Quartz','Foundry Core','Skyline Pulse']
    sub=['DEFAULT','ISLAND COAST','LANTERN VILLAGE','MOUNTAIN PEAKS','STEEL CITY','SKYLINE ROOFTOPS']
    bg=Image.new('RGB',(1500,1000),(13,24,39))
    d=ImageDraw.Draw(bg)
    font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
    bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
    d.text((32,20),'BOUNCE BALL  /  WORLD SKINS',font=ImageFont.truetype(bold,43),fill=(235,244,255))
    d.text((32,78),'Original in-game sprite assets  •  cosmetic only',font=ImageFont.truetype(font,24),fill=(149,178,202))
    for i,(im,name,label) in enumerate(zip(sprites,names,sub)):
        l=32+(i%3)*492;t=135+(i//3)*422
        d.rounded_rectangle((l,t,l+452,t+390),20,fill=(22,40,60),outline=(57,81,109),width=2)
        bg.paste(im,(l+98,t+18),im)
        d.text((l+226,t+298),name,font=ImageFont.truetype(bold,31),fill=(235,244,255),anchor='mm')
        d.text((l+226,t+343),label,font=ImageFont.truetype(font,20),fill=(151,200,218),anchor='mm')
    (ROOT/'docs').mkdir(exist_ok=True)
    bg.save(ROOT/'docs/ball-skins.jpg',quality=93,optimize=True)
if __name__=='__main__':main()
