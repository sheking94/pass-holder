# Responsywny interfejs wtyczki – plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans. Kroki z `- [ ]`.

**Goal:** wtyczka czytelna na dużych monitorach; w szerokiej karcie lista i wpis obok siebie.
**Architecture:** CSS w rem/em + `clamp()`; nowy moduł `extension/src/views/workspace.ts` trzyma
układ dwukolumnowy karty (panel listy, panel wpisu, stan „zmienione”); `list.ts` i `edit.ts` z niego korzystają.
**Tech Stack:** TypeScript, CSS, vitest + happy-dom, Playwright (zrzuty).
**Spec:** docs/archive/specs/2026-12-06-responsywna-wtyczka-design.md

## Global Constraints

- Popup: `body` 460 px, tekst 15 px. Karta: tekst `clamp(14px, 0.4vw + 8px, 18px)`, kolumna do 720 px, dwie kolumny od 1000 px.
- `body { font-size: 1rem }` jawnie (nadpisuje `extension_fonts.css` Chrome).
- Teksty interfejsu po polsku, kod/komentarze po angielsku (jak w repo).
- Bez zmian w tym, co otwiera się w popupie, a co w karcie.

## Review Focus

1. Zmiana szerokości okna karty przy otwartym wpisie – wpis nie znika, wąsko widać sam wpis.
2. Zapis wpisu w prawej kolumnie – lista odświeżona (nowa nazwa, „•”), wpis dalej otwarty.
3. Usunięcie wpisu w prawej kolumnie – panel pusty („Wybierz wpis z listy”), komunikat w statusie listy.
4. Tryb `?edit&type=…` (załączniki z popupu) – w karcie lista + ten wpis po prawej.
5. Okno pytania o zapis – treść mieści się bez przewijania w nowym rozmiarze okna.

---

### Task 1: CSS – rozmiary względne, popup, karta, panel zapisu

**Files:** Modify `extension/static/popup.css`, `extension/src/popup.ts`, `extension/src/save/prompt-window.ts` (PROMPT_WIDTH/HEIGHT).

- [ ] `popup.ts`: w karcie klasa `tab` także na `document.documentElement` (dla `font-size` na `html`).
- [ ] CSS: `:root` 15px, `html.tab` clamp; `body { font-size: 1rem; width: 460px }`; `body.tab { width: auto; max-width: 720px }`; px → rem/em (nagłówki, odstępy, panel zapisu).
- [ ] Klasy `.split`, `.split-list`, `.split-detail`, `.split-empty`, `body.detail-open` (wąsko), `li[aria-current]`.
- [ ] Okno pytania o zapis: większe (np. 440×500) i `body.panel` o stałym tekście 14 px.
- [ ] Commit.

### Task 2: Układ dwukolumnowy karty + niezapisane zmiany

**Files:** Create `extension/src/views/workspace.ts`; Modify `views/list.ts`, `views/edit.ts`, `views/locked.ts`; Test `extension/test/ui/workspace.test.ts`.

**Interfaces (Produces, workspace.ts):**
- `showSplit(listNodes: Child[]): void` – w karcie rysuje `.split` (lista + pusty panel wpisu).
- `detailPane(): HTMLElement | undefined` – panel wpisu, gdy `.split` jest na stronie.
- `showDetail(...children: Child[]): void`, `clearDetail(): void`.
- `markDirty(form: HTMLElement): void` – zdarzenia `input`/`change` ustawiają stan „zmienione”.
- `leaveDetail(then: () => void): void` – gdy zmienione: `confirmBox("Porzucić niezapisane zmiany?", "Porzuć", then)` w panelu; inaczej `then()`.
- `selectRow(id: string | undefined): void` – `aria-current` na wierszu.

- [ ] Testy (happy-dom, `history.replaceState(null, "", "?tab")` przed `setupPopup`):
  - `tab list shows the split with an empty detail pane` – `.split-list` i `.split-empty` „Wybierz wpis z listy”.
  - `opening an entry fills the detail pane and keeps the list` – po kliknięciu „Bank”: `h1` „Edytuj login” w `.split-detail`, lista nadal widoczna, wiersz z `aria-current="true"`.
  - `saving keeps the entry open and refreshes the list` – zmiana nazwy na „Bank 2”, „Zapisz” → lista ma „Bank 2”, panel dalej formularz tego wpisu.
  - `deleting empties the detail pane`.
  - `a changed form asks before another entry opens` – wpisz w nazwę, kliknij „Poczta” → `.confirm-box` „Porzucić niezapisane zmiany?”; „Porzuć” → formularz „Poczta”.
  - `edit mode opens the list with the entry on the right` (`?edit&type=login&id=l1`).
  - `popup has no split` (bez `?tab`).
- [ ] Implementacja; `leaveForm` w trybie split: zapis → `list({message,type})` + `edit(type,id)`; anuluj → `list({type})`.
- [ ] `npm test -w extension`, `npm run typecheck -w extension`, lint; commit.

### Task 3: Zrzuty i sprawdzanie rozmiarów

**Files:** Modify `extension/scripts/screenshots.mjs`, `extension/test/screens/harness.ts`.

- [ ] Popup w 460 px; panel zapisu w nowym rozmiarze; nowe zrzuty karty 1920/2560/3840 px (lista + wpis), wąska karta 900 px.
- [ ] Sprawdzenia: brak poziomego przewijania; w ≥ 1000 px `.split-list` i `.split-detail` obok siebie (różne `offsetLeft`); tekst w karcie 2560 px = 18 px.
- [ ] Zrzuty do `/mnt/project-files/wtyczka-v3.1/`; commit.

### Task 4: Dokumentacja i PR

- [ ] ARCHITEKTURA „Widoki wtyczki” (workspace.ts, układ), FUNKCJE (dwie kolumny, rozmiary), TESTY (nowe testy + ręczny T34: Windows, monitor > 1080p, popup i karta, zmiana szerokości okna).
- [ ] PR, przypisanie, prośba o przegląd.
