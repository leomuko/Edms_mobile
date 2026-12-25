#!/usr/bin/env python3
"""Generates core/designsystem EdmsIcons.kt from the official Lucide SVGs (ISC licence).

Usage: scripts/generate-icons.py
Edit ICONS to add one. Names are Lucide's. Arrows and chevrons listed in MIRRORED flip in right-to-left layouts.
Shapes are converted to path data, so the output needs no resource files and works on every target.
"""
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = "https://raw.githubusercontent.com/lucide-icons/lucide/main/icons/"
OUT = Path(__file__).resolve().parent.parent / "core/designsystem/src/commonMain/kotlin/com/edmsplus/mobile/core/designsystem/icons/EdmsIcons.kt"

ICONS = """
house folder inbox briefcase ellipsis ellipsis-vertical
arrow-left arrow-right arrow-up arrow-down arrow-up-down arrow-up-right arrow-down-left
chevron-left chevron-right chevron-down chevron-up chevrons-up-down
x check check-check plus minus search list-filter sliders-horizontal layout-grid list refresh-cw
copy share-2 download upload trash pencil square-pen folder-input folder-plus folder-open folder-up
info link external-link eye eye-off send paperclip camera image image-plus scan-line qr-code
calendar calendar-days calendar-plus clock timer rotate-ccw-clock hourglass
bell bell-off bell-ring user users user-plus user-round building mail mail-open
message-square message-circle face-slightly-smiling reply forward at-sign phone video
file file-text file-spreadsheet file-image file-archive file-check file-up files file-pen presentation
notebook-text megaphone workflow list-checks square-check clipboard-list clipboard-check layout-dashboard
circle circle-check circle-x circle-exclamation-point circle-question-mark triangle-exclamation-point ban
lock lock-open shield-check shield-exclamation-point fingerprint-pattern key-round smartphone monitor laptop globe wifi-off cloud-off
settings sun moon palette languages log-out log-in undo-2 redo-2 rotate-ccw
bot sparkles flag star tag map-pin pin plane layers grip-vertical pen-line signature eraser stamp
zoom-in zoom-out maximize badge-check save archive repeat
""".split()

MIRRORED = {
    "arrow-left", "arrow-right", "chevron-left", "chevron-right", "arrow-up-right", "arrow-down-left",
    "reply", "forward", "log-out", "log-in", "undo-2", "redo-2", "send", "list",
}


def num(v, default=0.0):
    return float(v) if v is not None else default


def fmt(x):
    s = f"{x:.4f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


def shape_to_path(el):
    tag = el.tag.split("}")[1]
    a = el.attrib
    if tag == "path":
        return a["d"]
    if tag == "circle":
        cx, cy, r = num(a.get("cx")), num(a.get("cy")), num(a["r"])
        return f"M{fmt(cx - r)} {fmt(cy)}a{fmt(r)} {fmt(r)} 0 1 0 {fmt(2 * r)} 0a{fmt(r)} {fmt(r)} 0 1 0 {fmt(-2 * r)} 0"
    if tag == "ellipse":
        cx, cy, rx, ry = num(a.get("cx")), num(a.get("cy")), num(a["rx"]), num(a["ry"])
        return f"M{fmt(cx - rx)} {fmt(cy)}a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(2 * rx)} 0a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(-2 * rx)} 0"
    if tag == "line":
        return f"M{a['x1']} {a['y1']}L{a['x2']} {a['y2']}"
    if tag in ("polyline", "polygon"):
        pts = re.split(r"[\s,]+", a["points"].strip())
        pairs = [f"{pts[i]} {pts[i + 1]}" for i in range(0, len(pts), 2)]
        return "M" + "L".join(pairs) + ("Z" if tag == "polygon" else "")
    if tag == "rect":
        x, y, w, h = num(a.get("x")), num(a.get("y")), num(a["width"]), num(a["height"])
        rx = num(a.get("rx"), num(a.get("ry")))
        ry = num(a.get("ry"), rx)
        if rx == 0:
            return f"M{fmt(x)} {fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}Z"
        return (f"M{fmt(x + rx)} {fmt(y)}h{fmt(w - 2 * rx)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(ry)}"
                f"v{fmt(h - 2 * ry)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(ry)}h{fmt(-(w - 2 * rx))}"
                f"a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(-ry)}v{fmt(-(h - 2 * ry))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(-ry)}Z")
    raise ValueError(f"unsupported element {tag}")


KOTLIN_NAMES = {
    "circle-exclamation-point": "CircleAlert", "triangle-exclamation-point": "TriangleAlert",
    "circle-question-mark": "CircleHelp", "face-slightly-smiling": "Smile", "rotate-ccw-clock": "History",
    "fingerprint-pattern": "Fingerprint", "shield-exclamation-point": "ShieldAlert",
}


def pascal(name):
    if name in KOTLIN_NAMES:
        return KOTLIN_NAMES[name]
    return "".join(p.capitalize() for p in name.split("-"))


def main():
    lines = []
    names = []
    missing = []
    for name in sorted(set(ICONS)):
        try:
            svg = urllib.request.urlopen(BASE + name + ".svg", timeout=30).read()
        except Exception:
            missing.append(name)
            continue
        root = ET.fromstring(svg)
        paths = [shape_to_path(e) for e in root if e.tag.split("}")[1] in
                 ("path", "circle", "ellipse", "line", "polyline", "polygon", "rect")]
        args = ", ".join(f'"{p}"' for p in paths)
        mirror = "true" if name in MIRRORED else "false"
        lines.append(f'    val {pascal(name)}: ImageVector by lazy {{ lucide("{name}", {mirror}, {args}) }}')
        names.append(pascal(name))
    if missing:
        sys.exit("not found in Lucide: " + ", ".join(missing))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(
        "// Generated by scripts/generate-icons.py from Lucide (ISC licence, see licenses/LICENSE-Lucide.txt). Do not edit.\n"
        "package com.edmsplus.mobile.core.designsystem.icons\n\n"
        "import androidx.compose.ui.graphics.vector.ImageVector\n\n"
        "/** Lucide outline icons. Tint them with `Icon`; arrows and chevrons mirror in right-to-left layouts. */\n"
        "object EdmsIcons {\n" + "\n".join(lines) + "\n\n    /** Every icon with its name, for the component catalog. */\n    val all: List<Pair<String, ImageVector>> by lazy {\n        listOf(\n" + "\n".join(f'            "{n}" to {n},' for n in names) + "\n        )\n    }\n}\n"
    )
    print(f"wrote {len(lines)} icons to {OUT}")


main()
