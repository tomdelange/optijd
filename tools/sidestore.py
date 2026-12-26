#!/usr/bin/env python3
"""The source SideStore reads to find optijd and its updates: tools/sidestore.py <version> <build> <ipa>. Goes with each release.

Format: https://faq.altstore.io/developers/make-a-source
"""
import datetime
import json
import pathlib
import plistlib
import sys
import zipfile

REPO = "https://github.com/tomdelange/optijd"
RAW = "https://raw.githubusercontent.com/tomdelange/optijd/main"

version, build, ipa = sys.argv[1:]
with zipfile.ZipFile(ipa) as z:
    info = plistlib.loads(z.read("Payload/optijd.app/Info.plist"))
assert info["CFBundleShortVersionString"] == version and info["CFBundleVersion"] == build

about = (
    "Vertel waar en hoe laat je er moet zijn. optijd rekent terug wanneer je weg moet en hoe laat je opstaat, met het echte reisschema, "
    "en zet je wekkers. Gratis, zonder reclame en open source."
)
json.dump({
    "name": "optijd",
    "subtitle": "Op tijd opstaan, vertrekken en aankomen",
    "website": REPO,
    "tintColor": "#1F4FD1",
    "apps": [{
        "name": "optijd",
        "bundleIdentifier": info["CFBundleIdentifier"],
        "developerName": "tomdelange",
        "subtitle": "Rekent terug van aankomst naar wekker",
        "localizedDescription": about,
        "iconURL": f"{RAW}/iosApp/Resources/Assets.xcassets/AppIcon.appiconset/icon.png",
        "tintColor": "#1F4FD1",
        "category": "utilities",
        "versions": [{
            "version": version,
            "buildVersion": build,
            "date": datetime.date.today().isoformat(),
            "localizedDescription": f"{REPO}/releases/tag/v{version}",
            "downloadURL": f"{REPO}/releases/download/v{version}/{pathlib.Path(ipa).name}",
            "size": pathlib.Path(ipa).stat().st_size,
            "minOSVersion": info["MinimumOSVersion"],
        }],
        "appPermissions": {
            "entitlements": [],
            "privacy": {k: v for k, v in info.items() if k.startswith("NS") and k.endswith("UsageDescription")},
        },
    }],
}, sys.stdout, ensure_ascii=False, indent=2)
