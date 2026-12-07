// @vitest-environment happy-dom
// Tab and Enter in the forms: Tab skips the helper buttons (Pokaż, Kopiuj, Generuj, Usuń, + Dodaj…), Enter in a
// field submits the whole form.
import { afterEach, describe, expect, it } from "vitest";
import { emptyContent } from "../../src/entry-types.ts";
import type { SavePromptInfo } from "../../src/save/messages.ts";
import { PASSWORD } from "../fake-phone.ts";
import { byText, click, settle, setupPopup, teardownPopup } from "./fake-chrome.ts";

afterEach(teardownPopup);

/**
 * What Chrome does on Enter in a text field (implicit submission, HTML spec): it clicks the form's first submit
 * button, unless that one is disabled. happy-dom has no implicit submission, so the test does the same.
 */
async function pressEnter(field: HTMLInputElement): Promise<void> {
  const form = field.form;
  expect(form, "the field is in a <form>").toBeTruthy();
  const submit = form!.querySelector<HTMLButtonElement>("button[type=submit]");
  expect(submit, "the form has a submit button").toBeTruthy();
  if (!submit!.disabled) await click(submit!);
}

/** The buttons a Tab reaches inside root, by their text (or aria-label). */
function tabbableButtons(root: Element): string[] {
  return [...root.querySelectorAll("button")]
    .filter((b) => b.tabIndex >= 0 && !b.hidden)
    .map((b) => b.getAttribute("aria-label") ?? b.textContent!.trim());
}

function fill(el: HTMLInputElement, value: string) {
  el.value = value;
  el.dispatchEvent(new Event("input"));
}

const SAVED = "Zapisano lokalnie. Zsynchronizuj, gdy telefon będzie w trybie Synchronizacja.";

describe("entry form", () => {
  it("Tab reaches the fields and then only Zapisz and Anuluj; Enter in the password saves", async () => {
    const { app, store } = await setupPopup();
    const { editView } = await import("../../src/views/edit.ts");
    await editView("login");
    const form = app.querySelector("form")!;
    // Rows of the lists and custom fields, so their „Usuń” and „Pokaż/Kopiuj” are there too.
    await click(byText(app, "+ Dodaj adres"));
    await click(byText(app, "+ Dodaj pole"));

    expect(tabbableButtons(form)).toEqual(["Zapisz", "Anuluj"]);
    for (const field of form.querySelectorAll("input:not([type=file]), textarea"))
      expect((field as HTMLInputElement).tabIndex).toBe(0);

    const [name, , password] = [...form.querySelectorAll<HTMLInputElement>("input")];
    fill(name!, "Poczta");
    fill(password!, "sekret");
    expect(password!.type).toBe("password");
    await pressEnter(password!);
    await settle(() => app.querySelector(".status")?.textContent === SAVED);
    expect(store.listEntries("login")[0]!.data.name).toBe("Poczta");
  }, 30_000);

  it("in an existing entry Usuń stays a plain button (Enter does not click it)", async () => {
    const { app } = await setupPopup([
      { id: "n1", content: { ...emptyContent("note"), name: "Notatka" } },
    ]);
    const { editView } = await import("../../src/views/edit.ts");
    await editView("note", "n1");
    expect(byText(app, "Usuń").getAttribute("type")).toBe("button");
    const buttons = [...app.querySelectorAll("form button")] as HTMLButtonElement[];
    expect(buttons.filter((b) => b.type === "submit").map((b) => b.textContent)).toEqual([
      "Zapisz",
    ]);
  });
});

describe("lock screen", () => {
  it("Pokaż is skipped by Tab; Enter in the password unlocks", async () => {
    const { app, store } = await setupPopup();
    await store.lock();
    const { showLocked } = await import("../../src/views/locked.ts");
    await showLocked();
    const password = app.querySelector<HTMLInputElement>("input[type=password]")!;
    expect(byText(app, "Pokaż").tabIndex).toBe(-1);
    fill(password, PASSWORD);
    await pressEnter(password);
    await settle(() => app.querySelector(".tabs"), 30_000);
  }, 60_000);
});

describe("save question", () => {
  const INFO: SavePromptInfo = {
    id: "c1",
    host: "sklep.example.com",
    username: "jan",
    password: "s3cret",
    decision: "create",
    locked: false,
  };

  it("Tab skips Pokaż and Zamknij; Enter in a field is „Zapisz”", async () => {
    const { app, messages } = await setupPopup([], {
      activeTab: { id: 7, url: "https://sklep.example.com/login" },
      saveInfo: INFO,
    });
    const { showUnlocked } = await import("../../src/views/locked.ts");
    await showUnlocked();
    await settle(() => app.textContent?.includes("Nowy login"));
    const form = app.querySelector("form.save-prompt")!;
    expect(tabbableButtons(form)).toEqual(["Zapisz", "Nie teraz", "Nigdy dla tej strony"]);
    await pressEnter(form.querySelector<HTMLInputElement>("input[aria-label=Login]")!);
    await settle(() => app.textContent?.includes("Zapisano login."));
    expect(messages).toContainEqual(
      expect.objectContaining({ type: "save-answer", answer: "save" }),
    );
  });

  it("Enter does nothing while „Zapisz” is off (empty password)", async () => {
    const { app, messages } = await setupPopup([], {
      activeTab: { id: 7, url: "https://sklep.example.com/login" },
      saveInfo: INFO,
    });
    const { showUnlocked } = await import("../../src/views/locked.ts");
    await showUnlocked();
    await settle(() => app.textContent?.includes("Nowy login"));
    const password = app.querySelector<HTMLInputElement>(
      "form.save-prompt input[aria-label=Hasło]",
    )!;
    fill(password, "");
    await pressEnter(password);
    expect(messages).not.toContainEqual(expect.objectContaining({ type: "save-answer" }));
  });
});
