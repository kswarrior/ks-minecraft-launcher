#!/usr/bin/env python3
"""Generates the original KS MCL launcher icon, adaptive icon, and splash art.

Usage:
    python3 tool/generate_brand_assets.py

Requires Pillow. All art is drawn procedurally from the same voxel-cube brand
mark used by the in-app `KsLogo` widget, so every launcher surface stays
consistent without relying on third-party artwork.
"""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageOps

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "android" / "app" / "src" / "main" / "res"
DOCS = ROOT / "docs" / "branding"

Color = tuple[int, int, int]

# Palette shared with lib/core/theme/app_colors.dart.
MINT: Color = (203, 255, 157)
EMERALD: Color = (87, 229, 154)
EMERALD_DEEP: Color = (25, 169, 124)
TEAL: Color = (34, 199, 177)
TILE_TOP: Color = (27, 64, 50)
TILE_BOTTOM: Color = (8, 22, 17)
TILE_HIGHLIGHT: Color = (60, 138, 103)

DENSITIES: dict[str, float] = {
    "mdpi": 1.0,
    "hdpi": 1.5,
    "xhdpi": 2.0,
    "xxhdpi": 3.0,
    "xxxhdpi": 4.0,
}


def _rgba(color: Color, alpha: float = 1.0) -> tuple[int, int, int, int]:
    return (color[0], color[1], color[2], round(max(0.0, min(1.0, alpha)) * 255))


def _lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def _vertical_gradient(
    size: tuple[int, int], top: Color, bottom: Color
) -> Image.Image:
    mask = Image.linear_gradient("L").resize(size, Image.Resampling.BICUBIC)
    return ImageOps.colorize(mask, black=top, white=bottom).convert("RGBA")


def _radial_alpha(size: tuple[int, int], strength: float) -> Image.Image:
    """Returns an inverted radial gradient mask (opaque center, clear edge)."""
    mask = Image.radial_gradient("L").resize(size, Image.Resampling.BICUBIC)
    mask = ImageOps.invert(mask)
    mask = mask.point(lambda value: round(value * strength))
    return mask


def _blend_mask(
    image: Image.Image,
    mask: Image.Image,
    color: Color,
) -> None:
    layer = Image.new("RGBA", image.size, _rgba(color, 0.0))
    layer.putalpha(mask)
    # Tint the solid color while preserving the mask's alpha.
    tint = Image.new("RGBA", image.size, _rgba(color))
    tint.putalpha(mask)
    image.alpha_composite(tint)


def _draw_glow(
    image: Image.Image,
    center: tuple[float, float],
    radius: float,
    color: Color,
    peak_alpha: float,
) -> None:
    diameter = max(2, round(radius * 2))
    mask = _radial_alpha((diameter, diameter), peak_alpha)
    tint = Image.new("RGBA", (diameter, diameter), _rgba(color, 0.0))
    tint.putalpha(mask)
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    layer.alpha_composite(
        tint,
        (round(center[0] - radius), round(center[1] - radius)),
    )
    image.alpha_composite(layer)


def _rounded_mask(
    size: tuple[int, int], radius: float, circle: bool = False
) -> Image.Image:
    mask = Image.new("L", size, 0)
    draw = ImageDraw.Draw(mask)
    if circle:
        draw.ellipse((0, 0, size[0] - 1, size[1] - 1), fill=255)
    else:
        draw.rounded_rectangle(
            (0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255
        )
    return mask


def _gradient_polygon(
    image: Image.Image,
    points: list[tuple[float, float]],
    top: Color,
    bottom: Color,
    opacity: float = 1.0,
) -> None:
    mask = Image.new("L", image.size, 0)
    ImageDraw.Draw(mask).polygon(points, fill=round(255 * opacity))
    gradient = _vertical_gradient(image.size, top, bottom)
    image.alpha_composite(Image.composite(gradient, Image.new("RGBA", image.size, 0), mask))


def _blend_polygon(
    image: Image.Image,
    points: list[tuple[float, float]],
    color: Color,
    alpha: float,
) -> None:
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).polygon(points, fill=_rgba(color, alpha))
    image.alpha_composite(layer)


def _blend_line(
    image: Image.Image,
    points: list[tuple[float, float]],
    color: Color,
    alpha: float,
    width: int,
) -> None:
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).line(
        points, fill=_rgba(color, alpha), width=width, joint="curve"
    )
    image.alpha_composite(layer)


def _cube_points(
    cx: float, cy: float, s: float
) -> dict[str, tuple[float, float]]:
    top = (cx, cy - 0.31 * s)
    right = (cx + 0.27 * s, cy - 0.165 * s)
    middle = (cx, cy - 0.02 * s)
    left = (cx - 0.27 * s, cy - 0.165 * s)
    drop = 0.26 * s
    return {
        "top": top,
        "right": right,
        "middle": middle,
        "left": left,
        "left_bottom": (left[0], left[1] + drop),
        "middle_bottom": (middle[0], middle[1] + drop),
        "right_bottom": (right[0], right[1] + drop),
    }


def _facet(
    origin: tuple[float, float],
    u: tuple[float, float],
    v: tuple[float, float],
    inset: float,
    span: float = 0.16,
) -> list[tuple[float, float]]:
    a = (origin[0] + u[0] * inset + v[0] * inset, origin[1] + u[1] * inset + v[1] * inset)
    b = (
        origin[0] + u[0] * (inset + span) + v[0] * inset,
        origin[1] + u[1] * (inset + span) + v[1] * inset,
    )
    c = (
        origin[0] + u[0] * (inset + span) + v[0] * (inset + span),
        origin[1] + u[1] * (inset + span) + v[1] * (inset + span),
    )
    d = (
        origin[0] + u[0] * inset + v[0] * (inset + span),
        origin[1] + u[1] * inset + v[1] * (inset + span),
    )
    return [a, b, c, d]


def _offset_pair(a: tuple[float, float], b: tuple[float, float]):
    return (b[0] - a[0], b[1] - a[1])


def _draw_cube(
    image: Image.Image,
    cx: float,
    cy: float,
    s: float,
    *,
    monochrome: bool = False,
    shadow: bool = True,
    glow: bool = True,
) -> None:
    points = _cube_points(cx, cy, s)

    if glow and not monochrome:
        _draw_glow(image, (cx, cy + 0.02 * s), s * 0.78, EMERALD, 0.30)

    if shadow and not monochrome:
        shadow_layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
        shadow_draw = ImageDraw.Draw(shadow_layer)
        shadow_draw.ellipse(
            (
                cx - 0.30 * s,
                cy + 0.235 * s,
                cx + 0.30 * s,
                cy + 0.355 * s,
            ),
            fill=(0, 0, 0, 118),
        )
        shadow_layer = shadow_layer.filter(
            ImageFilter.GaussianBlur(radius=max(1.0, s * 0.035))
        )
        image.alpha_composite(shadow_layer)

    top, right, middle, left = (
        points["top"],
        points["right"],
        points["middle"],
        points["left"],
    )
    left_bottom = points["left_bottom"]
    middle_bottom = points["middle_bottom"]
    right_bottom = points["right_bottom"]

    left_face = [left, middle, middle_bottom, left_bottom]
    right_face = [middle, right, right_bottom, middle_bottom]
    top_face = [top, right, middle, left]

    if monochrome:
        for face in (left_face, right_face, top_face):
            _blend_polygon(image, face, (255, 255, 255), 1.0)

        # Negative-space seams and pixel facets keep the mark legible when the
        # system tints it for themed icons.
        seam_width = max(1, round(s * 0.016))
        for a, b in (
            (middle, middle_bottom),
            (left, middle),
            (middle, right),
            (left, left_bottom),
            (middle, middle_bottom),
            (right, right_bottom),
        ):
            _blend_line(image, [a, b], (255, 255, 255), 0.0, seam_width)

        cut = (255, 255, 255)
        # Clear pixels rather than painting white: cutouts show the system
        # background through the tinted silhouette.
        cutout = Image.new("RGBA", image.size, (0, 0, 0, 0))
        cutout_draw = ImageDraw.Draw(cutout)
        for poly in (
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.22),
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.58),
            _facet(middle, _offset_pair(middle, right), _offset_pair(middle, middle_bottom), 0.34),
            _facet(top, _offset_pair(top, right), _offset_pair(top, left), 0.36),
        ):
            cutout_draw.polygon(poly, fill=(0, 0, 0, 0))

        # Redraw only the requested cutout holes by punching out their polygons.
        for poly in (
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.22, 0.14),
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.60, 0.12),
            _facet(middle, _offset_pair(middle, right), _offset_pair(middle, middle_bottom), 0.36, 0.14),
            _facet(top, _offset_pair(top, right), _offset_pair(top, left), 0.36, 0.14),
        ):
            ImageDraw.Draw(image).polygon(poly, fill=(0, 0, 0, 0))

        # Seams need to be punched after the faces are filled too.
        draw = ImageDraw.Draw(image)
        for a, b in (
            (middle, middle_bottom),
            (left, middle),
            (middle, right),
            (left, left_bottom),
            (right, right_bottom),
            (middle, middle_bottom),
        ):
            draw.line([a, b], fill=(0, 0, 0, 0), width=seam_width)
        _ = cut
    else:
        _gradient_polygon(image, left_face, (124, 243, 173), (47, 208, 141))
        _gradient_polygon(image, right_face, (35, 191, 146), (14, 126, 102))
        _gradient_polygon(image, top_face, (236, 255, 208), (185, 250, 140))

        _blend_polygon(
            image,
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.22),
            (255, 255, 255),
            0.16,
        )
        _blend_polygon(
            image,
            _facet(left, _offset_pair(left, middle), _offset_pair(left, left_bottom), 0.58),
            (0, 0, 0),
            0.12,
        )
        _blend_polygon(
            image,
            _facet(middle, _offset_pair(middle, right), _offset_pair(middle, middle_bottom), 0.34),
            (0, 0, 0),
            0.14,
        )
        _blend_polygon(
            image,
            _facet(top, _offset_pair(top, right), _offset_pair(top, left), 0.36),
            (255, 255, 255),
            0.30,
        )

        edge_width = max(1, round(s * 0.012))
        _blend_line(image, [top, right, middle, left, top], (255, 255, 255), 0.30, edge_width)
        _blend_line(image, [left, middle_bottom, right], (255, 255, 255), 0.22, edge_width)
        _blend_line(image, [middle, middle_bottom], (255, 255, 255), 0.24, edge_width)
        _blend_line(image, [left, left_bottom, middle_bottom], (255, 255, 255), 0.22, edge_width)
        _blend_line(image, [right, right_bottom, middle_bottom], (255, 255, 255), 0.22, edge_width)

        _draw_sparkle(
            image,
            (cx + 0.32 * s, cy - 0.32 * s),
            s * 0.075,
            color=(255, 255, 255, 238),
            glow_color=EMERALD,
        )


def _draw_sparkle(
    image: Image.Image,
    center: tuple[float, float],
    radius: float,
    *,
    color: tuple[int, int, int, int],
    glow_color: Color | None = None,
) -> None:
    if glow_color is not None:
        _draw_glow(image, center, radius * 2.6, glow_color, 0.34)
    waist = radius * 0.18
    points = [
        (center[0], center[1] - radius),
        (center[0] + waist, center[1] - waist),
        (center[0] + radius, center[1]),
        (center[0] + waist, center[1] + waist),
        (center[0], center[1] + radius),
        (center[0] - waist, center[1] + waist),
        (center[0] - radius, center[1]),
        (center[0] - waist, center[1] - waist),
    ]
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).polygon(points, fill=color)
    image.alpha_composite(layer)


def _draw_tile(
    image: Image.Image,
    box: tuple[float, float, float, float],
    radius: float,
    *,
    circle: bool = False,
    glow: bool = False,
) -> None:
    """Paints the rounded obsidian-green brand tile inside ``box``."""
    x0, y0, x1, y1 = (round(value) for value in box)
    width, height = x1 - x0, y1 - y0
    size = (width, height)
    mask = _rounded_mask(size, radius, circle=circle)

    tile = _vertical_gradient(size, TILE_TOP, TILE_BOTTOM)

    # Top-left radial sheen for a glassy, premium feel.
    sheen = Image.new("RGBA", size, (0, 0, 0, 0))
    diameter = round(width * 1.45)
    glow_mask = _radial_alpha((diameter, diameter), 0.55)
    tint = Image.new("RGBA", (diameter, diameter), _rgba(TILE_HIGHLIGHT, 0.0))
    tint.putalpha(glow_mask)
    sheen.alpha_composite(tint, (round(width * 0.08 - diameter / 2 + width * 0.28), round(height * 0.08 - diameter / 2 + height * 0.18)))
    tile.alpha_composite(Image.composite(sheen, Image.new("RGBA", size, (0, 0, 0, 0)), mask))

    if glow:
        _draw_glow(tile, (width * 0.5, height * 0.54), width * 0.5, EMERALD, 0.10)

    tile.putalpha(mask)
    image.alpha_composite(tile, (x0, y0))

    # Crisp inner border.
    border = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(border)
    border_width = max(1, round(width * 0.018))
    if circle:
        draw.ellipse(box, outline=_rgba((255, 255, 255), 0.16), width=border_width)
    else:
        draw.rounded_rectangle(
            box, radius=radius, outline=_rgba((255, 255, 255), 0.16), width=border_width
        )
    image.alpha_composite(border)

    cx = (x0 + x1) / 2
    cy = (y0 + y1) / 2
    tile_size = width if circle else width * 0.92
    _draw_cube(image, cx * 0.98 + width * 0.01, cy, tile_size, shadow=True, glow=False)


def _finalize(image: Image.Image, size: tuple[int, int]) -> Image.Image:
    return image.resize(size, Image.Resampling.LANCZOS)


def render_legacy_icon(px: int, *, round_icon: bool = False, ss: int = 4) -> Image.Image:
    full = px * ss
    image = Image.new("RGBA", (full, full), (0, 0, 0, 0))
    if round_icon:
        box = (0, 0, full - 1, full - 1)
        _draw_tile(image, box, full / 2, circle=True)
    else:
        _draw_tile(image, (0, 0, full - 1, full - 1), full * 0.235)
    return _finalize(image, (px, px))


def render_adaptive_foreground(px: int, ss: int = 3) -> Image.Image:
    full = px * ss
    image = Image.new("RGBA", (full, full), (0, 0, 0, 0))
    # Keep the whole mark inside the adaptive icon's circular safe zone
    # (66dp of the 108dp canvas). The cube is shifted slightly left to balance
    # the sparkle on the right.
    s = full * 0.80
    cx = full * 0.5 - full * 0.03
    cy = full * 0.5
    _draw_cube(image, cx, cy, s, shadow=True, glow=True)
    return _finalize(image, (px, px))


def render_adaptive_monochrome(px: int, ss: int = 3) -> Image.Image:
    full = px * ss
    image = Image.new("RGBA", (full, full), (0, 0, 0, 0))
    s = full * 0.80
    cx = full * 0.5 - full * 0.03
    cy = full * 0.5
    _draw_cube(image, cx, cy, s, monochrome=True, shadow=False, glow=False)
    _draw_sparkle(
        image,
        (cx + 0.32 * s, cy - 0.32 * s),
        s * 0.075,
        color=(255, 255, 255, 255),
    )
    return _finalize(image, (px, px))


def render_splash_logo(px: int, ss: int = 3) -> Image.Image:
    """288dp Android splash canvas with the brand tile kept inside the mask."""
    full = px * ss
    image = Image.new("RGBA", (full, full), (0, 0, 0, 0))
    center = full / 2
    _draw_glow(image, (center, center), full * 0.42, EMERALD, 0.20)
    # 136dp tile within the 192dp visible circle.
    tile_side = full * (136 / 288)
    half = tile_side / 2
    box = (center - half, center - half, center + half, center + half)
    _draw_tile(image, box, tile_side * 0.27)
    return _finalize(image, (px, px))


def render_branding_icon(px: int = 512, ss: int = 2) -> Image.Image:
    full = px * ss
    image = Image.new("RGBA", (full, full), (0, 0, 0, 0))
    _draw_tile(image, (0, 0, full - 1, full - 1), full * 0.235)
    return _finalize(image, (px, px))


ADAPTIVE_XML = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
"""

BACKGROUND_XML = """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android"
    android:shape="rectangle">
    <gradient
        android:angle="315"
        android:endColor="#06110D"
        android:startColor="#163A2D"
        android:type="linear" />
</shape>
"""


def main() -> None:
    for density, scale in DENSITIES.items():
        mipmap = RES / f"mipmap-{density}"
        mipmap.mkdir(parents=True, exist_ok=True)
        legacy_px = round(48 * scale)
        render_legacy_icon(legacy_px).save(mipmap / "ic_launcher.png")
        render_legacy_icon(legacy_px, round_icon=True).save(
            mipmap / "ic_launcher_round.png"
        )

        adaptive_px = round(108 * scale)
        render_adaptive_foreground(adaptive_px).save(
            mipmap / "ic_launcher_foreground.png"
        )
        render_adaptive_monochrome(adaptive_px).save(
            mipmap / "ic_launcher_monochrome.png"
        )

        drawable = RES / f"drawable-{density}"
        drawable.mkdir(parents=True, exist_ok=True)
        render_splash_logo(round(288 * scale)).save(drawable / "splash_logo.png")

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    (anydpi / "ic_launcher.xml").write_text(ADAPTIVE_XML, encoding="utf-8")
    (anydpi / "ic_launcher_round.xml").write_text(ADAPTIVE_XML, encoding="utf-8")
    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    (RES / "drawable" / "ic_launcher_background.xml").write_text(
        BACKGROUND_XML, encoding="utf-8"
    )

    DOCS.mkdir(parents=True, exist_ok=True)
    render_branding_icon(512).save(DOCS / "app_icon_512.png")
    print("Generated launcher icons, adaptive icons, and splash assets.")


if __name__ == "__main__":
    main()
