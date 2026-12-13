#!/usr/bin/env python3
"""Apply explicit, short-lived Atlas TV requests over an already authorized ADB connection."""
import os
import re
import subprocess
import time

ADB = ["adb", "-s", os.environ["ATLAS_TV"]]
PACKAGES = {
    "com.tcl.bi", "com.tcl.gallery", "com.tcl.waterfall.overseas",
    "com.google.android.youtube.tvmusic", "com.google.android.play.games",
    "com.amazon.amazonvideo.livingroom", "com.google.android.videos",
}


def shell(*args):
    return subprocess.check_output(ADB + ["shell", *args], timeout=8, text=True).strip()


def apply_request(token):
    # The log is only a wake-up signal. Read the actual choice from the foreground Atlas.
    state = shell("dumpsys", "activity", "tv.atlas.launcher/.HomeActivity", "--atlas-optional")
    match = re.search(r"^\s*ATLAS_OPTIONAL ([a-f0-9-]+) (enable|disable-user) ([a-z0-9.]+)$", state, re.M)
    if not match or match[1] != token or match[3] not in PACKAGES:
        return
    package = match[3]
    if "package:" + package not in shell("pm", "list", "packages", "-s", package).splitlines():
        return
    print(shell("pm", match[2], "--user", "0", package), flush=True)


def listen():
    with subprocess.Popen(ADB + ["shell", "logcat", "-b", "main", "-v", "raw", "-T", "1",
                                 "-s", "AtlasOptional:I"], stdout=subprocess.PIPE, text=True) as log:
        try:
            for line in log.stdout:
                if re.fullmatch(r"[a-f0-9-]{36}", line.strip()):
                    apply_request(line.strip())
        finally:
            log.terminate()


if __name__ == "__main__":
    while True:
        try:
            if subprocess.run(ADB + ["get-state"], stdout=subprocess.DEVNULL,
                              stderr=subprocess.DEVNULL, timeout=5).returncode:
                subprocess.run(["adb", "connect", ADB[-1]], timeout=8, stdout=subprocess.DEVNULL)
            listen()
        except (OSError, subprocess.SubprocessError) as error:
            print(error, flush=True)
        time.sleep(8)
