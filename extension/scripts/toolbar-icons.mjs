/**
 * Draws the extension's toolbar icons (static/icons/icon-<size>.png): the Material Symbols "key" from
 * src/ui/icons.ts, white on the accent blue. Run again only when the icon changes:
 *   node scripts/toolbar-icons.mjs   (needs Playwright with Chromium; not a dependency of the extension)
 */
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";

const { chromium } = createRequire(import.meta.url)("playwright");

const source = readFileSync(new URL("../src/ui/icons.ts", import.meta.url), "utf8");
const key = /^\s*key: "([^"]+)"/m.exec(source)?.[1];
if (!key) throw new Error("No key icon in src/ui/icons.ts");

const browser = await chromium.launch();
for (const size of [16, 32, 48, 128]) {
  const page = await browser.newPage({ viewport: { width: size, height: size } });
  await page.setContent(
    `<body style="margin:0"><svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}"` +
      ` viewBox="0 0 960 960"><rect width="960" height="960" rx="200" fill="#2463eb"/>` +
      `<g transform="translate(96 864) scale(0.8)"><path fill="#fff" d="${key}"/></g></svg></body>`,
  );
  const out = new URL(`../static/icons/icon-${size}.png`, import.meta.url);
  await page.screenshot({ path: out.pathname, omitBackground: true });
}
await browser.close();
