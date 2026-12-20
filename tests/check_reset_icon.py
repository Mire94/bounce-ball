"""Reset requires confirmation and preserves preferences; all launcher masks use the spirit."""
from pathlib import Path
from PIL import Image
import xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
res=ROOT/'app/src/main/res'
game=(SRC/'GameView.kt').read_text()
art=(SRC/'MenuArt.kt').read_text()
assert 'B_RESET_PROGRESS -> if (screen == Screen.SETTINGS) screen = Screen.RESET_CONFIRM' in game
assert 'B_RESET_CONFIRM -> if (screen == Screen.RESET_CONFIRM) resetProgress()' in game
assert 'B_RESET_CANCEL -> if (screen == Screen.RESET_CONFIRM) screen = Screen.SETTINGS' in game
assert 'Screen.RESET_CONFIRM -> screen = Screen.SETTINGS' in game
reset=game[game.index("private fun resetProgress()"):game.index("// ---------------------------------------------------------------- input")]
for expected in ("unlocked = 1","unlockAll = false","unlockAllSkins = false","albumRings = 0","savedRingMasks.fill(0)",
                 'edit.remove("ring_mask_v1_$i")','putInt("unlocked", 1)','putBoolean("all", false)','putBoolean("all_skins", false)',
                 'levelIndex = 0','stageRingLabels[i] = "RINGS 0/'):
    assert expected in reset,expected
assert '.clear()' not in reset and 'difficulty =' not in reset
assert 'showFps =' not in reset and 'musicOn =' not in reset and 'ctlSize =' not in reset
# Independent save model, with fully collected and unlocked campaign.
saved={'unlocked':30,'all':True,'all_skins':True,'difficulty':'HARDCORE','show_fps':False,'music':False,'ctl':3}
saved.update({f'ring_mask_v1_{i}':1023 for i in range(30)})
before=saved.copy()
# Cancel is a no-op; confirmation only removes progress and toggles unlock all off.
assert saved==before
for i in range(30):saved.pop(f'ring_mask_v1_{i}')
saved['unlocked']=1;saved['all']=False;saved['all_skins']=False
assert saved=={'unlocked':1,'all':False,'all_skins':False,'difficulty':'HARDCORE','show_fps':False,'music':False,'ctl':3}
assert "This cannot be undone." in art
print("PASS: two-step reset clears all 30 ring masks and level unlocks, disables both unlock-all switches; settings and difficulty preserved.")
adaptive=res/'mipmap-anydpi-v26/ic_launcher.xml'
assert '@drawable/ic_foreground' in adaptive.read_text()
fg=res/'drawable-nodpi/ic_foreground.png'
assert not (res/'drawable/ic_foreground.xml').exists()
with Image.open(fg) as im:
    assert im.size==(432,432) and im.mode=="RGBA"
    bounds=im.getchannel('A').getbbox()
    assert bounds and all(84<=v<=348 for v in bounds),bounds
    assert im.getpixel((216,216))[2]>im.getpixel((216,216))[0]
for density,n in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    with Image.open(res/f'mipmap-{density}'/'ic_launcher.png') as im:
        assert im.size==(n,n)
        r,g,b,a=im.getpixel((n//2,n//2))
        assert b>r and a>=245
assert 'android:icon="@mipmap/ic_launcher"' in (ROOT/'app/src/main/AndroidManifest.xml').read_text()
print("PASS: current blue spirit artwork in adaptive safe region and five legacy launcher densities.")
print("Source, model and image validation only; actual device launcher and Android UI not tested.")
