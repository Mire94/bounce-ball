"""Measure actual opaque foot/root contours from the six packed game atlases.

Coordinates are cell-local, matching PropAnchor. Use the lowest firm pixel
in each short band of the basal footprint, not the transparent crop bottom.
"""
from pathlib import Path
import json
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
THEMES = ('forest','island','village','mountain','city','rooftop')
ART = ROOT/'app/src/main/res/drawable-nodpi'
BOUNDS = json.loads((ROOT/'scripts/prop_bounds.json').read_text())

def measure():
    result = []
    for theme,bounds in zip(THEMES,BOUNDS):
        alpha = Image.open(ART/f'props_{theme}.webp').convert('RGBA').getchannel('A')
        world = []
        for i,(l,t,r,b,_) in enumerate(bounds):
            cell = alpha.crop((i%3*256,i//3*192,(i%3+1)*256,(i//3+1)*192))
            columns = []
            for x in range(l,r):
                ys = [y+1 for y in range(t,b) if cell.getpixel((x,y)) >= 150]
                if ys: columns.append((x,max(ys)))
            low = max(y for _,y in columns)
            foot = [(x,y) for x,y in columns if y >= low-max(5,round((b-t)*.09))]
            # Keep real feet at both sides of the sprite, even when separated
            # by a transparent opening (bridge, arch, cart).
            groups = {}
            for x,y in foot:
                groups.setdefault((x-foot[0][0])//max(4,round((r-l)/16)),[]).append((x,y))
            points = []
            for group in groups.values():
                peak = max(y for _,y in group)
                base = [x for x,y in group if y>=peak-1]
                points.append([round(sum(base)/len(base),1),peak])
            assert points
            world.append(points)
        result.append(world)
    return result

if __name__ == '__main__':
    (ROOT/'scripts/prop_contacts.json').write_text(json.dumps(measure(),separators=(',',':'))+'\n')
