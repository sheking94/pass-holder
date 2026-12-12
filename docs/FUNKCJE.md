# Funkcje wtyczki i aplikacji

Funkcje działające tylko na urządzeniu: nie zmieniają formatu danych ani protokołu synchronizacji. Dla
każdej: jak działa, gdzie jest kod, ograniczenia. Na początku: [typy wpisów](#typy-wpisów-wtyczka-i-telefon).

Spis: [Automatyczna blokada](#automatyczna-blokada) · [PIN we wtyczce](#pin-we-wtyczce) ·
[Import i eksport](#import-i-eksport) · [Otwórz w karcie](#otwórz-w-karcie) ·
[Odcisk palca i blokada po wyjściu (Android)](#odcisk-palca-i-blokada-po-wyjściu-android) ·
[Zmiana hasła głównego](#zmiana-hasła-głównego) · [Czyszczenie schowka](#czyszczenie-schowka) · [Autouzupełnianie](#autouzupełnianie) ·
[Pytanie o zapis](#pytanie-o-zapis)

## Typy wpisów (wtyczka i telefon)

Sejf używa formatu wpisu v3 ([SPEC.md](SPEC.md) punkt 4). Wtyczka i telefon pokazują i edytują wszystkie pięć
typów; reguły (opis wiersza, pola wrażliwe, formaty, zapis) są wspólne, różni się układ ekranów.

### Wtyczka

- **Zakładki** nad listą, w jednym rzędzie (ikona Material Design + podpis, 360 px bez przewijania w poziomie):
  Loginy (klucz, startowa), Kontakty (osoba), Karty (karta), Notatki (notatka), Dokumenty (identyfikator). „+ Dodaj” dodaje wpis typu otwartej zakładki.
  Po zapisie, anulowaniu i usunięciu lista wraca na zakładkę typu wpisu.
- **Wiersz:** ikona, nazwa i opis: login → `username`; karta → `•••• ` + 4 ostatnie znaki numeru bez spacji; dokument →
  rodzaj (Dowód osobisty, Paszport, Prawo jazdy, Legitymacja, Inny); kontakt → pierwszy telefon; notatka →
  pierwsza niepusta linia. Kliknięcie wiersza otwiera formularz (bez podglądu); login ma też „Login” i „Hasło”.
- **Wyszukiwanie** w obrębie zakładki: podciąg nazwy i opisu, bez rozróżniania wielkości liter. Zmiana
  zakładki czyści frazę.
- **Formularz:** Nazwa, pola typu (listy z „+ Dodaj” i „Usuń”), Notatka (w notatce „Treść”), Własne pola
  (etykieta, wartość, „ukryte”). Generator haseł przy haśle loginu jak dotąd. Aplikacje Androida wpisuje się
  ręcznie (nazwa pakietu, np. `com.example.app`).
- **Pola wrażliwe** (hasło, TOTP, numer karty, CVC, PIN, własne pola „ukryte”): zakryte, „Pokaż/Ukryj” i
  „Kopiuj”; kopia czyści schowek po minucie ([Czyszczenie schowka](#czyszczenie-schowka)). Kopia jawnego pola
  nie czyści schowka. Zaznaczenie „ukryte” zakrywa pole od razu.
- **Formaty:** daty `RRRR-MM-DD` (prawdziwa data), ważność karty `MM/RR`; puste wolno. Sprawdzane jest tylko
  pole zmienione w formularzu, więc wpis z innym zapisem (z telefonu, z importu) da się otworzyć i zapisać.
  Błędy: „Podaj nazwę”, „Podaj albo wygeneruj hasło”, „<Pole>: wpisz datę RRRR-MM-DD”, „Ważność: wpisz
  MM/RR”, „Aplikacje Androida: zła nazwa pakietu <x>”, „Wpis jest za duży” (blob > 64 KiB), „Ten wpis ma
  inny typ”.
- **Zapis:** tekst bez zmian (przycinana tylko nazwa); puste elementy list i puste własne pola są pomijane.
  Pola, których formularz nie zna, zostają; typu wpisu nie da się zmienić.
- **Załączniki** (każdy typ wpisu, sekcja „Załączniki” formularza; opis w SPEC punkt 4):
  - **Dodawanie:** „+ Dodaj plik” wybiera plik, który jest szyfrowany od razu, ale zapisuje się dopiero z wpisem
    („Zapisz”); „Anuluj” nie zostawia nic. Ten sam plik wybrany dwa razy to dwa niezależne załączniki. „Usuń” zdejmuje
    plik z formularza.
  - **Limity** (z rdzenia, `MAX_FILE_SIZE`, `MAX_ATTACHMENTS_PER_ENTRY`): plik do 10 MB, najwyżej 20 we wpisie.
    Błędy: „Plik jest za duży (limit 10 MB)”, „Najwyżej 20 plików we wpisie”, „Plik jest pusty”,
    „Nieprawidłowa nazwa pliku”. Rozmiar na ekranie: „N KB” poniżej 1 MiB, wyżej „4,6 MB”.
  - **Telefon** (ta sama sekcja w formularzu każdego typu): plik z systemowego wyboru trafia od razu na dysk,
    zaszyfrowany, więc „Anuluj”, Wstecz i „Usuń wpis” kasują go od razu, a „Zapisz” kasuje te usunięte z formularza
    (rdzeń pomija plik używany przez żywy wpis). Wybór i zapis pliku mają okno 60 s bez blokady sejfu; sejf zablokowany w
    trakcie wyboru → plik nie jest czytany. Telefon niczego nie pobiera, więc stany są trzy: gotowy, „czeka na
    synchronizację” (wtyczka jeszcze nie wysłała, „Pobierz” nieaktywne) i „nowy – zapisz wpis”. „Pobierz”: ostrzeżenie,
    systemowe okno zapisu, komunikat „Zapisano plik <nazwa>.”; błędy „Plik jest uszkodzony”, „Nie udało się odczytać
    pliku z sejfu.”, „Nie udało się zapisać pliku. Jeśli plik powstał, usuń go.”. Lista pokazuje przy nazwie spinacz
    Material (attach_file) i liczbę plików.
    Ekran eksportu mówi, ile plików pominie (jak we wtyczce).
  - **Okienko i karta:** okienko zamyka się przy wyborze pliku, więc „+ Dodaj plik” w okienku najpierw pyta: „Formularz
    otworzy się w karcie. Niezapisane zmiany z tego okna przepadną – najpierw zapisz wpis, jeśli coś zmieniłeś.”
    („Otwórz w karcie” / „Anuluj”) i otwiera ten sam formularz w karcie (`?edit&type=<typ>&id=<id>`).
  - **Pobieranie:** „Pobierz” pokazuje ostrzeżenie „Pobierasz plik, który zostanie odszyfrowany i będzie dostępny na tym
    urządzeniu.” („Pobierz” / „Anuluj”); dopiero po nim plik jest odszyfrowywany i zapisywany. Treść jawna nie trafia
    nigdzie indziej (ani do IndexedDB, ani do `chrome.storage`).
  - **Stany:** „czeka na synchronizację” (pliku nie ma jeszcze lokalnie albo nie został wysłany), „Plik jest
    uszkodzony”; takiego pliku nie da się pobrać. Wiersz listy pokazuje ikonę spinacza i liczbę plików.
  - Edycja loginu przez pytanie o zapis zachowuje załączniki. Synchronizacja plików: [SYNCHRONIZACJA.md](SYNCHRONIZACJA.md#75-pliki-we-wtyczce-vaultfilests-filesidb-file-storets).
- **Import i eksport obejmują wszystkie typy** ([Import i eksport](#import-i-eksport)); pliki wpisów przenosi tylko PassHolder ZIP.
- **Obie aplikacje trzeba zaktualizować razem.** Stara wtyczka dostaje od nowego telefonu 410 i pokazuje
  ogólny błąd synchronizacji; nowa wtyczka ze starym telefonem pokazuje „Zaktualizuj aplikację na telefonie”
  ([SYNCHRONIZACJA.md](SYNCHRONIZACJA.md#41-transport-noise-kk)).
- Stare bloby v2 są czytane jako loginy. Na telefonie zostają v2, dopóki wpis nie zostanie edytowany; we wtyczce
  cały lokalny sejf jest przy odblokowaniu w pamięci zamieniany na v3 i zapisywany jako v3 przy najbliższym
  zapisie dowolnego rodzaju, a po zmianie epoki (`adoptEpoch`) wpisy idą na telefon ponownie jako v3.

Kod: `extension/src/entry-types.ts` (zakładki, opis wiersza, `tidyContent`, `validateContent`),
`views/list.ts`, `views/edit.ts`, `views/forms/*.ts`, `ui/dom.ts` (`secretField`), `ui/list-editor.ts`,
`ui/copy.ts`; `VaultStore.listEntries`, `getEntry`, `putEntry`.

### Telefon (Android)

- **Wygląd:** Material 3. Na Androidzie 12+ kolory biorą się z systemu (Material You: tapeta albo „Paleta kolorów” Samsunga; jasny/ciemny jak
  system), na starszych zostaje własna granatowa paleta. Ikony to Material Symbols (ikona aplikacji: kłódka „lock”).
- **Górny pasek:** „Synchronizacja” i menu „Więcej” (ikona ⋮ more_vert: Urządzenia, Ustawienia, Zablokuj). **Ustawienia**: przełączniki
  odcisku palca i opóźnienia blokady po wyjściu z aplikacji ([opis](#odcisk-palca-i-blokada-po-wyjściu-android)).
- **Dolny pasek** z pięcioma zakładkami jak we wtyczce, z ikonami Material Symbols (key Loginy startowa, person
  Kontakty, credit_card Karty, sticky_note_2 Notatki, id_card Dokumenty; wybrana zakładka ma ikonę wypełnioną). Każda zakładka ma własne wyszukiwanie, czyszczone przy zmianie zakładki; „+ Dodaj” dodaje wpis
  typu otwartej zakładki. Wiersz: ikona typu, nazwa, opis; login zachowuje „Login” i „Hasło”. Wpis z plikami ma przy nazwie spinacz
  (attach_file) i liczbę plików, czytnik ekranu mówi „Pliki: N”.
- **Formularz** jak we wtyczce (Nazwa, pola typu, Notatka/Treść, Własne pola z „ukryte”). Pola wrażliwe: zakryte,
  „Pokaż/Ukryj” i „Kopiuj”; kopia czyści schowek po minucie, status „Skopiowano PIN. Schowek zostanie wyczyszczony
  za 1 min.”. Błędy i formaty jak we wtyczce; „Ten wpis ma inny typ” gdy `id` należy do żywego wpisu innego typu.
- **Aplikacje Androida** (login): „+ Wybierz aplikację” otwiera „Wybierz aplikację” z wyszukiwaniem (wiersz „nazwa · pakiet”);
  „+ Wpisz pakiet” pozwala wpisać nazwę ręcznie. Lista zawiera tylko aplikacje z ikoną w launcherze (`<queries>`
  MAIN + LAUNCHER, bez `QUERY_ALL_PACKAGES`), więc usług bez ikony brak: te wpisuje się ręcznie.
- **Stare wpisy** i wpisy dodane we wtyczce są widoczne od razu; zapis zachowuje pola, których formularz nie zna.
- Stan formularza jest tylko w pamięci (nie w stanie zapisanym przez system); blokada zamyka formularz i Ustawienia,
  a po odblokowaniu lista jest na zakładce Loginy.

Kod: `app/entries/EntryTypes.kt` (typy, opisy, wyszukiwanie, `tidy`, walidacja), `ui/ListScreen.kt`,
`ui/VaultTopBar.kt`, `ui/SettingsScreen.kt`, `ui/EditScreen.kt`, `ui/forms/*`, `InstalledApps.kt`;
`PhoneVault.entries()`, `upsertContent`.

## Automatyczna blokada

Obie części blokują sejf po **15 minutach** bez aktywności. Niezapisany formularz wpisu przepada.

**Wtyczka** (`extension/src/auto-lock.ts`), dwa niezależne strażniki:

1. Każda otwarta strona (okienko albo karta) uruchamia `watchIdle()`: co 15 s oraz przy `visibilitychange`
   i `focus` woła `VaultStore.lockIfIdle()`. Kliknięcie i klawisz przesuwają termin (`noteActivity()`, zapis
   najwyżej co 30 s).
2. Service worker (`background.ts`) ustawia alarm `auto-lock` na termin `unlockedUntil` i po nim usuwa
   klucze z `chrome.storage.session`, nawet gdy żadna strona nie jest otwarta.

Po terminie `requireVault()` / `requireKeys()` odmawiają każdej akcji, zanim strona zdąży się zablokować.
Strony dzielą termin przez `storage.session`, więc blokada w jednej blokuje wszystkie.

**Android:** `LockController.checkIdle()` co 15 s; blokada po wyjściu z aplikacji opisana niżej.

## PIN we wtyczce

PIN to skrót zamiast hasła głównego, **tylko w tej jednej przeglądarce**. Hasło główne działa zawsze.

- Włączanie: przycisk **PIN** na liście (przy odblokowanym sejfie). PIN ma **4-8 dowolnych znaków** (cyfry,
  litery, spacje, znaki specjalne; mogą być same cyfry). Długość liczona w znakach `string.length`.
- Po **5 błędnych PIN-ach z rzędu** PIN jest kasowany i trzeba podać hasło główne. Próby z kilku kart wtyczki
  idą po kolei (`navigator.locks`, blokada `passholder-pin` w `PinStore.unlock`), więc każda się liczy
  (przegląd V3-N4).
- PIN jest **zawsze zapamiętany** na dysku (`chrome.storage.local`): działa też po zamknięciu Chrome i
  przeładowaniu wtyczki (decyzja właściciela 2026-12-07; wcześniej domyślnie tylko w pamięci, a na dysku tylko długi PIN).
- **Migracja ze starszych wersji:** PIN trzymany w pamięci (`chrome.storage.session`) jest przy pierwszym
  odczycie przenoszony na dysk (`PinStore.find`; `PinLock` jest już zaszyfrowany, więc PIN nie jest potrzebny). PIN
  sprzed restartu, który się już skasował, trzeba włączyć od nowa. Stary długi PIN (9-64 znaki) dalej otwiera sejf
  (`isAcceptedPin`); nowy PIN musi mieć 4-8 znaków (`isValidPin`).
- Ponowne parowanie po zmianie hasła głównego na telefonie wyłącza PIN ([Zmiana hasła głównego](#zmiana-hasła-głównego)).

**Kryptografia** (`extension/src/pin-lock.ts`):

```
salt    = 16 losowych bajtów (własna sól PIN-u)
pinKey  = Argon2id(PIN, salt, 64 MiB, 3 iteracje, 4 wątki)
wrapped = AES-256-GCM(pinKey, JSON {vaultKey}, AAD = "passholder/v1/pin-lock")
PinLock = { kdf, wrappedKeys: wrapped, failedAttempts }
```

Zły PIN daje inny klucz, więc tag GCM się nie zgadza (`WrongPinError`). Wtyczka nigdy nie zapisuje hasła
głównego, tylko klucz sejfu.

**Przechowywanie** (`pin-store.ts`, `PinStore`): `PinLock` leży w `local`; `disable()` kasuje go też z
`session` (stare wersje). `unlock(pin)` odrzuca złą długość (poza 4-64) bez liczenia próby, a licznik zapisuje **przed** sprawdzeniem PIN-u
(Argon2id trwa ok. 1 s; zamknięcie okienka w trakcie nie daje darmowej próby). Odczyt i zapis licznika nie są
atomowe, więc cała próba biegnie pod blokadą Web Locks `passholder-pin` (`pinAttemptLock`; okienko, karty i
service worker mają ten sam origin wtyczki); bez `navigator.locks` (testy w Node) kolejka w obrębie jednego
kontekstu. Parametry KDF z `PinLock` są sprawdzane (`assertKdfParamsAcceptable`, przegląd V3-I5) przed Argon2id. Udane hasło główne zeruje
licznik. Parowanie przeglądarki (`pairFinish`) i odłączenie kasują PIN; `repair` (inny telefon) go
zostawia, bo klucz sejfu jest ten sam.

**Słabość krótkiego PIN-u na dysku (uczciwie):**

- Limit 5 prób chroni tylko przed zgadywaniem przez okienko wtyczki.
- `PinLock` (sól + `wrappedKeys`) leży na dysku w profilu Chrome. Kto zdobędzie kopię profilu (kradzież
  niezaszyfrowanego dysku, kopia zapasowa, złośliwy program na koncie), sprawdza PIN-y u siebie bez limitu, a
  dobry PIN daje klucz sejfu (`vaultKey`), czyli wszystkie wpisy z lokalnej kopii. Szacunek (nie mierzony; Argon2id
  64 MiB/3 iteracje, ok. 0,3 s na próbę na rdzeń, 8 rdzeni): 4 cyfry (10⁴) – kilka minut; 8 cyfr (10⁸) – ok. 1,5 miesiąca
  na takim komputerze, dużo mniej na wielu maszynach; 4 dowolne znaki drukowalne (ok. 95⁴ ≈ 8·10⁷) – ok. miesiąca; 8 dowolnych
  znaków (95⁸ ≈ 7·10¹⁵) – praktycznie niewykonalne, o ile PIN nie jest słowem ze słownika.
- Przed zmianą 2026-12-07 PIN na dysku musiał mieć ≥ 8 znaków i nie same cyfry (przegląd bezpieczeństwa S4).
  Ta zmiana świadomie to cofa na prośbę właściciela.
- Wtyczka jest „rozpakowana” (tryb dewelopera), więc ktoś przy odblokowanym koncie systemowym może odczytać
  `chrome.storage` narzędziami deweloperskimi.
- Zalecenia: zaszyfrowany dysk (BitLocker), PIN dłuższy z literami. Prawdziwy limit prób wymagałby sprzętu
  (TPM), do którego wtyczka nie ma dostępu. Hasło główne i telefon nie są zagrożone (PIN nie jest pochodną hasła).

Widoki: `views/locked.ts` (`pinLockedView`), `views/pin-settings.ts`.

## Import i eksport

Wszystkie pięć typów wpisów, w czterech formatach. Lista → **Plik** otwiera kartę `?transfer` (okno wyboru pliku
zamknęłoby okienko).

- **Eksport:** wybierz format (PassHolder JSON, **PassHolder ZIP (wpisy i pliki)**, Bitwarden JSON, NordPass CSV), zaznacz „Rozumiem, plik będzie
  zawierał hasła jawnym tekstem” (dla ZIP ostrzeżenie mówi też o odszyfrowanych plikach), wpisz **hasło główne**
  (przegląd V3-N6: `VaultStore.confirmMasterPassword`; puste → „Wpisz hasło główne, żeby pobrać plik.”, złe →
  „Złe hasło główne”; pole czyszczone po każdym kliknięciu; PIN nie wystarczy) → **Pobierz plik**
  (`<format>-RRRR-MM-DD.json`, `.csv` albo `.zip`; domyślnie nadal JSON). Wpisy posortowane po
  nazwie (`localeCompare` „pl”), przy równej nazwie w kolejności login, kontakt, karta, notatka, dokument.
  **JSON i CSV nie niosą plików:** gdy sejf je ma, ekran eksportu pisze np. „2 pliki nie zostaną
  wyeksportowane w formatach JSON i CSV. Wybierz PassHolder ZIP, żeby je zabrać.” (`transfer.countAttachments`; czasownik odmienia
  `skippedFilesPhrase`: „1 plik nie zostanie wyeksportowany”, „5 plików nie zostanie wyeksportowanych”).
- **PassHolder ZIP:** `passholder.json` (pierwszy wpis archiwum) + odszyfrowane pliki `files/<n>-<nazwa>` (`<>:"|?*` w
  nazwie → `_`; prawdziwa nazwa jest w indeksie). Eksport nie czeka na pliki: niekompletny (czeka na synchronizację)
  albo uszkodzony jest pomijany, wpis wychodzi bez niego. Status: „Wyeksportowano 2 wpisy i 3 pliki.”, przy
  pominiętych „Pominięto 1 plik, który czeka na synchronizację albo jest uszkodzony.”, na końcu „Usuń archiwum, gdy nie będzie już potrzebne.”
- **Import:** wybierz plik → **Importuj**. Format rozpoznaje się z treści pliku (ZIP po pierwszych bajtach `PK\x03\x04`; JSON z `"format":"passholder"` →
  PassHolder; JSON z `items` → Bitwarden; plik niebędący JSON-em → NordPass CSV; inny JSON → błąd). Podsumowanie mówi, ile dodano, ile pominięto i dlaczego
  (z numerem wpisu albo wiersza), przy ZIP także „Dodano N plików.” i „Pominięto N plików: wpis 3, umowa.pdf: uszkodzony; …” (pierwsze 5).
  Wpisy są zmianami lokalnymi (•); na telefon trafiają po **Synchronizuj**.
- **CSV a arkusze (przegląd bezpieczeństwa N2):** eksport NordPass CSV zapisuje wartości bez zmian (import musi
  je odtworzyć co do znaku), więc pole zaczynające się od `=`, `+`, `-` lub `@` Excel albo LibreOffice wykona jako
  formułę. Pod opcją NordPass CSV jest ostrzeżenie „Nie otwieraj pliku CSV w Excelu ani LibreOffice…”
  (`CSV_WARNING` we wtyczce i na telefonie).
- **Import ZIP – zasady:**
  - Duplikaty jak dla JSON: wpis o tej samej treści (bez załączników) jest pomijany razem ze swoimi plikami, więc ponowny
    import tego samego archiwum nic nie dubluje. Jeśli w sejfie jest ten sam wpis bez plików, pliki nie zostaną dołączone. Sprawdzany jest tylko sejf, nie powtórzenia w samym archiwum.
  - Problem z jednym plikiem nie blokuje importu: wpis wchodzi bez tego pliku, plik trafia na listę pominiętych
    („brak w archiwum”, „inny rozmiar niż w opisie”, „za duży”, „uszkodzony”; wpis wskazany jako „wpis N, <nazwa>”). Ta sama ścieżka powtórzona w indeksie → wpis pominięty.
  - Problem z całym archiwum (uszkodzony ZIP, brak `passholder.json`, brak miejsca, blokada sejfu w trakcie) → nic nie
    zostaje zaimportowane, dodane pliki są usuwane. Błędy: „Archiwum ZIP jest uszkodzone albo nieobsługiwane”
    (ZIP64, szyfrowane, metoda inna niż 0/8, wiele dysków, obcięty albo niezgodny katalog centralny lub koniec archiwum,
    powtórzone nazwy, zły CRC-32 samego `passholder.json`), „Plik jest za duży (limit 256 MiB)”. Zły CRC-32 pliku
    z `files/` nie blokuje importu: ten plik jest pomijany jako „uszkodzony”.
  - Telefon czyta archiwum strumieniowo (jeden plik naraz w pamięci, bez kopii na dysku), więc `passholder.json` musi być
    pierwszy – tak zapisują obie strony; inaczej „Archiwum nie jest eksportem PassHolder”. Wtyczka czyta całość do pamięci i kolejność jej nie obchodzi.
  - `passholder.json` wyjęty z ZIP i zaimportowany sam daje wpisy bez plików; podsumowanie: „Pominięto N plików: … importuj całe archiwum ZIP”.
  - Format i limity: [SPEC.md](SPEC.md#4-wpisy); działanie w kodzie: [ARCHITEKTURA.md](ARCHITEKTURA.md).

| Format | Import | Eksport |
|---|---|---|
| PassHolder ZIP (`passholder.json` + `files/`) | wpisy z plikami; limit archiwum 256 MiB | wpisy z odszyfrowanymi plikami |
| PassHolder JSON `{"format":"passholder","version":3,"entries":[…]}` | wszystko, bez strat; wpis ze złym typem albo nieznanym kluczem pominięty z numerem | wpisy `{type,name,note,fields,custom}` (bez `v`, `hlc`) |
| Bitwarden JSON | typy 1–4; plik zaszyfrowany (`"encrypted": true`, także chroniony hasłem, bez `items`) → komunikat o zaszyfrowanym eksporcie, nic nie wchodzi | wszystkie typy |
| NordPass CSV | typ z kolumny `type` (`password`, `note`, `credit_card`, `identity`), a bez niej po kolumnach | ze stratą: nadmiar do `note` |

**Bitwarden:** login (adresy `androidapp://<pakiet>` → aplikacje), notatka, karta (`expMonth`/`expYear` →
`MM/RR`), tożsamość → kontakt. Tożsamość z własnym polem „Rodzaj dokumentu” wraca jako dokument. Bez odpowiednika:
własne pola („Marka karty”, „Tytuł”, „Drugie imię”, „Firma”, „Numer SSN”, …). Eksport: dokument → tożsamość, PIN
karty, dalsze telefony, e-maile i adresy → własne pola. Pełne mapowania i etykiety:
[spec typów wpisów](archive/specs/2026-11-07-typy-wpisow-design.md) punkt 6.

**NordPass:** nagłówek `name,url,username,password,note,cardholdername,cardnumber,cvc,expirydate,zipcode,folder,
full_name,phone_number,email,address1,address2,city,country,state,totp,shared_folder`; kolumny po nazwie, w dowolnej
kolejności, brakujące traktowane jak puste. Pusta `name` przy `url` → host bez `www.`. Eksport pierwsze wartości
wpisuje w kolumny, resztę w `note` jako linie `etykieta: wartość`. (Listę kolumn wzięto z importera NordPass w
Bitwardenie; prawdziwego pliku NordPass nie sprawdzono.)

**Duplikaty:** wpis jest duplikatem, gdy jego cała treść (typ, nazwa, notatka, pola, własne pola) jest identyczna z
wpisem w sejfie albo wcześniejszym w pliku, po przycięciu spacji na brzegach każdego tekstu. Ten sam plik
zaimportowany drugi raz: 0 dodanych. Wpis usunięty nie liczy się. Wpis powyżej 64 KiB po zaszyfrowaniu jest
pomijany jako „za duży”. Sejf zapisuje się raz, po całym imporcie. Pusty plik, uszkodzony JSON i nierozpoznany
format dają błąd po polsku, a sejf zostaje bez zmian. Parser nie sprawdza formatu dat ani `expiry`.

**Parser CSV** (`parseCsv`, RFC 4180): cudzysłowy z przecinkami, nowymi liniami i `""`, CRLF/LF, BOM usuwany,
puste linie pomijane, niezamknięty cudzysłów → „Plik CSV jest uszkodzony”. Eksport bierze pole w cudzysłów
przy przecinku, cudzysłowie, nowej linii albo spacji na brzegu.

**Bezpieczeństwo:** eksport to jedyne miejsce, gdzie hasła opuszczają sejf jawnie. Celowo **brak** ochrony
przed formułami arkusza (`'` przed `=`, `+`, `-`, `@`), bo zepsułaby hasła; nie otwieraj pliku w Excelu.
Usuń plik po użyciu.

**Ograniczenia:** foldery, ulubione, historia haseł i daty z innych menedżerów giną; Bitwarden tylko bez
szyfrowania.

### Android

Menu ⋮ → **Import i eksport** (po „Ustawienia”). Te same trzy formaty, te same reguły mapowania, duplikatów i
sortowania co we wtyczce; pliki przez systemowy wybór pliku (bez uprawnień do pamięci).

- **Import:** **Importuj plik** → wybór pliku, format rozpoznawany z treści. Plik ponad **10 MiB** →
  „Plik jest za duży (limit 10 MiB)”; plik niebędący UTF-8 (np. Windows-1250 z Excela) → „Plik nie jest zapisany w
  UTF-8”. Podsumowanie jak we wtyczce („Dodano N wpisów (zsynchronizuj, żeby trafiły do wtyczki).”, w NordPass
  „wiersze”); nowe wpisy są lokalne do następnej synchronizacji. Import jest atomowy (jeden zapis `putAll`).
- **Eksport:** wybór formatu, ostrzeżenie, „Rozumiem…”, pole **Hasło główne**, **Zapisz plik** (nieaktywny do
  zaznaczenia zgody) → sprawdzenie hasła (przegląd V3-N6, także gdy sejf odblokowano odciskiem palca:
  `TransferModel.confirmExport` → `PhoneVaultStore.confirmMasterPassword`) → wybór miejsca. Zgoda jest
  jednorazowa (`exportApproved`): następny powrót z okna zapisu ją zużywa, a eksport bez niej kończy się
  „Wpisz hasło główne, żeby zapisać plik.”; nazwa `passholder-RRRR-MM-DD.json` (NordPass `.csv`). Po zapisie: „Zapisano plik. Usuń go zaraz
  po użyciu, zawiera hasła jawnym tekstem.”
- **Okno wyboru pliku (60 s):** wybór pliku wyprowadza z aplikacji, więc zwykła blokada po wyjściu zablokowałaby
  sejf w trakcie. Przy otwieraniu wyboru blokada po pierwszym wyjściu czeka 60 s, nawet gdy opóźnienie jest
  wyłączone; po powrocie po ponad 60 s sejf jest zablokowany („Zablokowano: wybór pliku trwał ponad 60 s”).
  Kolejne wyjście blokuje już według ustawienia.
- **Sortowanie eksportu:** `Collator` JDK „pl” z dodatkowymi regułami (spacja i interpunkcja przed cyframi, jak w
  ICU). Zgodny z wektorem `sort.json`; znane różnice: apostrof i znaki sterujące są pomijane przy porównaniu,
  `$`, emoji, pełna szerokość, `æ œ ß Ø` mogą wypaść inaczej niż w przeglądarce. Różni się tylko kolejność wpisów w
  pliku.

Zrzut: `android/app/screenshots/50-import-eksport.png`.

Kod: `core/src/transfer/` (parsery i eksport, czyste funkcje), `VaultStore.importContents` i `allContents`,
`import-summary.ts`, `views/transfer.ts`; Android: `core/transfer/*.kt`, `PhoneVault.importContents`,
`ImportSummary.kt`, `TransferFiles.kt`, `ui/TransferScreen.kt`.

## Otwórz w karcie

Chrome zamyka okienko wtyczki, gdy traci fokus, i wpisany formularz przepada. Przycisk **Otwórz w karcie ↗**
(ekrany: blokada, lista, edycja wpisu) otwiera tę samą stronę jako `popup.html?tab` w zwykłej karcie.

- Jeśli karta PassHolder jest już otwarta, przycisk przełącza na nią. W karcie przycisku nie ma.
- Odblokowany sejf zostaje odblokowany: klucze są w `chrome.storage.session`, wspólnym dla okienka i kart.
- To, co już wpisałeś w okienku, nie przechodzi do karty: kliknij przycisk przed pisaniem.

**Tryby strony** (`page-mode.ts`): `popup`, `tab` (karta z przycisku), `setup` (parowanie), `addresses`,
`transfer` (import i eksport). `isMainTab` to `tab` albo `setup`; tylko na nie przełącza przycisk. `showInTab(tryb,
widok)` (`ui/page.ts`) pokazuje widok od razu w karcie albo otwiera kartę i zamyka okienko.

`open-in-tab.ts`: `chrome.runtime.getContexts({contextTypes: ["TAB"]})` znajduje karty wtyczki bez
uprawnienia `tabs` (Chrome 116+), `chrome.tabs.update` + `chrome.windows.update` przełączają, a
`chrome.tabs.create` otwiera nową.

## Klawiatura w formularzach wtyczki: Tab i Enter

- **Tab** przechodzi tylko między polami (tekst, hasło, lista wyboru, pole wyboru, suwak generatora). Przyciski przy
  polach i w środku formularza są pomijane: Pokaż/Ukryj, Kopiuj, Generuj, Usuń przy wierszu, „+ Dodaj adres/pole/
  aplikację/plik”, Pobierz/Usuń przy załączniku, Zamknij (×) w oknie pytania o zapis. Działają myszą jak dotąd.
- Po ostatnim polu Tab trafia na przyciski formularza (Zapisz, Anuluj, Usuń, Odblokuj…), więc formularz da się
  zatwierdzić albo porzucić samą klawiaturą.
- **Enter** w polu zatwierdza cały formularz: zapisuje wpis, odblokowuje sejf (hasło lub PIN), paruje, włącza PIN,
  zapisuje adresy telefonu, pobiera plik eksportu, zapisuje login w oknie pytania o zapis.
- Wyjątek: w polu Notatka/Treść Enter to nowa linia.
- Enter nic nie robi, gdy przycisk zatwierdzenia jest nieaktywny (np. „Zapisz” w pytaniu o zapis przy pustym haśle)
  albo trwa zapis (przyciski wyłączone), więc nie zapisze dwa razy.

## Wygląd na dużych monitorach (wersja 3.1)

- **Okienko wtyczki** jest większe: 460 px szerokości, tekst 15 px.
- **Karta** dopasowuje się do okna: tekst rośnie z szerokością (14 px w małym oknie, 18 px przy 2560 px,
  najwyżej 22 px). Ctrl + / Ctrl − nadal powiększa i pomniejsza.
- **Szeroka karta (od 1000 px):** lista po lewej, wpis po prawej. Kliknięcie wiersza otwiera wpis obok listy,
  „+ Dodaj” otwiera tam nowy. Otwarty wpis jest podświetlony na liście. Po „Zapisz” wpis zostaje otwarty, lista się
  odświeża. „Anuluj” i „Usuń” zamykają prawą stronę.
- **Wąska karta:** jak w okienku, lista albo wpis.
- **Niezapisane zmiany:** gdy zmienisz wpis i klikniesz inny (albo „+ Dodaj”), PassHolder pyta „Masz niezapisane
  zmiany. Porzucić je?”.
- **Okno pytania o zapis hasła** jest większe (460 × 440), układ bez zmian.
- **Przyciski pod listą** są ikonami Material Design w jednym rzędzie: Synchronizuj, PIN, Zapis (pytanie o zapis
  haseł), Adresy telefonu, Plik (import i eksport), a z prawej Zablokuj (kłódka). Nazwa pokazuje się po najechaniu
  myszą (czytnik ekranu też ją odczytuje).
- **Ikony Material Design:** wszystkie ikony wtyczki (zakładki, wiersze, przyciski, spinacz, „Otwórz w karcie”,
  zamknięcie okna pytania o zapis, ikona na pasku Chrome) to Material Symbols zamiast emoji; kolor biorą z motywu.
- **Okienko się nie przewija:** przy długiej liście przewija się sama lista, a „Pasujące do tej strony”, przyciski
  i linia stanu są zawsze widoczne. Kilka pasujących loginów zajmuje najwyżej ok. dwa wiersze, resztę przewijasz.

## Odcisk palca i blokada po wyjściu (Android)

### Co widzi użytkownik

- Przełącznik **„Odblokowanie odciskiem palca”** w **Ustawieniach** (menu ⋮ „Więcej”; bez czytnika go nie ma; bez zapisanego
  odcisku jest wyszarzony).
- Okno odcisku otwiera się samo przy każdym otwarciu aplikacji i po blokadzie po 15 min. Po ręcznym
  „Zablokuj” trzeba nacisnąć przycisk „Odblokuj odciskiem palca”. Hasło główne działa zawsze.
- **Sejf blokuje się po wyjściu z aplikacji** (Home, lista aplikacji, Wstecz),
  domyślnie **60 s** po wyjściu. Przełącznik **„Blokuj dopiero po 60 s poza aplikacją”** wyłącza
  opóźnienie. Obrót ekranu nie blokuje.
- **Wyłączenie ekranu blokuje od razu**, także z opóźnieniem 60 s (przegląd bezpieczeństwa N1).
- „Usuń sejf z telefonu” i „Zmień hasło główne” wyłączają też odcisk.

Zrzuty (z testów): `android/app/screenshots/13-odcisk-wylaczony.png` … `19-opoznienie-wylaczone.png`.

### Blokada po wyjściu

Klucze sejfu trzyma `PhoneVaultStore`, który należy do procesu (`PassHolderApp`), a nie do ekranu. Proces
żyje po zamknięciu aktywności, więc blokadę trzeba wywołać jawnie:

```
MainActivity.onStop()  (nie przy obrocie ekranu)
  → LockController.onLeftApp()
      offerFingerprint = true, timesLeftApp += 1
      opóźnienie włączone → LeaveLock.schedule(60 s)
      opóźnienie wyłączone → lockNow()
lockNow(): trwa operacja → zablokuj po jej końcu; inaczej PhoneVaultStore.lock()
MainActivity.onStart() → LockController.onReturn()
      LeaveLock.cancel(): minęło 60 s? → lockNow()
  → LockedScreen: LaunchedEffect(timesLeftApp) → okno odcisku, gdy aktywność jest RESUMED
```

- **Wyłączenie ekranu:** `PassHolderApp` rejestruje odbiornik `ACTION_SCREEN_OFF`, który wywołuje
  `LeaveLock.lockNow()` (zatrzymuje minutnik i blokuje sejf w osobnym wątku). Powód: minutnik (`Handler`) stoi,
  gdy telefon śpi, więc bez tego klucze mogłyby zostać w pamięci dużo dłużej niż 60 s. Telefon zasypia tylko przy
  wyłączonym ekranie, więc po tej zmianie spóźniony minutnik nie przedłuża już życia kluczy.
- `LeaveLock` odlicza `SystemClock.elapsedRealtime` (liczy też w uśpieniu). Gdy system zamrozi minutnik,
  sprawdzenie przy powrocie i tak zablokuje sejf przed pokazaniem wpisu. Usługa autouzupełniania sprawdza ten
  sam termin (`LeaveLock.expired()`) przed podpowiedziami: po 60 s blokuje sejf i pokazuje „Odblokuj PassHolder”.
- Operacja na sejfie (np. Argon2id) trzyma blokadę `@Synchronized`, więc `lock()` na głównym wątku
  zamroziłby aplikację; zamiast tego `lockWaitsForOperation` blokuje sejf zaraz po końcu operacji.
- Ustawienie: `SharedPreferences "settings"`, klucz `lockDelay` (domyślnie `true`).
- Koszt: przez 60 s klucze zostają w pamięci; po blokadzie niezapisany formularz przepada.

### Kryptografia

Hasło główne nie jest nigdzie zapisywane. Zapisywany jest klucz sejfu (32 B), zaszyfrowany kluczem z
Android Keystore:

```
Włączanie: Keystore: AES-256-GCM "passholder-biometric-unlock"
           (silna biometria przy każdym użyciu, unieważniany po dodaniu odcisku)
           okno odcisku → AES-GCM(klucz sejfu) → SharedPreferences "biometric": iv + data
Odblokowanie: okno odcisku → odszyfruj data → PhoneVaultStore.unlockWithVaultKey
              (porównanie z keyCheck w stałym czasie; zły klucz = odmowa)
```

- Klucz Keystore nie opuszcza Keystore; kopia plików aplikacji nic nie daje. Od przeglądu bezpieczeństwa (I2):
  klucz powstaje w **StrongBox** (osobny układ), gdy telefon go ma (Android 9+), inaczej w zwykłym Keystore
  (TEE); działa tylko przy **odblokowanym telefonie** (`setUnlockedDeviceRequired`, Android 9+). Dotyczy klucza
  utworzonego przy włączeniu odcisku: kto włączył odcisk wcześniej, dostaje te ustawienia po wyłączeniu i
  ponownym włączeniu przełącznika.
- Każde użycie wymaga palca (`setUserAuthenticationRequired(true)` bez okna czasowego), tylko
  `BIOMETRIC_STRONG`.
- Nowy odcisk w telefonie unieważnia klucz (`KeyPermanentlyInvalidatedException`): aplikacja kasuje dane i
  prosi o hasło główne.
- Słabe punkty: odcisk jest tak silny jak zabezpieczenie telefonu (można zmusić do przyłożenia palca);
  root albo Keystore bez sprzętu osłabia ochronę.

Kod (`android/app/.../app/`): `BiometricUnlock.kt` (Keystore, zapis, okno systemowe), `BiometricController.kt`,
`LockController.kt`, `LeaveLock.kt`, `ui/FingerprintDialog.kt`, `ui/LockedScreen.kt`, `ui/ListScreen.kt`;
`PhoneVaultStore.exportVaultKey()` / `unlockWithVaultKey()`.

**Nie sprawdzono na prawdziwym telefonie** w testach automatycznych (Robolectric nie ma Keystore ani
czytnika). Do ręcznego sprawdzenia: włączenie, odblokowanie, Home i powrót przed i po 60 s, wyłączenie
ekranu, obrót, dodanie nowego odcisku.

## Zmiana hasła głównego

Tylko na telefonie: **Ustawienia → „Zmień hasło główne”** (przegląd bezpieczeństwa I1, wariant „a”).

- Pola: obecne hasło, nowe, powtórz. Nowe musi spełniać te same reguły co przy zakładaniu sejfu (`MasterPasswordRules`) i
  różnić się od obecnego. Obecne hasło jest sprawdzane jeszcze raz, choć sejf jest odblokowany.
- Telefon liczy nowy klucz z hasła (nowy salt, kilka sekund) i zawija nim **ten sam** klucz sejfu. Wpisy i pliki zostają.
- Potem telefon **zapomina wszystkie sparowane wtyczki** i anuluje kod parowania. Wtyczka przy synchronizacji dostaje
  „Telefon nie zna tej przeglądarki…”. We wtyczce: „Adresy telefonu” → „Sparuj z innym telefonem / odtwórz telefon”,
  kod z telefonu i **nowe** hasło. Wtyczka zapisuje nową kopię klucza, więc stare hasło przestaje ją otwierać. Wpisy
  niezsynchronizowane przed zmianą zostają i wysyłają się przy tym parowaniu.
- **Odcisk palca** na telefonie i **PIN** we wtyczce są wyłączane (telefon od razu, wtyczka przy ponownym parowaniu). Oba
  przechowują klucz sejfu, nie hasło, więc technicznie by działały; wyłączenie jest po to, żeby „zmiana hasła” znaczyła
  „wszystko od nowa”. Włącza się je jak wcześniej.
- Stare hasło nadal otwiera wtyczkę, dopóki nie zostanie sparowana ponownie (jej plik ma starą kopię klucza).
  Ograniczenie wariantu: klucz sejfu się nie zmienia, więc stare hasło razem ze starą kopią pliku nadal go odsłania
  ([SPEC.md](SPEC.md) §2).

Kod: `android/core/.../p2p/PhoneVaultStore.kt` (`changeMasterPassword`), `android/app/.../VaultModel.kt`
(`changeMasterPassword`), `ui/ChangePasswordScreen.kt`, `ui/SettingsScreen.kt`; wtyczka `extension/src/vault/pairing.ts`
(`repair`, `opensStaticKey`). Zrzuty: `android/app/screenshots/64-zmiana-hasla.png`, `65-haslo-zmienione.png`.

## Czyszczenie schowka

Skopiowane hasło znika ze schowka po minucie.

- Wtyczka: alarm w service workerze i dokument offscreen (`clipboard.ts`, `background.ts`, `offscreen.ts`).
- Android: WorkManager (`SecureClipboard.kt`). Zadanie WorkManagera leży w bazie na dysku, więc trafia do niego
  tylko **HMAC-SHA256 hasła z losowym kluczem procesu** (klucz jest tylko w pamięci), a nie sam skrót SHA-256,
  który dla słabego hasła dałoby się odwrócić słownikiem (przegląd bezpieczeństwa N6). Zadanie niesie też jawny
  identyfikator klucza: gdy proces zdążył się zrestartować, klucza już nie ma i schowek jest czyszczony bez
  porównania (tak samo jak wtedy, gdy Android 10+ nie pozwala czytać schowka w tle).

## Autouzupełnianie

Chrome: wtyczka wpisuje login, kartę albo adres w pola otwartej strony. Android: telefon podpowiada wpisy z
sejfu w polach innych aplikacji i przeglądarek ([niżej](#android-1)).

### Chrome

- **Pasujące do tej strony:** na zakładce Loginy okienko pokazuje u góry sekcję „Pasujące do tej strony” z
  loginami dla adresu otwartej karty (dokładny host przed subdomenami, w grupie po nazwie). Przycisk
  **Wypełnij** wpisuje login i hasło. Adres wpisu `http` pasuje do strony `http` i `https`, adres `https` tylko
  do `https`; `www.`, port i schemat są brane pod uwagę, `localhost` i adresy IP tylko dokładnie. Subdomena
  pasuje tylko w obrębie jednej domeny rejestrowalnej z listy sufiksów publicznych (PSL): wpis `example.com`
  pasuje do `x.example.com`, ale wpis `github.io` albo `co.uk` nie pasuje do `ktos.github.io` ani `sklep.co.uk`
  (inni właściciele). Lista jest wbudowana (ICANN i prywatne sufiksy, np. `github.io`, `blogspot.com`; także
  polskie jak `waw.pl`, `shop.pl`); aktualizacja: pobrać `public_suffix_list.dat` z publicsuffix.org i
  `npm run gen-psl -w core -- <plik>` (zapisuje kopię dla TypeScriptu i Kotlina).
- **Karta i kontakt:** wiersz na zakładce Karty i Kontakty ma **Wypełnij** (tylko w okienku, nie w karcie
  PassHolder). Karta: tylko na stronach `https` (i `localhost`); kontakt: imię, nazwisko, e-mail, telefon,
  pierwszy adres i data urodzenia. Ważność karty dzielona na miesiąc i rok zależnie od pól i opcji `<select>`.
- **Skrót** `Alt+Shift+L` (Mac: `Command+Shift+L`; do V3.1 był `Ctrl+Shift+L`): przy dokładnie jednym loginie
  zapisanym dla tego samego hosta wypełnia od razu, w pozostałych przypadkach (zero lub kilka, login pasujący tylko
  jako subdomena, zablokowany sejf) otwiera okienko, gdzie wybiera się **Wypełnij**. Zmiana skrótu:
  `chrome://extensions/shortcuts`. Chrome przypisuje proponowany skrót tylko przy instalacji i tylko gdy nikt go nie
  zajął (Chrome, inna wtyczka); inaczej skrót zostaje pusty. Dlatego pod „Pasujące do tej strony” okienko pokazuje
  „Skrót wypełniania: …” albo „Skrót wypełniania nie jest ustawiony” z przyciskiem **Ustaw skrót** (otwiera
  `chrome://extensions/shortcuts`). Odczyt: `chrome.commands.getAll()` (`fillShortcut` w `ui/active-tab.ts`).
- **Jak wpisuje:** pola rozpoznaje po `autocomplete`, typie, nazwie, etykiecie i placeholderze (polskie i
  angielskie słowa); wpisuje przez setter prototypu i wysyła `input` oraz `change`, więc działa z React/Vue. Pomija
  pola ukryte, wyłączone, tylko do odczytu i `type=hidden`; pusta wartość nie nadpisuje pola; `new-password`
  (rejestracja) zostaje puste. Pomija też pola niewidoczne (`opacity: 0`, zerowy rozmiar, poza ekranem). Kontakt i
  karta (każda strona może o nie poprosić) wypełniają tylko formularz pola z kursorem (bez kursora: formularz
  pierwszego pola, które da się wypełnić) i tylko pola naprawdę widoczne: nie przycięte `clip-path`/`clip`, co
  najmniej 10 × 10 px, nie ucięte przez rodzica z `overflow`, nie przykryte innym elementem (etykieta pola nad nim
  się nie liczy; pole poniżej ekranu tak). Formularz z dokładnie jednym widocznym polem hasła dostaje login i hasło; w przeciwnym razie (logowanie dwuetapowe, ale też rejestracja z dwoma polami hasła) wypełniane jest tylko pierwsze widoczne pole loginu, a gdy go nie ma, pierwsze pole e-mail.
- **Komunikaty:** „Nie znaleziono pól logowania”, „Nie znaleziono pól karty (mogą być w ramce operatora
  płatności), skopiuj dane ręcznie”, „Nie znaleziono pól adresu”; ponadto zablokowany sejf, strona niepasująca do
  loginu, karta na stronie bez https i strona, na której Chrome nie pozwala wstrzykiwać skryptów (np. `chrome://`).

**Bezpieczeństwo:**

- Nowe uprawnienia to tylko `activeTab` i `scripting`: bez `host_permissions` i bez skryptów w manifeście (istniejące opcjonalne `optional_host_permissions` `http://*/*` służy połączeniu z telefonem, nie autouzupełnianiu). Skrypt
  `autofill-content.js` jest wstrzykiwany dopiero przy wypełnianiu, w czynnej karcie.
- Do strony trafia tylko plan wypełnienia (`FillPlan`: pola jednego wpisu), nigdy klucze ani inne wpisy.
- Service worker sam sprawdza stronę (adres pobrany z karty przez `tabs.get`, `matchLogins` dla loginu, https dla
  karty) i przyjmuje komunikat `fill` (oraz `password-copied`) tylko ze stron wtyczki (`sender.id` i `sender.url`
  `chrome-extension://<id>/`), nie od skryptów wtyczki w stronie. Okienku nie ufa.
- Wypełniane są tylko ramki z tym samym origin co górna ramka, a origin sprawdzonej strony jest przypięty przy
  wstrzyknięciu (po nawigacji karty nic się nie wpisze). Ramki płatnicze z innego origin zostają puste.

Kod: `core/src/autofill/` (`match.ts`, `psl.ts` z `psl-rules.ts`, `fields.ts`, `keywords.ts`, `values.ts`), `extension/src/autofill/`
(`fill-page.ts`, `fill-tab.ts`), `autofill-content.ts`, `background.ts` (komunikat `fill`, polecenie `fill-login`),
`ui/active-tab.ts`, `views/list.ts`. Wymaga Chrome 127 lub nowszego.

### Android

PassHolder jest systemową usługą autouzupełniania (Android 8+). Włączenie: **Ustawienia** → wiersz
**Autouzupełnianie** („Włączone”/„Wyłączone”) → **Włącz** otwiera systemowy wybór usługi
([INSTALACJA.md](INSTALACJA.md#24-autouzupełnianie)).

- **Podpowiedzi:** pod polem lista (nazwa wpisu i opis: login, `•••• 1234`, imię i nazwisko), najwyżej 10. Na
  Androidzie 11+ z klawiaturą, która to obsługuje (np. Gboard), te same podpowiedzi także w pasku klawiatury.
  Wybór wpisuje wszystkie pola formularza naraz.
- **Co pasuje:** loginy w aplikacji – te z pakietem aplikacji na liście „Aplikacje” wpisu; w
  zaufanej przeglądarce (Chrome, Firefox, Edge, Brave, Samsung Internet, Opera, DuckDuckGo, Vivaldi i ich
  odmiany) – po adresie strony, te same reguły co we wtyczce. Domenę strony podaną przez inną aplikację (np. jej
  WebView) PassHolder pomija, więc obca aplikacja nie dostanie loginu banku. Karty i kontakty: wszystkie, w
  kolejności listy; kartę przeglądarka dostaje tylko na `https` (i `localhost`). Strona, której schematu
  przeglądarka nie podaje (Android 8.0–8.1 zawsze), liczy się jak `http`: bez loginów zapisanych jako `https` (także
  adresów bez schematu) i bez kart; nowy login z takiej strony dostaje adres `http://domena`.
- **Ręczne wyszukiwanie (V3.1):** gdy lista nie ma tego, czego trzeba (np. login zapisany pod inną domeną), ostatnią
  podpowiedzią jest **Szukaj w PassHolder** (przy otwartym sejfie i ≥ 1 wpisie tego rodzaju; na pasku klawiatury
  przypięta). Stuknięcie otwiera ekran z polem „Szukaj…” (nazwa, login, adresy) i listą wpisów formularza. Stuknij
  wpis: **Wpisz** wypełnia pola od razu; przyciski kopiowania: login i hasło (login), numer i CVC (karta), e-mail i
  telefon (kontakt). Hasła, numer i CVC znikają ze schowka po minucie. **Wpisz** jest nieaktywne, gdy wpisu nie wolno
  tu wpisać (np. karta na stronie `http`). Przy zablokowanym sejfie i braku dopasowań „Odblokuj PassHolder” po
  odblokowaniu pokazuje ten sam ekran; po „Wpisz” trzeba jeszcze stuknąć pokazaną podpowiedź (ograniczenie systemu).
- **Rozpoznanie po podpisie (przegląd V3-S3):** sama nazwa pakietu nie wystarcza, bo aplikacja spoza sklepu może
  zająć nazwę nieobecnej przeglądarki albo aplikacji banku.
  - Przeglądarka liczy się jako zaufana tylko z certyfikatem podpisu z listy (SHA-256, lista Google'a uprzywilejowanych
    przeglądarek dla kluczy dostępu). Z innym certyfikatem jest zwykłą aplikacją: jej domena się nie liczy.
  - Aplikacja wpisu: telefon zapamiętuje certyfikat aplikacji (skrót SHA-256, w prywatnych ustawieniach
    PassHoldera, `app_certs`) przy wyborze z listy „+ Wybierz aplikację”, przy zapisie nowego loginu w tej
    aplikacji, a dla pakietu wpisanego ręcznie albo przyszłego z wtyczki lub importu – przy pierwszej podpowiedzi
    (zaufanie przy pierwszym użyciu). Potem loginy dostaje tylko aplikacja z tym certyfikatem (albo jego następcą
    z historii podpisu po zmianie klucza). Nowy wybór z listy zastępuje zapamiętany certyfikat.
  - Pakiet, którego PassHolder nie widzi (widoczność pakietów Androida 11+), nie dostaje nic.
  - Ograniczenie: fałszywa aplikacja zainstalowana **przed** pierwszą podpowiedzią dla ręcznie wpisanego pakietu
    zostanie zapamiętana jako prawdziwa.
- **Rodzaj formularza:** pola rozpoznawane jak we wtyczce (`autofillHints`, `autocomplete` z HTML, typ pola,
  identyfikator, podpowiedź, opis; polskie i angielskie słowa). Pole loginu lub hasła → loginy; samo pole
  e-mail (pierwszy krok logowania, np. Google) → też loginy; pola karty → karty; pozostałe pola adresu → kontakty.
  Formularz rejestracji z samym polem `new-password` nie dostaje nic; z polem e-mail i `new-password` pole e-mail
  dostaje loginy (jak wyżej), pole nowego hasła nic. Wpis bez żadnej wartości dla pól jest pomijany.
- **Zablokowany sejf:** jedna podpowiedź **Odblokuj PassHolder** → ekran z hasłem głównym i
  **Odblokuj odciskiem palca** (okno odcisku otwiera się samo) → od razu podpowiedzi dla tego samego formularza.
  Potem sejf znów się blokuje: po 60 s albo od razu, zależnie od „Blokuj dopiero po 60 s poza aplikacją”.
  **Anuluj** albo Wstecz: nic się nie wypełnia, sejf zostaje zablokowany (także gdy odblokowanie już trwało).
- Bez sejfu na telefonie i w samym PassHolderze usługa nic nie podpowiada. Zapisywanie nowych haseł:
  [Pytanie o zapis, Android](#android-2).

**Bezpieczeństwo:**

- Usługę wywołuje tylko system (`BIND_AUTOFILL_SERVICE`); ekran odblokowania nie jest dostępny dla innych
  aplikacji (`exported="false"`) i ma blokadę zrzutów ekranu (`FLAG_SECURE`).
- Usługa nie trzyma wpisów ani kluczy: wpisy są odszyfrowywane przy każdym żądaniu, tylko do budowy odpowiedzi.
- Aplikacja widzi tylko wartości wybranego wpisu, i to dopiero po wyborze podpowiedzi.

Kod: `android/core/.../core/autofill/` (`Keywords.kt`, `Fields.kt`, `Values.kt`, `Match.kt`, `PublicSuffix.kt` z
zasobem `public_suffix_rules.txt`, `Planner.kt`; port
`core/src/autofill/` plus `matchApp`, `verifyApp` i `planDatasets`), `android/app/.../app/autofill/` (`ViewNodeReader.kt`,
`ResponseBuilder.kt`, `PassHolderAutofillService.kt`, `AutofillUnlockActivity.kt`), `AppTrust.kt` (certyfikaty
aplikacji), `ui/AutofillUnlockScreen.kt`, `AutofillStatus.kt`, `ui/SettingsScreen.kt`.

## Pytanie o zapis

Po zalogowaniu wtyczka (Chrome) albo telefon (Android) pyta, czy zapisać nowy login albo zaktualizować hasło
istniejącego. Tylko loginy.

### Chrome

- **Włączenie:** przycisk **Zapis** na liście (obok „PIN”) → **Pytaj o zapis haseł**. Chrome prosi o dostęp do
  wszystkich stron (`https://*/*` i `http://*/*`); odmowa zostawia przełącznik wyłączony. Domyślnie wyłączone.
  Przełącznik to samo uprawnienie `https://*/*` (bez osobnej flagi): odebranie go w `chrome://extensions` też
  wyłącza pytanie. Wyłączenie zabiera uprawnienie; `http://*/*` zostaje, gdy któryś adres telefonu jest `http`.
- **Kiedy pyta:** po wysłaniu formularza przez użytkownika z widocznym, niepustym polem hasła (submit, Enter w
  polu hasła, klik przycisku w tym samym formularzu albo kontenerze; zdarzenia wywołane skryptem strony się nie
  liczą), także formularza z danymi kontaktowymi i hasłem oraz z
  samym polem „nowe hasło”. Hasło: pole „nowe hasło” (rejestracja, zmiana hasła), inaczej
  hasło; login: pole loginu, inaczej e-mail przed hasłem. Pyta, gdy nie ma wpisu z tym loginem (**Zapisz**) albo
  jest z innym hasłem (nagłówek „Zmiana hasła: <wpis>”, **Zapisz** zmienia hasło, a stare zostaje w ukrytym polu
  własnym „Poprzednie hasło” wpisu, tylko ostatnie); to samo hasło: cisza. Login porównywany bez
  wielkości liter i spacji na brzegach. Decyzja liczona jest od nowa przy każdym pytaniu i odpowiedzi.
  Zmienić hasło można tylko we wpisie z tym samym hostem: login z `moje.bank.pl` nie zmienia wpisu `bank.pl`
  (zamiast tego „Nowy login”), a ten sam login i hasło zapisane dla `bank.pl` nie wywołują pytania.
- **Co się zapisuje:** nazwa i adres to sama domena (`github.com`, bez `www.` i ścieżki); strona `http` →
  `http://domena`, port niestandardowy zostaje.
- **Okno (podgląd z edycją):** osobne małe okno wtyczki (380 × 420, przy prawym górnym rogu okna Chrome), a na
  ikonie wtyczki w tej karcie odznaka „?”. Nagłówek na żywo: „Nowy login”, „Zmiana hasła:
  <wpis>” albo „Ten login jest już zapisany”. Pola **Nazwa** (tylko nowy login; puste = domena), **Login**,
  **Hasło** (Pokaż/Ukryj, bez Kopiuj), „Strona: <host>”. Przyciski **Zapisz** (nieaktywny bez hasła i gdy login już jest),
  **Nie teraz** (×: to samo), **Nigdy dla tej strony**. Zmiana loginu albo hasła przelicza decyzję (nowy /
  zmiana hasła / już jest); przy zmianie hasła okno mówi, że obecne trafi do „Poprzednie hasło”. Po zapisie
  „Zapisano” i okno zamyka się po 2 s. Kandydat (login i hasło) żyje w pamięci sesji Chrome do 2 minut albo do
  decyzji, jeden na kartę; nowy login w tej samej karcie przełącza otwarte okno na siebie.
- **Zamknięcie okna jego własnym przyciskiem systemowym** (nie ×): pytanie zostaje za odznaką; klik w ikonę
  wtyczki pokazuje je w okienku. Okno nie otwiera się samo ponownie w tej karcie, dopóki nie przyjdzie nowy login.
- **„Nigdy”:** host trafia na listę w **Zapis** → „Nigdy dla tych stron” (**Usuń** przywraca pytanie).
- **Zablokowany sejf:** okno nie ma pól ani hasła, tylko host, login i **Odblokuj i zapisz** → przełącza na kartę
  i otwiera nad nią okienko wtyczki; po odblokowaniu (hasło albo PIN) okienko najpierw pokazuje ten sam podgląd z bieżącej karty, potem pokazuje listę. Czytanie sejfu na potrzeby pytania nie
  przedłuża automatycznej blokady.
- **Złe hasło:** gdy po wysłaniu strona (ten sam origin) znów pokazuje ten sam pusty formularz logowania,
  okno się zamyka (odznaka zostaje); kandydat czeka na następne wysłanie.

**Ograniczenia:**

- Karty otwarte przed włączeniem wymagają przeładowania.
- Logowanie w ramce z innym origin niż strona nie jest zgłaszane.
- Złe hasło bez przeładowania strony (SPA) i tak pokazuje okno.
- Okno kradnie fokus stronie; strona to widzi (`blur`) i może się domyślić, że login nie był zapisany z tym
  hasłem. Wymaga prawdziwego wysłania formularza przez użytkownika, więc nie da się tak sprawdzać haseł seriami.
- Strona może wysłać formularz skryptem w ciągu kilku sekund po dowolnym kliknięciu użytkownika (aktywacja
  użytkownika): wtedy okno pyta o login i hasło podsunięte przez stronę. Zapis wymaga kliknięcia **Zapisz** w
  osobnym oknie, a stare hasło zostaje w „Poprzednie hasło”.
- Lista „Nigdy” jest jawna w `chrome.storage.local` (działa przy zablokowanym sejfie): kto ma dostęp do profilu
  Chrome, zobaczy te hosty.

**Bezpieczeństwo:**

- Skrypt `save-watch.js` widzi pola formularzy na wszystkich stronach, dlatego uprawnienie jest opcjonalne i
  domyślnie wyłączone. Wysyła do tła tylko login, hasło i podpis formularza, bez adresu.
- Skrypt liczy tylko zdarzenia użytkownika: `click` i `keydown` z `isTrusted`, `submit` z `isTrusted` i aktywną
  aktywacją użytkownika (`navigator.userActivation.isActive`), bo Chrome oznacza jako zaufany też `submit` z
  `form.requestSubmit()` skryptu.
- Service worker bierze adres z `sender.url` (ramka, która wysłała), sprawdza, że ma ten sam origin co karta, i
  przyjmuje wiadomości tylko od własnych skryptów (`sender.id`); pytania i odpowiedzi tylko ze stron wtyczki.
  Strona nie podszyje się pod inną domenę.
- Pytanie jest w osobnym oknie (`chrome.windows.create`, `type: "popup"`), nie w stronie: strona go nie widzi,
  nie przykryje i nie podsunie pod kliknięcie. `save-prompt.html` nie jest już `web_accessible_resources`, więc
  strona nie może go osadzić u siebie. Okno dostaje `{id, host, username, password, decision, entryName, locked}`:
  hasło kandydata, żeby dało się je poprawić (przy zablokowanym sejfie bez hasła). Hasło nie trafia do skryptu
  strony ani do `chrome.storage.local`. Haseł innych wpisów sejfu okno nie dostaje.
- Okno zamyka service worker: od razu po „Nie teraz” i „Nigdy”, 2 s po zapisie, po wygaśnięciu kandydata.

Kod: `core/src/save/` (`url.ts`: `saveUrl`, `saveName`; `decide.ts`: `decideSave`, `newLogin`, `withPassword`;
wektory `core/test-vectors/save/`), `extension/src/save/` (`read-form.ts`, `watch.ts`, `candidates.ts`,
`registration.ts`, `messages.ts`, `prompt-view.ts`: podgląd z edycją, `prompt-window.ts`: okno i odznaka), `save-watch.ts`, `save-prompt.ts`, `views/save-settings.ts`,
`views/save-question.ts`, `background.ts`.

### Android

Po wysłaniu formularza logowania w aplikacji lub w Chrome system wyświetla okno z pytaniem o zapis w
PassHolder (treść zależy od wersji Androida i języka). Od Androida 9 po „Zapisz” otwiera się podgląd, w którym można poprawić dane
przed zapisem; PassHolder zapisuje nowy login albo nowe hasło istniejącego. Tylko loginy.

- **Włączenie:** ⋮ → **Ustawienia** → **Pytaj o zapis haseł** (domyślnie włączone). Wymaga włączonej usługi
  autouzupełniania ([Autouzupełnianie](#android-1)). Chrome musi używać „innej usługi autouzupełniania”. Przy
  wyłączonym przełączniku odpowiedzi usługi nie mają prośby o zapis; zmiana działa od następnego wypełniania.
- **Kiedy pyta:** system pyta, gdy ekran z polem hasła (także „nowe hasło”) znika po wpisaniu danych: logowanie,
  rejestracja, formularz z danymi kontaktowymi i hasłem, zmiana hasła. Login może być pusty (uzupełnisz go w podglądzie).
  Hasło: pole „nowe hasło”, inaczej hasło; login: pole loginu, inaczej ostatni e-mail przed hasłem. Decyzja jak w
  Chrome: brak wpisu z tym loginem → nowy; jest z innym hasłem → zmiana hasła (stare w ukrytym polu
  „Poprzednie hasło”); to samo hasło: nic. Jak w Chrome hasło zmienia się tylko we wpisie z tym samym hostem
  (subdomena daje nowy login).
  Login porównywany bez wielkości liter i spacji na brzegach. Pytanie dotyczy także ekranu logowania, na którym
  nie było pasujących wpisów (usługa zwraca wtedy odpowiedź tylko z prośbą o zapis, nie „nic”).
- **Podgląd przed zapisem (Android 9+):** ekran „Zapisz w PassHolder” z polami **Nazwa** (tylko nowy wpis),
  **Login** i **Hasło** (ukryte, **Pokaż**) do edycji oraz adresem strony albo aplikacją (tylko do odczytu).
  Nagłówek liczy się na bieżąco: „Nowy login” albo „Zmiana hasła: <nazwa wpisu>”. **Zapisz** jest nieaktywny przy
  pustym haśle i gdy login z tym hasłem już jest; jeśli taki jest już przy wejściu, krótki komunikat „Ten login jest
  już zapisany w PassHolder” i zamknięcie. Przy zapisie sejf jest czytany od nowa, więc zmiana z ostatnich chwil
  (synchronizacja, inny zapis) nie zostaje nadpisana. Zablokowanie sejfu w trakcie podglądu: „Zapisz” prosi o
  odblokowanie i wraca do podglądu z tym, co wpisano. Wyjście z podglądu (także w tło) blokuje sejf (D1), jeśli to
  ten ekran go odblokował; sejf otwarty wcześniej w aplikacji zostaje otwarty.
  Dane z podglądu żyją tylko w pamięci ekranu.
- **Co się zapisuje:** w zaufanej przeglądarce (Chrome i pozostałe z listy, rozpoznane po certyfikacie podpisu) nazwa i adres to sama domena, jak w
  Chrome (`github.com`; `http` → `http://domena`). W innej aplikacji wpis dostaje nazwę aplikacji i jej pakiet na
  liście „Aplikacje”; domenę zgłoszoną przez obcą aplikację (WebView) PassHolder pomija. Po zapisie komunikat
  „Zapisano w PassHolder” albo „Zaktualizowano hasło w PassHolder”; błąd to komunikat „Nie udało się zapisać w
  PassHolder” (Android 8.0–8.1: błąd trafia do systemu, a czy i jak go pokaże, zależy od niego). Zmiana czeka na synchronizację jak każda inna.
- **Zablokowany sejf:** po zaakceptowaniu okna systemowego otwiera się ekran odblokowania (hasło główne albo
  odcisk palca, ten sam co przy podpowiedzi), po nim podgląd (otwarty sejf: od razu podgląd) i zapis z komunikatem. Login i hasło czekają w pamięci procesu
  do 2 minut (nie w intencji, nie na dysku); starszych nie zapisuje nic. Wstecz i **Anuluj**: nic nie zapisane,
  kandydat skasowany; przed odblokowaniem sejf zostaje zablokowany, na podglądzie blokuje się jak po zapisie (D1). Po zapisie sejf blokuje się jak po podpowiedzi: po 60 s albo od
  razu (zależnie od „Blokuj dopiero po 60 s poza aplikacją”); stary termin 60 s po wcześniejszym odblokowaniu nie
  przeszkadza. Sejf otwarty wcześniej w aplikacji zostaje otwarty.
- **Android 8.0–8.1 (API 26–27):** bez podglądu (system nie pozwala otworzyć ekranu): otwarty sejf zapisuje od
  razu; przy zablokowanym system dostaje komunikat „Odblokuj PassHolder i
  spróbuj ponownie” (ekran odblokowania z prośby o zapis działa od API 28); nic nie jest zapisane.

**Ograniczenia:**

- Tylko login i hasło; adres w aplikacji bez przeglądarki z listy zaufanych zapisuje się pod pakietem.
- Okno systemowe pojawia się wedle uznania Androida i aplikacji (np. gdy ekran logowania nie znika).
- Logowanie dwuetapowe (e-mail na wcześniejszym ekranie, hasło na następnym): wpis zapisuje się z pustym loginem, który (od API 28) można uzupełnić w podglądzie.
- Zapis w tle odświeża listę po powrocie do aplikacji, ale otwarty już formularz edycji nie jest przeładowywany:
  edycja tego samego wpisu tuż po zapisie w tle może nadpisać nowe hasło.

**Bezpieczeństwo:**

- Prośbę o zapis dokleja tylko usługa; identyfikatory pól i opis aplikacji (pakiet, domena) trafiają do
  `clientState` w chwili wypełniania, bo przy zapisie formularz bywa już ukryty.
- Kandydat przy zablokowanym sejfie żyje tylko w pamięci procesu (2 minuty), ekran odblokowania ma
  `exported="false"` i `FLAG_SECURE`.

Kod: `android/core/.../core/save/` (`SaveUrl.kt`, `Decide.kt`, `SaveFields.kt`; port `core/src/save/`, te same
wektory), `android/app/.../app/autofill/` (`SaveState.kt`, `SaveLogin.kt`, `PendingSave.kt`,
`AutofillAuthActivity.kt`, `AutofillSaveActivity.kt`, `AutofillUnlockActivity.kt`, `PassHolderAutofillService.kt`,
`ResponseBuilder.kt`), `PassHolderApp.kt` (`Settings.askToSave`), `ui/SettingsScreen.kt`.
