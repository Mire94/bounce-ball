"""Validate the portable asset budget and model the scenery's screen-cover geometry."""
from collections import Counter
from pathlib import Path
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/mire/bounce"
ART = ROOT / "app/src/main/res/drawable-nodpi"


def dimensions(path):
    # Assets are opaque lossy WebP; verify their RIFF and VP8 frame headers.
    data = path.read_bytes()
    assert data[:4] == b"RIFF" and data[8:12] == b"WEBP"
    assert struct.unpack_from("<I", data, 4)[0] + 8 == len(data)
    assert data[12:16] == b"VP8 " and data[23:26] == b"\x9d\x01\x2a"
    w, h = struct.unpack_from("<HH", data, 26)
    return w & 0x3fff, h & 0x3fff


def bounds(w, h, iw, ih, progress, low):
    scale = max(w * (1 if low else 1.10) / iw, h / ih)
    bw, bh = iw * scale, ih * scale
    extra = max(0, bw - w)
    travel = 0 if low else min(extra, w * .22)
    left = -extra * .5 + (.5 - progress) * travel
    top = -max(0, bh - h) * .42
    return left, top, left + bw, top + bh


def main():
    source = (SRC / "LevelScenery.kt").read_text()
    mapping = dict(re.findall(r"([A-Z_]+)\(R.drawable.(bg_[a-z]+)\)", source))
    assert len(mapping) == 6
    levels = (SRC / "Levels.kt").read_text()
    assignments = Counter(re.findall(r"\), [0-5], Backdrop\.([A-Z_]+)\)", levels))
    assert sum(assignments.values()) == 30 and set(assignments) == set(mapping)
    groups = re.findall(r"\), [0-5], Backdrop\.([A-Z_]+)\)", levels)
    expected = ["FOREST", "ISLAND", "VILLAGE", "MOUNTAIN", "CITY", "ROOFTOP"]
    assert groups == [name for name in expected for _ in range(5)]
    assert all(assignments[name] == 5 for name in expected)
    sizes = set()
    total = 0
    for name in mapping.values():
        path = ART / (name + ".webp")
        sizes.add(dimensions(path))
        total += path.stat().st_size
    assert sizes == {(764, 336)}
    assert total < 400 * 1024
    print(f"PASS: distribution {dict(assignments)}")
    print(f"PASS: 6 opaque WebP images, {total / 1024:.1f} KiB total; one normal decoded scene <= {764*336*4/1024:.1f} KiB; Low <= {382*168*4/1024:.1f} KiB.")
    cases = 0
    for w, h in [(640, 480), (1280, 720), (1920, 1080), (2160, 1080), (2400, 1080), (2560, 1080), (2800, 1080), (720, 1280)]:
        for low in (False, True):
            iw, ih = (382, 168) if low else (764, 336)
            frames = []
            for i in range(101):
                pos = bounds(w, h, iw, ih, i/100, low)
                l, t, r, b = pos
                assert l < .0001 and t < .0001 and r > w-.0001 and b > h-.0001
                assert abs((r-l)/(b-t) - iw/ih) < .0001
                frames.append(pos)
                cases += 1
            if low:
                assert len(set(frames)) == 1
            else:
                assert all(a[0] >= b[0] for a,b in zip(frames, frames[1:]))
    print(f"PASS: {cases} modeled screen positions, proportionate image coverage, bounded monotonic pan, static Low mode.")


if __name__ == "__main__":
    main()
