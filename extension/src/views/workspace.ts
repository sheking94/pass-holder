/**
 * The whole extension in a tab: the list and the open entry side by side (popup.css shows them in two
 * columns from 1000 px; narrower, the entry while one is open, otherwise the list). The popup keeps one view
 * at a time (ui/dom.ts show()).
 *
 * Module state on purpose, like the list's current tab: one page, one workspace at a time.
 */
import { confirmBox, h, show, type Child } from "../ui/dom.ts";

interface Split {
  root: HTMLElement;
  detail: HTMLElement;
}

let split: Split | undefined;
/** The entry open on the right (its row is marked in the list); undefined for a new one or none. */
let selectedId: string | undefined;
/** The form on the right was changed since it was opened. */
let changed = false;

export const EMPTY_DETAIL = "Wybierz wpis z listy albo dodaj nowy.";
export const LEAVE_QUESTION = "Masz niezapisane zmiany. Porzucić je?";

/** The workspace if it is the page shown now (another view may have replaced it). */
function current(): Split | undefined {
  return split?.root.isConnected ? split : undefined;
}

/** Shows the list on the left and an empty entry pane on the right. */
export function showSplit(...listNodes: Child[]): void {
  const list = h("section", { class: "split-list", "aria-label": "Lista wpisów" }, ...listNodes);
  const detail = h("section", { class: "split-detail", "aria-label": "Wpis" });
  split = { root: h("div", { class: "split" }, list, detail), detail };
  show(split.root);
  clearDetail();
}

/** True while the workspace is shown: the entry form then goes to the right pane (showDetail). */
export function hasDetailPane(): boolean {
  return current() !== undefined;
}

/** Shows the form of this entry (undefined: a new one) on the right; any input or change marks it changed. */
export function showDetail(entryId: string | undefined, ...children: Child[]): void {
  const s = current();
  if (!s) return;
  const form = h("div", { class: "detail-form" }, ...children);
  const markChanged = () => (changed = true);
  form.addEventListener("input", markChanged);
  form.addEventListener("change", markChanged);
  s.detail.replaceChildren(form);
  s.detail.scrollTop = 0;
  s.root.classList.add("detail-open");
  changed = false;
  selectRow(entryId);
}

/** Empties the right pane. */
export function clearDetail(): void {
  const s = current();
  if (!s) return;
  s.detail.replaceChildren(h("p", { class: "split-empty" }, EMPTY_DETAIL));
  s.root.classList.remove("detail-open");
  changed = false;
  selectRow(undefined);
}

/**
 * Runs next (opening another entry or a new one) at once, or, while the form on the right has unsaved changes,
 * after „Porzuć” in a question above the form.
 */
export function leaveDetail(next: () => void): void {
  const s = current();
  if (!s || !changed) return next();
  if (s.detail.querySelector(".leave-question")) return;
  const box = confirmBox(LEAVE_QUESTION, "Porzuć", next);
  box.classList.add("leave-question");
  s.detail.prepend(box);
  s.detail.scrollTop = 0;
}

/** Marks the row of this entry in the list (aria-current); again after the list is drawn anew. */
export function selectRow(entryId: string | undefined): void {
  selectedId = entryId;
  markSelectedRow();
}

/** Re-applies the mark after the list rows were replaced (search, tab, sync). */
export function markSelectedRow(): void {
  const s = current();
  if (!s) return;
  for (const row of s.root.querySelectorAll<HTMLElement>("li[data-id]")) {
    if (row.dataset.id === selectedId) row.setAttribute("aria-current", "true");
    else row.removeAttribute("aria-current");
  }
}
