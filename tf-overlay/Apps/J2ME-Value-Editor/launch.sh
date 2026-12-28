#!/bin/sh
set -eu

APP_DIR=$(CDPATH= cd "$(dirname "$0")" && pwd)
SD_DIR=$(CDPATH= cd "$APP_DIR/../.." && pwd)
RA_DIR="$SD_DIR/RetroArch"
LOG_FILE="$APP_DIR/launch.log"
exec >"$LOG_FILE" 2>&1
printf "=== J2ME Value Editor v0.5.1 (game entry) ===\n"
date "+%Y-%m-%d %H:%M:%S" || true

fail() {
    printf '%s\n' "$1" >&2
    exit 1
}

RA=
for bin in "$RA_DIR/ra64.trimui" "$RA_DIR/retroarch" /usr/trimui/bin/retroarch; do
    if [ -x "$bin" ]; then
        RA="$bin"
        break
    fi
done
[ -n "$RA" ] || fail "RetroArch not found. Install the BRICK PRO stock SD base package."

ORIGINAL_LD="${LD_LIBRARY_PATH:-}"
export LD_LIBRARY_PATH="/usr/trimui/lib:$SD_DIR/System/lib:$RA_DIR:$RA_DIR/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"

# Font and Java runtime isolation. Built-in zpix; old SDL fonts are optional.
FIX="$APP_DIR/fontfix"
SOURCE="$SD_DIR/Emus/JAVA/zulu17/lib"
BRICK_FONT_ROOT="$FIX"
BRICK_ORIGINAL_LD="${ORIGINAL_LD:-}"
export BRICK_FONT_ROOT BRICK_ORIGINAL_LD
mkdir -p "$FIX/fonts" "$FIX/cache"
for font in "$SOURCE/fonts/"*.ttf "$SOURCE/fonts/"*.otf; do
    [ -s "$font" ] || continue
    [ -s "$FIX/fonts/${font##*/}" ] || cp "$font" "$FIX/fonts/"
done
[ -s "$FIX/fonts/zpix.ttf" ] || fail "Required zpix.ttf missing from app fontfix/fonts; restore v0.3 package."
# Explicit native fontconfig configuration for the embedded OS.
cat > "$FIX/fonts.conf" <<EOF
<?xml version="1.0"?>
<!DOCTYPE fontconfig SYSTEM "urn:fontconfig:fonts.dtd">
<fontconfig>
  <dir>$FIX/fonts</dir>
  <cachedir>$FIX/cache</cachedir>
  <alias><family>sans-serif</family><prefer><family>Zpix</family></prefer></alias>
  <alias><family>serif</family><prefer><family>Zpix</family></prefer></alias>
  <alias><family>monospace</family><prefer><family>Zpix</family></prefer></alias>
</fontconfig>
EOF
# OpenJDK logical fonts; reuse the known mappings, pointing at the isolated copies.
[ -s "$FIX/template.properties" ] || fail "Missing v0.3 font template"
sed "s|/mnt/SDCARD/Emus/JAVA/zulu17/lib/fonts|$FIX/fonts|g" "$FIX/template.properties" > "$FIX/fontconfig.properties"
chmod +x "$FIX/bin/java" 2>/dev/null || true
[ -f "$FIX/FontCheck.class" ] || fail "Missing FontCheck.class"
JAVA_OK=0
for BRICK_RUNTIME in "$APP_DIR/jre" "$SD_DIR/Emus/JAVA/zulu17"; do
    [ -f "$BRICK_RUNTIME/bin/java" ] || continue
    chmod +x "$BRICK_RUNTIME/bin/java" 2>/dev/null || true
    [ -x "$BRICK_RUNTIME/bin/java" ] || continue
    export BRICK_RUNTIME
    # Try native fontconfig first, then the JVM's explicit mapping.
    for BRICK_JAVA_FONT_CONFIG in "" "$FIX/fontconfig.properties"; do
        export BRICK_JAVA_FONT_CONFIG
        printf '\nTesting runtime: %s; mapping: %s\n' "$BRICK_RUNTIME" "${BRICK_JAVA_FONT_CONFIG:-native}"
        if command -v timeout >/dev/null 2>&1; then
            if timeout 20 "$FIX/bin/java" -cp "$FIX" FontCheck "$FIX/fonts/zpix.ttf"; then JAVA_OK=1; break; fi
        else
            if "$FIX/bin/java" -cp "$FIX" FontCheck "$FIX/fonts/zpix.ttf"; then JAVA_OK=1; break; fi
        fi
    done
    [ "$JAVA_OK" = 1 ] && break
done
[ "$JAVA_OK" = 1 ] || fail "Font probe failed with both Java runtimes. RetroArch was not started; send launch.log."
# The core invokes java via PATH. Keep the runtime-specific library paths
# inside its wrapper rather than mixing them into RetroArch.
export JAVA_HOME="$BRICK_RUNTIME"
export PATH="$FIX/bin:$JAVA_HOME/bin:$PATH"
printf 'Selected Java: %s\n' "$BRICK_RUNTIME"
printf 'RetroArch: %s\n' "$RA"
"$FIX/bin/java" -version

ROM="$APP_DIR/library.jar"
CORE="$APP_DIR/freej2me_plus_libretro.so"
[ -f "$ROM" ] || fail "The game library entry point is missing. Copy the files from the install package again."
[ -f "$CORE" ] || fail "The FreeJ2ME-Plus core is missing."
[ -f "$APP_DIR/system/freej2me_plus-lr.jar" ] || fail "The modified FreeJ2ME-Plus JAR is missing."
BRICK_J2ME_LIBRARY="$SD_DIR/Roms/JAVA"
# v0.3 removes the old bundled demo; do not touch user ROMs.
rm -f "$APP_DIR/cang.jar" 2>/dev/null || true
BRICK_J2ME_DEMO="$APP_DIR/.demo-disabled.jar"
mkdir -p "$APP_DIR/saves" "$APP_DIR/retroarch-config" "$BRICK_J2ME_LIBRARY"
# Persist the chosen game only for this RetroArch session and its Java restarts.
BRICK_J2ME_SESSION=$(mktemp "$APP_DIR/.selection.XXXXXX")
export BRICK_J2ME_LIBRARY BRICK_J2ME_DEMO BRICK_J2ME_SESSION
# 1 = A/Fire + B/RightSoft, 0 = upstream layout
export BRICK_J2ME_STANDARD_KEYS=1
# Store candidate tables separately from actual game saves; no ROM modifications.
BRICK_J2ME_TABLES="$APP_DIR/cheat-tables"
BRICK_J2ME_SD="$SD_DIR"
export BRICK_J2ME_TABLES BRICK_J2ME_SD
trap 'rm -f "$BRICK_J2ME_SESSION" "$BRICK_J2ME_SESSION.exit"' 0
unset BRICK_J2ME_EXIT_REQUEST
if [ "$(LC_ALL=C.UTF-8 locale charmap 2>/dev/null || true)" = "UTF-8" ]; then
    export LC_ALL=C.UTF-8
fi
# A ROM argument comes from the stock Games frontend. Keep the library marker
# as RetroArch content and seed FreeJ2ME with the same path as the in-app list.
if [ "${BRICK_J2ME_DIRECT:-0}" = 1 ]; then
    [ "$#" -gt 0 ] || fail "No JAR selected."
    REQUEST="$1"
    [ -f "$REQUEST" ] || REQUEST="$*"
    [ -f "$REQUEST" ] || REQUEST="$BRICK_J2ME_LIBRARY/$REQUEST"
    [ -f "$REQUEST" ] || fail "Selected JAR does not exist."
    REQUEST_DIR=$(CDPATH= cd "$(dirname "$REQUEST")" && pwd)
    LIBRARY_DIR=$(CDPATH= cd "$BRICK_J2ME_LIBRARY" && pwd)
    [ "$REQUEST_DIR" = "$LIBRARY_DIR" ] || fail "The selected JAR must be in Roms/JAVA."
    printf '%s' "${REQUEST##*/}" > "$BRICK_J2ME_SESSION"
    "$FIX/bin/java" -cp "$APP_DIR/system/freej2me_plus-lr.jar" org.recompile.freej2me.DirectLaunch "$BRICK_J2ME_LIBRARY" "$BRICK_J2ME_SESSION" || fail "Could not select the JAR."
    export BRICK_J2ME_EXIT_REQUEST="$BRICK_J2ME_SESSION.exit"
fi
FONT_DIR="$APP_DIR/system/freej2me_system/customFont"
if [ ! -s "$FONT_DIR/stock-cjk.ttf" ]; then
    for font in "$FIX/fonts/zpix.ttf" "$SD_DIR/Themes/TRIMUI Blue/wqy-microhei.ttf" "$RA_DIR/.retroarch/assets/pkg/chinese-fallback-font.ttf"; do
        if [ -s "$font" ]; then
            mkdir -p "$FONT_DIR"
            cp "$font" "$FONT_DIR/stock-cjk.ttf"
            break
        fi
    done
fi
cat >"$APP_DIR/retroarch-session.cfg" <<EOF
system_directory = "$APP_DIR/system"
systemfiles_in_content_dir = "false"
savefile_directory = "$APP_DIR/saves"
savestate_directory = "$APP_DIR/saves"
rgui_config_directory = "$APP_DIR/retroarch-config"
core_options_path = "$APP_DIR/core-options.cfg"
sort_savefiles_enable = "false"
sort_savefiles_by_content_enable = "false"
auto_overrides_enable = "false"
auto_remaps_enable = "false"
game_specific_options = "false"
config_save_on_exit = "false"
cheevos_enable = "false"
input_driver = "sdl2"
video_shader_enable = "false"
video_filter = ""
video_threaded = "false"
input_overlay_enable = "false"
EOF
export HOME="$RA_DIR/"
cd "$RA_DIR"
if [ -f "$RA_DIR/retroarch.cfg" ]; then
    set -- --config "$RA_DIR/retroarch.cfg"
elif [ -f "$RA_DIR/.retroarch/retroarch.cfg" ]; then
    set -- --config "$RA_DIR/.retroarch/retroarch.cfg"
else
    set --
fi
# Watch for explicit core startup failure so the stock loading screen can return.
"$RA" -v "$@" --appendconfig "$APP_DIR/retroarch-session.cfg" -L "$CORE" "$ROM" &
RA_PID=$!
(
    while kill -0 "$RA_PID" 2>/dev/null; do
        if [ -n "${BRICK_J2ME_EXIT_REQUEST:-}" ] && [ -f "$BRICK_J2ME_EXIT_REQUEST" ]; then
            echo "Game exited; returning to stock game list."
            kill "$RA_PID" 2>/dev/null || true
            sleep 2
            kill -KILL "$RA_PID" 2>/dev/null || true
            break
        fi
        if grep -qE 'FreeJ2ME-Plus could not start|FreeJ2ME-Plus not running|Probable fatal error: No physical fonts found' "$LOG_FILE"; then
            # Probe failures were logged earlier, so only the core-specific messages
            # are authoritative here.
            if grep -qE 'FreeJ2ME-Plus could not start|FreeJ2ME-Plus not running' "$LOG_FILE"; then
                echo "Core startup failed; stopping RetroArch."
                kill "$RA_PID" 2>/dev/null || true
                sleep 2
                kill -KILL "$RA_PID" 2>/dev/null || true
                break
            fi
        fi
        sleep 1
    done
) &
WATCH_PID=$!
RET=0
wait "$RA_PID" || RET=$?
kill "$WATCH_PID" 2>/dev/null || true
wait "$WATCH_PID" 2>/dev/null || true
if [ -n "${BRICK_J2ME_EXIT_REQUEST:-}" ] && [ -f "$BRICK_J2ME_EXIT_REQUEST" ]; then
    RET=0
fi
exit "$RET"
