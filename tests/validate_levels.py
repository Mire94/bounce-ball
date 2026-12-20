"""Check the actual Kotlin level maps and optionally search with the C++ physics model."""
from pathlib import Path
import json
import re
import subprocess
import tempfile
import sys

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/mire/bounce/Levels.kt"

def read_levels():
    source = SOURCE.read_text(encoding="utf-8")
    levels = []
    for name, body, theme in re.findall(r'LevelDef\("([^"]+)", arrayOf\((.*?)\), (\d+)(?:, Backdrop\.[A-Z_]+)?\)', source, flags=re.S):
        rows = [json.loads(line) for line in re.findall(r'"(?:[^"\\]|\\.)*"', body)]
        levels.append((name, rows, int(theme)))
    return levels

def read_profiles():
    source = (SOURCE.parent / "TunnelProfiles.kt").read_text(encoding="utf-8")
    return re.findall(r'"([0-9A-Za-z]+)"\s*,\s*//', source)

def decode_depth(ch):
    return '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'.index(ch)/4

def read_splits():
    source = (SOURCE.parent / "SplitPassages.kt").read_text()
    return [[tuple(map(int,m)) for m in re.findall(r'SplitPassage\((\d+), (\d+), (\d+), (\d+)\)',line)]
            for line in source.splitlines() if 'listOf(SplitPassage(' in line]

def read_landmarks():
    source=(SOURCE.parent/'LevelDecorData.kt').read_text()
    return [tuple(map(int,m)) for m in re.findall(r'Landmark\((\d+), (\d+)\)',source)]

def route_data(levels):
    return str(len(levels)) + "\n" + "".join(
        name+"\n"+str(len(rows))+"\n"+"\n".join(rows)+"\n"+profile+"\n"+
        str(len(gates))+" "+" ".join(" ".join(map(str,g)) for g in gates)+"\n"+
        " ".join(map(str,landmark))+"\n"
        for (name,rows,_),profile,gates,landmark in zip(levels,read_profiles(),read_splits(),read_landmarks()))

def validate(levels):
    profiles = read_profiles()
    assert len(profiles) == len(levels) == 30
    splits = read_splits()
    assert len(splits)==len(levels)
    passages = 0
    assert len(levels) == 30
    assert len({name for name, _, _ in levels}) == len(levels)
    assert len({tuple(rows) for _, rows, _ in levels}) == len(levels)
    direct_traps = 0
    ring_sum = 0
    max_safe_run = 0
    for i,((name, rows, theme), profile, gates) in enumerate(zip(levels, profiles, splits)):
        depth = [decode_depth(ch) for ch in profile]
        assert len(depth) == len(rows[0])*2+1 and depth[0] == depth[-1] == 0, name
        assert max(depth) > 0 and max(depth) <= 15.25, name
        assert not any(ch == "#" for ch in rows[0]), (name, "legacy top block")
        passages += sum(a == 0 and b > 0 for a,b in zip(depth,depth[1:]))
        assert 17 <= len(rows) <= 22 and len(set(map(len, rows))) == 1, name
        assert 0 <= theme <= 5, name
        assert any(ch in "/\\uUDd" for row in rows for ch in row), (name, "no slopes")
        joined = "".join(rows)
        assert set(joined) <= set(" #/\\uUDd=^va~!xobCSG"), name
        assert joined.count("S") == joined.count("G") == 1, name
        assert joined.count("C") == 1, name
        rings=joined.count('o')
        assert rings==5+i//5 and 5<=rings<=10, (name,rings)
        ring_sum+=rings
        traps = sum(joined.count(ch) for ch in "^va")
        assert traps >= 5, (name, "too few direct traps", traps)
        direct_traps += traps
        obstacle_columns = "".join(
            "1" if any(row[c] in "^va~!x=/\\uUDdb" for row in rows) else "0"
            for c in range(len(rows[0]))
        )
        longest = max(map(len, obstacle_columns.split("1")))
        assert longest <= 24, (name, "long feature-free stretch", longest)
        max_safe_run = max(max_safe_run, longest)
        for r, row in enumerate(rows):
            for c, tile in enumerate(row):
                if tile in "SbC^Ga":
                    assert r+1 < len(rows) and rows[r+1][c] in "#=", (name, tile, c, r)
                if tile == "v":
                    assert r > 0 and (all(d == r for d in depth[2*c:2*c+3]) or rows[r-1][c]=="#"), (name, "unsupported ceiling spike", c, r)
                if tile != " " and tile != "v":
                    # Geometry stays above every interactive marker/floor.
                    assert max(depth[2*c:2*c+3]) <= r + 1e-6, (name, "roof overlaps marker", c, r, tile)
                if tile in "/\\uUDd":
                    assert r+1 < len(rows) and rows[r+1][c] == "#", (name, "unsupported ramp", c, r)
        assert gates
        for left,right,top,floor in gates:
            assert 0<=left<right<=len(rows[0]) and floor-top>=4
            assert all(rows[top][c] in '#UD' and rows[floor][c]=='#' for c in range(left,right))
            assert all(rows[r][(left+right)//2]!='#' for r in range(top+1,floor))
    print(f"PASS: {len(levels)} unique, rectangular, supported level layouts; {passages} continuous ceiling tunnels and {sum(map(len,splits))} real split passages.", flush=True)
    assert ring_sum == 225
    print(f"PASS: {ring_sum} individual rings across all levels, 5–10 per course.", flush=True)
    print(f"PASS: {direct_traps} direct traps; longest feature-free stretch {max_safe_run} tiles.", flush=True)

def main():
    levels = read_levels()
    validate(levels)
    if "--routes" in sys.argv:
        data = route_data(levels)
        with tempfile.TemporaryDirectory() as d:
            checker = Path(d) / "route_check"
            subprocess.run(["g++", "-std=c++17", "-O2", str(ROOT/"tests/route_check.cpp"), "-o", str(checker)], check=True)
            args = [str(checker), "--witnesses", str(ROOT/"tests/route_witnesses.txt")]
            if "--level" in sys.argv:
                args += [sys.argv[sys.argv.index("--level")+1]]
            subprocess.run(args, input=data, text=True, check=True)

if __name__ == "__main__":
    main()
