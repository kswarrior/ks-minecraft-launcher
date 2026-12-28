#!/usr/bin/env python3
"""Subset and normalise the bundled Sora/Inter fonts for the KS MCL UI.

The full upstream fonts live in assets/fonts/. The UI only uses Latin copy,
so shipping the full glyph sets would add roughly 600 KB of unused data to
the APK. The upstream files also use style-specific family names (for example
"Inter Medium" / "Sora SemiBold"), so the name tables are normalised here to
let Slint select weights from the "Inter" and "Sora" families.

Requires fontTools (`pip install fonttools`).

Usage:
    python3 tool/subset_fonts.py
"""

from __future__ import annotations

from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "assets" / "fonts"
DST = ROOT / "ui" / "fonts"

# Basic Latin, Latin-1 punctuation/symbols, and a few typographic marks
# used in the launcher copy.
UNICODES = (
    "U+0020-007E,"
    "U+00A0-00FF,"
    "U+2013-2014,"
    "U+2018-201A,"
    "U+201C-201E,"
    "U+2022,U+2026,"
    "U+2192"
)

# source file -> (family, subfamily)
FONTS = {
    "Inter-400.ttf": ("Inter", "Regular"),
    "Inter-500.ttf": ("Inter", "Medium"),
    "Inter-600.ttf": ("Inter", "SemiBold"),
    "Sora-600.ttf": ("Sora", "SemiBold"),
    "Sora-700.ttf": ("Sora", "Bold"),
}


def normalize_names(font: TTFont, family: str, subfamily: str) -> None:
    """Give every weight of a family a consistent name table."""
    full_name = family if subfamily == "Regular" else f"{family} {subfamily}"
    postscript_name = f"{family}-{subfamily}"
    values = {
        1: family,
        2: subfamily,
        4: full_name,
        6: postscript_name,
        16: family,
        17: subfamily,
    }
    name_table = font["name"]
    name_table.names = [n for n in name_table.names if n.nameID not in values]
    for name_id, value in values.items():
        for platform_id, plat_enc_id, lang_id in ((3, 1, 0x409), (1, 0, 0)):
            name_table.setName(value, name_id, platform_id, plat_enc_id, lang_id)


def main() -> None:
    DST.mkdir(parents=True, exist_ok=True)
    for name, (family, subfamily) in sorted(FONTS.items()):
        source = SRC / name
        output = DST / name
        args = [
            str(source),
            f"--output-file={output}",
            f"--unicodes={UNICODES}",
            "--layout-features=*",
            "--name-IDs=*",
            "--name-languages=*",
            "--notdef-outline",
            "--recommended-glyphs",
        ]
        subset.main(args)

        font = TTFont(output)
        normalize_names(font, family, subfamily)
        font.save(output)
        print(f"{name}: {source.stat().st_size} -> {output.stat().st_size} bytes")


if __name__ == "__main__":
    main()
