#!/bin/sh
set -eu

nohup npx react-native start --client-logs > metro.log 2>&1 &

for attempt in $(seq 1 60); do
  if curl --silent http://localhost:8081/status | grep --quiet "packager-status:running"; then
    exit 0
  fi

  sleep 2
done

cat metro.log

exit 1
