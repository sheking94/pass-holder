# Jak PassHolder szyfruje dane (opis dla laika)

Ten dokument tłumaczy, jak działają algorytmy szyfrowania w PassHolder i którędy płyną dane między
użytkownikiem, telefonem i wtyczką Chrome. Jest pisany dla kogoś, kto nie zna kryptografii: najpierw
analogie i obrazki, potem dokładne parametry z kodu.

Dokładne formaty bajt po bajcie są w [SPEC.md](SPEC.md), protokół sieciowy w
[SYNCHRONIZACJA.md](SYNCHRONIZACJA.md), funkcje urządzeń (PIN, odcisk palca) w [FUNKCJE.md](FUNKCJE.md).
Ten plik ich nie zastępuje, tylko łączy w jedną opowieść.

**Skąd te informacje.** Każdy parametr sprawdzono w kodzie 2026-12-13 (gałąź `main` po PR #84). Przy
twierdzeniach podana jest nazwa pliku. Fragmenty oznaczone **„Założenie:”** to moja ocena albo szacunek,
a nie coś, co wynika wprost z kodu.

Spis: [1. Wielki obraz](#1-wielki-obraz) · [2. Słowniczek](#2-słowniczek) ·
[3. Klocki kryptograficzne](#3-klocki-kryptograficzne) · [4. Klucze i gdzie leżą](#4-klucze-i-gdzie-leżą) ·
[5. Przepływy krok po kroku](#5-przepływy-krok-po-kroku) · [6. Co widzi kto](#6-co-widzi-kto) ·
[7. Ograniczenia](#7-ograniczenia-uczciwie) · [8. Gdzie to jest w kodzie](#8-gdzie-to-jest-w-kodzie)

## 1. Wielki obraz

**Analogia.** Wszystkie wpisy leżą w sejfie. Sejf otwiera jeden **klucz sejfu** (losowy, 32 bajty). Tego
klucza nikt nie pamięta, więc leży w **kopercie** zaklejonej Twoim **hasłem głównym**. Każde urządzenie
ma kopię koperty. Kto zna hasło, otwiera kopertę, wyjmuje klucz i otwiera sejf. Kto hasła nie zna, ma
tylko zamkniętą kopertę i zamknięty sejf.

```mermaid
flowchart LR
    U(["Ty: hasło główne"]) -->|"wpisujesz"| T["Telefon Android<br/>(kotwica sejfu)"]
    U -->|"wpisujesz"| W["Wtyczka Chrome<br/>(pełna kopia)"]
    T <-->|"Wi-Fi / Tailscale<br/>tunel Noise KK<br/>w środku zaszyfrowane wpisy"| W
    T --- TD[("Dysk telefonu:<br/>tylko szyfrogramy")]
    W --- WD[("Dysk Chrome:<br/>tylko szyfrogramy")]
```

Trzy zasady, na których wszystko stoi (fakty, `docs/SPEC.md` §1, kod w `core/src/`):

1. **Szyfrowanie po stronie urządzenia.** Wpis jest szyfrowany na telefonie albo we wtyczce, zanim gdziekolwiek
   trafi. Na dysk i do sieci idą tylko szyfrogramy.
2. **Hasło główne nigdy nie jest zapisywane ani wysyłane.** Urządzenie liczy z niego klucz i zaraz go używa.
3. **Brak serwera.** Telefon jest „kotwicą”: przechowuje zaszyfrowane wpisy i przekazuje je wtyczkom. Telefon
   jako przekaźnik (host) nie potrzebuje hasła; synchronizacja działa nawet przy zablokowanym sejfie telefonu.

Są **dwie warstwy** ochrony danych w drodze:

| Warstwa | Co chroni | Klucz | Analogia |
|---|---|---|---|
| Szyfrowanie wpisu (AES-256-GCM) | treść wpisu, na zawsze | klucz sejfu | list w zaklejonej kopercie |
| Tunel Noise KK | całą rozmowę telefon–wtyczka: które wpisy, ile, kiedy | klucze sesji, nowe przy każdym połączeniu | koperta włożona do pancernej skrzynki kuriera |

## 2. Słowniczek

| Pojęcie | Po ludzku |
|---|---|
| **Szyfrowanie symetryczne** | Ten sam klucz zamyka i otwiera. Jak zwykła kłódka z kluczem. |
| **Szyfrowanie asymetryczne / para kluczy** | Klucz prywatny (tajny) i publiczny (można rozdawać). Publiczny jest jak adres skrzynki, prywatny jak klucz do niej. |
| **Szyfrogram** | Zaszyfrowane dane. Bez klucza wyglądają jak losowe bajty. |
| **Bajt, 32 B** | 32 bajty = 256 bitów. Liczba możliwych kluczy 256-bitowych ma 78 cyfr; zgadnięcie jest niewykonalne. |
| **AES-256-GCM** | Standardowy szyfr symetryczny. „GCM” dokleja **tag**, czyli pieczęć: każda zmiana choćby jednego bitu szyfrogramu albo zły klucz sprawia, że odszyfrowanie się nie uda. |
| **Nonce** | „Liczba użyta raz”: 12 losowych bajtów dodawanych do każdego szyfrowania, żeby ten sam tekst nigdy nie dał tego samego szyfrogramu. |
| **AAD** | Dane dodatkowe: napis, który nie jest szyfrowany, ale jest objęty pieczęcią. Jak adnotacja „wpis nr X” na kopercie: przeklejenie koperty do innego wpisu łamie pieczęć. |
| **Funkcja skrótu (SHA-256, SHA-512)** | Robi z dowolnych danych „odcisk palca” stałej długości. Nie da się go odwrócić. |
| **KDF, Argon2id** | Funkcja, która zamienia hasło w klucz, celowo **wolno** i z użyciem dużej ilości pamięci, żeby zgadywanie haseł było drogie. |
| **Sól (salt)** | Losowe bajty mieszane z hasłem. To samo hasło w dwóch sejfach daje różne klucze. Sól nie jest tajna. |
| **HKDF** | Szybka funkcja, która z jednego dobrego klucza robi inne klucze do różnych celów. |
| **HMAC** | Pieczęć liczona kluczem: kto nie ma klucza, nie podrobi jej. |
| **X25519 (Diffie-Hellman)** | Dwie strony wymieniają klucze publiczne i każda liczy ten sam wspólny sekret, którego podsłuchujący nie policzy. |
| **PAKE, CPace** | Sposób, by dwa urządzenia znające ten sam krótki kod uzgodniły silny klucz, nie dając podsłuchującemu możliwości zgadywania kodu u siebie. |
| **Noise KK** | Protokół zestawiania szyfrowanego tunelu, gdy obie strony znają nawzajem swoje klucze publiczne. |
| **Poufność do przodu** | Kradzież klucza jutro nie pozwala odszyfrować nagranej dzisiaj rozmowy, bo klucze sesji były jednorazowe. |
| **CSPRNG** | Generator liczb losowych nadający się do kryptografii (`crypto.getRandomValues` we wtyczce, `SecureRandom` w Androidzie). |
| **Android Keystore / StrongBox** | Sejf na klucze wbudowany w telefon. Klucz z niego nie wychodzi; aplikacja może go tylko poprosić o zaszyfrowanie albo odszyfrowanie. |
| **Epoka** | Losowy numer „wersji sejfu” na telefonie (16 B). Zmienia się, gdy sejf zakłada się od nowa. Nie jest tajny. |
| **HLC** | Zegar, który mówi, która zmiana wpisu jest nowsza. Leży wewnątrz szyfrogramu. |

## 3. Klocki kryptograficzne

Każdy klocek jest zaimplementowany dwa razy: w TypeScripcie (`core/src/`, używa wtyczka) i w Kotlinie
(`android/core/`, używa telefon). Obie wersje muszą dać te same bajty; pilnują tego wektory testowe w
`core/test-vectors/`.

### 3.1. Argon2id: z hasła do klucza

- Kod: `core/src/kdf.ts` (biblioteka `@noble/hashes`), `android/core/.../Kdf.kt` (Bouncy Castle).
- Parametry domyślne: **64 MiB pamięci** (`memoryKiB = 65536`), **3 przebiegi** (`iterations = 3`),
  **4 wątki** (`parallelism = 4`), **sól 16 losowych bajtów**, wynik 32 bajty.
- Przed liczeniem hasło jest normalizowane do NFC i kodowane w UTF-8 (`core/src/encoding.ts`, funkcja `utf8`).
  Dzięki temu „ż” wpisane na różnych klawiaturach daje te same bajty.
- Granice przyjmowane od innego urządzenia albo z dysku (`assertKdfParamsAcceptable`): najmniej 19 456 KiB, 2
  przebiegi, 1 wątek (żeby nikt nie wymusił słabego KDF); najwięcej 1 GiB, 100 przebiegów, 64 wątki (żeby nikt
  nie zawiesił urządzenia).

**Po co tak wolno?** Złodziej, który ukradnie plik sejfu, może zgadywać hasło u siebie bez limitu prób. Każda
próba kosztuje go 64 MiB pamięci i ułamek sekundy. Przy długim haśle to miliardy lat. **Założenie:** dokładny
czas próby zależy od sprzętu; w [FUNKCJE.md](FUNKCJE.md#pin-we-wtyczce) szacowano ok. 0,3 s na rdzeń.

**Reguły hasła głównego** (telefon, `MasterPasswordRules.kt`): co najmniej 12 znaków, co najmniej 5 różnych
znaków, bez powtarzanego fragmentu („abcabc…”), bez prostego ciągu („123456…”), nie z samych popularnych
fragmentów („qwerty”, „haslo”, „123”…).

### 3.2. HKDF: klucz do szyfrowania koperty

`encKey = HKDF-SHA256(masterKey, salt pusty, info = "passholder/v1/enc", 32 B)` (`kdf.ts`, `splitMasterKey`).
Wynik Argon2id (`masterKey`) nie jest używany bezpośrednio, tylko przez HKDF z etykietą celu. Dawniej z tego samego
`masterKey` powstawał też `authKey` do serwera Pi; usunięto go, a `encKey` się nie zmienił.

### 3.3. AES-256-GCM: szyfrowanie wszystkiego

Jedna funkcja `seal` / `open` (`core/src/cipher.ts`, Kotlin `Aead`) szyfruje: kopertę z kluczem sejfu, każdy
wpis, kawałki plików, lokalny sejf wtyczki, klucz prywatny wtyczki i PIN. Format:

```
blob = Base64( 0x01 | nonce (12 B, losowy) | szyfrogram | tag (16 B) )
```

- `0x01` to wersja formatu. Narzut to 29 bajtów na każdy szyfrogram.
- Nonce jest losowany przy każdym szyfrowaniu (`seal`). Funkcja ze stałym nonce (`sealWithNonce` z podanym nonce)
  służy tylko do wektorów testowych.
- **AAD**, czyli „adnotacje na kopercie”, wiążą szyfrogram z jego przeznaczeniem:

| Co jest szyfrowane | AAD | Kluczem |
|---|---|---|
| klucz sejfu (koperta) | `passholder/v1/vault-key` | `encKey` z hasła |
| wpis o identyfikatorze `id` | `passholder/v2/entry/<id>` | klucz sejfu |
| kawałek `i` z `n` pliku `id` | `passholder/v3/file/<id>/<i>/<n>` | losowy klucz pliku |
| cały lokalny sejf wtyczki | `passholder/v2/local-vault` | klucz sejfu |
| klucz prywatny X25519 wtyczki | `passholder/v2/ext-static-key` | klucz sejfu |
| klucz sejfu zamknięty PIN-em | `passholder/v1/pin-lock` | klucz z PIN-u |
| wiadomości parowania | `passholder/v2/pair/<rodzaj>/<nadawca>` | klucz z CPace |

Dlaczego to ważne: telefon przechowuje szyfrogramy wtyczki. Gdyby ktoś podmienił szyfrogram wpisu A na
szyfrogram wpisu B, pieczęć się nie zgodzi, bo AAD zawiera `id`. Tak samo nie da się przestawić kawałków pliku.

### 3.4. HMAC-SHA256: sprawdzenie klucza na telefonie

Telefon zapisuje `keyCheck = Base64(HMAC-SHA256(klucz sejfu, "passholder/v2/key-check"))` w `host.json`
(`VaultKeys.kt`). Przy odblokowaniu odciskiem palca telefon dostaje klucz sejfu z Keystore i porównuje jego
`keyCheck` z zapisanym w stałym czasie (`MessageDigest.isEqual`). Z `keyCheck` nie da się odtworzyć klucza.

### 3.5. X25519, CPace i Noise KK: rozmowa urządzeń

- **X25519**: każde urządzenie ma stałą parę kluczy (klucz „statyczny”), która jest jego tożsamością.
- **CPace** (`core/src/p2p/cpace.ts`, wariant `CPACE-RISTR255-SHA512`, draft IETF nr 21): jednorazowe parowanie
  8-cyfrowym kodem. Szczegóły w punkcie 5.3.
- **Noise KK** (`core/src/p2p/noise.ts`, `Noise_KK_25519_AESGCM_SHA256`, rewizja 34, prolog `passholder/v2/noise`):
  tunel przy każdej synchronizacji. Szczegóły w punkcie 5.5.
- Projekt świadomie implementuje CPace i Noise samodzielnie (cel: nauka). Wariant produkcyjny opisuje
  [SYNCHRONIZACJA.md](SYNCHRONIZACJA.md#10-wariant-produkcyjny).

### 3.6. Losowość

Wszystkie klucze, sole, nonce, kod parowania i generator haseł biorą bajty z CSPRNG. Generator haseł i kod
parowania odrzucają bajty, które dałyby nierówne szanse znakom (`generator.ts`, `randomIndex`; `pairing.ts`,
bajty ≥ 250 odrzucane). Generator haseł: 4–128 znaków (domyślnie 20), co najmniej jeden znak z każdej wybranej
grupy, potem tasowanie Fishera-Yatesa.

## 4. Klucze i gdzie leżą

```mermaid
flowchart TD
    P(["Hasło główne<br/>(tylko w Twojej głowie)"]) -->|"Argon2id + sól"| MK["masterKey 32 B<br/>(tylko w pamięci, chwilę)"]
    MK -->|"HKDF, info passholder/v1/enc"| EK["encKey 32 B<br/>(tylko w pamięci, chwilę)"]
    EK -->|"AES-GCM otwiera"| WVK[("wrappedVaultKey<br/>koperta, jawnie na dyskach")]
    WVK --> VK["Klucz sejfu 32 B<br/>(w pamięci, gdy odblokowane)"]
    VK -->|"szyfruje"| E[("Wpisy")]
    VK -->|"szyfruje"| FK["Klucze plików 32 B<br/>(wewnątrz wpisu)"]
    FK -->|"szyfruje"| F[("Kawałki plików")]
    VK -->|"szyfruje"| SK[("Klucz prywatny wtyczki")]
    PIN(["PIN wtyczki"]) -->|"Argon2id + własna sól"| PK["pinKey"]
    PK -->|"druga koperta"| VK
    BIO(["Odcisk palca"]) -->|"Android Keystore"| VK
```

| Klucz | Skąd | Gdzie leży | Co chroni |
|---|---|---|---|
| hasło główne | Ty | nigdzie | wszystko |
| `masterKey`, `encKey` | Argon2id + HKDF z hasła | tylko w pamięci na czas odblokowania | kopertę z kluczem sejfu |
| **klucz sejfu** (`vaultKey`) | 32 losowe bajty, raz, przy zakładaniu sejfu na telefonie (`VaultLifecycle.create`) | zapisany tylko w kopertach; odszyfrowany w pamięci przy otwartym sejfie | wpisy, lokalny sejf wtyczki, klucz prywatny wtyczki |
| koperta (`wrappedVaultKey`) + `kdf` (sól, parametry) | AES-GCM klucza sejfu kluczem `encKey` | telefon `host.json`; wtyczka `accountV2` w `chrome.storage.local` | – |
| klucz pliku | 32 losowe bajty na każdy plik (`encryptFile`) | w opisie załącznika, czyli wewnątrz zaszyfrowanego wpisu | kawałki jednego pliku |
| klucz statyczny telefonu (X25519) | losowy | `host.json`, zaszyfrowany kluczem z Android Keystore `passholder-p2p-wrap` (bez odcisku, bo telefon odpowiada też przy zablokowanym sejfie) | tożsamość telefonu w Noise |
| klucz statyczny wtyczki (X25519) | losowy, przy parowaniu | `accountV2.sealedStaticKey`, zaszyfrowany kluczem sejfu | tożsamość wtyczki w Noise |
| klucz z PIN-u | Argon2id(PIN, własna sól, 64 MiB/3/4), bez HKDF (`pin-lock.ts`) | tylko w pamięci; na dysku `pinLock` (sól + koperta z kluczem sejfu) | druga koperta klucza sejfu |
| klucz odcisku palca | Android Keystore `passholder-biometric-unlock` (StrongBox, gdy jest) | nie wychodzi z Keystore; w `SharedPreferences "biometric"` leży klucz sejfu zaszyfrowany tym kluczem | trzecia koperta klucza sejfu |
| klucze sesji Noise | nowe przy każdym połączeniu | tylko w pamięci, ok. 60 s | jedną rozmowę |

**Wtyczka przy otwartym sejfie** trzyma klucz sejfu (Base64) w `chrome.storage.session` (`vault/session.ts`,
`SessionKeys`) razem z terminem blokady. To pamięć przeglądarki, która znika po zamknięciu Chrome; dzięki niej
ponowne otwarcie okienka nie wymaga hasła. Po 15 minutach bez aktywności klucz jest usuwany.

## 5. Przepływy krok po kroku

### 5.1. Zakładanie sejfu (telefon)

Sejf zakłada się **tylko na telefonie** (`VaultLifecycle.create`). Wtyczka dostaje go przez parowanie.

```mermaid
sequenceDiagram
    actor U as Ty
    participant T as Telefon
    participant KS as Android Keystore
    participant D as Dysk telefonu
    U->>T: hasło główne (2 razy)
    T->>T: sprawdza reguły hasła (12+ znaków...)
    T->>T: klucz sejfu = 32 losowe bajty
    T->>T: sól = 16 losowych bajtów
    T->>T: Argon2id(hasło, sól) → HKDF → encKey
    T->>T: koperta = AES-GCM(encKey, klucz sejfu)
    T->>T: keyCheck = HMAC(klucz sejfu)
    T->>T: losuje epokę i klucz X25519 telefonu
    T->>KS: zaszyfruj klucz prywatny X25519
    T->>D: host.json: kdf, koperta, keyCheck, epoka, zaszyfrowany klucz X25519
    Note over T: hasło i encKey zapominane, klucz sejfu zostaje w pamięci (sejf otwarty)
```

### 5.2. Odblokowanie

**Hasłem** (telefon: `VaultLifecycle`/`VaultKeys.unwrap`; wtyczka: `VaultStore.unlock` → `unwrapWithPassword`):

```mermaid
sequenceDiagram
    actor U as Ty
    participant A as Telefon lub wtyczka
    participant D as Dysk
    U->>A: hasło główne
    A->>D: czyta kdf (sól, parametry) i kopertę
    A->>A: sprawdza granice parametrów KDF
    A->>A: Argon2id → HKDF → encKey
    A->>A: otwiera kopertę AES-GCM
    alt pieczęć się nie zgadza
        A-->>U: „Złe hasło główne”
    else pieczęć OK
        A->>A: klucz sejfu w pamięci
        A->>D: wtyczka: odszyfrowuje lokalny sejf (vaultV2)
        A-->>U: lista wpisów
    end
```

Zły klucz i uszkodzona koperta wyglądają tak samo: tag GCM się nie zgadza. Dlatego aplikacja nie musi
przechowywać „skrótu hasła” do sprawdzania.

**PIN-em (wtyczka)**: `Argon2id(PIN, sól PIN-u)` otwiera drugą kopertę (`pinLock`) z kluczem sejfu. Po 5 złych
PIN-ach z rzędu koperta PIN-u jest kasowana. Licznik zapisuje się przed sprawdzeniem, pod blokadą
`navigator.locks`, więc zamknięcie okienka w trakcie nie daje darmowej próby.

**Odciskiem palca (telefon)**: system pokazuje okno odcisku, Keystore odszyfrowuje klucz sejfu zapisany w
`SharedPreferences "biometric"`, telefon porównuje jego `keyCheck` i otwiera sejf. Klucz Keystore wymaga palca przy
każdym użyciu, tylko silna biometria, przestaje działać po dodaniu nowego odcisku do telefonu.

**Blokada**: wtyczka po 15 min bez aktywności usuwa klucz sejfu z `chrome.storage.session`; telefon blokuje po
15 min, po 60 s poza aplikacją (albo od razu, zależnie od ustawienia) i od razu po wyłączeniu ekranu.

### 5.3. Parowanie wtyczki z telefonem (CPace)

**Analogia.** Telefon i wtyczka znają tylko krótki kod z ekranu. CPace działa jak rozmowa, w której każda strona
miesza kod z losową liczbą i wysyła wynik. Jeśli kody się zgadzają, obie strony dochodzą do tego samego długiego
sekretu. Podsłuchujący widzi tylko „wymieszane” liczby i nie może u siebie sprawdzać kolejnych kodów; może zgadywać
tylko na żywo, a telefon daje **jedną** próbę.

```mermaid
sequenceDiagram
    actor U as Ty
    participant W as Wtyczka
    participant T as Telefon
    U->>T: Synchronizacja → „Dodaj wtyczkę”
    T-->>U: 8 cyfr na ekranie (ważne 2 min, 1 próba)
    U->>W: przepisujesz kod i adres
    W->>T: /p2p/v1/pair/hello
    T-->>W: sid (16 losowych B), tryb
    W->>T: /pair/start: wiadomość CPace (Y_a, deviceId wtyczki)
    Note over T: kod zostaje zużyty od razu, także przy błędzie
    T-->>W: wiadomość CPace (Y_b)
    Note over W,T: obie strony liczą ISK, potem pairingKey = HKDF(ISK, "passholder/v2/pair-key")
    W->>T: /pair/finish: AES-GCM(pairingKey, tożsamość wtyczki: deviceId, nazwa, klucz publiczny X25519)
    T-->>W: AES-GCM(pairingKey, tożsamość telefonu + vaultInfo: epoka, kdf, koperta, adresy)
    Note over T: telefon dopisuje wtyczkę do listy urządzeń
    U->>W: hasło główne sejfu telefonu
    W->>W: Argon2id → otwiera kopertę z vaultInfo → klucz sejfu
    W->>W: szyfruje swój klucz prywatny X25519 kluczem sejfu, zapisuje konto
    W->>T: pierwsza synchronizacja (punkt 5.5)
```

Ważne szczegóły (fakty, `pairing.ts`, `cpace.ts`, [SYNCHRONIZACJA.md](SYNCHRONIZACJA.md#3-parowanie)):

- Kod to 8 cyfr z CSPRNG. Szansa zgadnięcia w jednej próbie: 1 do 100 milionów.
- Zły kod daje inny `pairingKey`, więc pierwsza zaszyfrowana wiadomość nie otwiera się (403 `pairing failed`).
- AAD wiadomości zawiera rolę nadawcy, więc wiadomości nie da się „odbić” z powrotem do nadawcy.
- **Hasło główne nie jest wejściem CPace.** Gdyby było, każda próba parowania byłaby okazją do zgadywania hasła.
  Koperta w `vaultInfo` sama w sobie niczego nie zdradza bez hasła.
- Telefon dostaje od wtyczki tylko jej **klucz publiczny**; klucz prywatny nigdy nie opuszcza wtyczki.

### 5.4. Zapis wpisu

**Analogia.** Każdy wpis to osobny list w osobnej kopercie, na której jest napisany numer wpisu.

```mermaid
sequenceDiagram
    actor U as Ty
    participant W as Wtyczka
    participant D as chrome.storage.local
    U->>W: „Zapisz” (nazwa, login, hasło...)
    W->>W: dopisuje HLC (czas zmiany) do treści
    W->>W: wpis w pamięci, oznaczony jako niezsynchronizowany
    W->>D: cały lokalny sejf → JSON → AES-GCM(klucz sejfu, AAD passholder/v2/local-vault)
    Note over W: przy synchronizacji: każdy zmieniony wpis osobno<br/>AES-GCM(klucz sejfu, JSON wpisu, AAD passholder/v2/entry/id)
```

- **Wtyczka** trzyma na dysku cały sejf jako jeden szyfrogram (`vault/local-vault.ts`). Osobne szyfrogramy
  wpisów powstają dopiero przy wysyłce na telefon (`encryptPayload` w `core/src/p2p/sync.ts`).
- **Telefon** trzyma każdy wpis jako osobny szyfrogram w `filesDir/p2p/records.jsonl` (`{id, revision, deleted,
  blob}`), także swoje własne zmiany.
- Treść wpisu (JSON v3) zawiera typ, nazwę, notatkę, pola, własne pola, opisy załączników i HLC. Wszystko to jest
  w szyfrogramie. Jawne dla telefonu-hosta są tylko `id`, numer `revision`, flaga `deleted` i długość szyfrogramu.
- Usunięcie zostawia „nagrobek”: `deleted = true` jawnie i zaszyfrowane samo `{hlc}`. Odbiorca sprawdza, czy treść
  pasuje do flagi.
- Limit: szyfrogram wpisu najwyżej 65 536 znaków Base64.

### 5.5. Synchronizacja (Noise KK)

**Analogia.** Przy każdej synchronizacji urządzenia zamawiają nową pancerną skrzynkę kurierską. Żeby ją otworzyć,
trzeba mieć klucz prywatny jednej ze stron **i** jednorazowe klucze tej konkretnej skrzynki. W skrzynce leżą
koperty z wpisami, nadal zaklejone kluczem sejfu.

```mermaid
sequenceDiagram
    participant W as Wtyczka
    participant T as Telefon (host)
    Note over W: otwiera swój klucz prywatny X25519 kluczem sejfu
    W->>T: POST /p2p/v2/handshake: deviceId + wiadomość 1 (e, es, ss)
    T->>T: deviceId na liście? klucz publiczny pasuje? wiadomość nie powtórzona?
    T-->>W: session (16 B) + wiadomość 2 (e, ee, se)
    Note over W,T: obie strony mają klucze tunelu (AES-256-GCM, jednorazowe)
    W->>T: POST /p2p/v2/sync: ramki tunelu z {epoch, sinceRevision, changes: zaszyfrowane wpisy}
    T->>T: odszyfrowuje tunel, sprawdza żądanie, zapisuje szyfrogramy wpisów (nie otwiera ich)
    T-->>W: ramki tunelu z {accepted, conflicts, changes, addresses, more}
    W->>W: otwiera każdy wpis kluczem sejfu (AAD z id), sprawdza format, rozstrzyga konflikty po HLC
    W->>W: zapisuje lokalny sejf (jeden szyfrogram)
```

- **Noise KK** = obie strony znają z góry klucz publiczny drugiej (z parowania). Wiadomość 1 udowadnia telefonowi,
  że pisze ta wtyczka (`ss`, `es`); wiadomość 2 udowadnia wtyczce, że odpowiada ten telefon (`ee`, `se`).
  Podszywający się komputer pod adresem telefonu nie przejdzie uzgadniania. Dlatego zmiana IP nie wymaga ponownego
  parowania: tożsamość to klucz, nie adres.
- Klucze efemeryczne `e` są nowe przy każdym połączeniu, więc rozmowa ma poufność do przodu.
- Jedno uzgadnianie = jedno żądanie; sesja żyje w pamięci telefonu 60 s i jest jednorazowa. Telefon pamięta ostatnie
  4096 kluczy `e`, żeby nikt nie odtworzył nagranej wiadomości 1.
- Ramki: każda do 65 519 B tekstu jawnego, 1–18 ramek, zaszyfrowane kluczami tunelu (AES-GCM z licznikiem jako nonce).
- Transport to zwykłe HTTP na porcie 8787; poufność i uwierzytelnienie daje Noise, nie TLS (wtyczka nie umie przypiąć
  samopodpisanego certyfikatu).
- Telefon nie zna treści wpisów. Konflikty rozstrzyga wtyczka po HLC (wygrywa nowszy zapis), a HLC jest wewnątrz
  szyfrogramu, więc telefon nie zna nawet czasów zmian.
- **Epoka** (jawna): gdy telefon ma inną epokę niż wtyczka (nowy sejf albo odtworzenie), wtyczka wysyła wszystkie
  wpisy od nowa.

### 5.6. Pliki w sejfie

```mermaid
flowchart LR
    F["Plik ≤ 10 MiB"] --> S["SHA-256 całości"]
    F --> K["losowy klucz pliku 32 B"]
    F --> C["kawałki po 256 KiB (≤ 40)"]
    C -->|"AES-GCM(klucz pliku, AAD file/id/i/n)"| B[("zaszyfrowane kawałki<br/>IndexedDB wtyczki / p2p/files telefonu")]
    K --> A["opis załącznika: id, nazwa, typ, rozmiar,<br/>liczba kawałków, sha256, klucz"]
    S --> A
    A -->|"wewnątrz wpisu"| E[("wpis zaszyfrowany kluczem sejfu")]
```

- Każdy plik ma **własny losowy klucz** (`encryptFile`, `core/src/files/chunks.ts`). Klucz leży w opisie załącznika
  wewnątrz zaszyfrowanego wpisu, więc kto nie otworzy wpisu, nie otworzy pliku.
- AAD kawałka zawiera `id` pliku, numer kawałka i ich liczbę: nie da się zamienić, uciąć ani przestawić kawałków.
- Przy pobieraniu (`decryptFile`) odbiorca sprawdza każdy tag, łączny rozmiar i SHA-256 całości; każda niezgodność to
  „Plik jest uszkodzony”.
- Kawałki idą tym samym tunelem Noise (`/p2p/v2/file`) i leżą na dyskach zaszyfrowane; odszyfrowuje się je dopiero
  przy „Pobierz”.

### 5.7. Eksport i import

**Eksport to jedyne miejsce, gdzie dane wychodzą z sejfu jawnym tekstem.**

```mermaid
sequenceDiagram
    actor U as Ty
    participant A as Wtyczka lub telefon
    participant P as Plik na dysku
    U->>A: format + „Rozumiem, plik będzie zawierał hasła jawnym tekstem”
    U->>A: hasło główne (PIN i odcisk palca nie wystarczą)
    A->>A: Argon2id → otwiera kopertę → ten sam klucz sejfu co w sesji?
    A->>A: odszyfrowuje wpisy (i pliki dla ZIP)
    A->>P: PassHolder JSON / ZIP / Bitwarden JSON / NordPass CSV, BEZ szyfrowania
    A-->>U: „Usuń plik po użyciu”
```

- Plik eksportu **nie jest zaszyfrowany**. Kto go dostanie, ma wszystko. Hasło główne przed eksportem chroni tylko
  przed kimś, kto siedzi przy odblokowanym urządzeniu.
- **Import** robi drogę odwrotną: czyta jawny plik, każdy wpis szyfruje kluczem sejfu, każdy plik z ZIP dostaje
  **nowy** `id` i nowy klucz pliku. Zaszyfrowane eksporty Bitwardena nie są obsługiwane.

### 5.8. Autouzupełnianie

Autouzupełnianie nie dodaje nowej kryptografii: działa tylko przy **odblokowanym** sejfie i bierze wartości z pamięci.

- **Chrome:** okienko albo skrót Alt+Shift+L → service worker sprawdza, czy sejf jest otwarty, bierze adres karty
  z `chrome.tabs` (nie od strony), dopasowuje wpis do domeny i wstrzykuje do strony tylko wartości tego jednego wpisu.
  Karta płatnicza tylko na `https`. Szczegóły: [ARCHITEKTURA.md](ARCHITEKTURA.md#przepływ-autouzupełniania-chrome).
- **Pytanie o zapis (Chrome):** skrypt na stronie wysyła do service workera login i hasło z wysłanego formularza;
  kandydat leży tylko w `chrome.storage.session` przez 2 minuty i pokazuje się w osobnym oknie wtyczki, którego
  strona nie widzi.
- **Android:** usługa autouzupełniania nie trzyma kluczy; przy każdym żądaniu czyta sejf od nowa. Zablokowany sejf
  → „Odblokuj PassHolder” (hasło albo odcisk). Przeglądarki są rozpoznawane po certyfikacie podpisu, nie tylko po
  nazwie pakietu. Szczegóły: [ARCHITEKTURA.md](ARCHITEKTURA.md#przepływ-autouzupełniania-android).
- **Schowek:** skopiowane hasło znika po minucie. Na Androidzie zadanie czyszczenia zapisuje na dysku tylko
  HMAC-SHA256 hasła z losowym kluczem trzymanym w pamięci, nie samo hasło ani jego zwykły skrót.

### 5.9. Zmiana hasła głównego (telefon)

```mermaid
sequenceDiagram
    actor U as Ty
    participant T as Telefon
    participant W as Wtyczka
    U->>T: obecne hasło + nowe hasło (2 razy)
    T->>T: sprawdza obecne hasło (Argon2id) i reguły nowego
    T->>T: nowa sól → Argon2id(nowe hasło) → nowy encKey
    T->>T: nowa koperta = AES-GCM(nowy encKey, TEN SAM klucz sejfu)
    T->>T: zapisuje host.json, usuwa wszystkie sparowane wtyczki, wyłącza odcisk palca
    Note over T: wpisy, pliki, keyCheck i epoka bez zmian
    W->>T: synchronizacja → 403 „Telefon nie zna tej przeglądarki”
    U->>W: ponowne parowanie kodem + NOWE hasło
    W->>W: nowa koperta z vaultInfo otwiera ten sam klucz sejfu (sprawdza: otwiera sealedStaticKey)
    W->>W: zapisuje nową kopertę, wyłącza PIN
```

Klucz sejfu się **nie zmienia** (wariant „a” z przeglądu bezpieczeństwa I1). To szybkie, bo nic nie trzeba
przeszyfrowywać, ale ma skutek opisany w punkcie 7.

### 5.10. Odtwarzanie telefonu z wtyczki

Nowy telefon tworzy nową tożsamość i epokę **bez** sejfu i pokazuje kod w trybie `restore`. Wtyczka paruje się
(CPace jak w 5.3) i w `finish` wysyła swoje `vaultInfo` (`kdf`, koperta). Potem wysyła wszystkie wpisy jako
szyfrogramy. Na końcu wpisujesz na telefonie hasło główne: telefon otwiera kopertę, zapisuje `keyCheck` i od tej
pory jest kotwicą. Telefon nie widzi treści aż do chwili, gdy podasz hasło.

## 6. Co widzi kto

| Kto | Widzi | Nie widzi |
|---|---|---|
| Ty z hasłem głównym | wszystko | – |
| Telefon jako host (sejf zablokowany) | `id` wpisów, numery `revision`, flagę `deleted`, długości szyfrogramów, `id` i liczbę kawałków plików, listę sparowanych wtyczek, epokę | treść wpisów, nazwy, loginy, hasła, nazwy plików, czasy zmian (HLC) |
| Ktoś w tej samej sieci Wi-Fi | że telefon nasłuchuje na 8787, rozmiary i czas połączeń | cokolwiek z rozmowy (tunel Noise), także które wpisy się zmieniły |
| Złodziej pliku sejfu (kopii dysku) | szyfrogramy, sól, parametry Argon2id, kopertę | treść, dopóki nie zgadnie hasła (Argon2id czyni to bardzo drogim) |
| Złodziej profilu Chrome z włączonym PIN-em | dodatkowo `pinLock` | treść, dopóki nie zgadnie PIN-u; krótki PIN da się zgadnąć offline (punkt 7) |
| Strona internetowa | wartości jednego wpisu, który sam wypełniłeś na tej stronie | resztę sejfu; pytanie o zapis jest w oknie wtyczki, nie w stronie |
| Ktoś z plikiem eksportu | **wszystko** (plik jest jawny) | – |

## 7. Ograniczenia (uczciwie)

Fakty z kodu i dokumentacji ([SYNCHRONIZACJA.md](SYNCHRONIZACJA.md#9-ograniczenia), [FUNKCJE.md](FUNKCJE.md)):

- **Hasło główne to jedyna prawdziwa ochrona kopii offline.** Argon2id spowalnia zgadywanie, ale nie uratuje słabego
  hasła. Telefon wymusza co najmniej 12 znaków i odrzuca proste wzory.
- **Krótki PIN wtyczki na dysku jest łamliwy offline** (decyzja właściciela 2026-12-07; świadomie cofa wcześniejsze
  wymaganie ≥ 8 znaków). Limit 5 prób działa tylko w okienku wtyczki. **Założenie** (szacunek z FUNKCJE.md, nie
  pomiar): PIN z 4 cyfr pada w minuty, z 8 dowolnych znaków jest praktycznie bezpieczny.
- **Zmiana hasła nie zmienia klucza sejfu.** Kto ma stare hasło **i** starą kopię koperty (np. kopię profilu Chrome
  sprzed zmiany), nadal otworzy sejf. Pomogłaby dopiero rotacja klucza sejfu z przeszyfrowaniem wszystkiego (poza
  zakresem).
- **Usunięcie wtyczki z telefonu nie wymazuje jej kopii.** Odcięta wtyczka zachowuje sejf chroniony hasłem.
- **Własne CPace i Noise**, w dwóch językach. Wektory testowe zmniejszają ryzyko błędu, ale to nie jest zewnętrzny audyt.
- **ristretto255 w Kotlinie nie działa w stałym czasie** (`BigInteger`). Akceptowane tylko dla jednorazowego CPace;
  klucze długoterminowe liczy X25519 z Bouncy Castle.
- **Kod parowania można „spalić” z sieci:** każdy w LAN zna `sid` i jedną złą próbą zużywa kod (nie zgadnie go, ale
  zmusi do wygenerowania nowego).
- **Klucz statyczny telefonu jest w Keystore bez wymogu odcisku**, bo telefon odpowiada przy zablokowanym sejfie. Kto
  przejmie odblokowany telefon z rootem, może udawać telefon przed wtyczką; treści wpisów i tak nie odczyta bez
  klucza sejfu. **Założenie:** to moja ocena skutków, nie opis z kodu.
- **Metadane:** telefon-host zna liczbę wpisów, ich rozmiary i rytm zmian.
- **Eksport jest jawny.** Usuń plik po użyciu.

## 8. Gdzie to jest w kodzie

| Temat | TypeScript (wtyczka, `core/src/`, `extension/src/`) | Kotlin (`android/`) |
|---|---|---|
| Argon2id, HKDF, granice KDF | `core/src/kdf.ts` | `core/.../Kdf.kt` |
| AES-256-GCM (`seal`, `open`) | `core/src/cipher.ts` | `core/.../Aead.kt` |
| Koperta klucza sejfu | `core/src/vault.ts` | `core/.../VaultCrypto.kt`, `p2p/VaultKeys.kt` |
| Zakładanie, odblokowanie, zmiana hasła | `extension/src/vault-store.ts`, `vault/account.ts`, `vault/session.ts` | `core/.../p2p/VaultLifecycle.kt` |
| Szyfrowanie wpisu (AAD z `id`) | `core/src/p2p/entry.ts` (`encryptPayload`) | `core/.../p2p/Entry.kt` |
| Lokalny sejf wtyczki | `extension/src/vault/local-vault.ts` | – |
| Pliki (kawałki) | `core/src/files/chunks.ts`, `attachment.ts` | `core/.../files/FileChunks.kt` |
| CPace, parowanie | `core/src/p2p/cpace.ts`, `pairing.ts`, `pair-client.ts` | `core/.../p2p/Cpace.kt`, `Pairing.kt` |
| Noise KK | `core/src/p2p/noise.ts`, `transport.ts` | `core/.../p2p/Noise.kt` |
| PIN | `extension/src/pin-lock.ts`, `pin-store.ts` | – |
| Odcisk palca | – | `app/.../BiometricKeyProtector.kt`, `BiometricUnlock.kt` |
| Klucz telefonu w Keystore | – | `app/.../KeystoreSecretWrapper.kt` |
| Generator haseł | `core/src/generator.ts` | `core/.../Generator.kt` |
| Wektory testowe | `core/test-vectors/v1.json` (KDF), `v2.json` (parowanie, Noise), `v3.json` (wpisy), `files/files.json`, `noise-kk.json`, `cpace-ristretto255.json` | czytane przez testy Kotlina |
