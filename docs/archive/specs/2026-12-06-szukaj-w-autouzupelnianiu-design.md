# Ręczne wyszukiwanie w autouzupełnianiu Androida (V3.1) – projekt

Data: 2026-12-06. Status: zaakceptowany 2026-12-06.

## Cel

Gdy autouzupełnianie nie dopasuje wpisu (inna domena, nieznana aplikacja), użytkownik ma znaleźć wpis ręcznie
z poziomu pola, bez przełączania się do aplikacji: wyszukać, potem **wpisać** dane w pola albo **skopiować** je.

## Decyzje użytkownika

- Podpowiedź „Szukaj w PassHolder” widoczna zawsze: sejf otwarty i zamknięty, z dopasowaniami i bez.
- Przy wpisie wybór: „Wpisz” albo kopiowanie.
- Podejście A (wybrane z A/B/C):
  - **A** dodatkowa podpowiedź „Szukaj w PassHolder” + po odblokowaniu bez dopasowań od razu lista. Wybrane.
  - B zawsze lista po odblokowaniu – psuje szybką ścieżkę przy dopasowaniu.
  - C zwykła aplikacja (MainActivity) – nie może oddać danych do pola, „Wpisz” niemożliwe.

## Ograniczenie systemu (fakt z dokumentacji `AutofillManager.EXTRA_AUTHENTICATION_RESULT`)

- Odblokowanie całej odpowiedzi („Odblokuj PassHolder”) musi zwrócić `FillResponse`: wynik pojawia się jako
  podpowiedź, którą trzeba stuknąć.
- Odblokowanie jednej podpowiedzi (dataset) zwraca `Dataset`, który system **od razu wpisuje** w pola.
- Odpowiedź z blokadą całości nie może mieć innych podpowiedzi obok „Odblokuj PassHolder”.

## Zachowanie

| Stan | Pod polem / w pasku klawiatury | Po stuknięciu |
|---|---|---|
| Sejf otwarty | dopasowania (jak dziś) + „Szukaj w PassHolder” na końcu | ekran wyszukiwania; „Wpisz” wypełnia pola od razu |
| Sejf zamknięty | „Odblokuj PassHolder” (jak dziś) | hasło/odcisk → są dopasowania: wracają dopasowania + „Szukaj…”; brak: ekran wyszukiwania w tym samym oknie |
| Ekran wyszukiwania po „Odblokuj” | – | „Wpisz” zwraca odpowiedź z tym jednym wpisem: system pokazuje go pod polem, **jedno dodatkowe stuknięcie** wpisuje (ograniczenie wyżej) |

Ekran wyszukiwania: pole „Szukaj…” (nazwa, login, adresy), lista wpisów typu pasującego do pól (logowanie →
loginy, pola karty → karty, pola kontaktu → kontakty). Stuknięcie wpisu rozwija przyciski:

- „Wpisz” – nieaktywny, gdy wpis nie ma wartości dla tych pól, albo dla karty na stronie bez https (zasada D3).
- Kopiowanie: login → „Kopiuj login”, „Kopiuj hasło”; karta → „Kopiuj numer”, „Kopiuj CVC”; kontakt →
  „Kopiuj e-mail”, „Kopiuj telefon”. Hasło, CVC przez `copySecret` (czyszczenie schowka jak w aplikacji). Ekran
  zostaje otwarty, można wrócić do aplikacji i wkleić.
- „Anuluj”/Wstecz zamyka bez wyniku. Blokada po wyjściu jak dziś (D1).

## Budowa

- Rdzeń (`core/autofill/Planner.kt`): publiczne `searchCandidates(plan, request, entries, query)` (wszystkie wpisy
  typu grupy, filtr frazy) i `datasetFor(plan, entry)` (wartości dla pól, dziś prywatne `valuesFor`); testy JVM.
- `ResponseBuilder.datasets(…)` dokłada podpowiedź „Szukaj w PassHolder”: dataset z blokadą (`setAuthentication`,
  pusta wartość dla każdego pola planu), w pasku klawiatury przypięta (`isPinned`), osobny `PendingIntent`
  (requestCode 2, MUTABLE – system dokłada `EXTRA_ASSIST_STRUCTURE`).
- Nowe `AutofillSearchActivity : AutofillAuthActivity`: `skipsUnlockWhenOpen = true`, `afterUnlock` → `Stay`,
  `UnlockedContent` = ekran wyszukiwania; „Wpisz” → `finishAfterUnlock` z `Dataset`, na API 31+ z
  `EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET = true` (podpowiedź „Szukaj…” zostaje na kolejne użycie).
- `AutofillUnlockActivity`: brak dopasowań → `Stay` z tym samym ekranem; „Wpisz” → `FillResponse` z jednym wpisem
  (+ pytanie o zapis jak dziś).
- Wspólny composable `ui/AutofillSearchScreen.kt`; odszyfrowane wpisy trzyma ViewModel ekranu, kasowane przy
  blokadzie (`onLockedWhileOpen`) i zamknięciu. `FLAG_SECURE` jak dziś.
- Testy: rdzeń (wyszukiwanie, `datasetFor`), Robolectric: odpowiedź z „Szukaj…”, ekran wyszukiwania (zrzut),
  „Wpisz” i kopiowanie. Ręczny test T35 w `docs/TESTY.md`.
- Dokumentacja: `ARCHITEKTURA.md` (przepływ autouzupełniania), `FUNKCJE.md`.

## Poza zakresem

- Dopisywanie adresu strony/aplikacji do wybranego wpisu (można później).
- Ostrzeżenie przy wpisaniu wpisu z innej domeny (wybór jest świadomy).
- Zaufanie aplikacji (V3-S3) dotyczy tylko dopasowań automatycznych; ręczny wybór go nie wymaga.
