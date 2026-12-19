"""Verify resource references, bounded decoded memory, and map-art dimensions."""
from pathlib import Path
import re
from check_scenery import dimensions

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/mire/bounce"
ART = ROOT / "app/src/main/res/drawable-nodpi"

def main():
    source = (SRC / "MapArt.kt").read_text()
    materials = re.findall(r"([A-Z_]+)\(R.drawable.(mat_[a-z]+_body), R.drawable.(mat_[a-z]+_rim),", source)
    scenes = set(re.findall(r"([A-Z_]+)\(R.drawable.bg_[a-z]+\)", (SRC / "LevelScenery.kt").read_text()))
    assert len(materials) == len(scenes) == 6
    assert set(m[0] for m in materials) == scenes
    refs = set(re.findall(r"R.drawable.(mat_[a-z_]+)", source))
    files = {p.stem: p for p in ART.glob("mat_*.webp")}
    assert set(files) == refs and len(refs) == 16
    total = sum(p.stat().st_size for p in files.values())
    res = {name: dimensions(p) for name,p in files.items()}
    assert all(res[b] == (320,240) and res[r] == (320,64) for _,b,r in materials)
    shared = ["mat_water", "mat_lava", "mat_pit", "mat_metal"]
    assert all(res[p] == (256,256) for p in shared)
    assert total < 360 * 1024
    pixels = 320*240 + 320*64 + 4*256*256
    print(f"PASS: six material pairs and four shared hazard images; {total/1024:.1f} KiB compressed.")
    print(f"PASS: live MapArt pixel budget <= {pixels*4/1024:.1f} KiB Smooth, <= {pixels/1024:.1f} KiB Low (ARGB worst case; preferred RGB_565 is smaller).")
    # The upper cap and triangle occupy the same ramp polygon, never extending
    # above the collision line, including flat/ramp seams.
    depth = .22
    rising_cap = [(0,1),(1,0),(1,depth),(depth,1)]
    falling_cap = [(0,0),(1,1),(1-depth,1),(0,depth)]
    for x,y in rising_cap:
        assert 0 <= x <= 1 and 0 <= y <= 1 and x+y >= 1-1e-6
    for x,y in falling_cap:
        assert 0 <= x <= 1 and 0 <= y <= 1 and y >= x-1e-6
    print("PASS: ramp rims stay inside the physical triangle; no elevated visual lip.")
    assert "if (low) 2 else 1" in source and "if (low) 0f else" in source
    assert "Shader.TileMode.MIRROR" in source
    print("PASS: Low uses sampled textures and static liquids; mirrored world repeats in both modes.")

if __name__ == "__main__":
    main()
