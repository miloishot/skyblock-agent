#!/usr/bin/env bash
# Fetches the pinned private test-server source into WSL Ubuntu. Local testing only.
set -euo pipefail
REPO="https://github.com/Swofty-Developments/HypixelRecreation.git"
PIN="05609c1bd63b288670b60cf78f8a130cc1b4f83b"
DIR="${1:-$HOME/skyagent-test/HypixelRecreation}"
mkdir -p "$DIR"
cd "$DIR"
if [ ! -d .git ]; then
  git init -q
  git remote add origin "$REPO"
fi
git fetch --depth 1 origin "$PIN"
git checkout -q FETCH_HEAD
echo "HEAD=$(git rev-parse HEAD)"
du -sh .
ls -1 | head -40
