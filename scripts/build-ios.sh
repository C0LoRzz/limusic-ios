#!/usr/bin/env bash
# Usage: bash scripts/build-ios.sh [base|widgets|carplay] [Debug|Release]
set -euo pipefail
cd "$(dirname "$0")/.."

variant=${1:-base}
configuration=${2:-Debug}
validation=standalone
case "$variant" in
  base) spec=project.yml ;;
  widgets) spec=project-widgets.yml; validation=device ;;
  carplay) spec=project-carplay.yml ;;
  *) echo "Expected base, widgets or carplay" >&2; exit 2 ;;
esac
case "$configuration" in Debug|Release) ;; *) echo "Expected Debug or Release" >&2; exit 2 ;; esac

[[ $(uname -s) == Darwin ]] || { echo "The iOS SDK and Xcode on macOS are required." >&2; exit 1; }
for cmd in java python3 xcodegen xcodebuild xcrun ditto; do command -v "$cmd" >/dev/null; done
xcrun --sdk iphoneos --show-sdk-version
if [[ -z "${ANDROID_HOME:-}" && -d "$HOME/Library/Android/sdk" ]]; then
  export ANDROID_HOME="$HOME/Library/Android/sdk"
fi
if [[ ! -d "${ANDROID_HOME:-}" && ! -f local.properties ]]; then
  echo "Set ANDROID_HOME or sdk.dir in local.properties for Gradle configuration." >&2
  exit 1
fi

python3 ci/apple/verify_integrated.py source .
if [[ "$variant" == carplay ]]; then python3 iosApp/prepare-carplay.py; fi
(cd iosApp && xcodegen generate --spec "$spec")
chmod +x gradlew
if [[ "$configuration" == Release ]]; then
  ./gradlew --no-daemon --max-workers=2 \
    "-Dorg.gradle.jvmargs=-Xmx${LIMUSIC_GRADLE_HEAP:-10g} -XX:+UseParallelGC -Dfile.encoding=UTF-8" \
    -Plimusic.leanReleaseLink=true :composeApp:linkReleaseFrameworkIosArm64
fi
derived="$PWD/build/ios-$variant"
xcodebuild -project iosApp/Limusic.xcodeproj -scheme Limusic \
  -configuration "$configuration" -sdk iphoneos -destination 'generic/platform=iOS' \
  -derivedDataPath "$derived" CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" DEVELOPMENT_TEAM="" ARCHS=arm64 build

app="$derived/Build/Products/$configuration-iphoneos/Limusic.app"
python3 ci/apple/verify_integrated.py "$validation" "$app"
mkdir -p dist
stage=$(mktemp -d "$derived/package.XXXXXXXX")
trap 'rm -rf "$stage"' EXIT
mkdir "$stage/Payload"
ditto "$app" "$stage/Payload/Limusic.app"
ipa="Limusic-$variant-$configuration-unsigned.ipa"
ditto -c -k --norsrc --keepParent "$stage/Payload" "$stage/$ipa"
unzip -tq "$stage/$ipa"
mv "$stage/$ipa" "dist/$ipa"
echo "Unsigned IPA at dist/$ipa"
