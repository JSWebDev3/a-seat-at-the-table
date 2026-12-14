"""Run several adb_ui steps in one go and save shots for the demo video.

Usage: python video/tools/capture.py "tap Aisha" "shot s2-01-list" "scroll" "text hello" "wait 2" ...
Shots go to video/remotion/public/screens/fresh/.
"""
import os, sys, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "tools"))
import adb_ui

adb_ui.OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "remotion", "public", "screens", "fresh")
for step in sys.argv[1:]:
    cmd, _, arg = step.partition(" ")
    if cmd == "wait":
        time.sleep(float(arg))
    elif cmd == "swipe":  # swipe Y1 Y2 (scroll by a set amount)
        y1, y2 = arg.split()
        adb_ui.adb("shell", "input", "swipe", "540", y1, "540", y2, "400")
        time.sleep(1)
    elif cmd == "texts":
        import re
        print(sorted(set(re.findall(r'(?:text|content-desc)="([^"]+)"', adb_ui.dump()))))
    else:
        sys.argv = ["adb_ui", cmd, arg]
        adb_ui.main()
