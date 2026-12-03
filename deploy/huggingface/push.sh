#!/bin/bash
set -euo pipefail
SPACE="${1:?Usage: deploy/huggingface/push.sh <hf-user>/<space-name>}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

git clone -q "https://huggingface.co/spaces/$SPACE" "$WORK/space"
cd "$WORK/space"
rm -rf server Dockerfile README.md
mkdir server
cp "$ROOT"/server/fake_server.py "$ROOT"/server/promo.json "$ROOT"/server/admin.html server/
cp "$ROOT"/deploy/huggingface/Dockerfile "$ROOT"/deploy/huggingface/README.md .

git add -A
if git diff --cached --quiet; then
  echo "Space already up to date"
  exit 0
fi
git -c user.name="$(git -C "$ROOT" config user.name)" -c user.email="$(git -C "$ROOT" config user.email)" \
  commit -q -m "Deploy fake server from $(git -C "$ROOT" rev-parse --short HEAD)"
git push -q
echo "Pushed. Build log: https://huggingface.co/spaces/$SPACE?logs=build"
