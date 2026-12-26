#!/usr/bin/env bash
# Builds Hestia and runs it on the connected iPhone or iPad, or in the simulator.
# Needs a Mac with Xcode 27, a JDK and xtool (xtool.sh). For a real device, sign in once with `xtool auth login`.
# With --archive it builds ios/build/Hestia.xcarchive for App Store Connect instead, unsigned, which needs XcodeGen.
# Usage: scripts/ios.sh [--simulator [name] | --archive <build number>]
set -euo pipefail
cd "$(dirname "$0")/.."

[[ $(uname) == Darwin ]] || { echo "Kotlin can only link iOS apps on a Mac." >&2; exit 1; }

sdk_major() { xcrun --sdk iphonesimulator --show-sdk-version 2>/dev/null | cut -d. -f1; }

for xcode in /Applications/Xcode*.app; do
  (($(sdk_major) >= 27)) && break
  export DEVELOPER_DIR=$xcode/Contents/Developer
done
(($(sdk_major) >= 27)) || { echo "Kotlin 2.5 needs the iOS 27 SDK. Install Xcode 27." >&2; exit 1; }

if ! java -version &>/dev/null; then
  JAVA_HOME=$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home
  export JAVA_HOME
fi

# Allows plain HTTP to the servers in .env and nowhere else.
write_info_plist() {
  local host
  mkdir -p ios/build
  cp ios/Info.plist ios/build/Info.plist
  for host in $(sed -nE 's#^[A-Z_]+_URL=http://([^:/]+).*#\1#p' .env | sort -u); do
    plutil -insert "NSAppTransportSecurity.NSExceptionDomains.${host//./\\.}" \
      -json '{"NSExceptionAllowsInsecureHTTPLoads":true}' ios/build/Info.plist
  done
}

package_framework() {
  local target=$1 build=$2
  write_info_plist
  ./gradlew ":shared:link${build}Framework${target}" ":shared:assemble${target}MainResources"
  local lower; lower="$(tr '[:upper:]' '[:lower:]' <<<"${target:0:1}")${target:1}"
  local folder; folder="$lower/$(tr '[:upper:]' '[:lower:]' <<<"$build")Framework"
  rm -rf ios/compose-resources
  cp -R "shared/build/generated/compose/resourceGenerator/assembledResources/${lower}Main" ios/compose-resources
  rm -rf ios/Shared.xcframework
  xcodebuild -create-xcframework -output ios/Shared.xcframework -framework "shared/build/bin/$folder/Shared.framework"
}

if [[ ${1:-} == --simulator ]]; then
  package_framework IosSimulatorArm64 Debug
  xcrun simctl list devices booted | grep -q Booted || xcrun simctl boot "${2:-iPhone 18 Pro}"
  open -a Simulator
  cd ios
  LINK_PLATFORM=ios-simulator xtool dev run --simulator
  xcrun simctl launch --terminate-running-process booted com.sloan.hestia
elif [[ ${1:-} == --archive ]]; then
  build_number=${2:?Usage: scripts/ios.sh --archive <build number>}
  package_framework IosArm64 Release
  cd ios
  xcodegen generate
  xcodebuild archive -project Hestia.xcodeproj -scheme Hestia -destination generic/platform=iOS \
    -archivePath build/Hestia.xcarchive CURRENT_PROJECT_VERSION="$build_number" CODE_SIGNING_ALLOWED=NO
else
  package_framework IosArm64 Release
  cd ios
  xtool dev
fi
