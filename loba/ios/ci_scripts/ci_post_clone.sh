#!/bin/sh
# Xcode Cloud: the Xcode project is not committed. It is generated from
# project.yml with XcodeGen, as the GitHub Action does.
#
# project.yml signs by hand with named App Store profiles (what the GitHub
# Action uses). Xcode Cloud only signs automatically, so this clone is
# switched to automatic signing before the project is generated. The
# committed project.yml is not changed.
set -eu

cd "$CI_PRIMARY_REPOSITORY_PATH/loba/ios"

brew install xcodegen

sed -i '' \
  -e 's/CODE_SIGN_STYLE: Manual/CODE_SIGN_STYLE: Automatic/' \
  -e '/CODE_SIGN_IDENTITY:/d' \
  -e '/PROVISIONING_PROFILE_SPECIFIER:/d' \
  project.yml

export APPLE_TEAM_ID="${APPLE_TEAM_ID:-U2PP342T79}"
export BUILD_NUMBER="${CI_BUILD_NUMBER:-1}"

xcodegen generate
