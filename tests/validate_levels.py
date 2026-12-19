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
    for name, body, theme in re.findall(r'LevelDef\("([^"]+)", arrayOf\((.*?)\), (\d+)\)', source, flags=re.S):
        rows = [json.loads(line) for line in re.findall(r'"(?:[^"\\]|\\.)*"', body)]
        levels.append((name, rows, int(theme)))
    return levels

def validate(levels):
    assert len(levels) == 30
    assert len({name for name, _, _ in levels}) == len(levels)
    assert len({tuple(rows) for _, rows, _ in levels}) == len(levels)
    for name, rows, theme in levels:
        assert len(rows) == 12 and len(set(map(len, rows))) == 1, name
        assert 0 <= theme <= 5, name
        joined = "".join(rows)
        assert set(joined) <= set(" #/\\=^v~xobCSG"), name
        assert joined.count("S") == joined.count("G") == 1, name
        assert joined.count("C") == 1, name
        for r, row in enumerate(rows):
            for c, tile in enumerate(row):
                if tile in "SbC^G":
                    assert r+1 < len(rows) and rows[r+1][c] in "#=", (name, tile, c, r)
                if tile in "/\\":
                    assert r+1 < len(rows) and rows[r+1][c] == "#", (name, "unsupported ramp", c, r)
    print(f"PASS: {len(levels)} unique, rectangular, supported level layouts.", flush=True)

def main():
    levels = read_levels()
    validate(levels)
    if "--routes" in sys.argv:
        data = str(len(levels)) + "\n" + "".join(name+"\n"+"\n".join(rows)+"\n" for name,rows,_ in levels)
        with tempfile.TemporaryDirectory() as d:
            checker = Path(d) / "route_check"
            subprocess.run(["g++", "-std=c++17", "-O2", str(ROOT/"tests/route_check.cpp"), "-o", str(checker)], check=True)
            args = [str(checker)]
            if "--level" in sys.argv:
                args += [sys.argv[sys.argv.index("--level")+1]]
            subprocess.run(args, input=data, text=True, check=True)

if __name__ == "__main__":
    main()
