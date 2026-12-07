// @vitest-environment happy-dom
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { icon } from "../../src/ui/icons.ts";

// happy-dom gives import.meta.url a non-file scheme; vitest runs in extension/.
const SRC = join(process.cwd(), "src/");

/** Every .ts file under src/, recursively. */
function sources(dir: string): string[] {
  return readdirSync(dir, { withFileTypes: true }).flatMap((d) =>
    d.isDirectory()
      ? sources(`${dir}${d.name}/`)
      : d.name.endsWith(".ts")
        ? [`${dir}${d.name}`]
        : [],
  );
}

describe("Material Symbols icons", () => {
  it("are inline SVG in the text colour, hidden from screen readers", () => {
    const svg = icon("key");
    expect(svg.namespaceURI).toBe("http://www.w3.org/2000/svg");
    expect(svg.getAttribute("viewBox")).toBe("0 -960 960 960");
    expect(svg.getAttribute("aria-hidden")).toBe("true");
    expect(svg.getAttribute("data-icon")).toBe("key");
    expect(svg.querySelector("path")!.getAttribute("d")).toMatch(/^M/);
  });

  it("the CSS paints them with currentColor, so both themes work", () => {
    const css = readFileSync(join(process.cwd(), "static/popup.css"), "utf8");
    expect(css).toMatch(/svg\.ms-icon\s*\{[^}]*fill:\s*currentColor/);
  });

  it("no emoji pictograms are left in the extension's code", () => {
    const pictogram = /\p{Extended_Pictographic}/u;
    const left = sources(SRC).filter((f) => pictogram.test(readFileSync(f, "utf8")));
    expect(left).toEqual([]);
  });
});
