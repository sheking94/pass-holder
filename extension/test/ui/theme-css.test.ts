import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

const css = readFileSync(new URL("../../static/popup.css", import.meta.url), "utf8");

/** Declarations of the first rule whose selector list is exactly `selectors` (comments removed). */
function rule(selectors: string[]): Record<string, string> {
  const plain = css.replace(/\/\*[\s\S]*?\*\//g, "");
  for (const match of plain.matchAll(/([^{}]+)\{([^{}]*)\}/g)) {
    const list = (match[1] ?? "").split(",").map((s) => s.trim());
    if (list.join(",") !== selectors.join(",")) continue;
    return Object.fromEntries(
      (match[2] ?? "")
        .split(";")
        .map((d) => d.split(":").map((s) => s.trim()))
        .filter(([name, value]) => name && value),
    );
  }
  throw new Error(`no rule for ${selectors.join(", ")}`);
}

describe("dark theme drop-down lists", () => {
  it("give the select and its options solid theme colours, so the open list is not light text on white", () => {
    expect(rule(["select", "option", "optgroup"])).toMatchObject({
      "background-color": "var(--bg)",
      color: "var(--fg)",
    });
  });
});
