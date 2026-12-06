// @vitest-environment happy-dom
import { p2p } from "@passholder/core";
import { afterEach, describe, expect, it } from "vitest";
import { byText, click, settle, setupPopup, teardownPopup } from "./fake-chrome.ts";

afterEach(() => {
  teardownPopup();
  history.replaceState({}, "", "/");
});

function login(name: string, username: string): p2p.EntryContent {
  const l = p2p.emptyLogin(name);
  return { ...l, fields: { ...l.fields, username, password: "x" } };
}

const ENTRIES = [
  { id: "l1", content: login("Bank", "jan") },
  { id: "l2", content: login("Poczta", "ola") },
];

/** The extension in a tab (?tab), unlocked, showing the list. */
async function inTab() {
  history.replaceState({}, "", "/?tab");
  const ctx = await setupPopup(ENTRIES);
  const { listView } = await import("../../src/views/list.ts");
  listView();
  return ctx;
}

const detail = (app: Element) => app.querySelector<HTMLElement>(".split-detail")!;
const entryButton = (app: Element, name: string) =>
  [...app.querySelectorAll<HTMLElement>(".split-list button.entry-open")].find(
    (b) => b.querySelector(".name")?.textContent?.replace(/ •$/, "") === name,
  )!;
const names = (app: Element) =>
  [...app.querySelectorAll(".split-list .entries .name")].map((n) =>
    n.textContent!.replace(/ •$/, ""),
  );
const nameField = (app: Element) => detail(app).querySelector<HTMLInputElement>("input")!;
const current = (app: Element) =>
  [...app.querySelectorAll<HTMLElement>("li[aria-current='true']")].map((li) => li.dataset.id);
function typeInto(input: HTMLInputElement, value: string) {
  input.value = value;
  input.dispatchEvent(new Event("input", { bubbles: true }));
}

describe("tab workspace", () => {
  it("shows the list with an empty entry pane", async () => {
    const { app } = await inTab();
    expect(app.querySelector(".split")).not.toBeNull();
    expect(names(app)).toEqual(["Bank", "Poczta"]);
    expect(detail(app).textContent).toBe("Wybierz wpis z listy albo dodaj nowy.");
    expect(app.querySelector(".split")!.classList.contains("detail-open")).toBe(false);
  }, 30_000);

  it("opens an entry on the right and keeps the list", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => detail(app).querySelector("h1")?.textContent === "Edytuj login");
    expect(nameField(app).value).toBe("Bank");
    expect(names(app)).toEqual(["Bank", "Poczta"]);
    expect(current(app)).toEqual(["l1"]);
    expect(app.querySelector(".split")!.classList.contains("detail-open")).toBe(true);
  }, 30_000);

  it("saving keeps the entry open and refreshes the list", async () => {
    const { app, store } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => nameField(app));
    typeInto(nameField(app), "Bank 2");
    await click(byText(detail(app), "Zapisz"));
    await settle(() => names(app).includes("Bank 2"));
    await settle(() => nameField(app)?.value === "Bank 2");
    expect(store.getEntry("l1")!.data.name).toBe("Bank 2");
    expect(current(app)).toEqual(["l1"]);
    expect(app.querySelector(".split-list .status")!.textContent).toMatch(/^Zapisano lokalnie/);
  }, 30_000);

  it("a new entry saved on the right stays open with its new id", async () => {
    const { app } = await inTab();
    await click(byText(app, "+ Dodaj"));
    await settle(() => detail(app).querySelector("h1")?.textContent === "Nowy login");
    typeInto(nameField(app), "Sklep");
    typeInto(detail(app).querySelector<HTMLInputElement>("input[type=password]")!, "tajne");
    await click(byText(detail(app), "Zapisz"));
    await settle(() => detail(app).querySelector("h1")?.textContent === "Edytuj login");
    expect(names(app)).toContain("Sklep");
    expect(current(app)).toHaveLength(1);
  }, 30_000);

  it("deleting empties the entry pane", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => nameField(app));
    const remove = byText(detail(app), "Usuń");
    await click(remove);
    await click(remove);
    await settle(() => !names(app).includes("Bank"));
    expect(detail(app).textContent).toBe("Wybierz wpis z listy albo dodaj nowy.");
    expect(app.querySelector(".split-list .status")!.textContent).toMatch(/^Usunięto lokalnie/);
  }, 30_000);

  it("„Anuluj” empties the entry pane", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => nameField(app));
    await click(byText(detail(app), "Anuluj"));
    expect(detail(app).textContent).toBe("Wybierz wpis z listy albo dodaj nowy.");
    expect(current(app)).toEqual([]);
  }, 30_000);

  it("asks before a changed form is left for another entry", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => nameField(app));
    typeInto(nameField(app), "Bank zmieniony");
    await click(entryButton(app, "Poczta"));
    const box = detail(app).querySelector(".confirm-box")!;
    expect(box.textContent).toContain("Masz niezapisane zmiany. Porzucić je?");
    expect(nameField(app).value).toBe("Bank zmieniony");
    await click(byText(box as Element, "Anuluj"));
    expect(detail(app).querySelector(".confirm-box")).toBeNull();
    expect(nameField(app).value).toBe("Bank zmieniony");

    await click(entryButton(app, "Poczta"));
    await click(byText(detail(app).querySelector(".confirm-box")!, "Porzuć"));
    await settle(() => nameField(app)?.value === "Poczta");
    expect(current(app)).toEqual(["l2"]);
  }, 30_000);

  it("an unchanged form is left without a question", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Bank"));
    await settle(() => nameField(app));
    await click(entryButton(app, "Poczta"));
    await settle(() => nameField(app)?.value === "Poczta");
    expect(detail(app).querySelector(".confirm-box")).toBeNull();
  }, 30_000);

  it("keeps the mark on the open entry while searching", async () => {
    const { app } = await inTab();
    await click(entryButton(app, "Poczta"));
    await settle(() => nameField(app));
    const search = app.querySelector<HTMLInputElement>("input[type=search]")!;
    typeInto(search, "Pocz");
    expect(names(app)).toEqual(["Poczta"]);
    expect(current(app)).toEqual(["l2"]);
  }, 30_000);
});

describe("popup", () => {
  it("has no workspace: an entry replaces the list", async () => {
    const { app } = await setupPopup(ENTRIES);
    const { listView } = await import("../../src/views/list.ts");
    listView();
    expect(app.querySelector(".split")).toBeNull();
    await click(byText(app, "+ Dodaj"));
    await settle(() => app.querySelector("h1")?.textContent === "Nowy login");
    expect(app.querySelector("ul.entries")).toBeNull();
  }, 30_000);
});
