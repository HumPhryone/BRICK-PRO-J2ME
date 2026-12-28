#!/bin/sh
set -eu
EMU_DIR=$(CDPATH= cd "$(dirname "$0")" && pwd)
SD_DIR=$(CDPATH= cd "$EMU_DIR/../.." && pwd)
APP="$SD_DIR/Apps/J2ME-Value-Editor"
export BRICK_J2ME_DIRECT=1
exec sh "$APP/launch.sh" "$@"
