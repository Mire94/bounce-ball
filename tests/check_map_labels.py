"""Prop rendering must never add text labels to the game world."""
from pathlib import Path
from validate_levels import read_levels, read_landmarks

SRC = Path(__file__).resolve().parents[1] / 'app/src/main/java/com/mire/bounce'
decor = (SRC / 'LevelDecor.kt').read_text()
game = (SRC / 'GameView.kt').read_text()
assert len(read_levels()) == len(read_landmarks()) == 30
for name in ('Soft moss', 'Sea breeze', 'Grippy stone', 'Slippery ice',
             'Moving belt', 'Updraft'):
    assert name not in decor
assert 'drawText(' not in decor and 'measureText(' not in decor
assert 'c.drawBitmap(art, src, dst, bitmapPaint)' in decor
assert 'decor.draw(c, ts' in game and 'decor.drawLandmark(c, ts' in game
assert 'LANDMARKS[levelIndex].contains(' in game
assert 'hudArt.drawRings(c,hud.rings,ringCountText,rings,ringTotal)' in game and 'fps.label' in game
print('PASS: all 30 levels use label-free prop rendering; scenery, terrain effects, HUD and FPS remain.')
