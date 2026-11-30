const fs = require("node:fs");
const path = require("node:path");

const sourceDir = path.join(__dirname, "..", "src", "codegen");
const targetDir = path.join(__dirname, "..", "types", "codegen");

fs.mkdirSync(targetDir, { recursive: true });

for (const fileName of fs.readdirSync(sourceDir)) {
  fs.copyFileSync(
    path.join(sourceDir, fileName),
    path.join(targetDir, fileName),
  );
}
