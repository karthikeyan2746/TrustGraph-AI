#!/usr/bin/env bash
# Run the React dev server without Docker (Node 20.19+ or 22.12+).
set -euo pipefail
cd "$(dirname "$0")/../frontend"
[ -d node_modules ] || npm install
exec npm run dev
