#!/bin/sh
set -eu

nohup npx react-native start --client-logs > metro.log 2>&1 &

for attempt in $(seq 1 60); do
  if curl --silent http://localhost:8081/status | grep --quiet "packager-status:running"; then
    # Compile before launching the app so a cold Metro cache does not consume
    # the timeout reserved for JavaScript startup and event delivery.
    curl --fail --show-error --silent --max-time 240 \
      "http://localhost:8081/index.bundle?platform=${1:-android}&dev=true&minify=false" \
      --output /dev/null

    exit 0
  fi

  sleep 2
done

cat metro.log

exit 1
