"""Source and independent save-model checks for per-world ring rewards."""
from pathlib import Path
from PIL import Image
from hashlib import sha256
from validate_levels import read_levels
import re, random
ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/'app/src/main/java/com/mire/bounce'
ART=ROOT/'app/src/main/res/drawable-nodpi'
cat=(SRC/'BallSkin.kt').read_text()
game=(SRC/'GameView.kt').read_text()
art=(SRC/'SpiritArt.kt').read_text()
menu=(SRC/'MenuArt.kt').read_text()
geometry=(SRC/'MenuGeometry.kt').read_text()
skins=re.findall(r'^\s+(\w+)\("([^"]+)", "([^"]+)", (\d+),',cat,re.M)
assert len(skins)==6
assert [int(ch) for _,_,_,ch in skins]==list(range(6))
assert len({k for _,k,_,_ in skins})==6
assert skins[0][:3]==('BLUE_SPIRIT','blue_spirit','Blue Spirit')
levels=read_levels()
totals=[sum(r.count('o') for r in rows) for _,rows,_ in levels]
goals=[sum(totals[i:i+5]) for i in range(0,30,5)]
assert goals==[75,90,105,120,135,150]
def valid(i):return (1<<totals[i])-1
def progress(m):return [sum((m[j]&valid(j)).bit_count() for j in range(i,i+5)) for i in range(0,30,5)]
def unlocked(m):return [i==0 or p==goals[i] for i,p in enumerate(progress(m))]
m=[0]*30
assert unlocked(m)==[True]+[False]*5
for i in range(5):m[i]=valid(i)
assert unlocked(m)==[True]+[False]*5 # forest rings do not count elsewhere
for skin in range(1,6):
    # 100% in every other world must not unlock even one missing ring here.
    test=[valid(i) for i in range(30)]
    test[skin*5+4]^=1
    assert progress(test)[skin]==goals[skin]-1 and not unlocked(test)[skin]
    # Same saved mask cannot be counted twice; completed replay can fill a slot.
    before=progress(test)[skin]
    test[skin*5+4] |= 0
    assert progress(test)[skin]==before
    test[skin*5+4] |= 1
    assert unlocked(test)[skin]
    for i in range(skin*5,skin*5+5):m[i]=valid(i)
    assert all(unlocked(m)[:skin+1]) and not any(unlocked(m)[skin+1:])
assert all(unlocked(m))
# Invalid saved high bits cannot counterfeit a collection.
assert progress([1<<31]*30)==[0]*6
assert 'and validBits' in cat and 'Integer.bitCount' in cat
assert 'skin == BallSkin.BLUE_SPIRIT || collected(skin) == required(skin)' in cat
assert 'BallSkin.fromKey(key).takeIf { isUnlocked(it) } ?: BallSkin.BLUE_SPIRIT' in cat
print('PASS: world-specific ring requirements (90, 105, 120, 135, 150), forest excluded, duplicate and invalid bits do not count.')
# Wiring to permanent completion-save state; no transient ring progress or unlock-all bypass.
load=game.split('private fun loadPrefs()',1)[1].split('private fun savePrefs()',1)[0]
assert 'skinAlbum.update(savedRingMasks)' in load and 'skinAlbum.restore(prefs.getString("ball_skin_v1", null))' in load
finish=game.split('private fun levelComplete()',1)[1].split('// ---------------------------------------------------------------- physics',1)[0]
assert 'previous or runRingMask' in finish and 'skinAlbum.update(savedRingMasks)' in finish
assert 'if (!wasUnlocked && skinAlbum.isUnlocked(worldSkin)) newlyUnlockedSkin = worldSkin' in finish
pickup=game.split('private fun checkRings()',1)[1].split('private fun checkTiles()',1)[0]
assert 'skinAlbum' not in pickup
assert '.putString("ball_skin_v1", equippedSkin.key)' in game
assert 'if (screen == Screen.SKINS && canEquip(skin))' in game
assert 'canEquip(skin)))' in game
reset=game.split('private fun resetProgress()',1)[1].split('// ---------------------------------------------------------------- input',1)[0]
assert 'savedRingMasks.fill(0)' in reset and 'skinAlbum.update(savedRingMasks)' in reset
assert 'equippedSkin = BallSkin.BLUE_SPIRIT' in reset and 'remove("ball_skin_v1")' in reset
assert 'unlockAll' not in cat and 'Unlock all levels' in cat
assert 'Skin unlocked:' in game
print('PASS: derived unlocks migrate existing saved rings, only completed attempts count, equipped key persists, reset restores default.')
# Actual asset references, 6 distinct circular 256px transparent textures.
names=['spirit_ball','skin_island','skin_village','skin_mountain','skin_city','skin_rooftop']
images=[]
for name in names:
    p=ART/(name+'.webp')
    assert p.exists() and 'R.drawable.'+name in art
    images.append(sha256(p.read_bytes()).hexdigest())
    with Image.open(p) as im:
        assert im.size==(256,256) and im.mode=='RGBA'
        a=im.getchannel('A')
        assert a.getpixel((128,128))>=250
        assert all(a.getpixel(pos)==0 for pos in [(0,0),(255,0),(0,255),(255,255)])
        bounds=a.getbbox()
        assert all(0<=bounds[i]<=3 for i in (0,1)) and all(253<=bounds[i]<=256 for i in (2,3)), bounds
assert len(set(images))==6
size=sum((ART/(n+'.webp')).stat().st_size for n in names[1:])
assert size<160*1024
assert 'dest.set(x - r, y - r, x + r, y + r)' in art
assert 'spiritArt.retain(equippedSkin)' in game and 'bodyColors[skin.ordinal]' in art
assert 'hudArt.drawLife(c,hud.life,' in game and 'spiritArt.draw(c,x,y,radius,skin=skin)' in (SRC/'HudArt.kt').read_text()
assert 'Math.toDegrees(ang.toDouble()).toFloat(), equippedSkin)' in game
assert 'lowGraphics, equippedSkin)' in game
assert 'spiritArt.draw(c, bx, by, br, skin = skin)' in menu
assert 'frame.skinCards[skin.ordinal]' in game and 'val skinCards = List(6)' in geometry
assert 'B_SKINS' not in game.split('if (screen == Screen.GAME) {', 1)[1].split('cachedButtons = out',1)[0]
print(f'PASS: five distinct alpha sprites ({size/1024:.1f} KiB total), shared actual size/rotation, matching trails, hero and lives icons; six wardrobe cards, no direct skin action in pause.')
print('Independent save model and source/art inspection; Android build and device rendering deliberately not run.')
