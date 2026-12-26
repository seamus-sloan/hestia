#!/usr/bin/env bash
# Signs a connected device in to Home Assistant and Jellyfin. Needs the debug build installed.
# Reads the Home Assistant token from the desktop keyring and gets a Jellyfin token through Quick Connect.
# Usage: scripts/provision.sh [adb serial]
set -euo pipefail
cd "$(dirname "$0")/.."

from_env() { sed -n "s/^$1=//p" .env; }

HOME_ASSISTANT=$(from_env HOME_ASSISTANT_URL)
JELLYFIN=$(from_env JELLYFIN_URL)
PACKAGE=com.sloan.hestia
ADB=(adb ${1:+-s "$1"})

keyring() { secret-tool lookup service "$1" account "$2"; }

jellyfin_sign_in() {
  local device='Authorization: MediaBrowser Client="Theater", Device="Theater tablet", DeviceId="theater-tablet", Version="0.1.0"'
  local request secret
  request=$(curl -fsS -X POST -H "$device" "$JELLYFIN/QuickConnect/Initiate")
  secret=$(jq -r .Secret <<<"$request")
  echo "In Jellyfin, open your profile > Quick Connect and enter: $(jq -r .Code <<<"$request")" >&2
  until [[ $(printf %s "$secret" | curl -fsS -G --data-urlencode secret@- "$JELLYFIN/QuickConnect/Connect" | jq -r .Authenticated) == true ]]; do
    sleep 2
  done
  jq -n --arg s "$secret" '{Secret: $s}' |
    curl -fsS -X POST -H "$device" -H 'Content-Type: application/json' -d @- "$JELLYFIN/Users/AuthenticateWithQuickConnect" |
    jq -j .AccessToken | secret-tool store --label='Jellyfin theater tablet token' service jellyfin account theater-tablet
}

keyring jellyfin theater-tablet >/dev/null || jellyfin_sign_in

HA_TOKEN=$(keyring home-assistant tablet-setup) JF_TOKEN=$(keyring jellyfin theater-tablet) \
  jq -n --arg ha "$HOME_ASSISTANT" --arg jf "$JELLYFIN" \
  '{homeAssistantUrl: $ha, homeAssistantToken: env.HA_TOKEN, jellyfinUrl: $jf, jellyfinToken: env.JF_TOKEN}' |
  "${ADB[@]}" shell "run-as $PACKAGE sh -c 'mkdir -p files && cat > files/config.json'"
"${ADB[@]}" shell am force-stop "$PACKAGE"
echo "Provisioned. Open Hestia on the device."
