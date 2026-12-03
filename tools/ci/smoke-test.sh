#!/usr/bin/env bash
# Sovereign Seasons - Advanced Minecraft Seasonal Mechanics Plugin
# Copyright (C) 2026 Cristian (@Consterna) <cristianguerrero1958@outlook.com>
# SPDX-License-Identifier: GPL-3.0-or-later
#
# CI smoke test: boots a real Paper server with the 5 freshly built plugin
# jars, drives it through the console (no bot, no RCON, so CI needs no extra
# credentials or Mineflayer/RCON fragility), and fails if the plugins log any
# error while loading, running their basic commands, or reloading.
#
# This is a boot-and-basic-commands check, not a replacement for
# tools/e2e/run-local.sh: it never verifies in-game behaviour, only that the
# 5 plugins come up clean on a real server and respond to their commands.
#
# Usage: tools/ci/smoke-test.sh <server-dir> <java-binary> [mc-version]
#   <server-dir>  folder to create/reuse for the server (not checked into git)
#   <java-binary> Java 21 for Paper 1.21.x
#   [mc-version]  defaults to 1.21.11
set -euo pipefail

SERVER_DIR="$1"
JAVA="$2"
MC_VERSION="${3:-1.21.11}"

TOOLS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_DIR="$(cd "$TOOLS_DIR/../.." && pwd)"

mkdir -p "$SERVER_DIR"
SERVER_DIR="$(cd "$SERVER_DIR" && pwd)"

echo "eula=true" > "$SERVER_DIR/eula.txt"
cat > "$SERVER_DIR/server.properties" <<PROPS
server-ip=127.0.0.1
server-port=25577
online-mode=false
level-type=minecraft\:flat
enable-rcon=false
PROPS

if [[ ! -f "$SERVER_DIR/paper.jar" ]]; then
  echo "Fetching the latest Paper ${MC_VERSION} build from the PaperMC v3 API..."
  API_URL="https://fill.papermc.io/v3/projects/paper/versions/${MC_VERSION}/builds/latest"
  DOWNLOAD_URL=$(curl -fsSL "$API_URL" | jq -r '.downloads["server:default"].url // empty')
  if [[ -z "$DOWNLOAD_URL" ]]; then
    echo "Could not resolve a Paper build for version ${MC_VERSION}." >&2
    exit 2
  fi
  curl -fsSL -o "$SERVER_DIR/paper.jar" "$DOWNLOAD_URL"
fi

# Fresh plugin jars for every run; refuse stale ones the same way run-local.sh does.
mkdir -p "$SERVER_DIR/plugins"
rm -rf "$SERVER_DIR"/plugins/sovereign-seasons-*.jar
for module in core pantry logistics commerce resourcepack; do
  jar=$(ls "$REPO_DIR"/sovereign-seasons-$module/build/libs/sovereign-seasons-$module-*[0-9].jar 2>/dev/null | head -n 1)
  if [[ -z "$jar" ]]; then
    echo "sovereign-seasons-$module: plugin jar missing. Run ./gradlew shadowJar first." >&2
    exit 3
  fi
  cp "$jar" "$SERVER_DIR/plugins/"
done

: > "$SERVER_DIR/console.log"
FIFO="$SERVER_DIR/console_in"
rm -f "$FIFO"
mkfifo "$FIFO"
exec 9<>"$FIFO"

send() {
  echo "$1" >&9
  sleep "${2:-2}"
}

cleanup() {
  if [[ -n "${SERVER_PID:-}" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
    send "stop" 5
    wait "$SERVER_PID" 2>/dev/null || true
  fi
  exec 9>&- 2>/dev/null || true
  rm -f "$FIFO"
}
trap cleanup EXIT

(cd "$SERVER_DIR" && "$JAVA" -Xms1G -Xmx2G -jar paper.jar --nogui < "$FIFO" > console.log 2>&1) &
SERVER_PID=$!

echo "Waiting for the server to finish starting..."
STARTED=false
for _ in $(seq 1 180); do
  if grep -qE 'Done \(' "$SERVER_DIR/console.log"; then
    STARTED=true
    break
  fi
  if ! kill -0 "$SERVER_PID" 2>/dev/null; then
    echo "Server exited during startup:" >&2
    tail -n 40 "$SERVER_DIR/console.log" >&2
    exit 1
  fi
  sleep 1
done
if [[ "$STARTED" != true ]]; then
  echo "Server did not finish starting within 180s:" >&2
  tail -n 40 "$SERVER_DIR/console.log" >&2
  exit 1
fi

# The later grep is case-sensitive and only looks for the plugin-tagged log prefixes a
# plugin prints once it reaches onEnable(); a plugin that fails earlier (e.g. Paper
# rejecting its jar) can log only a lowercase jar filename, which that grep would miss,
# and the console commands below would then just silently be unknown commands. Assert
# every plugin actually reached "Enabling ..." before relying on any of that.
echo "Checking that all 5 plugins finished loading..."
MISSING_PLUGINS=()
for name in SovereignSeasons-Core SovereignSeasons-Pantry SovereignSeasons-Logistics SovereignSeasons-Commerce SovereignSeasons-ResourcePack; do
  if ! grep -qF "Enabling $name" "$SERVER_DIR/console.log"; then
    MISSING_PLUGINS+=("$name")
  fi
done
if [[ ${#MISSING_PLUGINS[@]} -gt 0 ]]; then
  echo "These plugins never finished loading: ${MISSING_PLUGINS[*]}" >&2
  tail -n 60 "$SERVER_DIR/console.log" >&2
  exit 1
fi

echo "Driving the 5 plugins through their basic console commands..."
send "plugins" 2
send "season info" 2
send "season hud" 2
send "season reload" 2
send "pantry stats" 2
send "pantry reload" 2
send "logistics status" 2
send "logistics reload" 2
send "commerce stats" 2
send "commerce reload" 2
send "seasonpack stats" 2

echo
echo "Plugin log lines with errors or warnings:"
if grep -nE 'SovereignSeasons|Pantry|Logistics|Commerce|ResourcePack' "$SERVER_DIR/console.log" | grep -E 'ERROR|WARN|Exception'; then
  echo "Smoke test FAILED: see the plugin log lines above." >&2
  exit 1
fi
echo "  none"
echo "Smoke test passed: all 5 plugins loaded, enabled, reloaded and ran their commands without errors."
