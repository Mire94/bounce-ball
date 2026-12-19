"""Model the Low-mode terrain batching over every 20-column viewport."""
from validate_levels import read_levels

terrain = "#/\\"

def runs(rows, y, c0, c1):
    def exposed(c):
        return y == 0 or rows[y - 1][c] not in terrain
    row = rows[y]
    c = c0
    result = []
    while c <= c1:
        if row[c] != "#":
            c += 1
            continue
        start = c
        top = exposed(c)
        c += 1
        while c <= c1 and row[c] == "#" and exposed(c) == top:
            c += 1
        result.append((start, c, top))
    return result

def main():
    viewports = old_ops = low_ops = cache_ops = 0
    for name, rows, _ in read_levels():
        for c0 in range(len(rows[0])):
            c1 = min(c0 + 19, len(rows[0]) - 1)
            viewports += 1
            for y, row in enumerate(rows):
                expected = [c for c in range(c0, c1 + 1) if row[c] == "#"]
                actual = []
                for start, end, top in runs(rows, y, c0, c1):
                    actual.extend(range(start, end))
                    assert all(top == (y == 0 or rows[y - 1][c] not in terrain) for c in range(start, end)), name
                    low_ops += 1 + int(top)
                assert actual == expected, (name, y, c0, c1)
                for c in expected:
                    exposed = y == 0 or rows[y - 1][c] not in terrain
                    old_ops += 6 + 4 * int(exposed)
                    cache_ops += 1
    print(f"PASS: {viewports} viewports, no missing/extra solid blocks in the batch model.")
    print(f"Ground drawing calls across viewports (model only): v1.3={old_ops}, cached={cache_ops}, Low={low_ops}")
    print(f"Estimated call reduction for solid ground alone: cached={100*(1-cache_ops/old_ops):.1f}%, Low={100*(1-low_ops/old_ops):.1f}%")
    print("These are modeled draw-call counts, not measured FPS or whole-frame performance.")

if __name__ == "__main__":
    main()
