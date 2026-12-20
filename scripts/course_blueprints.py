"""Thirty new courses, arranged as distinct terrain journeys.
Q/H = deep bowl / rounded crest with a short floor or summit; U/D = slope.
p = low debris trap, h = low hanging weight, ^/v = spikes, a = saw.
P/K = long deck over a gap, J = spring jump, G = direct gap, F = alternate route.
"""
BLUEPRINTS = [
 ("Rootline Ravine", """
  D3 Q4:.. U3 ..p... G2x U3 ..^... Q3:.. ..C.. J3x+2 .a... H3:.. G2x ..p... D3 ..^...
 """),
 ("Foxglove Switchback", """
  H4:..^.. D2 G2x ..p... U4 ..a... Q5:.. ..C.. H3:.. G2x ..^... D3 T:...h....p....v....a...
 """),
 ("Bramble Sink", """
  U3 ..^... Q6:... D2 .a... G2x ..p... C... U4 F4:..p....a..:broken:.... H3:.. G2x ..^...
 """),
 ("Cedar Drop", """
  H3:..a.. Q5:.. G2x ..p... U3 ..^... F5:..a...p..:steps:.... ..C.. D3 J3x+3 ..a... Q4:.. ..^...
 """),
 ("Mossvault Trail", """
  D5 T:...p....h....^....v....a... U4 Q4:.. G2x ..a... C... H4:.. J3x+2 ..p... G2x ..^...
 """),
 ("Seabreak Shelf", """
  D3 ..p... G2w P8w ..^... U3 Q4:.. ..C.. K9w+3 ..a... D4 G3w H3:.. ..p...
 """),
 ("Sandstone Sluice", """
  Q5:.. U3 ..p... G2w+1 ..a... H3:.. P8w ..C.. D4 J3w+3 ..^... Q4:.. G2w ..p...
 """),
 ("Saltcut Grotto", """
  D4 T:...p....v....a....h....^... U3 G2w ..a... ..C.. Q5:.. P8w ..p... J3w+2 ..^... D2 G2w
 """),
 ("Breakwater Steps", """
  U5 ..a... K9w+3 ..p... D4 Q4:.. G2w ..^... C... H4:.. P8w ..a... D3 J3w+2 ..p... G2w
 """),
 ("Riptide Escarpment", """
  H4:..p.. G2w ..a... D4 F5:..p....^..:board:.... ..C.. K9w+3 ..^... Q5:.. U4 ..a... P8w ..p...
 """),
 ("Terracotta Terraces", """
  U4 ..p... Q4:.. G2x ..^... H4:..a.. D3 ..C.. U3 F4:..a...p..:steps:.... J3x+2 ..p... G2x D3 ..^...
 """),
 ("Millstone Descent", """
  D5 T:...h....p....a....v....^... U4 ..p... H4:.. C... G2x+1 ..a... Q5:.. J3x+2 ..^... D3 G2x ..p...
 """),
 ("Vineyard Cuttings", """
  H3:.. Q5:...p... U3 G2x ..a... F4:..p...^..:broken:.... C... H4:.. G2x ..p... D4 J3x+3 ..a...
 """),
 ("Cobbled Cellarway", """
  D4 Q3:.. T:...p....h....a....v....^... U4 G2x ..p... C... D3 T:...a....h....p....v....^... U4 J3x+2 ..a...
 """),
 ("Chimney Courtyard", """
  U4 H4:..a.. G2x ..p... Q5:.. F5:..a....p..:board:.... C... D4 ..^... J3x+3 ..p... H3:.. G2x ..a...
 """),
 ("Alpine Switchyard", """
  U5 ..p... H3:.. K9x+3 ..^... Q5:.. U4 ..C.. G3x ..a... D4 H4:..p.. J3x+3 ..^... G2x
 """),
 ("Glacier Punchbowl", """
  D5 Q6:.. ..p... J3x+3 ..a... U4 ..C.. F5:..p....^..:broken:.... H4:.. G3x ..p... D5 G2x ..a...
 """),
 ("Slate Needle Pass", """
  U5 K9x+3 ..p... D4 Q5:.. G2x ..a... C... H5:..^.. P8x ..p... U4 J3x+3 ..a... Q4:.. G3x
 """),
 ("Icicle Gallery", """
  D4 T:...h....^....v....p....h....a... U5 Q5:.. ..C.. G3x ..p... H4:.. D4 T:...p....h....a....v....^... U5 J3x+3
 """),
 ("Whiteout Ridge", """
  H5:..p.. U4 G3x ..a... Q6:.. F5:..p...a...^..:steps:..p... ..C.. K9x+3 ..^... D5 H4:.. G3x ..p... J3x+2 ..a...
 """),
 ("Stormdrain Run", """
  D5 T:...p....h....a....v....p....^... U4 G3x ..p... H3:.. C... Q5:.. D3 T:...h....a....p....v....^... U4 J3x+2 ..a...
 """),
 ("Foundry Switches", """
  Q4:.. G2l ..p... U4 F4:..a....p...^..:steps:..p... C... D4 T:...p....h....a....v....^... U3 J3l+2 ..a... G3l ..p...
 """),
 ("Railcut Junction", """
  H5:..p.. P8x ..a... D4 F5:..p....^..:broken:.... C... U4 K9x+3 ..a... Q5:.. G3x ..p... H4:..^..
 """),
 ("Service Shaft", """
  D5 Q4:.. T:...h....p....v....a....h....^... U4 G3x ..p... ..C.. H4:.. D4 T:...a....h....p....v....^... U4 J3l+2 ..p...
 """),
 ("Boiler Ridge", """
  U4 G2l ..p... Q5:.. J3l+3 ..a... F5:..p...a...^..:board:.... C... D4 T:...h....p....v....a....^... U4 G3l ..p... H3:..
 """),
 ("Windward Catwalk", """
  H5:..p.. G3x+1 ..a... K9x+3 ..p... Q5:.. ..C.. F4:..a...p..:broken:.... D4 P8x ..^... U4 J3x+3 ..p... G3x
 """),
 ("Crane Span", """
  U5 P8x ..p... D4 Q5:.. J3x+3 ..a... C... H4:..p.. F5:..p....a..:steps:..^... K9x+3 ..^... D4 G3x ..p...
 """),
 ("Rainline Traverse", """
  D4 F5:..p...a...^..:board:..p... H4:.. G3x ..a... K9x+3 ..p... C... Q5:.. U4 P8x ..^... D4 J3x+3 ..a... G3x
 """),
 ("Ventstack Drop", """
  H4:..p.. K9x+3 ..a... D5 Q5:.. G3x ..p... C... T:...h....a....v....p....h....^... U5 J3x+3 ..a... P8x ..p...
 """),
 ("Last Light Viaduct", """
  U5 K9x+3 ..p... F5:..p...a...^..:broken:.... D5 G3x ..a... H4:.. C... Q6:.. J3x+3 ..p... D4 T:...h....p....v....a....h....^... U5 P8x ..p... G3x
 """),
]
