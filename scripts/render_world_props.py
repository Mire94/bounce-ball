"""Create the actual new in-game prop atlas contact sheet for review."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parents[1]
ART=ROOT/'app/src/main/res/drawable-nodpi'
THEMES=[
 ("forest","Enchanted Forest",["Ancient roots","Spirit mushrooms","Hollow trunk","Stone lantern","Mossy ruins","Vine arch","Spirit flowers","Spring waterfall","Elder stump"]),
 ("island","Island Coast",["Palm tree","Shipwreck","Timber bridge","Seashell","Coral","Fishing hut","Stone statue","Coastal falls","Driftwood"]),
 ("village","Lantern Village",["Wooden fence","Windmill","Water wheel","Hay bales","Handcart","Lantern","Stone well","Market stall","Stone arch"]),
 ("mountain","Mountain Peaks",["Ice crystals","Frozen falls","Snowy pine","Alpine camp","Frozen pillar","Rope bridge","Snowy rocks","Icy arch","Ice ledge"]),
 ("city","Steel City",["Machinery","Pipe manifold","Ventilation fan","Generator","Railway","Warning beacon","Steel gantry","Cargo","Steam vent"]),
 ("rooftop","Skyline Rooftops",["Satellite dish","Antenna","AC unit","Energy engine","Garden planter","Spirit crystal","Skybridge","Cable reel","Energy pillar"])]
W=1800;panel_w=865;panel_h=583
im=Image.new('RGB',(W,130+panel_h*3),'#101923');d=ImageDraw.Draw(im)
font_path='/usr/share/fonts/truetype/dejavu/DejaVuSans'
def f(n,b=False):return ImageFont.truetype(font_path+('-Bold' if b else '')+'.ttf',n)
d.text((24,18),'BOUNCE SPIRIT  /  WORLD PROP COLLECTION',fill='#f4f4e6',font=f(39,True))
d.text((26,76),'54 original in-game sprites  •  9 per world  •  actual packaged WebP assets',fill='#b7cdda',font=f(23))
for i,(theme,title,labels) in enumerate(THEMES):
    x=24+(i%2)*(panel_w+22);y=130+(i//2)*panel_h
    d.rounded_rectangle((x,y,x+panel_w,y+panel_h-15),radius=18,fill='#21313e')
    d.text((x+20,y+16),title,font=f(28,True),fill='#f1e6c6')
    atlas=Image.open(ART/('props_'+theme+'.webp')).convert('RGBA')
    for j,label in enumerate(labels):
        col=j%3;row=j//3
        cell=atlas.crop((col*256,row*192,(col+1)*256,(row+1)*192))
        cell.thumbnail((252,145),Image.Resampling.LANCZOS)
        xx=x+15+col*280;yy=y+62+row*164
        im.paste(cell,(xx+(280-cell.width)//2,yy+145-cell.height),cell)
        d.text((xx+140,yy+145),label,font=f(17),fill='#e0edf0',anchor='mt')
im.save(ROOT/'docs/world-props.jpg',quality=87,optimize=True)
