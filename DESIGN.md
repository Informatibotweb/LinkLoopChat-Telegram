# LinkLoopChat — Design System (specifica Figma)

Vero Liquid Glass Apple (iOS 26, come le foto di riferimento di Mattia:
Telegram iOS nuovo chiaro): contenuto bianco/piatto, **vetro trasparente
chiaro** solo sugli elementi flottanti — tab bar a capsula, composer,
bottoni circolari, card login, pillola data. Dietro il vetro un'aurora
chiara colorata (blu/viola/rosa/teal) che il vetro **rifrange ai bordi**
come una lente; niente grafite opaco, niente arcobaleno sul contenuto.

## Token colore
- `bg` aurora chiara #C9E4FF→#E9E2FF→#FFE3EE + aloni blu/viola/rosa/teal
- `pane` bianco 232/255 · `selected` #DCEEFF · `bubble-in` bianco
- `bubble-out` #DFF5D2 · `search` bianco 215/255 con bordo vetro
- `text` #111318 · `sub` #6E7B8A · `icon` #1C1C1E · `accent` #0A84FF
- `glass` bianco trasparente alpha 88–138 adattivo alla luminanza sotto,
  backdrop campionato+sfocato forte, rifrazione a lente (zoom 2%→15% in
  bande inset), speculare diagonale forte, rim bianco 215, dispersione
  ciano/rosa ai bordi, ombra morbida blu-grigia
- `logo` LinkLoopChat Liquid Composer v3 (`assets/logo.png`)

## Icone — GRANDI e visibili (fix 0.9.0)
Bug 0.8.x Android: `u=s/dp(24)` rendeva il tratto quasi invisibile sul
Redmi. Ora `u=s/24`, tratto 2.15 in unità griglia. Misure: tab 30,
bottoni header/composer 27 in cerchio vetro 44, ricerca 22, invio 24,
mute/spunte/pin 18, badge tab rosso 20. Mai icone piccole/grigie chiare.

## Misure
- Tab bar capsula flottante h76 r38, label 12, selezionato pillola blu
- Composer capsula h62 r31 · Ricerca h48 · FAB 62 · Riga chat 72, avatar 54
- Titolo 26 · Nome 16 semibold · Anteprima 14 · Bolla 15
- Ogni schermata Android/Linux/Windows stessi token e misure (dp=px).
