#!/usr/bin/env bash
set -euo pipefail

code_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
data_dir="$code_dir/emulator-data"
android_jdk='/Applications/Android Studio.app/Contents/jbr/Contents/Home'
config_file="$code_dir/firebase.json"

if [[ "${1:-}" == "--lan" ]]; then
  config_file="$code_dir/firebase.android-lan.json"
  echo "Auth and Functions will be reachable on the local network."
fi

if [[ -d "$android_jdk" ]]; then
  export JAVA_HOME="$android_jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

export VEHICLE_REGISTRATION_HMAC_KEY="${VEHICLE_REGISTRATION_HMAC_KEY:-local-only-synthetic-registration-key}"

if [[ "${SAFARSAATHI_EMULATOR_FCM:-0}" == "1" ]]; then
  export SAFARSAATHI_EMULATOR_FCM_PROJECT='safarsaathi-ridepooling'
  echo "Local ride requests will send test FCM only to registered Android emulator drivers."
fi

args=(
  emulators:start
  --project demo-safarsaathi
  --only auth,functions,firestore,storage
  --config "$config_file"
  --export-on-exit "$data_dir"
)

if [[ -f "$data_dir/firebase-export-metadata.json" ]]; then
  args+=(--import "$data_dir")
  echo "Importing saved emulator data from $data_dir"
else
  echo "Starting with empty emulator data; it will be saved to $data_dir on clean stop."
fi

cd "$code_dir/cloud-functions"
exec ./node_modules/.bin/firebase "${args[@]}"
