"""Model textured terrain strip batching for both graphics modes."""
from validate_levels import read_levels

terrain = "#/\\"

def runs(rows, y, c0, c1, low):
    def flags(c):
        top = y == 0 or rows[y - 1][c] not in terrain
        bottom = not low and y + 1 < len(rows) and rows[y + 1][c] not in terrain
        return top, bottom
    row = rows[y]
    c = c0
    result = []
    while c <= c1:
        if row[c] != "#":
            c += 1
            continue
        start = c
        top, bottom = flags(c)
        c += 1
        while c <= c1 and row[c] == "#" and flags(c) == (top, bottom):
            c += 1
        left = start == 0 or row[start-1] not in terrain
        right = c == len(row) or row[c] not in terrain
        result.append((start, c, top, bottom, left, right))
    return result

def main():
    viewports = old_ops = low_ops = cache_ops = smooth_ops = 0
    for name, rows, _ in read_levels():
        for c0 in range(len(rows[0])):
            c1 = min(c0 + 19, len(rows[0]) - 1)
            viewports += 1
            for y, row in enumerate(rows):
                expected = [c for c in range(c0, c1 + 1) if row[c] == "#"]
                for low in (True, False):
                    actual = []
                    for a, b, top, bottom, left, right in runs(rows, y, c0, c1, low):
                        actual.extend(range(a, b))
                        assert all(top == (y == 0 or rows[y-1][c] not in terrain) for c in range(a,b)), name
                        if low:
                            assert not bottom
                            low_ops += 1 + int(top)
                        else:
                            assert all(bottom == (y+1 < len(rows) and rows[y+1][c] not in terrain) for c in range(a,b)), name
                            smooth_ops += 1 + sum(map(int, (top,bottom,left,right)))
                    assert actual == expected, (name, y, c0, c1, low)
                for c in expected:
                    exposed = y == 0 or rows[y - 1][c] not in terrain
                    old_ops += 6 + 4 * int(exposed)
                    cache_ops += 1
    assert smooth_ops < cache_ops
    print(f"PASS: {viewports} viewports in both quality modes, no missing/extra solid blocks or incorrectly grouped rims.")
    print(f"Solid ground drawing calls (model only): old brick={old_ops}, previous sprite={cache_ops}, textured Smooth={smooth_ops}, textured Low={low_ops}")
    print("These are modeled draw-call counts, not measured FPS or whole-frame performance.")

if __name__ == "__main__":
    main()
