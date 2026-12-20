"""Source and lifecycle model for difficulty selection, spare lives and FPS visibility."""
from pathlib import Path
import re
SRC=Path(__file__).resolve().parents[1]/"app/src/main/java/com/mire/bounce"
game=(SRC/"GameView.kt").read_text()
modes=(SRC/"Difficulty.kt").read_text()
art=(SRC/"MenuArt.kt").read_text()
assert re.findall(r'(?m)^    (EASY|NORMAL|HARD|HARDCORE)\("[^"]+", (\d+),',modes)==[
    ("EASY","5"),("NORMAL","3"),("HARD","1"),("HARDCORE","0")]
assert "B_NEW_GAME -> openMenuPage(Screen.DIFFICULTY)" in game
assert "difficulty = Difficulty.MODES[id - B_DIFFICULTY_BASE]" in game
assert "startGame(0)" in game and "lives = difficulty.lives" in game
assert 'B_PLAY -> startGame(unlocked - 1)' in game
assert '.putString("difficulty", difficulty.name)' in game
assert 'Difficulty.restore(prefs.getString("difficulty", null)' in game
assert '.remove("lives")' in game and 'B_LIVES' not in game and 'lifeSetting' not in game
assert 'Screen.LEVELS, Screen.SKINS, Screen.SETTINGS, Screen.DIFFICULTY -> backFromMenuPage()' in game
assert "menuArt.drawDifficulty(c, b.rect, mode, mode == difficulty)" in game
assert "mode.description" in art
death=game[game.index("private fun die()"):game.index("private fun updateRingText()")]
assert re.search(r'if \(lives > 0\) \{\s*lives--\s*state = State.DEAD\s*\} else \{\s*state = State.GAME_OVER',death)
assert 'livesLabels = Array(6) { "×$it" }' in game and "lives.coerceIn(0, livesLabels.lastIndex)" in game
# Spare lives are consumed only when retrying. Thus all four modes differ.
for starting in (5,3,1,0):
    remaining=starting;retries=0;attempts=0
    while True:
        attempts+=1
        if remaining==0:break
        remaining-=1;retries+=1
    assert retries==starting and attempts==starting+1 and remaining==0
print("PASS: New Game difficulty picker, 5/3/1/0 spare lives, first-death Hardcore, nonnegative lives, persisted mode and existing progress.")
assert 'showFps = prefs.getBoolean("show_fps", true)' in game
assert '.putBoolean("show_fps", showFps)' in game
assert 'showFps = !showFps' in game
assert 'if (playing && showFps) fps.recordPostedFrame' in game
assert 'if (!playing || !showFps) fps.reset()' in game
assert re.search(r'if \(showFps\) \{[\s\S]+?fitText\(c, fps.label',game)
print("PASS: FPS toggle controls both HUD visibility and measurement, defaults on, persists.")
print("Independent state and source checks only; APK and device interaction not tested.")
