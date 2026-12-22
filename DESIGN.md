# LinkLoopChat — Design System (specifica Figma)

Vero Liquid Glass Apple (iOS 26, come le foto di riferimento di Mattia:
Telegram iOS nuovo chiaro): contenuto bianco/piatto, **vetro trasparente
chiaro su tutto** (1.2.0, richiesta Mattia): tab bar, composer, bottoni,
card login, pillola data, righe chat, bolle, header, fogli/menu (niente
dialoghi Android grigi), info persona hero foto + azioni/card vetro,
picker Nexiquar Cloud. Dietro il vetro un'aurora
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

## Icone — misura Apple (fix 0.9.1)
0.9.0 esagerava (screenshot Redmi: cerchi header/composer sovrapposti,
glifi enormi, bolla "ciao" tagliata). Ora `u=s/24`, tratto sottile 1.65 in
unità griglia. Misure: glifi header/composer 21 (invio 20) in cerchio vetro
38 inset 2 dentro bottone 42, margini 4–6 tra i bottoni (microfono/invio
separati), tab 25, ricerca 20, mute/spunte/pin 16, badge tab rosso 18.
Bolla: min 108 in uscita / 96 in entrata, padding 14/9/14/7, riga meta
ora+spunte (15) con gap 5 e margine sopra 3 — testo corto mai tagliato.

## Misure
- Tab bar capsula flottante h76 r38, label 12, selezionato pillola blu
- Composer capsula h60 r31 · Ricerca h48 · FAB 62 · Riga chat 72, avatar 54
- Titolo 26 · Nome 16 semibold · Anteprima 14 · Bolla 15
- Ogni schermata Android/Linux/Windows stessi token e misure (dp=px).
