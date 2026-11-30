#!/bin/sh
set -eu

simulator_id=$(sh "$(dirname "$0")/find-ios-simulator.sh")

scheme="RNOAuthKit"

if xcodebuild -list | grep -q "RNOAuthKit-Package"; then
  scheme="RNOAuthKit-Package"
fi

xcodebuild test -scheme "$scheme" -destination "id=$simulator_id"
