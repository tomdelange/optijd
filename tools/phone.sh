#!/bin/bash
# tools/phone.sh start|tap <phone> <iOS>: starts this simulator, or goes through the app on it (after the build in iphone.yml).
# The pictures come in build/screens/<iOS>.
set -eo pipefail
PHONE="$(xcrun simctl list devices available -j | python3 -c '
import json, sys
name, ios = sys.argv[1:]
print(next(d["udid"] for system, all in json.load(sys.stdin)["devices"].items() if system.endswith("iOS-" + ios.replace(".", "-")) for d in all if d["name"] == name))
' "$2" "$3")"
xcrun simctl boot "$PHONE" 2> /dev/null || true # it runs already
[ "$1" = tap ] || exit 0

xcrun simctl bootstatus "$PHONE"
xcrun simctl install "$PHONE" build/xcode/Build/Products/Debug-iphonesimulator/optijd.app
DATA="$(xcrun simctl get_app_container "$PHONE" app.optijd data)/Library/Application Support"
mkdir -p "$DATA" "build/screens/$3"
cp iosApp/Tests/example.json "$DATA/optijd.json" # places and a routine
xcrun simctl addmedia "$PHONE" iosApp/Tests/example.jpg # a photo to choose; on its side, as a phone keeps them

good=0
xcodebuild test-without-building -project iosApp/optijd.xcodeproj -scheme optijd -destination "platform=iOS Simulator,id=$PHONE" \
    -derivedDataPath build/xcode -resultBundlePath "build/screens-$3.xcresult" | grep -E "^ *t = |error:|Test Case|Executed" || good=1
xcrun xcresulttool export attachments --path "build/screens-$3.xcresult" --output-path "build/screens/$3" || true
if [ $good != 0 ]; then # what iOS says about the alarm
    xcrun simctl spawn "$PHONE" log show --last 8m --info --style compact \
        --predicate 'process == "optijd" OR process == "linkd" OR eventMessage CONTAINS "app.optijd"' > "build/screens/$3/log.txt" || true
fi
xcrun simctl shutdown "$PHONE" || true # room for the next one
exit $good
