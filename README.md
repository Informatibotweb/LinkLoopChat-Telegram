# LinkLoopChat

Client Telegram **non ufficiale** Nexiquar per Android, Linux e Windows.

Versione provvisoria 0.9.0: vero Liquid Glass Apple chiaro (vetro trasparente con rifrazione sopra aurora chiara, come Telegram iOS nuovo nelle foto di Mattia) e icone grandi visibili — corretto il bug Android che rendeva le icone quasi invisibili (scala tratto). Tab bar a capsula h76 icone 30, composer h62, bottoni vetro 44. Base 0.8.1: fix crash Android.
(`assets/logo.png`, icona adattiva in safe zone, logo vero nella card login
e accanto al titolo) e Liquid Glass serio migliorato secondo i principi di
liquidglassdesign.com: rifrazione a lente sui bordi (bande inset con zoom
crescente), tinta grafite adattiva al colore/luminanza del backdrop,
speculare diagonale, dispersione appena visibile sul rim, ombra a due
strati e spessore interno. Niente arcobaleno, niente giocattolo.
Specifica in `DESIGN.md`.
Layout del Telegram ufficiale nuovo — lista chat piatta con avatar
online/verificato/muto/spunte/badge a pillola, ricerca "Cerca chat", chip
cartelle, FAB, tab bar flottante — con il Liquid Glass del Nexiquar Store
**solo sugli elementi flottanti** (tab bar, composer, pillola data, card
login): backdrop campionato e sfocato davvero, rifrazione, rim light,
speculare. Sfondo blu notte neutro, niente arcobaleno, icone vettoriali
disegnate. Stessi token su Android, Linux e Windows. Rebrand LinkLoopChat,
nessun marchio Telegram. Vedi NOTICE.md e LICENSE (GPLv2).

Funzioni: allega **Nexiquar Drive**, foto, video, documenti, audio, posizione,
sondaggi, contatti; emoji/sticker/GIF, vocali, reazioni, rispondi/modifica/
fissa, cerca, contatti, profilo, impostazioni.

## Accesso: solo numero e codice

Come iMe e gli altri client pubblici, le credenziali API (api_id/api_hash) sono
**integrate nell'app da Nexiquar**: l'utente inserisce solo numero di telefono,
codice ricevuto via Telegram ed eventuale password 2FA. Nessuno deve andare su
my.telegram.org. I valori reali vengono iniettati in build
(`LINKLOOP_API_ID`/`LINKLOOP_API_HASH`) appena Telegram sblocca la creazione
dell'app; nel sorgente pubblico restano vuoti (`core/AppCredentials.java`).

Il motore nativo TDLib (`tdjson`) verrà collegato tramite `TelegramEngine`
insieme alle credenziali integrate; fino ad allora la build mostra chiaramente
lo stato provvisorio/anteprima e non simula un accesso reale.

Non è un'app ufficiale Telegram e non è affiliata a Telegram.
