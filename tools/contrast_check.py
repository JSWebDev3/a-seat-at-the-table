"""WCAG contrast check for the app's light and dark colour schemes.

Reads the colours from Theme.kt and checks every text/background pair the screens use.
Text needs 4.5:1 (WCAG AA). Icons and outlines need 3:1.
Usage: python tools/contrast_check.py
"""
import os, re, sys

THEME = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "java", "com", "seatatthetable", "app",
                     "core", "ui", "theme", "Theme.kt")

# Material 3 defaults the theme does not override (error roles).
DEFAULTS = {
    "light": {"error": "B3261E", "onError": "FFFFFF", "errorContainer": "F9DEDC", "onErrorContainer": "8C1D18"},
    "dark": {"error": "F2B8B5", "onError": "601410", "errorContainer": "8C1D18", "onErrorContainer": "F9DEDC"},
}

# (foreground, background, minimum ratio, where it is used)
PAIRS = [
    ("onPrimary", "primary", 4.5, "filled buttons, selected toggle"),
    ("onPrimaryContainer", "primaryContainer", 4.5, "FAB, selected role card"),
    ("onSecondary", "secondary", 4.5, "secondary buttons"),
    ("onSecondaryContainer", "secondaryContainer", 4.5, "seats-left pill, selected chips, nav indicator"),
    ("onTertiary", "tertiary", 4.5, "tertiary buttons"),
    ("onTertiaryContainer", "tertiaryContainer", 4.5, "banners, Open pill"),
    ("onError", "error", 4.5, "Call 911 button"),
    ("onErrorContainer", "errorContainer", 4.5, "emergency card, removed pill"),
    ("onSurface", "surface", 4.5, "body text"),
    ("onSurface", "surfaceContainerLowest", 4.5, "text on cards"),
    ("onSurface", "surfaceContainerHigh", 4.5, "text in dialogs"),
    ("onSurfaceVariant", "surface", 4.5, "secondary text"),
    ("onSurfaceVariant", "surfaceContainerLowest", 4.5, "secondary text on cards"),
    ("onSurfaceVariant", "surfaceContainerHigh", 4.5, "secondary text in dialogs"),
    ("onSurfaceVariant", "surfaceVariant", 4.5, "plain pills"),
    ("primary", "surface", 4.5, "text buttons and links"),
    ("primary", "surfaceContainerLowest", 4.5, "text buttons on cards"),
    ("primary", "surfaceContainerHigh", 4.5, "dialog buttons"),
    ("error", "surfaceContainerHigh", 4.5, "'call 911 first' line in dialogs"),
    ("secondary", "surfaceContainerLowest", 3.0, "check icons"),
    ("secondary", "surfaceContainer", 4.5, "selected bottom bar label (text)"),
    ("secondary", "surface", 4.5, "selected navigation rail label (text)"),
]


def parse(src, name):
    block = re.search(name + r"\s*=\s*\w+ColorScheme\((.*?)\n\)", src, re.S).group(1)
    colors = {k: v[-6:] for k, v in re.findall(r"(\w+)\s*=\s*Color\(0x([0-9A-Fa-f]{8})\)", block)}
    colors.update({k: "FFFFFF" for k in re.findall(r"(\w+)\s*=\s*Color\.White", block)})
    colors.update({k: "000000" for k in re.findall(r"(\w+)\s*=\s*Color\.Black", block)})
    return colors


def lum(hex6):
    def ch(c):
        c = c / 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (int(hex6[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)


def ratio(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def main():
    src = open(THEME, encoding="utf-8").read()
    failed = 0
    for mode, name in (("light", "LightColors"), ("dark", "DarkColors")):
        colors = {**DEFAULTS[mode], **parse(src, name)}
        print(f"{mode} theme")
        for fg, bg, need, where in PAIRS:
            r = ratio(colors[fg], colors[bg])
            ok = r >= need
            failed += not ok
            print(f"  {'ok  ' if ok else 'FAIL'} {r:5.2f}:1 (needs {need}) {fg} on {bg}  [{where}]")
    print("All pairs pass." if not failed else f"{failed} pair(s) fail.")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
