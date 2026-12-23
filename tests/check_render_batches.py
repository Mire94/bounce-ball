"""Estimate bounded visible contour work in both graphics modes."""
from validate_levels import read_levels,read_ground
from design_levels import decode,RATE
views=max_segments=max_spans=0
for (name,rows,_),encoded in zip(read_levels(),read_ground()):
    heights=decode(encoded)
    assert not any(ch in '#/\\uUDd' for row in rows for ch in row)
    for c in range(len(rows[0])):
        views+=1
        sample=heights[max(0,(c-1)*RATE):min(len(heights),(c+21)*RATE+1)]
        valid=[a is not None and b is not None for a,b in zip(sample,sample[1:])]
        max_segments=max(max_segments,sum(valid))
        max_spans=max(max_spans,sum(v and (i==0 or not valid[i-1]) for i,v in enumerate(valid)))
assert max_segments<=22*RATE and max_spans<=5
print(f'PASS: {views} visible windows, max {max_segments} collision-aligned segments and {max_spans} ground paths in a 22-tile window; shared batched rendering for Low/Smooth.')
print('Modeled work, not measured Android FPS.')
