# Przegląd bezpieczeństwa PassHolder nr 4 (po przeglądzie czystości kodu)

## 1. Nagłówek

- **Data:** 2026-12-06
- **Stan kodu:** `main` @ `c267b88` (po PR #73). Od przeglądu V3 (`8a5b193`) doszły poprawki V3 (PR #51–#55) i
  przebudowa z przeglądu czystości kodu G1–G14 (PR #58–#71): 254 pliki źródłowe, ok. 24 tys. linii zmian.
- **Metoda:** ręczne czytanie kodu. Wtyczka Claude Security nie zadziałała w chmurze (brak narzędzia Workflow),
  więc nie ma tu weryfikacji panelem agentów. Punkty zamknięte w V3 i ograniczenia z
  [SYNCHRONIZACJA.md §9](SYNCHRONIZACJA.md#9-ograniczenia) nie są zgłaszane ponownie.
- **Zakres czytania:** serwer telefonu (`SyncHttpServer`, `PhoneRouter`, `P2pHost`, `PairingHost`, `HostSync`,
  `FileHost`, `SyncNetworks`, `SyncController`), cykl sejfu i blokada (`VaultLifecycle`, `LockController`,
  `LeaveLock`, klucze Keystore), autouzupełnianie Androida (`PassHolderAutofillService`, `ViewNodeReader`,
  `Planner`, `Match`, `AppTrust`, `SaveReview`, `ResponseBuilder`), schowek, eksport; wtyczka (`background.ts`,
  `save/*`, `autofill/fill-tab.ts`, `fill-page.ts`, `vault/pairing.ts`, `vault/session.ts`, `auto-lock.ts`,
  `pin-*.ts`, `phone-*.ts`, manifest); rdzeń (`cipher.ts`, `kdf.ts`, `vault.ts`, `transfer/zip.ts`).
- **Uruchomione:** `npm ci`, `npm test` (rdzeń 690, wtyczka 415, wszystkie zielone), `npm audit`,
  `npm audit --omit=dev`, przeszukanie wzorców (`innerHTML`, `eval`, `href`, `WebView`, `Intent`, sekrety w
  historii git od V3).

## 2. Podsumowanie

| Waga | Liczba |
|---|---|
| Krytyczna (K) | 0 |
| Wysoka (W) | 0 |
| Średnia (S) | 1 (przeniesiona z V3) |
| Niska (N) | 1 |
| Informacyjna (I) | 2 |

Nie znalazłem nowej drogi do haseł ani `vaultKey`. Przebudowa G1–G14 zachowała zabezpieczenia z V3: każde
sprawdzenie z poprawek V3 jest na miejscu (szczegóły w punkcie 4). Jedyny punkt średni to niedokończona część
V3-S4 na Androidzie.

| ID | Waga | Pewność | Obszar | Problem | Pokrywa się z |
|---|---|---|---|---|---|
| V4-S1 | S | z kodu (hipoteza na telefonie) | Android, autouzupełnianie | kontakt i karta wypełniają wszystkie pasujące pola okna, także te, których użytkownik nie widzi | V3-S4 (część Androida nie zrobiona) |
| V4-N1 | N | potwierdzone (`npm audit`) | zależności deweloperskie | `cross-spawn` (krytyczna, Windows), `ws` (wysoka), `minimatch` (niska) | nowe |
| V4-I1 | I | z kodu | CI | akcje GitHub przypięte tagiem `@v4`, nie skrótem commita | nowe |
| V4-I2 | I | z kodu | dokumentacja | tabela „Stan przeglądu bezpieczeństwa” nie mówi, że V3-S4 na Androidzie jest otwarte | V3-I1 (ten sam typ) |

## 3. Znaleziska

### V4-S1. Android: kontakt i karta trafiają też w pola, których użytkownik nie widzi

- **Gdzie:** `android/app/.../autofill/ViewNodeReader.kt` (`skipSubtree`, `fillableNode`),
  `android/core/.../autofill/Planner.kt` (`planRequest`, `planDatasets`, `cardAllowed`).
- **Co jest:** czytnik pomija tylko węzły z `visibility != VISIBLE`. Nie sprawdza rozmiaru, przezroczystości,
  położenia poza ekranem ani tego, który formularz ma kursor. Planner bierze do kontaktu i karty wszystkie
  pasujące pola okna. Karta trafia do każdej aplikacji z polami karty; zablokowana jest tylko zweryfikowana
  przeglądarka na stronie bez `https`.
- **Scenariusz:** aplikacja (albo strona w przeglądarce, jeśli przeglądarka zgłasza takie pola) pokazuje
  widoczne pole „E-mail” i ukryte pola telefonu, adresu albo CVV. Użytkownik wybiera podpowiedź „Jan Kowalski”,
  a do aplikacji trafia cały kontakt albo cała karta.
- **Stan:** w V3 (grupa 1) poprawiono to tylko we wtyczce. Raport V3 mówi wprost: „Android (`ViewNodeReader`)
  bez zmian: poza grupą 1, do osobnego wątku”. Tego wątku nie było.
- **Pewność:** kod pewny. Nie sprawdziłem, które ukryte pola strony Chrome na Androidzie przekazuje usłudze
  (zakładam, że pola z `display:none` nie, a pola małe lub przezroczyste tak).
- **Kierunek poprawki:** dla kontaktu i karty brać tylko pola z wymiarami `width`/`height` ≥ 10 px w granicach
  okna, bez `alpha` 0 (`ViewNode.getAlpha`), i tylko z grupy pola, które ma fokus (`isFocused`). Rozważyć kartę
  tylko w zweryfikowanej przeglądarce na `https` albo w aplikacji przypiętej do wpisu karty.

### V4-N1. Podatne zależności deweloperskie

- **Gdzie:** `package-lock.json`: `cross-spawn` 7.0.6 (przez `eslint`), `ws` 8.22.2 (przez `happy-dom`),
  `minimatch` 11.0.8 (przez `eslint`).
- **Co jest:** `npm audit` zgłasza 3 podatności: krytyczną w `cross-spawn` (wstrzyknięcie polecenia na Windows,
  GHSA-ghv9-86vm-4v8m i dwie pokrewne), wysoką w `ws` (wyczerpanie pamięci, GHSA-37g9-w4hg-h9qr) i niską w
  `minimatch`. `npm audit --omit=dev`: 0. Nic z tego nie trafia do wtyczki ani aplikacji.
- **Ryzyko:** tylko na komputerze dewelopera i w CI. `cross-spawn` jest groźny na Windows, ale ESLint nie
  przekazuje mu danych z zewnątrz; `ws` działa tylko w testach (`happy-dom`).
- **Kierunek poprawki:** `npm audit fix` i sprawdzenie, czy lint i testy dalej przechodzą.

### V4-I1. Akcje CI przypięte tagiem

- **Gdzie:** `.github/workflows/ci.yml`: `actions/checkout@v4`, `actions/setup-node@v4`, `actions/setup-java@v4`,
  `gradle/actions/*@v4`.
- **Co jest:** tag można przesunąć na inny commit. Uprawnienia są minimalne (`contents: read`), wyzwalacze
  `push` i `pull_request` (nie `pull_request_target`), bez sekretów, więc podmieniona akcja niewiele zyska.
- **Kierunek poprawki (opcjonalnie):** przypiąć pełnym SHA z komentarzem z wersją.

### V4-I2. Tabela stanu nie mówi o otwartej części V3-S4

- **Gdzie:** `docs/ARCHITEKTURA.md`, wiersz „V3-S1, V3-N3, V3-S4, V3-I4”: „kontakt i karta tylko w widocznych polach
  formularza z kursorem”.
- **Co jest:** zdanie dotyczy tylko wtyczki, a czytane samo sugeruje, że V3-S4 jest zamknięte. Ten PR dopisuje
  wiersz V4 z odnośnikiem do V4-S1.

## 4. Sprawdzone i w porządku

**Serwer telefonu:** ścisły parser HTTP, limity (nagłówki 16 KiB, ciało 1 MiB, termin 15 s, 4 wątki + 16 w
kolejce), `Host` tylko IPv4 lub `localhost`, 403 dla obcego `Origin`, 415 bez `application/json` (więc strona
WWW nie wyśle prostego POST bez preflightu, a `OPTIONS` dostaje 405). Połączenia tylko na adresach Wi-Fi,
Ethernet i Tailscale (`SyncNetworks`). Aktywność trybu Synchronizacja tylko po 200 na `sync`, `file`,
`pair/finish`.

**Noise i parowanie:** pamięć 4096 przyjętych pierwszych wiadomości (kopia → 400), ≤ 4 sesje na urządzenie i
32 łącznie, sesja jednorazowa i 60 s, ponowne sprawdzenie urządzenia i klucza przed odszyfrowaniem. Kod
parowania: jedna próba (`consumed` przed CPace), 2 min, `finish` jednorazowy i 30 s, wszystkie metody
`@Synchronized`; `vaultInfo` wychodzi dopiero po otwarciu `identity` kluczem z CPace; `assertAcceptable` dla KDF.

**Synchronizacja i pliki:** walidacja żądania przed zapisem, sprawdzenie `baseRevision`, zapis pod
`synchronized(store)`, stronicowanie odpowiedzi; pliki tylko z UUID v4 i indeksem w zakresie, ten sam kawałek
bez zapisu, inny → 409.

**Wtyczka:** komunikaty `fill`, `password-copied`, `save-info`, `save-answer`, `save-preview`, `save-unlock` tylko
ze stron wtyczki (`fromExtensionPage`); `save-candidate` i `save-pending` tylko ze skryptu wtyczki w ramce o tym
samym origin co karta. Skrypt zapisu liczy tylko zdarzenia użytkownika (`isTrusted`, przy `submit` także
`userActivation`). Ścieżki wywoływane przez strony nie przedłużają blokady (`touch: false`). `fillTab` sprawdza
adres karty sam, karta tylko na `https`, skrypt wypełniania w świecie izolowanym, ramki tylko z origin karty.
Brak `innerHTML`, `eval` i linków poza `blob:` pobierania. PIN: Argon2id, limit 5 prób pod `navigator.locks`,
na dysku tylko długi PIN. Eksport wymaga hasła głównego (wtyczka i telefon).

**Android:** eksportowane tylko `MainActivity` (bez czytania danych z intencji) i usługa z
`BIND_AUTOFILL_SERVICE`; `PendingIntent` z jawnym komponentem; zapis zawsze przez ekran podglądu (Android 9+),
kandydat tylko w pamięci. Przeglądarki po certyfikacie, aplikacje po zapamiętanym certyfikacie (zaufanie przy
pierwszym użyciu, jak w V3). Klucz odcisku: `setUserAuthenticationRequired`, `setInvalidatedByBiometricEnrollment`,
`setUnlockedDeviceRequired`, StrongBox gdy jest. Wyłączenie ekranu blokuje od razu; autouzupełnianie sprawdza
termin blokady przed odpowiedzią. Schowek: hasło oznaczone jako wrażliwe, czyszczenie po minucie, w WorkManagerze
tylko HMAC z kluczem procesu.

**Rdzeń:** AES-256-GCM z losowym nonce i AAD, sprawdzenie wersji i długości, granice KDF (min i max), ZIP bez
ZIP64 i szyfrowania, ≤ 5000 pozycji, licznik podczas inflate, CRC i rozmiar.

**Repozytorium:** w commitach od V3 brak kluczy i haseł (tylko szablon `storePassword=<hasło magazynu>` w
dokumentacji); wydanie z R8, klucz debug tylko bez `keystore.properties` (decyzja właściciela).

## 5. Nie sprawdzono

- **Testy Androida** (`gradlew`): tylko w CI; tu nie uruchamiane.
- **Prawdziwy telefon i Chrome:** V4-S1 (które ukryte pola strony Chrome przekazuje usłudze autouzupełniania).
- **Podatności Gradle:** baza OSV niedostępna z chmury (403), jak w V3. Do zrobienia ręcznie według
  [TESTY.md](TESTY.md#zależności-przegląd-bezpieczeństwa-i5).
- **Automatyczny skan Claude Security:** wymaga narzędzia Workflow (lokalnie: `/config` → „Dynamic workflows”).
- Formalny audyt CPace i Noise (poza zakresem).

## 6. Proponowane poprawki

Jeden wątek i jeden PR na grupę:

1. **V4-S1** (Android, kontakt i karta): wymaga decyzji, czy kartę ograniczyć do przeglądarek na `https` i
   aplikacji przypiętych do wpisu.
2. **V4-N1 + V4-I1** (zależności i CI): `npm audit fix`, opcjonalnie przypięcie akcji SHA.
