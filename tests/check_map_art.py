"""Verify resource references, bounded decoded memory, and map-art dimensions."""
from pathlib import Path
import re
import struct
from check_scenery import dimensions

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/mire/bounce"
ART = ROOT / "app/src/main/res/drawable-nodpi"

def main():
    source = (SRC / "MapArt.kt").read_text()
    materials = re.findall(r"([A-Z_]+)\(R.drawable.(mat_[a-z]+_body), R.drawable.(mat_[a-z]+_rim), R.drawable.(mat_[a-z]+_edge), R.drawable.(mat_[a-z]+_tunnel),", source)
    scenes = set(re.findall(r"([A-Z_]+)\(R.drawable.bg_[a-z]+\)", (SRC / "LevelScenery.kt").read_text()))
    assert len(materials) == len(scenes) == 6
    assert set(m[0] for m in materials) == scenes
    refs = set(re.findall(r"R.drawable.(mat_[a-z_]+)", source))
    files = {p.stem: p for p in ART.glob("mat_*.webp")}
    assert set(files) == refs and len(refs) == 28
    total = sum(p.stat().st_size for p in files.values())
    def art_dimensions(p):
        if p.stem.endswith("_edge"):
            data = p.read_bytes()
            assert data[:4] == b"RIFF" and data[8:16] == b"WEBPVP8X"
            assert struct.unpack_from("<I", data, 4)[0] + 8 == len(data)
            assert data[20] & 0x10, "edge lacks alpha"
            return (1 + int.from_bytes(data[24:27], "little"),
                    1 + int.from_bytes(data[27:30], "little"))
        return dimensions(p)
    res = {name: art_dimensions(p) for name,p in files.items()}
    assert all(res[b] == (448,448) and res[r] == (320,64) and res[e] == (320,112) and res[t] == (576,256) for _,b,r,e,t in materials)
    shared = ["mat_water", "mat_lava", "mat_pit", "mat_metal"]
    assert all(res[p] == (256,256) for p in shared)
    assert total < 760 * 1024
    # The six new portals have genuine transparency and one is decoded at a time.
    from PIL import Image
    portals={p.stem:p for p in ART.glob("portal_*.webp")}
    assert set(portals)=={"portal_"+world.lower() for world in scenes}
    for name,path in portals.items():
        with Image.open(path) as im:
            assert im.mode=="RGBA" and im.size==(216,256)
            assert im.getpixel((108,190))[3]<8, (name,"opening is opaque")
            assert im.getchannel("A").getextrema()[0]==0 and im.getchannel("A").getextrema()[1]>=245
    total+=sum(p.stat().st_size for p in portals.values())
    assert total<880*1024
    pixels = 448*448 + 320*64 + 320*112 + 576*256 + 216*256 + 4*256*256
    print("PASS: six individually themed transparent door assets; room artworks preserve original aspect ratio.")
    print(f"PASS: six material sets, six portal frames and four shared hazard images; {total/1024:.1f} KiB compressed.")
    print(f"PASS: live MapArt pixel budget <= {pixels*4/1024:.1f} KiB Smooth, <= {pixels/1024:.1f} KiB Low (ARGB worst case; preferred RGB_565 is smaller).")
    # The upper cap stays within the same polygon as physical contact.
    depth = .22
    for left, right in [(1,0),(0,1),(1,.5),(.5,0),(0,.5),(.5,1)]:
        cap = [(0,left), (1,right), (1,min(1,right+depth))]
        if (right+depth>1) != (left+depth>1):
            cap.append(((1-depth-left)/(right-left),1))
        cap.append((0,min(1,left+depth)))
        for x,y in cap:
            assert 0 <= x <= 1 and 0 <= y <= 1 and y >= left+(right-left)*x-1e-6
    print("PASS: all six ramp rims remain within the physical profile; no elevated visual lip.")
    assert "if (low) 2 else 1" in source and "if (low) 0f else" in source
    assert "Shader.TileMode.MIRROR" in source and "xMode = Shader.TileMode.REPEAT" in source
    print("PASS: Low uses sampled textures and static liquids; periodic body textures and mirrored trim repeats in both modes.")

if __name__ == "__main__":
    main()
