import { build } from "vite";
import { writeFileSync } from "node:fs";
const { output } = await build({
  build: {
    write: false,
    assetsInlineLimit: 5000000,
    rollupOptions: { output: { inlineDynamicImports: true } },
  },
});
const js = output
  .find((x) => x.type === "chunk")
  .code.replaceAll(/<\/script/gi, "<\\/script");
const css = output.find((x) => x.fileName.endsWith(".css")).source;
writeFileSync(
  "PawDay.html",
  '<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>爪伴 PawDay</title><style>body{margin:0}' +
    css +
    '</style><body><div id="app"></div><script type="module">' +
    js +
    "</script></body></html>",
);
