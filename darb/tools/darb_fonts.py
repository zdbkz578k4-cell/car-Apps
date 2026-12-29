#!/usr/bin/env python3
"""Makes Darb's four font files from the fonts' own static files (both under the SIL Open Font License 1.1).

    python3 tools/darb_fonts.py <kufi 600> <kufi 800> <overpass 700> <overpass 900>

The letters are untouched. What changes is each file's line: Noto Kufi Arabic leaves room for stacked
vowel marks (1.9 em), which titles don't have, and Compose always gives a text its font's whole
line, so every sign would stand half empty. Overpass is only used for digits: its line is the
digits', with the same room above and below. The names inside the files say they're changed.
"""
import sys
from pathlib import Path

from fontTools.ttLib import TTFont

OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/font"
# file, its weight, family name inside it, ascent and descent in em
FILES = [
    ("darb_kufi_semibold", 600, "Darb Kufi", 1.00, 0.48),
    ("darb_kufi_extrabold", 800, "Darb Kufi", 1.00, 0.48),
    ("darb_overpass_bold", 700, "Darb Digits", 0.84, 0.14),
    ("darb_overpass_black", 900, "Darb Digits", 0.84, 0.14),
]


def main(sources):
    for source, (name, weight, family, ascent, descent) in zip(sources, FILES, strict=True):
        font = TTFont(source)
        if font["OS/2"].usWeightClass != weight:
            sys.exit(f"{source} has weight {font['OS/2'].usWeightClass}, not {weight}")
        em = font["head"].unitsPerEm
        up, down = round(ascent * em), round(descent * em)
        hhea, os2 = font["hhea"], font["OS/2"]
        hhea.ascent, hhea.descent, hhea.lineGap = up, -down, 0
        os2.sTypoAscender, os2.sTypoDescender, os2.sTypoLineGap = up, -down, 0
        style = {600: "SemiBold", 700: "Bold", 800: "ExtraBold", 900: "Black"}[weight]
        names = font["name"]
        for i in (16, 17, 21, 22, 25):
            names.removeNames(nameID=i)
        for i, text in ((1, f"{family} {style}"), (2, "Regular"), (3, f"{family} {style}, for Darb"),
                        (4, f"{family} {style}"), (6, f"{family}-{style}".replace(" ", ""))):
            names.removeNames(nameID=i)
            names.setName(text, i, 3, 1, 0x409)
        font.save(OUT / f"{name}.ttf")
        print(f"{name}.ttf: {ascent + descent:.2f} em a line")


if __name__ == "__main__":
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    main(sys.argv[1:])
