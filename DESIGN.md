# LinkLoopChat — Design System (specifica Figma)

Design professionale da client di messaggistica: layout del Telegram ufficiale
nuovo (lista chat piatta, ricerca a pillola, barra inferiore flottante) con il
Liquid Glass del Nexiquar Store usato **solo** sugli elementi flottanti
(barra tab, composer, FAB, card login, pillola data), come in iOS 26.
Niente arcobaleno: sfondo blu notte neutro, vetro sobrio.

## Token colore
- `bg`        #0E1621  sfondo conversazione
- `pane`      #17212B  pannello lista / header
- `pane-2`    #1C2A38  hover riga
- `selected`  #2B5278  riga selezionata / bolla in uscita
- `bubble-in` #182533  bolla in entrata
- `search`    #242F3D  campo ricerca / input
- `text`      #FFFFFF
- `sub`       #8A9BA8  anteprime, orari, sottotitoli
- `accent`    #2AABEE  link, badge, FAB, invio
- `accent-2`  #8774E1  gradiente logo / rim vetro
- `hairline`  #FFFFFF14 separatori 1px
- `glass`     bianco 10–16% + blur backdrop + rim 1px bianco 28% + speculare

## Tipografia (scala 8pt)
- Titolo app 22 semibold · Nome chat 16 semibold · Anteprima 14 regular
- Orario 12 · Badge 12 semibold · Bolla 15/20 · Sottotitolo header 13
- Tab label 11 medium · Chip 13 medium

## Griglia e misure
- Spaziature multiple di 4, margini laterali 12–16
- Riga chat 72, avatar 54, gap 12, separatore rientrato 78
- Ricerca pillola h40 r20 · Chip h32 r16 · Tab bar flottante h64 r32, margine 12
- Header h64 · Composer flottante h56 r28, margine 16 · FAB 56
- Bolle r18 (angolo coda r6), padding 8×12, max 430 desktop / 78% mobile
- Icone disegnate vettoriali 24, tratto 1.8, mai emoji come icone UI

## Componenti
ChatRow (avatar+online, nome+verificato/muto, anteprima, ora+spunte, badge
pillola, pin), FolderChips, GlassTabBar, GlassComposer (emoji, allega,
campo, vocale/invio), Bubble (testo, ora+spunte in linea), DatePill,
PinnedBar, LoginCard (logo loop, campi etichettati, CTA 48 r14).

## Regole
- Vetro vero: backdrop campionato e sfocato, rifrazione leggera, rim light,
  speculare superiore, ombra morbida. Solo elementi flottanti.
- Aurora: due aloni blu/viola a bassa opacità, mai saturi, mai dietro il testo.
- Ogni schermata Android/Linux/Windows usa gli stessi token e misure (dp=px).
