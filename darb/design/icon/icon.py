#!/usr/bin/env python3
"""«دروب»'s icon, packed into the app's resources (numpy, Pillow, fonttools; and node with Playwright for icon.html):

    python icon.py

- mipmap-*/ic_launcher_{background,foreground}.webp: the two layers from Android 8 on (mipmap-anydpi-v26/ic_launcher.xml);
- mipmap-*/ic_launcher.webp: the button by itself, for Android 7, which knows no layers;
- drawable/ic_launcher_monochrome.xml and drawable/ic_notification.xml: one-colour outlines, for themed icons and the status bar.

And icon.webp beside this file: the icon as a phone with rounded squares shows it, for the README.
"""
import subprocess
import tempfile
from pathlib import Path

import numpy as np
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from PIL import Image

HERE = Path(__file__).resolve().parent
RES = HERE.parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
FONT = TTFont(HERE.parent / "fonts/Alexandria-700.ttf")


def small(picture: Image.Image, side: int) -> Image.Image:
    """[picture] at [side] pixels, its clear parts not darkening its edges."""
    a = np.asarray(picture.convert("RGBA"), np.float32) / 255
    a[..., :3] *= a[..., 3:]
    a = np.stack([np.asarray(Image.fromarray(a[..., i]).resize((side, side), Image.BOX if picture.width % side == 0 else Image.LANCZOS)) for i in range(4)], -1).clip(0, 1)
    a[..., :3] /= np.maximum(a[..., 3:], 1e-4)
    return Image.fromarray((a.clip(0, 1) * 255).round().astype(np.uint8), "RGBA")


def save(picture: Image.Image, folder: str, name: str) -> None:
    (RES / folder).mkdir(exist_ok=True)
    picture.save(RES / folder / f"{name}.webp", quality=95, method=6, exact=False)


def pictures() -> None:
    with tempfile.TemporaryDirectory() as t:
        subprocess.run(["node", HERE / "icon.cjs", t], check=True)
        back, front, whole = (Image.open(Path(t) / f"{n}.png").convert("RGBA") for n in ("back", "front", "whole"))
    # Android 7's icon: the button with the little shadow that has room round it, which ends before the picture does.
    m = front.width // 2
    r = round(front.width * .306)
    button = front.crop((m - r, m - r, m + r, m + r))
    y, x = np.mgrid[0:2 * r, 0:2 * r]
    ends = ((1 - np.hypot(x - r + .5, y - r + .5) / r) / .06).clip(0, 1)
    button.putalpha(Image.fromarray((np.asarray(button.getchannel("A")) * ends).round().astype(np.uint8)))
    for density, k in DENSITIES.items():
        side = round(108 * k)
        save(small(back, side).convert("RGB"), f"mipmap-{density}", "ic_launcher_background")
        save(small(front, side), f"mipmap-{density}", "ic_launcher_foreground")
        save(small(button, round(48 * k)), f"mipmap-{density}", "ic_launcher")
    # The README's picture: the middle 72 of the 108 dp, in the rounded square of many phones.
    side = whole.width * 2 // 3
    shown = whole.crop((side // 4, side // 4, side // 4 + side, side // 4 + side))
    y, x = (np.mgrid[0:side, 0:side] + .5) / side * 2 - 1
    inside = ((1 - (abs(x) ** 5 + abs(y) ** 5) ** .2) * side / 2 + .5).clip(0, 1)
    shown.putalpha(Image.fromarray((inside * 255).round().astype(np.uint8)))
    small(shown, 288).save(HERE / "icon.webp", quality=95, method=6)


def word(text: str, wide: float, x: float, y: float) -> str:
    """The outlines of [text] (letters that don't join), [wide] across, its middle at [x], [y]."""
    glyphs, names, widths = FONT.getGlyphSet(), FONT.getBestCmap(), FONT["hmtx"]
    at, placed = 0, []
    for letter in reversed(text):
        name = names[ord(letter)]
        placed.append((name, at))
        at += widths[name][0]
    box = BoundsPen(glyphs)
    for name, dx in placed:
        glyphs[name].draw(TransformPen(box, (1, 0, 0, 1, dx, 0)))
    x0, y0, x1, y1 = box.bounds
    k = wide / (x1 - x0)
    pen = SVGPathPen(glyphs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
    for name, dx in placed:
        glyphs[name].draw(TransformPen(pen, (k, 0, 0, -k, x + (dx - (x0 + x1) / 2) * k, y + (y0 + y1) / 2 * k)))
    return pen.getCommands()


def ring(x: float, y: float, outer: float, inner: float) -> str:
    def circle(r: float, sweep: int) -> str:
        return f"M{x - r:g},{y:g} A{r:g},{r:g} 0 1,{sweep} {x + r:g},{y:g} A{r:g},{r:g} 0 1,{sweep} {x - r:g},{y:g} Z"
    return circle(outer, 1) + " " + circle(inner, 0)


def pill(x: float, y: float, wide: float, high: float) -> str:
    r = high / 2
    return f"M{x - wide / 2 + r:g},{y - r:g} h{wide - high:g} a{r:g},{r:g} 0 0,1 0,{high:g} h{high - wide:g} a{r:g},{r:g} 0 0,1 0,{-high:g} Z"


def outline(name: str, side: int, says: str, *paths: str) -> None:
    body = "\n".join(f'    <path android:fillColor="#FFFFFFFF"\n        android:pathData="{p}" />' for p in paths)
    (RES / "drawable" / f"{name}.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {says} Drawn by design/icon/icon.py. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{side}dp" android:height="{side}dp"
    android:viewportWidth="{side}" android:viewportHeight="{side}">
{body}
</vector>
""", encoding="utf-8")


if __name__ == "__main__":
    pictures()
    outline("ic_launcher_monochrome", 108, "The start button's outlines, for themed icons, which keep only the shape.",
            ring(54, 54, 30.6, 26.4), word("دروب", 40, 54, 53.4), pill(54, 67.4, 8, 1.9))
    outline("ic_notification", 24, "The start button in the status bar: its rim, and the name's first letter.",
            ring(12, 12, 10.6, 8.6), word("د", 8.4, 11.8, 12))
