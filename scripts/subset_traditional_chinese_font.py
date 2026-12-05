#!/usr/bin/env python3
"""Create a compact Traditional Chinese-only CJK fallback font.

ASCII is intentionally excluded so Android's monospace system fallback remains
responsible for Latin/code glyphs in the terminal and editor.
"""
from pathlib import Path
import sys

from fontTools.subset import Options, Subsetter
from fontTools.ttLib import TTFont

source = Path(sys.argv[1])
destination = Path(sys.argv[2])
destination.parent.mkdir(parents=True, exist_ok=True)

codepoints = {0x3000, *range(0x2E80, 0x2F00), *range(0x3001, 0x3040)}
codepoints.update(range(0x31C0, 0x31F0))
codepoints.update(range(0x3200, 0x3300))
codepoints.update(range(0xFE30, 0xFE50))
codepoints.update(range(0xFF01, 0xFFEF))
codepoints.update(range(0x2190, 0x2200))
codepoints.update(range(0x2200, 0x2300))
codepoints.update(range(0x2500, 0x2580))

# Include the complete Big5/CP950 repertoire used by Traditional Chinese
# documents, including extension mappings where Python provides them.
for lead in range(0x81, 0xFF):
    for trail in range(0x40, 0xFF):
        try:
            decoded = bytes((lead, trail)).decode("cp950")
        except UnicodeDecodeError:
            continue
        codepoints.update(ord(char) for char in decoded)

options = Options()
options.layout_features = ["*"]
options.name_IDs = ["*"]
options.name_legacy = True
options.name_languages = ["*"]
options.notdef_glyph = True
options.notdef_outline = True
options.recommended_glyphs = True
options.hinting = True

font = TTFont(str(source), recalcBBoxes=False, recalcTimestamp=False)
subsetter = Subsetter(options=options)
subsetter.populate(unicodes=codepoints)
subsetter.subset(font)
font.save(str(destination))
if destination.stat().st_size < 1_000_000:
    raise SystemExit(f"Subset font unexpectedly small: {destination.stat().st_size}")
print(f"Subset font: {destination.stat().st_size} bytes; {len(codepoints)} requested codepoints")
