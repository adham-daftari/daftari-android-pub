"""Widen the counter of one measured Amiri 1.002 medial glyph, without moving its exterior or metrics.

Use only the Amiri-Regular bundled with Daftari. Requires fontTools.
Upstream and original copyright: https://github.com/aliftype/amiri/tree/1.002
Modified output remains SIL OFL 1.1. See app/src/main/assets/licenses/Amiri-OFL-1.002.txt.
"""
from pathlib import Path
from fontTools.ttLib import TTFont

base = Path(__file__).resolve().parents[1] / 'app/src/main/res/font'
f = TTFont(base / 'amiri.ttf')
assert f['name'].getDebugName(5) == 'Version 1.002'
assert f['glyf']['glyph04408'].components[0].glyphName == 'glyph01440'
g = f['glyf']['glyph01440']
# This is the existing interior contour, not the stroke or an added glyph.
assert g.endPtsOfContours == [25,31]
assert list(g.coordinates[26:32]) == [(220,168),(162,204),(138,168),(205,130),(262,125),(253,147)]
cx, cy = 205, 159
for i in range(26, 32):
    x, y = g.coordinates[i]
    g.coordinates[i] = round(cx + (x-cx)*1.18), round(cy+(y-cy)*1.30)
for record in f['name'].names:
    replacement = {1:'Daftari Naskh',3:'1.002;Daftari;DaftariNaskh-Regular',4:'Daftari Naskh Regular',6:'DaftariNaskh-Regular'}.get(record.nameID)
    if replacement:
        f['name'].setName(replacement, record.nameID, record.platformID, record.platEncID, record.langID)
f.recalcTimestamp=False
f.save(base / 'daftari_meem.ttf')
