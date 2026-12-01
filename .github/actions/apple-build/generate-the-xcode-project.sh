#!/usr/bin/env bash
#
# Generate the Xcode project. Run by .github/actions/apple-build/action.yml.
#
set -eo pipefail

# Without the Apple Watch app: App Store Connect refuses an iPhone app whose watch app lacks the arm64 slice (ITMS-90733,
# on 3.2.0 and 3.3.0), and the Shared framework has none until lifecycle-viewmodel and supabase-kt publish
# watchosDeviceArm64 (docs/architecture/stack.md#watchos). Pull request builds (apple.yml) still embed it.
./iosApp/generate-project.sh --no-watch
# Tells the archive's guard (iosApp/project.yml, "Build the Shared framework") this is meant: delete this line with
# --no-watch, and an archive without the watch app stops again.
echo "BLITZSPLIT_SHIPS_WITHOUT_WATCH=YES" >> "${GITHUB_ENV:-/dev/null}"
if ! grep -q 'GoogleService-Info.plist in Resources' iosApp/BoraRachar.xcodeproj/project.pbxproj; then
  echo "::error::The generated project does not bundle GoogleService-Info.plist."
  exit 1
fi
