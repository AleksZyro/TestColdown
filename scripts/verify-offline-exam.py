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
        if text_node(root, "Deine erste Prüfung") is not None and text_node(root, "0 Prüfungen") is not None:
            return "fixed-empty-screen", None
        return None

    for _ in range(5):
        label, node = wait_for(next_step, "onboarding dismissal or the exam tab")
        if label == "Neue Prüfung":
            tap(node)
            return
        if label == "fixed-empty-screen":
            # Android 14's UI dump omits the visible floating action button on
            # this specific 320x640 empty screen. Use the verified bounds
            # (144,501)-(304,557) only on that emulator/configuration.
            dims = re.findall(r"\d+x\d+", adb("shell", "wm", "size"))
            if not dims or dims[-1] != "320x640":
                raise RuntimeError("The visible add button is not accessible on an unverified viewport.")
            adb("shell", "input", "tap", "224", "529")
            return
        tap(node)
    raise RuntimeError("Could not reach the exam tab after dismissing first-run dialogs")

def visible_exam_input(root):
    fields = [n for n in root.iter("node") if n.get("class") == "android.widget.EditText"]
    # The add dialog shows subject, title and room, in that order.
    if len(fields) != 3 or not any(n.get("text") == "Speichern" for n in root.iter("node")):
        return None
    return fields[1]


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

    adb("shell", "am", "force-stop", PKG)
    launch = adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity", timeout=45)
    if "Status: ok" not in launch.splitlines():
        raise RuntimeError("Android did not restart the app")
    wait_for(lambda x: text_node(x, TITLE), "the saved exam after restarting the app")

    with (output / "testcoldown-offline-exam.png").open("wb") as png:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=png, check=True, timeout=20)
    print("Created a fictional exam offline and found it after a full app restart.")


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
