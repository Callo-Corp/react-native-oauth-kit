#!/bin/sh
set -eu

xcrun simctl list devices available --json | python3 -c '
import json
import sys

devices = json.load(sys.stdin)["devices"]

for runtime in sorted(devices, reverse=True):
    if "iOS" not in runtime:
        continue

    for device in devices[runtime]:
        if device["name"].startswith("iPhone"):
            print(device["udid"])
            sys.exit(0)

sys.exit("No available iPhone simulator")
'
