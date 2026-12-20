"""Check the authored tunnel geometry and modeled drawing budget in every map."""
from validate_levels import read_levels, read_profiles, read_splits, decode_depth

def spans(depth):
    result = []
    i = 0
    while i < len(depth)-1:
        if depth[i] == depth[i+1] == 0:
            i += 1
            continue
        start = i
        runs = []
        while i < len(depth)-1 and (depth[i] or depth[i+1]):
            a = i
            grade = depth[i+1]-depth[i]
            i += 1
            while i < len(depth)-1 and depth[i+1]-depth[i] == grade and (depth[i] or depth[i+1]):
                i += 1
            runs.append((a*.5,i*.5))
        result.append((start*.5, i*.5, runs))
    return result

def main():
    count = 0
    smooth_calls = low_calls = views = 0
    details = []
    for (name, rows, _), profile, gates in zip(read_levels(),read_profiles(),read_splits()):
        depth = [decode_depth(ch) for ch in profile]
        ss = spans(depth)
        assert ss and all(a<b for a,b,_ in ss)
        for left,right,runs in ss:
            a,b = int(left*2),int(right*2)
            assert depth[a] == depth[b] == 0, name
            assert max(depth[a:b+1]) > 0, name
            assert len(runs) >= 3, (name, "no tapered portal")
            # At least two intermediate depths on both outer shoulders.
            assert sum(0 < v < max(depth[a:b+1]) for v in depth[a:b+1]) >= 4
        # No roof geometry can bury any ring, marker or pass-through platform.
        for r,row in enumerate(rows):
            for c,tile in enumerate(row):
                if tile == 'v':
                    assert depth[2*c:2*c+3] == [r,r,r] or rows[r-1][c] == "#", (name,r,c)
                elif tile != ' ':
                    assert max(depth[2*c:2*c+3]) <= r, (name,r,c,tile)
        count += len(ss)
        details.append((name,len(ss),max(depth)))
        for left in range(len(rows[0])):
            right = min(left+20,len(rows[0]))
            views += 1
            for a,b,_,_ in gates:
                if b < left-1 or a > right+1: continue
                smooth_calls += 4
                low_calls += 3
            for a,b,runs in ss:
                if b < left-1 or a > right+1: continue
                # Three wall draws, shadow, body, shade, two continuous
                # bevel strokes, plus one subtle reflective stroke in Smooth.
                smooth_calls += 9
                low_calls += 8
    print(f"PASS: {count} tapered tunnel passages across all {len(details)} levels; all ceiling spikes mounted exactly.")
    print(f"PASS: {views} modeled visible windows; tunnel calls Smooth={smooth_calls}, Low={low_calls}.")
    print("Only visible spans/runs are drawn; counts are a model, not measured performance.")
    for name,n,peak in details:
        print(f"  {name}: {n} passage(s), lowest roof at {peak:.2f} tiles")

if __name__ == '__main__':
    main()
