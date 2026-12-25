#!/usr/bin/env bash
# Fails unless the in-app updater's fixed download link serves the APK just published.
#
# Bemo Play's updater reads the newest stable GitHub release and accepts only an asset named
# bemo-play.apk, downloaded from releases/latest/download/bemo-play.apk. A release whose APK is
# uploaded under any other name is invisible to every installed copy, so every publish ends here.
set -euo pipefail

expected="${1:?usage: check-update-link.sh <sha256-of-the-apk> [repo]}"
repo="${2:-pesb26689-cmyk/bemo-play}"
url="https://github.com/${repo}/releases/latest/download/bemo-play.apk"

for attempt in $(seq 1 18); do
  code="$(curl -sL -o /tmp/published-bemo-play.apk -w '%{http_code}' "$url" || true)"
  if [ "$code" = "200" ]; then
    got="$(sha256sum /tmp/published-bemo-play.apk | awk '{print $1}')"
    if [ "$got" = "$expected" ]; then
      echo "OK: $url serves the published APK ($got)"
      exit 0
    fi
    echo "attempt $attempt: link serves $got, expected $expected"
  else
    echo "attempt $attempt: HTTP $code from $url"
  fi
  sleep 10
done

echo "FAIL: $url does not serve this release's APK; the in-app updater cannot see it" >&2
exit 1
