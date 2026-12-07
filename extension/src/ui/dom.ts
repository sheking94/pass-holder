/** Small DOM helpers shared by all views of popup.html. */
import { errorMessage } from "../error-messages.ts";
import { PIN_MAX_LENGTH } from "../pin-lock.ts";
import { copySecret, copyText } from "./copy.ts";
import { setStatus } from "./status.ts";

export { setStatus };

const app = document.getElementById("app")!;

export type Child = Node | string | false | undefined;

/** Small DOM helper: h("button", { class: "primary", onclick }, "Zapisz"). */
export function h<K extends keyof HTMLElementTagNameMap>(
  tag: K,
  props: Partial<Record<string, unknown>> = {},
  ...children: Child[]
): HTMLElementTagNameMap[K] {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value === undefined || value === false) continue;
    if (key.startsWith("on")) el.addEventListener(key.slice(2), value as EventListener);
    else if (key in el && key !== "list") (el as unknown as Record<string, unknown>)[key] = value;
    else el.setAttribute(key, String(value));
  }
  for (const child of children) if (child) el.append(child);
  return el;
}

/** Replaces the whole page with a new view. */
export function show(...children: Child[]) {
  app.replaceChildren(...children.filter((c): c is Node | string => Boolean(c)));
}

export function statusLine() {
  return h("div", { class: "status", role: "status" });
}

/** Runs an async action with the buttons disabled and errors shown in the status line. */
export async function busy(status: HTMLElement, message: string, action: () => Promise<void>) {
  // Buttons disabled before (e.g. „Pobierz” of a file that is not here) stay disabled afterwards.
  const buttons = [...app.querySelectorAll("button")].filter((b) => !b.disabled);
  buttons.forEach((b) => (b.disabled = true));
  setStatus(status, message);
  try {
    await action();
  } catch (error) {
    setStatus(status, errorMessage(error), true);
  } finally {
    buttons.forEach((b) => (b.disabled = false));
  }
}

/**
 * A helper button of a form (Pokaż/Ukryj, Kopiuj, Generuj, Usuń, + Dodaj…): type "button", so Enter in a field
 * does not click it, and out of the Tab order, so Tab moves from field to field. It still works with the mouse
 * and keeps its title/aria-label for screen readers. The form's own buttons (Zapisz, Anuluj…) stay in the Tab
 * order, after the last field.
 */
export function helperButton(props: Partial<Record<string, unknown>>, ...children: Child[]) {
  return h("button", { ...props, type: "button", tabindex: "-1" }, ...children);
}

/** An input that fills the row, followed by its buttons. */
function fieldRow(input: HTMLInputElement, ...buttons: HTMLElement[]): HTMLElement {
  return h("div", { class: "row" }, h("div", { class: "grow" }, input), ...buttons);
}

/** „Pokaż/Ukryj” for an input; while isSecret() is false the input stays plain text. */
function visibilityToggle(input: HTMLInputElement, title: string, isSecret: () => boolean) {
  const toggle = helperButton({ title });
  const setVisible = (visible: boolean) => {
    input.type = visible || !isSecret() ? "text" : "password";
    toggle.textContent = visible ? "Ukryj" : "Pokaż";
    toggle.setAttribute("aria-pressed", String(visible));
  };
  toggle.addEventListener("click", () => setVisible(input.type === "password"));
  return { toggle, setVisible };
}

/** A password input with a button that shows or hides what was typed. */
export function passwordField(input: HTMLInputElement) {
  const { toggle, setVisible } = visibilityToggle(input, "Pokaż lub ukryj hasło", () => true);
  setVisible(false);
  return { row: fieldRow(input, toggle), setVisible };
}

/**
 * A field with „Kopiuj” (unless options.copy is false) and, while secret, hidden behind „Pokaż/Ukryj”; copying a
 * secret clears the clipboard after a minute. setSecret(false) makes it a plain field (e.g. a custom field not
 * marked hidden).
 */
export function secretField(
  input: HTMLInputElement,
  what: string,
  status: HTMLElement,
  options: { copy?: boolean } = {},
) {
  let secret = true;
  const { toggle, setVisible } = visibilityToggle(input, `Pokaż lub ukryj: ${what}`, () => secret);
  const copy = helperButton(
    {
      title: `Kopiuj: ${what}`,
      onclick: () => {
        if (input.value === "") return setStatus(status, "Pole jest puste");
        void (secret ? copySecret : copyText)(input.value, what, status).catch((error: unknown) =>
          setStatus(status, errorMessage(error), true),
        );
      },
    },
    "Kopiuj",
  );
  const setSecret = (value: boolean) => {
    secret = value;
    toggle.hidden = !value;
    setVisible(false);
  };
  setSecret(true);
  return {
    row: options.copy === false ? fieldRow(input, toggle) : fieldRow(input, toggle, copy),
    setVisible,
    setSecret,
  };
}

/**
 * A PIN input: any characters, at most maxLength (a new PIN: PIN_MAX_LENGTH; the lock screen allows the
 * longer PIN of an older version, see pin-lock.ts). Text keyboard, because a PIN may have letters.
 */
export function pinInput(options: { autocomplete?: string; maxLength?: number } = {}) {
  const input = h("input", {
    type: "password",
    autocomplete: options.autocomplete ?? "off",
    class: "mono",
  });
  input.maxLength = options.maxLength ?? PIN_MAX_LENGTH;
  return input;
}

/**
 * A form whose submit button (and Enter in any of its inputs, except a textarea, where Enter is a new line)
 * runs onSubmit. Other buttons inside must have type "button" (helperButton), or Enter would click them too.
 */
export function form(onSubmit: () => void, ...children: Child[]) {
  return h(
    "form",
    {
      onsubmit: (event: Event) => {
        event.preventDefault();
        onSubmit();
      },
    },
    ...children,
  );
}

/** A button that asks "Na pewno?" on the first click and runs action on the second. */
export function confirmButton(
  label: string,
  props: Partial<Record<string, unknown>>,
  action: () => void,
  confirmLabel = "Na pewno? Kliknij ponownie",
) {
  let confirmed = false;
  const button = h(
    "button",
    {
      ...props,
      onclick: () => {
        if (!confirmed) {
          confirmed = true;
          button.textContent = confirmLabel;
          return;
        }
        action();
      },
    },
    label,
  );
  return button;
}

/**
 * An inline question box (window.confirm would block the extension): the text, then confirmLabel and „Anuluj”.
 * Either button removes the box; confirmLabel then runs onConfirm.
 */
export function confirmBox(text: string, confirmLabel: string, onConfirm: () => void): HTMLElement {
  const box: HTMLElement = h(
    "div",
    { class: "confirm-box", role: "alertdialog" },
    h("p", {}, text),
    h(
      "div",
      { class: "actions" },
      h(
        "button",
        {
          type: "button",
          class: "primary",
          onclick: () => {
            box.remove();
            onConfirm();
          },
        },
        confirmLabel,
      ),
      h("button", { type: "button", onclick: () => box.remove() }, "Anuluj"),
    ),
  );
  return box;
}
