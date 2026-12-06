# Ręczne wyszukiwanie w autouzupełnianiu Androida – plan implementacji

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Podpowiedź „Szukaj w PassHolder” i ekran wyszukiwania z „Wpisz” / kopiowaniem w autouzupełnianiu Androida.

**Architecture:** Rdzeń (`core/autofill/Planner.kt`) daje listę wpisów typu grupy i wartości jednego wpisu dla pól.
Usługa dokłada dataset z własną blokadą (`setAuthentication`) prowadzący do nowego `AutofillSearchActivity`.
`AutofillUnlockActivity` bez dopasowań zostaje otwarte z tym samym ekranem (`AfterUnlock.Stay`).

**Tech Stack:** Kotlin, Jetpack Compose, Android Autofill API (API 26+, pasek klawiatury API 30+), Robolectric + Roborazzi.

**Spec:** `docs/archive/specs/2026-12-06-szukaj-w-autouzupelnianiu-design.md`

## Global Constraints

- Teksty: „Szukaj w PassHolder”, „Szukaj…”, „Wpisz”, „Anuluj”, „Kopiuj login”, „Kopiuj hasło”, „Kopiuj numer”,
  „Kopiuj CVC”, „Kopiuj e-mail”, „Kopiuj telefon”, „Nic nie pasuje.”
- Hasło i CVC kopiowane przez `SecureClipboard.copyPassword` (czyszczenie po 1 min), reszta `copyText`.
- „Wpisz” karty nieaktywne, gdy `cardAllowed(request)` = false (D3).
- `FLAG_SECURE`, blokada D1 bez zmian (dziedziczone z `AutofillAuthActivity`).
- Podpowiedź „Szukaj…” tylko gdy w sejfie jest ≥1 wpis typu grupy (moja decyzja: pusta lista nic nie daje); przy
  zamkniętym sejfie bez zmian (tylko „Odblokuj PassHolder”).
- Testy UI: jedna klasa = jeden `@Test` (Compose przecieka między testami).

## Review Focus

- Obrót ekranu na liście wyszukiwania: lista i fraza zostają (wpisy w ViewModelu), sejf nie blokuje się.
- Sejf zablokowany (60 s) przy otwartej liście: ekran wraca do odblokowania, odszyfrowane wpisy znikają (`onLockedWhileOpen`).
- Wpis bez wartości dla pól (login z pustym hasłem na ekranie tylko z hasłem): „Wpisz” nieaktywne, kopiowanie działa.
- „Szukaj…” stuknięte, gdy sejf w międzyczasie zablokowany: najpierw odblokowanie, potem lista.
- Pasek klawiatury: „Szukaj…” przypięte, nie zjada miejsca dopasowań (indeks po ostatnim dopasowaniu).

---

### Task 1: Rdzeń – kandydaci i wartości jednego wpisu

**Files:**
- Modify: `android/core/src/main/kotlin/io/github/sheking94/passholder/core/autofill/Planner.kt`
- Test: `android/core/src/test/kotlin/io/github/sheking94/passholder/core/autofill/PlannerTest.kt`

**Interfaces:**
- Produces: `fun searchCandidates(group: FillGroup, entries: List<PhoneEntry>): List<PhoneEntry>` (wszystkie wpisy typu
  grupy, kolejność wejścia, bez limitu 10); `fun <Id> datasetFor(plan: FillRequestPlan<Id>, request: AppRequest, entry: PhoneEntry): DatasetSpec<Id>?`
  (null: brak wartości dla pól albo karta i `!cardAllowed`). `planDatasets` używa `datasetFor`.

- [ ] Testy: `searchCandidates` zwraca 12 loginów z 12 (bez limitu) i nie zwraca kart dla LOGIN; `datasetFor` dla
  loginu spoza domeny zwraca wartości username/password; dla karty na `http` zwraca null; dla loginu z pustym hasłem
  na planie z samym polem hasła zwraca null.
- [ ] `./gradlew :core:test --tests '*PlannerTest*'` – FAIL, implementacja, PASS, commit.

### Task 2: Podpowiedź „Szukaj w PassHolder” w odpowiedzi

**Files:**
- Modify: `app/.../autofill/ResponseBuilder.kt`, `app/.../autofill/PassHolderAutofillService.kt`, `app/.../UiTexts.kt`
- Test: `app/src/test/.../autofill/FillLogicTest.kt`

**Interfaces:**
- Produces: `UiTexts.SEARCH_TITLE = "Szukaj w PassHolder"`; `internal fun searchPendingIntent(context: Context): PendingIntent`
  (requestCode 2, `FLAG_UPDATE_CURRENT or FLAG_MUTABLE`, `AutofillSearchActivity`); `ResponseBuilder.datasets(specs, save, search: SearchSpec?)`
  gdzie `class SearchSpec(val ids: List<AutofillId>, val auth: IntentSender)`; dataset: `setValue(id, null)` dla
  każdego id, `setAuthentication(auth)`, inline z `isPinned = true` pod indeksem `specs.size`.
- `datasetsFor` → także `searchCandidates(...).isNotEmpty()`; `buildFillResponse` i `respond` dostają parametr
  `search: () -> IntentSender`.

- [ ] Testy w `FillLogicTest`: odblokowany z dopasowaniem → datasetów = dopasowania + 1, ostatni ma `authentication`;
  odblokowany bez dopasowania z innym loginem → 1 dataset (szukaj) + SaveInfo; sejf bez loginów → brak datasetów.
  Istniejący test „no matching entry gives save info only” zmienić na sejf bez wpisów typu grupy.
- [ ] Uruchom `:app:testDebugUnitTest --tests '*FillLogicTest*'`, commit.

### Task 3: Ekran wyszukiwania

**Files:**
- Create: `app/.../ui/AutofillSearchScreen.kt`, `app/.../autofill/AutofillSearch.kt`
- Test: `app/src/test/.../AutofillSearchScreenTest.kt` (zrzut Roborazzi)

**Interfaces:**
- Produces: `class SearchModel : ViewModel` z `var rows: List<SearchRow>` (stan Compose) i `fun clear()`;
  `data class SearchRow(val entry: PhoneEntry, val fill: DatasetSpec<AutofillId>?)`;
  `fun loadRows(app: PassHolderApp, request: ParsedRequest): List<SearchRow>` (plan → `searchCandidates` → `datasetFor`);
  `fun copyActions(entry: PhoneEntry): List<CopyAction>` z `data class CopyAction(val label: String, val value: String, val secret: Boolean)`
  (pomija puste wartości; kontakt: pierwszy e-mail / telefon);
  `@Composable fun AutofillSearchScreen(rows, status: String?, onFill: (SearchRow) -> Unit, onCopy: (CopyAction) -> Unit, onCancel: () -> Unit)`.
- Pole „Szukaj…” filtruje przez `matchesQuery`; stuknięcie wiersza rozwija przyciski; „Wpisz” `enabled = row.fill != null`.

- [ ] Test: dwa loginy, fraza zawęża do jednego, rozwinięty wiersz ma „Wpisz”, „Kopiuj login”, „Kopiuj hasło”; zrzut.
- [ ] Test `copyActions` dla karty (numer, CVC jako secret) i kontaktu.
- [ ] Uruchom, commit.

### Task 4: `AutofillSearchActivity`

**Files:**
- Create: `app/.../autofill/AutofillSearchActivity.kt`; Modify: `AndroidManifest.xml`, `ManifestTest.kt`
- Test: `app/src/test/.../AutofillSearchTest.kt`

**Interfaces:**
- Consumes: Task 3. `skipsUnlockWhenOpen = true`; `afterUnlock` ładuje `SearchModel.rows`, zwraca `Stay`;
  `UnlockedContent` = `AutofillSearchScreen`; `onFill` → `finishAfterUnlock(Intent().putExtra(EXTRA_AUTHENTICATION_RESULT, dataset))`
  + na API 31+ `EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET = true`; `onLockedWhileOpen`/`onCancelled` → `clear()`.
  Dataset budowany przez publiczne `ResponseBuilder.dataset(index, spec)`.

- [ ] Testy (po jednym w klasie): sejf otwarty → lista od razu, „Wpisz” → RESULT_OK z `Dataset`; sejf zamknięty →
  hasło → lista; „Anuluj” → RESULT_CANCELED, sejf zablokowany (otwarty przez ten ekran).
- [ ] Uruchom, commit.

### Task 5: `AutofillUnlockActivity` bez dopasowań

**Files:**
- Modify: `app/.../autofill/AutofillUnlockActivity.kt`; Test: `AutofillUnlockTest.kt`

- [ ] `afterUnlock`: brak dopasowań i niepusty `loadRows` → `Stay` z ekranem z Task 3; „Wpisz” → `FillResponse` z
  jednym datasetem (+ save jak w `buildFillResponse`) przez `finishAfterUnlock`. Brak wpisów typu grupy → jak dziś.
- [ ] Test `AutofillUnlockNoMatchTest`: po haśle widać „Szukaj…”, „Wpisz” → RESULT_OK, odpowiedź z 1 datasetem, sejf zablokowany.
- [ ] Pełne `:app:testDebugUnitTest` (~18 min) + `:core:test`, przywrócić `android/app/screenshots/`, commit.

### Task 6: Dokumentacja

- [ ] `docs/ARCHITEKTURA.md` „Przepływ autouzupełniania (Android)”: diagram + akapit o „Szukaj…” i ograniczeniu
  `FillResponse` vs `Dataset`; `docs/FUNKCJE.md`; `docs/TESTY.md` test ręczny T35; commit, PR.
