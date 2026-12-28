#!/usr/bin/env bash
# Run the standalone host and import tests on an installed Apple Silicon simulator.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ "$(uname -s)" != Darwin || "$(uname -m)" != arm64 ]]; then
  echo "Use an Apple Silicon Mac with Xcode and an iOS 17+ simulator." >&2
  exit 1
fi
family=${1:-iPhone}
case "$family" in iPhone|iPad) ;; *) echo "Usage: bash scripts/test-ios.sh [iPhone|iPad]" >&2; exit 2 ;; esac
if [[ -z "${ANDROID_HOME:-}" && -d "$HOME/Library/Android/sdk" ]]; then
  export ANDROID_HOME="$HOME/Library/Android/sdk"
fi
simulator=$(xcrun simctl list devices available --json | python3 -c '
import json, re, sys
choices = []
for runtime, devices in json.load(sys.stdin)["devices"].items():
    match = re.search(r"\.iOS-(\d+(?:-\d+)*)$", runtime)
    if not match:
        continue
    version = tuple(map(int, match[1].split("-")))
    if version[0] < 17:
        continue
    for device in devices:
        if device.get("isAvailable") and device["name"].startswith(sys.argv[1]):
            choices.append((device["state"] == "Booted", version, device["udid"]))
if not choices:
    sys.exit("Install an iOS 17+ " + sys.argv[1] + " simulator in Xcode.")
print(max(choices)[2])
' "$family")

python3 ci/apple/verify_integrated.py source .
chmod +x gradlew
(cd iosApp && xcodegen generate --spec project.yml)
xcodebuild -project iosApp/Limusic.xcodeproj -scheme Limusic \
  -configuration Debug -sdk iphonesimulator -destination "platform=iOS Simulator,id=$simulator" \
  -derivedDataPath "$PWD/build/ios-test-$family" ARCHS=arm64 CODE_SIGNING_ALLOWED=NO \
  -parallel-testing-enabled NO \
  -only-testing:IntegratedNativeTests/NativeIntegrationTests \
  -only-testing:IntegratedNativeTests/DeviceLibraryTests \
  -only-testing:IntegratedNativeTests/RoomCodesTests test
