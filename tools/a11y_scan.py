"""Accessibility scan of the screen that is open on the emulator.

Flags what TalkBack users and people with big fingers trip over:
- tappable things with no label (TalkBack would say only "button")
- tap targets that are too small (see HARD_MIN_DP)

Usage: python tools/a11y_scan.py NAME [-v] [-r]   (NAME is a label; -v lists notes; -r prints what TalkBack reads)
Run it from your home folder or the repo root, not inside build/.
"""
import os, re, subprocess, sys
import xml.etree.ElementTree as ET

ADB = os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe")
MIN_DP = 48
# Material 3 controls (chips, icon buttons) draw smaller but Compose gives them a 48 dp touch area that this
# tree does not show. Anything under 32 dp is a real problem; 32 to 47 dp is listed as a note to check by eye.
HARD_MIN_DP = 32


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True).stdout.decode("utf-8", "replace")


def density():
    m = re.findall(r"(\d+)", adb("shell", "wm", "density"))
    return int(m[-1]) / 160 if m else 2.625


def labels(node):
    """Text a screen reader can use for this node: its own, or its children's (Compose merges them)."""
    own = [node.get("text", ""), node.get("content-desc", "")]
    kids = [n.get("text", "") or n.get("content-desc", "") for n in node.iter()]
    return [t for t in own + kids if t.strip()]


def reading_order(root):
    """What TalkBack stops on, top to bottom: each tappable thing (with its merged label) and loose text."""
    lines = []

    def walk(node, inside_tap):
        tap = node.get("clickable") == "true" or node.get("checkable") == "true"
        if tap and not inside_tap:
            state = ""
            if node.get("checkable") == "true":
                state = ", checked" if node.get("checked") == "true" else ", not checked"
            lines.append(f"[tap] {' / '.join(labels(node))}{state}")
        elif not inside_tap and (node.get("text") or node.get("content-desc")):
            lines.append(f"      {node.get('text') or node.get('content-desc')}")
        for child in node:
            walk(child, inside_tap or tap)

    walk(root, False)
    return lines


def main():
    name = sys.argv[1] if len(sys.argv) > 1 else "screen"
    out = adb("shell", "uiautomator", "dump", "/sdcard/a11y.xml")
    if "dumped" not in out:
        print(f"[{name}] dump failed: {out.strip()}")
        return
    root = ET.fromstring(adb("shell", "cat", "/sdcard/a11y.xml"))
    d = density()
    screen_h = max(int(b) for b in re.findall(r"\]\[\d+,(\d+)\]", ET.tostring(root, encoding="unicode")) or [2400])
    problems, notes, count = [], [], 0
    for node in root.iter("node"):
        if node.get("package") not in (None, "com.seatatthetable.app"):
            continue
        if node.get("clickable") != "true" and node.get("checkable") != "true":
            continue
        count += 1
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "[0,0][0,0]")))
        w, h = (x2 - x1) / d, (y2 - y1) / d
        found = labels(node)
        where = f"at ({x1},{y1})"
        # Skip targets cut off by the screen edge: their real size is bigger and their label may be off screen.
        cut = y1 <= 0 or y2 >= screen_h - 1
        if not found and not cut:
            problems.append(f"NO LABEL {node.get('class', '').split('.')[-1]} {where}")
        if min(w, h) < HARD_MIN_DP and not cut:
            problems.append(f"SMALL {w:.0f}x{h:.0f}dp '{(found or ['?'])[0][:40]}' {where}")
        elif min(w, h) < MIN_DP and not cut:
            notes.append(f"check {w:.0f}x{h:.0f}dp '{(found or ['?'])[0][:40]}' (fine if it is a Material control)")
    print(f"[{name}] {count} tappable, {len(problems)} problem(s)")
    for p in problems:
        print("   " + p)
    if "-r" in sys.argv:
        print("   reading order:")
        for line in reading_order(root):
            print("     " + line[:110])
    if "-v" in sys.argv:
        for n in notes:
            print("   " + n)


if __name__ == "__main__":
    main()
