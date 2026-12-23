"""Bounce Spirit: thirty new journeys, each organized around a landmark.
Each sequence is deliberately authored; the offline compiler freezes its geometry.
V = curved vault (depth:entry:stone-floor:exit); R = linked rounded ridges.
Q/H = bowl/crest; U/D = elevation; P/K = usable deck; J = spring; F = split.
p/h = debris / hanging hazard; ^/v = spikes; a = saw.
"""
BLUEPRINTS = [
# Enchanted Forest: root arches, stream crossings, ancient woods.
 ("Fernroot Crossing", """
  R2:3:2 ..p... G2x Q4:... ..^...p... U4 ...... F3:...p...:board:.... C... D4 G2x H3:.. ..a... U2 ..p...
 """),
 ("The Hollow Oak", """
  H4:... D3 ..p... V3:......:...h....p....:...... G2x ..C.. Q4:.. J3x+2 ..^...p... U3 ..a...
 """),
 ("Moonlit Rootworks", """
  D3 Q5:.. ..p... P8x ..^...p... U4 R3:2:3 C... ..p... F4:..a....p..:steps:.... G2x U4 ..p...
 """),
 ("Lanterns of the Wildwood", """
  U5 ..a... G2x D4 V3:...p..:...v....p....h...:...... ..C.. H4:.. J3x+2 ..p... Q4:.. G2x
 """),
 ("Elderwood Sanctuary", """
  Q5:.. ..p... F5:..a...p..:broken:.... G2x C... H4:.. J3x+2 ..a... D4 T:...h....^....p.... G2x U3
 """),
# Tropical Island: tidal jumps, wrecks, cliffs and grottoes.
 ("Shellstrand Landing", """
  G2w ..p... H3:.. P8w ..a...p... D4 G2w+1 ..C.. Q4:.. J3w+2 ..^...p... U3 P8w ..p...
 """),
 ("Shipwreck Channel", """
  D3 P8w ..p... K9w+3 ..a...p... R4:2:2 ..C.. G3w U3 ..^...p... Q4:.. P8w ..p... D2
 """),
 ("Coralfall Grotto", """
  U3 G2w ..p...^... D4 V3:......:...h....v....p...:...... C... G2w H4:.. J3w+2 ..a...p... P8w ..^...
 """),
 ("Castaway's Arch", """
  H4:.. ..a... K9w+3 ..p...^... D5 F4:..p....^..:steps:.... C... G2w Q4:.. P8w ..p...^... U4
 """),
 ("The Tide King", """
  D4 G2w ..^...p... P8w Q5:.. ..p... C... K9w+3 ..a...p... U4 G2w F4:..a...p..:broken:.... D3 G2w
 """),
# Lantern Village: farms, mills, terraced roads and warm cellars.
 ("Harvest Mill", """
  R3:2:3 ..p... U3 H4:.. G2x ..^...p... F4:..a....p..:board:.... C... D4 J3x+2 ..a...p... Q4:.. G2x
 """),
 ("Old Lantern Cellar", """
  D6 V3:...p..:...h....p....v...:...... U5 ..C.. G2x ..a...p... H4:.. P8x ..p...^... D4 R2:3:2
 """),
 ("Market at Dusk", """
  U4 H3:..p.. G2x ..a...p... Q5:.. ..C.. F4:..p....a..:steps:.... D4 J3x+3 ..^... G2x U3
 """),
 ("Stonewell Hollow", """
  Q4:.. D3 T:...h....p....a....v.... U4 G2x ..p...^...a... C... H3:.. V3:......:...p....v....a...:...... J3x+2
 """),
 ("Windmill Ridge", """
  U5 G2x ..p...^... D3 H4:.. F5:..a...p..:broken:.... C... Q5:.. J3x+3 ..p...^... R3:3:2 G2x ..^...
 """),
# Frozen Mountain: real vertical ascents, alpine drops, ice platforms.
 ("Crystal Ascent", """
  U6 K9x+3 ..p...^... U4 H4:.. G3x ..a...p... C... D5 R3:3:2 G2x ..^...p... J3x+3 U4 ..p...
 """),
 ("White Pine Descent", """
  H5:.. D6 Q5:.. G3x ..p...^...a... C... D4 F5:..p....a..:steps:.... U5 J3x+2 ..^...p... H3:.. G2x
 """),
 ("Glacier Steps", """
  U5 P8x ..p...^... J3x+3 U4 R3:3:3 C... D4 G3x ..a...p... K9x+3 ..p...^... H4:.. G2x ..^...
 """),
 ("Frozen Waterfall", """
  D6 V4:......:...h....p....v...:...... U5 ..a...p... J3x+3 C... D4 Q5:.. G3x ..^...p... P8x ..p...^...
 """),
 ("Crown of Winter", """
  U6 H4:..p.. K9x+3 ..a...p... D5 F5:..p...a...^..:broken:..p... C... U5 G3x ..^...p... Q6:.. J3x+3 ..p...^...
 """),
# Steel City: industrial service routes, molten trenches and rail decks.
 ("Railway Embankment", """
  U4 P8x ..p... D4 F4:..a...p..:steps:..p... C... G2l ..a...p... Q5:.. K9x+3 ..^... D4 G3x ..p...
 """),
 ("Foundry Furnace", """
  Q5:.. G2l ..p... J3l+3 ..a...p... T:...h....p....v....a.... ..C.. D4 P8x ..p...^... U5 G3l H3:.. ..^...
 """),
 ("Pipeworks Underworld", """
  D5 V4:...p..:...h....p....v....a...:...... U5 G3x ..a...p... C... Q4:.. ...... F4:..p...^..:board:.... J3l+2 ..p...
 """),
 ("Cargo Line", """
  H4:..p.. K9x+3 ..^...p... D4 G2l ..a... F5:..p....a..:broken:...p.. C... U5 P8x ..p...^... Q4:.. G3l
 """),
 ("Heart of the Foundry", """
  D4 G2l ..p...^... T:...h....a....p....v.... U4 J3l+3 C... U4 ...... F5:..p...a...^..:steps:..p... G3l ..a...p... D5 Q4:..
 """),
# Skyline: high rises, skybridges, rooftop gardens and dangerous precision.
 ("Wind Garden", """
  U5 P8x ..p...^... R3:3:3 J3x+3 ..a... C... D5 F5:..p...a..:board:..p... K9x+3 ..^...p... G3x H4:..
 """),
 ("Antenna Heights", """
  H5:..p.. K9x+3 ..a...p... U4 G3x ..^...p... Q5:.. C... D4 P8x ..p...^... J3x+3 F4:..a....p..:steps:..^... G3x
 """),
 ("Skyline Observatory", """
  U5 K9x+3 ..p...^... U4 H4:..a.. G3x ..p...^... C... D5 F5:..a...p...^..:broken:..p... U5 P8x ..a...p... J3x+2
 """),
 ("Stormglass Canopy", """
  D5 F5:..p...a...^..:steps:..p... U4 G3x ..a...p... K9x+3 ..p...^... C... V3:...p..:...h....a....v....p...:...... P8x ..^...p... U4 G2x
 """),
 ("The Celestial Spire", """
  U6 J3x+3 ..p...^... H4:.. K9x+3 ..a... D5 F5:..p...a...^..:broken:..p... C... U5 G3x ..^...p... Q5:.. P8x ..a...p... J3x+3 ..p...
 """),
]
