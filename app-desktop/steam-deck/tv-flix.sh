#!/bin/sh
set -eu

APP_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
export TVFLIX_TORRSERVER_BINARY="$APP_DIR/bin/TorrServer"
exec "$APP_DIR/bin/tv-flix" "$@"
