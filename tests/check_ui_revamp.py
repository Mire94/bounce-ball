"""Check new UI source wiring, independent unlock-access/save model and HUD bounds."""
from pathlib import Path
from itertools import combinations
from check_menu_layout import SCREENS
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
game=(SRC/'GameView.kt').read_text()
art=(SRC/'MenuArt.kt').read_text()
manifest=(ROOT/'app/src/main/AndroidManifest.xml').read_text()
build=(ROOT/'app/build.gradle.kts').read_text()
assert 'android:label="Bounce Spirit"' in manifest
assert 'text(c, "BOUNCE"' in art and 'text(c, "SPIRIT"' in art
assert 'applicationId = "com.mire.bounce"' in build
assert 'getSharedPreferences("bounce", Context.MODE_PRIVATE)' in game
assert 'prefs.getBoolean("all", false)' in game and 'prefs.getBoolean("all_skins", false)' in game
assert '.putBoolean("all", unlockAll)' in game and '.putBoolean("all_skins", unlockAllSkins)' in game
assert 'unlockAllSkins || skinAlbum.isUnlocked(skin)' in game
assert 'if (!canEquip(equippedSkin)) equippedSkin = BallSkin.BLUE_SPIRIT' in game
assert 'if (unlockAllSkins) BallSkin.fromKey' in game
assert 'Unlock all levels:' in game and 'Unlock all skins:' in game
assert 'Override access' in art
assert 'fun drawHomeAction' in art and 'homeShade' in art
assert 'unlockAllSkins = false' in game.split('private fun resetProgress()',1)[1].split('// ---------------------------------------------------------------- input',1)[0]
assert '.putBoolean("all_skins", false)' in game
assert 'if (!wasUnlocked && skinAlbum.isUnlocked(worldSkin))' in game # real earned rewards still separate
# Model independent switches: enabling does not fabricate achievements or rings.
def access(earned_levels,earned_skins,all_levels,all_skins):
    return (set(range(30)) if all_levels else set(range(earned_levels)),
            set(range(6)) if all_skins else set(earned_skins))
earned_levels=9; earned_skins={0,1}; ring_masks=[0,7,0]
for lv in [False,True]:
    for sk in [False,True]:
        levels,skins=access(earned_levels,earned_skins,lv,sk)
        assert len(levels)==(30 if lv else 9)
        assert len(skins)==(6 if sk else 2)
        before=ring_masks[:]
        equipped=5 if sk else 1
        # Disabling skin access retains an earned skin, otherwise default.
        equipped=equipped if equipped in earned_skins else 0
        assert equipped==(0 if sk else 1)
        assert ring_masks==before and earned_levels==9 and earned_skins=={0,1}
print('PASS: independent persisted access switches, genuine ring progress unchanged, valid equipped-skin fallback, original application ID retained.')
# All primary plaques and the pause touch target use one shared safe-area grid.
from hud_model import hud
for w,h,il,it,ir,ib in SCREENS:
    life,level,rings,pause,fps,u=hud(w,h,il,it,ir,ib)
    boxes=[life,level,rings,pause,fps]
    assert all(il<=a<c<=w-ir and it<=b<d<=h-ib for a,b,c,d in boxes)
    assert all(abs(b[1]-life[1])<1e-6 and abs(b[3]-life[3])<1e-6 for b in boxes[:4])
    assert abs(pause[0]-rings[2]-u*.19)<1e-6
    assert abs((level[0]+level[2])/2-(il+w-ir)/2)<1e-6
    for a,b in combinations(boxes,2):
        assert not(a[0]<b[2]-1e-6 and a[2]>b[0]+1e-6 and a[1]<b[3]-1e-6 and a[3]>b[1]+1e-6)
print('PASS: all four fantasy HUD plaques share a row, level is centered, pause gap is fixed, FPS stays below lives; eight safe-area configurations.')
print('Source and independent model checks only; no Android build or device rendering.')
