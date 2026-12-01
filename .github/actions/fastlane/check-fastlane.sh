#!/usr/bin/env bash
#
# Check fastlane. Run by .github/actions/fastlane/action.yml.
#
set -eo pipefail

# Read whole before it is searched: grep -q closes a pipe at its match, and pipefail then fails a fastlane that was
# still writing
is_wanted_on_the_path() {
  local output
  output="$(FASTLANE_SKIP_UPDATE_CHECK=1 fastlane --version 2> /dev/null || true)"
  grep -qxF "fastlane $FASTLANE_VERSION" <<< "$output"
}

if ! is_wanted_on_the_path; then
  # Into a bindir of its own, so the wrapper never guesses where this gem command leaves its binstubs
  gem_bindir="$RUNNER_TEMP/fastlane-gem-bin"
  gem install fastlane -v "$FASTLANE_VERSION" --no-document --bindir "$gem_bindir"
  # Installing isn't enough on an image with a newer one: another fastlane may come first on the PATH, and the gems'
  # own binstub starts the highest version installed unless _<version>_ names one. This one goes ahead of both, here
  # and in the job's later steps
  wrapper_dir="$RUNNER_TEMP/fastlane-bin"
  mkdir -p "$wrapper_dir"
  printf '#!/usr/bin/env bash\nexec %q %q "$@"\n' "$gem_bindir/fastlane" "_${FASTLANE_VERSION}_" > "$wrapper_dir/fastlane"
  chmod +x "$wrapper_dir/fastlane"
  export PATH="$wrapper_dir:$PATH"
  echo "$wrapper_dir" >> "$GITHUB_PATH"
fi
if ! is_wanted_on_the_path; then
  echo "::error::The fastlane on the PATH is not $FASTLANE_VERSION."
  # What it answered instead, or why it didn't, so the log of a failed release says
  command -v fastlane || true
  FASTLANE_SKIP_UPDATE_CHECK=1 fastlane --version || true
  exit 1
fi
