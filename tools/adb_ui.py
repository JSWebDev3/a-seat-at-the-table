"""Tiny adb driver for emulator checks and screenshots.

Usage: python tools/adb_ui.py shot NAME | tap TEXT (=TEXT for an exact match) | text STRING | back | scroll | dump
Run it from your home folder (not inside build/) so adb does not lock build folders.
"""
import os, re, subprocess, sys, time

ADB = os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "screenshots")


def adb(*args, binary=False):
    r = subprocess.run([ADB, *args], capture_output=True)
    return r.stdout if binary else r.stdout.decode("utf-8", "replace")


def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return adb("shell", "cat", "/sdcard/ui.xml")


def tap(text):
    """Tap the first node whose text or content description contains TEXT ("=TEXT" for an exact match)."""
    exact = text.startswith("=")
    text = text.lstrip("=")
    xml = dump()
    for node in re.findall(r'<node [^>]*>', xml):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        labels = re.findall(r'(?:text|content-desc)="([^"]*)"', node)
        label = next((l for l in labels if (l.lower() == text.lower() if exact else text.lower() in l.lower())), None)
        if b and label is not None:
            x1, y1, x2, y2 = map(int, b.groups())
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            print(f"tapped '{label}'")
            time.sleep(1.2)
            return
    print(f"NOT FOUND: {text}")
    print(sorted(set(re.findall(r'text="([^"]+)"', xml))))


def main():
    cmd, arg = sys.argv[1], (sys.argv[2] if len(sys.argv) > 2 else "")
    if cmd == "shot":
        os.makedirs(OUT, exist_ok=True)
        time.sleep(0.8)
        png = adb("exec-out", "screencap", "-p", binary=True)
        path = os.path.join(OUT, arg + ".png")
        open(path, "wb").write(png)
        print(path)
    elif cmd == "tap":
        tap(arg)
    elif cmd == "text":
        adb("shell", "input", "text", arg.replace(" ", "%s"))
    elif cmd == "back":
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)
    elif cmd == "scroll":
        adb("shell", "input", "swipe", "540", "1800", "540", "700", "300")
        time.sleep(1)
    elif cmd == "dump":
        print(sorted(set(re.findall(r'text="([^"]+)"', dump()))))


if __name__ == "__main__":
    main()
