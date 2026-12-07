// Screenshots of the popup with sample entries of every type: node extension/scripts/screenshots.mjs <dir>
// Bundles test/screens/harness.ts, opens it with popup.css in Chromium (Playwright): the popup 460 px wide, the
// save question window, then the extension in a tab at 900, 1920, 2560 and 3840 px (index.html?tab). Checks
// every shot: no horizontal scroll, the tabs in one row, the list no higher than the popup with its buttons in one row, secrets masked (except the revealed one), the save
// question fits its window; in a tab the list and the entry side by side from 1000 px, the text size.
import { build } from "esbuild";
import { copyFileSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const outDir = process.argv[2];
if (!outDir) {
  console.error("Usage: node extension/scripts/screenshots.mjs <dir>");
  process.exit(2);
}
const root = fileURLToPath(new URL("../", import.meta.url));
const { chromium } = createRequire(import.meta.url)("playwright");

const pageDir = mkdtempSync(join(tmpdir(), "passholder-screens-"));
await build({
  entryPoints: [join(root, "test/screens/harness.ts")],
  bundle: true,
  format: "iife", // a module script would not load from file://
  target: "chrome120",
  outfile: join(pageDir, "harness.js"),
  logLevel: "warning",
});
copyFileSync(join(root, "static/popup.css"), join(pageDir, "popup.css"));
writeFileSync(
  join(pageDir, "index.html"),
  `<!doctype html>
<html lang="pl"><head><meta charset="utf-8"><title>PassHolder</title><link rel="stylesheet" href="popup.css"></head>
<body><main id="app"></main><script src="harness.js"></script></body></html>`,
);

const SHOTS = [
  ["01-loginy.png", (s) => s.show("login")],
  ["02-kontakty.png", (s) => s.show("contact")],
  ["03-karty.png", (s) => s.show("card")],
  ["04-notatki.png", (s) => s.show("note")],
  ["05-dokumenty.png", (s) => s.show("document")],
  ["06-formularz-login.png", (s) => s.openForm("login")],
  ["07-formularz-kontakt.png", (s) => s.openForm("contact")],
  ["08-formularz-karta.png", (s) => s.openForm("card")],
  ["09-formularz-dokument.png", (s) => s.openForm("document")],
  [
    "10-pole-ukryte-pokazane.png",
    async (s) => {
      await s.openForm("login");
      s.revealCustom();
    },
  ],
  ["11-import-eksport.png", (s) => s.openTransfer()],
  ["12-pasujace.png", (s) => s.show("login")],
  ["13-karta-wypelnij.png", (s) => s.show("card")],
  ["14-panel-zapisz.png", (s) => s.openPrompt("create")],
  ["15-panel-aktualizuj.png", (s) => s.openPrompt("update")],
  ["16-panel-zablokowany.png", (s) => s.openPrompt(null, true)],
  ["17-ustawienia-zapisu.png", (s) => s.openSaveSettings()],
  ["18-eksport-zip.png", (s) => s.openZipExport()],
  ["19-import-zip.png", (s) => s.importZip()],
  ["24-dluga-lista.png", (s) => s.showLongList()],
];
// The save question window (save/prompt-window.ts, 460 × 440 with its frame): its page is about 444 × 390
// (Windows title bar and borders); the content must fit without scrolling.
const PANEL_SHOTS = new Set([
  "14-panel-zapisz.png",
  "15-panel-aktualizuj.png",
  "16-panel-zablokowany.png",
]);
const POPUP_WIDTH = 460;
const PANEL_WIDTH = 444;
const PANEL_HEIGHT = 390;

mkdirSync(resolve(outDir), { recursive: true });
const browser = await chromium.launch();
const problems = [];
try {
  const page = await browser.newPage({
    viewport: { width: POPUP_WIDTH, height: 600 },
    deviceScaleFactor: 2,
  });
  page.on("pageerror", (error) => problems.push(`page error: ${error.message}`));
  page.on("console", (m) => m.type() === "error" && problems.push(`console: ${m.text()}`));
  await page.goto(pathToFileURL(join(pageDir, "index.html")).href);
  await page.waitForFunction(() => window.__screens, null, { timeout: 60_000 });
  await page.evaluate(() => window.__screens);
  for (const [file, action] of SHOTS) {
    const panel = PANEL_SHOTS.has(file);
    await page.setViewportSize(
      panel ? { width: PANEL_WIDTH, height: PANEL_HEIGHT } : { width: POPUP_WIDTH, height: 600 },
    );
    await page.evaluate(`window.__screens.then((s) => (${action.toString()})(s))`);
    // The focused search or name field would show a caret blinking in and out of the shots.
    await page.evaluate(() => document.activeElement?.blur());
    const check = await page.evaluate(() => ({
      overflow: document.documentElement.scrollWidth - document.documentElement.clientWidth,
      tabRows: new Set([...document.querySelectorAll(".tabs button")].map((b) => b.offsetTop)).size,
      clippedTabs: [...document.querySelectorAll(".tabs button")]
        .filter((b) => b.scrollWidth > b.clientWidth)
        .map((b) => b.title),
      // The list in the popup: the page no higher than the popup, the buttons under the list in one row.
      pageHeight: document.documentElement.scrollHeight,
      listView: Boolean(document.querySelector(".list-view")),
      actionRows: new Set(
        [...document.querySelectorAll(".list-actions button")].map((b) => b.offsetTop),
      ).size,
      // A secret field still masked shows „Pokaż”; one shown as text while its toggle says „Pokaż” is a bug.
      revealed: [...document.querySelectorAll(".row")].filter((row) => {
        const toggle = [...row.children].find(
          (c) => c.tagName === "BUTTON" && !c.hidden && /^(Pokaż|Ukryj)$/.test(c.textContent),
        );
        return toggle && row.querySelector("input")?.type !== "password";
      }).length,
    }));
    if (panel) {
      const height = await page.evaluate(() => document.documentElement.scrollHeight);
      if (height > PANEL_HEIGHT)
        problems.push(
          `${file}: panel content ${height} px high, the window shows ${PANEL_HEIGHT} px`,
        );
    }
    if (check.overflow > 0) problems.push(`${file}: horizontal scroll of ${check.overflow} px`);
    if (check.listView && check.pageHeight > 600)
      problems.push(`${file}: popup content ${check.pageHeight} px high, the popup shows 600 px`);
    if (check.listView && check.actionRows !== 1)
      problems.push(`${file}: buttons under the list in ${check.actionRows} rows`);
    if (check.clippedTabs.length)
      problems.push(`${file}: tab labels cut off: ${check.clippedTabs.join(", ")}`);
    if (check.tabRows > 1) problems.push(`${file}: tabs in ${check.tabRows} rows`);
    const expectRevealed = file.startsWith("10-") ? 1 : 0;
    if (check.revealed !== expectRevealed)
      problems.push(`${file}: ${check.revealed} secret field(s) shown, expected ${expectRevealed}`);
    await page.screenshot({ path: join(resolve(outDir), file), fullPage: true });
    console.log(`${file}`);
  }
  await page.close();

  // The extension in a tab: [file, viewport width, height, expected text size in px, two columns].
  const TAB_SHOTS = [
    ["20-karta-900.png", 900, 1000, 14, false],
    ["21-karta-1920.png", 1920, 1080, 15.68, true],
    ["22-karta-2560.png", 2560, 1440, 18.24, true],
    ["23-karta-3840.png", 3840, 2160, 22, true],
  ];
  for (const [file, width, height, fontSize, twoColumns] of TAB_SHOTS) {
    const tab = await browser.newPage({ viewport: { width, height }, deviceScaleFactor: 1 });
    tab.on("pageerror", (error) => problems.push(`${file} page error: ${error.message}`));
    await tab.goto(pathToFileURL(join(pageDir, "index.html")).href + "?tab");
    await tab.waitForFunction(() => window.__screens, null, { timeout: 60_000 });
    await tab.evaluate(() => window.__screens.then((s) => s.openWorkspace("login")));
    await tab.evaluate(() => document.activeElement?.blur());
    const check = await tab.evaluate(() => {
      const list = document.querySelector(".split-list");
      const detail = document.querySelector(".split-detail");
      const visible = (el) => Boolean(el && el.offsetWidth > 0);
      return {
        overflow: document.documentElement.scrollWidth - document.documentElement.clientWidth,
        fontSize: parseFloat(getComputedStyle(document.body).fontSize),
        listShown: visible(list),
        detailShown: visible(detail),
        sideBySide: visible(list) && visible(detail) && list.offsetTop === detail.offsetTop,
      };
    });
    if (check.overflow > 0) problems.push(`${file}: horizontal scroll of ${check.overflow} px`);
    if (Math.abs(check.fontSize - fontSize) > 0.1)
      problems.push(`${file}: text ${check.fontSize} px, expected ${fontSize} px`);
    if (twoColumns && !check.sideBySide) problems.push(`${file}: list and entry not side by side`);
    if (!twoColumns && (check.listShown || !check.detailShown))
      problems.push(`${file}: narrow tab should show only the open entry`);
    await tab.screenshot({ path: join(resolve(outDir), file) });
    console.log(`${file}`);
    await tab.close();
  }
} finally {
  await browser.close();
  rmSync(pageDir, { recursive: true, force: true });
}
if (problems.length) {
  console.error(problems.join("\n"));
  process.exit(1);
}
