#!/usr/bin/env python3
"""Subset the bundled Sora/Inter fonts for the KS MCL UI.

The full upstream fonts live in assets/fonts/. The UI only uses Latin
copy, so shipping the full glyph sets would add roughly 600 KB of unused
data to the APK. Requires fontTools (`pip install fonttools`).

Usage:
    python3 tool/subset_fonts.py
"""

from __future__ import annotations

from pathlib import Path

from fontTools import subset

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

WEIGHTS = {
    "Inter-400.ttf",
    "Inter-500.ttf",
    "Inter-600.ttf",
    "Sora-600.ttf",
    "Sora-700.ttf",
}


def main() -> None:
    DST.mkdir(parents=True, exist_ok=True)
    for name in sorted(WEIGHTS):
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
        print(f"{name}: {source.stat().st_size} -> {output.stat().st_size} bytes")


if __name__ == "__main__":
    main()
