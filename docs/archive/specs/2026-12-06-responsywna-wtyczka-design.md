# Responsywny interfejs wtyczki (wersja 3.1) – projekt

Zaakceptowany przez właściciela 2026-12-06 (wątek „Zrób responsywny interfejs wtyczki”).

## Cel i powód

Na monitorach większych niż 1080p wtyczka jest za mała, w okienku wtyczki i w karcie Chrome.
Przyczyny w kodzie: stałe rozmiary w px (tekst 13 px, szerokość 360 px, lista do 380 px), ta sama
kolumna 360 px w karcie, oraz domyślny arkusz Chrome dla stron rozszerzeń (`extension_fonts.css`),
który ustawia `body { font-size }` (na Windows zwykle 75%), więc tekst wychodzi jeszcze mniejszy.

## Cele

1. Karta Chrome, szerokie okno (≥ 1000 px): dwie kolumny – lewa: zakładki, szukaj, lista, przyciski;
   prawa: otwarty wpis albo nowy wpis („+ Dodaj”). Bez wyboru: „Wybierz wpis z listy”. Po zapisie
   wpis zostaje otwarty, lista się odświeża. Wybrany wiersz jest wyróżniony.
2. Karta Chrome, wąskie okno (< 1000 px): jedna kolumna jak dziś, do ~720 px szerokości
   (lista albo wpis, nie oba).
3. Pozostałe ekrany w karcie (odblokowanie, PIN, Zapis, Adresy, Plik, parowanie): jedna wyśrodkowana
   kolumna do ~720 px.
4. Tekst w karcie rośnie z szerokością okna (14 → 18 px), odstępy liczone względem tekstu (em/rem);
   powiększenie Chrome (Ctrl +/−) dalej działa.
5. Okienko wtyczki: jedna kolumna, szerokość 460 px, tekst 15 px, wyższa lista (limit Chrome 800×600).
6. Niezapisane zmiany: wybór innego wpisu albo „+ Dodaj”, gdy formularz w prawej kolumnie jest
   zmieniony, pokazuje pytanie „Porzucić niezapisane zmiany?”.
7. Okno pytania o zapis hasła: układ bez zmian, większe tak, żeby treść się mieściła.

## Poza zakresem

- Co otwiera się w okienku, a co w karcie (zostaje bez zmian, decyzja właściciela).
- Nowe funkcje widoków, zmiana kolorów i stylu.

## Podejścia

- **A) Tylko powiększenie** (większy tekst, szersza kolumna) – odrzucone przez właściciela.
- **B) Dwie kolumny w szerokiej karcie** – wybrane przez właściciela.
  Sposób budowy (moja decyzja): jeden układ DOM w karcie (`.split` z panelem listy i panelem wpisu);
  CSS decyduje: szeroko – dwie kolumny, wąsko – widać panel wpisu, gdy jest otwarty, inaczej listę.
  Dzięki temu zmiana szerokości okna nie wymaga ponownego rysowania w JS.

## Decyzje zostawione wykonawcy

- Dokładne wartości odstępów; progi w CSS (1000 px, 720 px) mogą się przesunąć o kilkadziesiąt px po zrzutach.
