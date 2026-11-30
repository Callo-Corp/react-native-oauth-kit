#!/bin/sh
set -eu

app_dir="$1"
library_dir=$(cd "$(dirname "$0")/.." && pwd)

cd "$app_dir"

echo "node-linker=hoisted" > .npmrc

node -e '
const fs = require("node:fs");

const packageJson = JSON.parse(fs.readFileSync("package.json", "utf8"));

packageJson.pnpm = {
  onlyBuiltDependencies: ["@callo-corp/react-native-oauth-kit"],
};

fs.writeFileSync("package.json", JSON.stringify(packageJson, null, 2));
'

pnpm install
pnpm add "github:$GITHUB_REPOSITORY#$GITHUB_SHA"

cp "$library_dir/e2e/App.tsx" App.tsx
