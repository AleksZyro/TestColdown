"""Smoke-test one fictional exam on the workflow's disposable Android emulator."""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.andrin.examcountdown"
TITLE = "CIProbeMathe"
DUMP = "/sdcard/testcoldown-ci-window.xml"


def adb(*args, timeout=25):
    return subprocess.check_output(["adb", *args], text=True, timeout=timeout)


def tree():
    adb("shell", "uiautomator", "dump", DUMP)
    return ET.fromstring(adb("shell", "cat", DUMP))


def text_node(root, text):
    for node in root.iter("node"):
        if node.get("enabled", "true") != "true":
            continue
        if text in (node.get("text"), node.get("content-desc")):
            return node
    return None


def wait_for(get, description, seconds=35):
    end = time.monotonic() + seconds
    last = None
    last_error = None
    while time.monotonic() < end:
        try:
            last = tree()
            result = get(last)
            if result is not None:
                return result
        except (subprocess.SubprocessError, ET.ParseError) as error:
            # Android may be changing windows or starting the accessibility tree.
            last_error = error
        time.sleep(0.5)
    if last is not None:
        labels = {v for n in last.iter("node") for v in (n.get("text"), n.get("content-desc")) if v}
        print(f"Visible labels on the disposable emulator: {sorted(labels)}", flush=True)
    elif last_error is not None:
        print(f"Failed to read the window: {last_error}", flush=True)
    raise RuntimeError(f"Timed out waiting for {description}")


def tap(node):
    points = re.findall(r"\d+", node.get("bounds", ""))
    if len(points) != 4:
        raise RuntimeError("The Android control has no visible bounds")
    x0, y0, x1, y1 = map(int, points)
    if x1 <= x0 or y1 <= y0:
        raise RuntimeError("The Android control has empty bounds")
    adb("shell", "input", "tap", str((x0 + x1) // 2), str((y0 + y1) // 2))


def open_add_dialog():
    # First app launch can show the onboarding and release notes dialogs.
    def next_step(root):
        for label in ("Verstanden", "Später", "Neue Prüfung"):
            node = text_node(root, label)
            if node is not None:
                return label, node
        return None

    for _ in range(5):
        label, node = wait_for(next_step, "onboarding dismissal or the exam tab")
        if label == "Neue Prüfung":
            tap(node)
            return
        tap(node)
    raise RuntimeError("Could not reach the exam tab after dismissing first-run dialogs")


def visible_exam_input(root):
    fields = [n for n in root.iter("node") if n.get("class") == "android.widget.EditText"]
    # The add dialog shows subject, title and room, in that order.
    if len(fields) != 3 or not any(n.get("text") == "Speichern" for n in root.iter("node")):
        return None
    return fields[1]


def restart():
    adb("shell", "am", "force-stop", PKG)
    launch = adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity", timeout=45)
    if "Status: ok" not in launch.splitlines():
        raise RuntimeError("Android did not restart the app")


def screenshot(path):
    with path.open("wb") as png:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=png, check=True, timeout=20)


def visible_bounds(node):
    points = tuple(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    if len(points) == 4 and points[2] > points[0] and points[3] > points[1]:
        return points
    return None


def large_text_overview(root):
    exam = text_node(root, TITLE)
    add = text_node(root, "Neue Prüfung")
    if exam is None or add is None:
        return None
    boxes = [visible_bounds(node) for node in (exam, add)]
    if any(box is None for box in boxes):
        return None
    (ex0, ey0, ex1, ey1), (ax0, ay0, ax1, ay1) = boxes
    if ex0 < ax1 and ax0 < ex1 and ey0 < ay1 and ay0 < ey1:
        return None
    return add


def scroll_to_large_text_overview(root):
    add = large_text_overview(root)
    if add is not None or text_node(root, TITLE) is not None:
        return add

    # At 200% font scale the search and filter controls may take up the first
    # viewport. Scroll only within the app's visible list and re-read the tree.
    viewports = [
        box for node in root.iter("node")
        if node.get("package") == PKG and node.get("scrollable") == "true"
        if (box := visible_bounds(node)) is not None
    ]
    if viewports:
        x0, y0, x1, y1 = max(viewports, key=lambda box: (box[2] - box[0]) * (box[3] - box[1]))
        x = str((x0 + x1) // 2)
        height = y1 - y0
        adb("shell", "input", "swipe", x, str(y0 + height * 4 // 5),
            x, str(y0 + height // 4), "350")
    return None


def main():
    output = Path(sys.argv[1])
    output.mkdir(parents=True, exist_ok=True)
    open_add_dialog()
    tap(wait_for(visible_exam_input, "the three add-exam fields"))
    adb("shell", "input", "text", TITLE)
    wait_for(lambda x: text_node(x, TITLE), "the typed fictional exam title")
    # On the pinned portrait emulator the IME covers the bottom of the dialog.
    # Accessibility can still report the obscured Save button's previous bounds.
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(wait_for(lambda x: text_node(x, "Speichern"), "the enabled Save action after closing the keyboard"))
    wait_for(lambda x: text_node(x, TITLE), "the fictional exam after saving")
    time.sleep(1)

    restart()
    wait_for(lambda x: text_node(x, TITLE), "the saved exam after restarting the app")
    screenshot(output / "testcoldown-offline-exam.png")
    print("Created a fictional exam offline and found it after a full app restart.")

    # This setting is scoped to the disposable API 34 emulator, not a personal device.
    adb("shell", "settings", "put", "system", "font_scale", "2.0")
    if adb("shell", "settings", "get", "system", "font_scale").strip() != "2.0":
        raise RuntimeError("The emulator did not accept the maximum text size")
    restart()
    add = wait_for(scroll_to_large_text_overview, "the saved exam and a usable Add action at maximum text size")
    screenshot(output / "testcoldown-max-text.png")
    tap(add)
    wait_for(
        lambda root: next((n for n in root.iter("node") if n.get("class") == "android.widget.EditText"), None),
        "an editable field in the Add dialog at maximum text size",
    )
    screenshot(output / "testcoldown-max-text-editor.png")
    print("Verified the same offline exam and opened the Add editor at Android 14's 200% text setting.")


if __name__ == "__main__":
    try:
        main()
    except Exception:
        output = Path(sys.argv[1])
        output.mkdir(parents=True, exist_ok=True)
        try:
            with (output / "failure-only.png").open("wb") as png:
                subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=png, check=True, timeout=15)
        except (OSError, subprocess.SubprocessError):
            pass
        raise
