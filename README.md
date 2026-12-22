# LinkLoopChat

Client Telegram **non ufficiale** Nexiquar per Android, Linux e Windows.

Versione 1.3.0 — sticker animati veri (WebM in loop su Android, WebP animato su PC con decoder TwelveMonkeys: prima su desktop gli sticker erano invisibili perché Java non decodifica WebP), pannello sticker con Salvati/Recenti/Pacchetti, click su uno sticker apre il pacchetto (aggiungi pacchetto, salva nei preferiti), sezioni forum visibili con lista sezioni e chip (niente più sezione a caso), player musicale interno con coda/seek/avanti-indietro (Android tutti i formati; desktop MP3/OGG/WAV interni, AAC/Opus col player di sistema), icona Linux corretta nella barra delle app (StartupWMClass + icone hicolor), compenetrazioni corrette (titoli lunghi, tab bar), Liquid Glass più opaco e leggibile, ricerca pubblica di canali/gruppi esterni con apertura e iscrizione, versione web su https://linkloopchat.netlify.app. Precedente 1.2.0 — redesign Telegram iOS: Liquid Glass su tutto (fogli, menu, info, bolle, righe chat), info persona con foto hero a tutto schermo, azioni vetro e card cellulare/username/bio (fix bio formattedText), picker **Nexiquar Cloud diretto**: accedi con account Nexiquar, navighi cartelle, cerchi e il file scelto viene decifrato e inviato in chat senza scaricarlo a mano. Precedente 1.1.0 con motore TDLib vero (tdjson 1.8.71) e credenziali app integrate in build da Nexiquar: login con numero e codice, chat vere, foto profilo, contatti e profilo veri, info contatto/gruppo/canale, comandi e pulsanti inline dei bot, media visibili e riproducibili (foto, sticker, video, documenti, audio, vocali). Precedente 0.9.1: fix icone/bolla dallo screenshot Redmi di Mattia — glifi 21dp (invio 20) in cerchi vetro da 38dp dentro bottoni 42dp con margini 4–6dp tra header e composer (niente più cerchi sovrapposti, microfono e invio separati), tratto sottile 1.65, tab 25. Bolla in uscita min 108dp con padding 14 e riga ora+spunte spaziata: anche "ciao" si legge intero con ora e doppia spunta. Vero Liquid Glass Apple chiaro (vetro trasparente con rifrazione sopra aurora chiara, come Telegram iOS nuovo), tab bar a capsula h76, composer h60. L'APK ora include TDLib nativo per arm64/arm/x86_64 (circa 35 MB).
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

Funzioni: allega da **Nexiquar Cloud** (picker diretto con login Nexiquar, cartelle e ricerca), foto, video, documenti e audio con invio
vero via TDLib; posizione e contatto condivisi, sondaggio testuale, emoji,
vocali registrati e inviati, reazioni, rispondi/modifica/fissa/elimina,
cerca, contatti veri, profilo vero, info e comandi bot.

## Accesso: solo numero e codice

Come iMe e gli altri client pubblici, le credenziali API (api_id/api_hash) sono
**integrate nell'app da Nexiquar**: l'utente inserisce solo numero di telefono,
codice ricevuto via Telegram ed eventuale password 2FA. Nessuno deve andare su
my.telegram.org. I valori reali vengono iniettati in build
(`LINKLOOP_API_ID`/`LINKLOOP_API_HASH`); nel sorgente pubblico restano vuoti
(`core/AppCredentials.java`) e non sono committati nel repo.

Il motore nativo TDLib (`tdjson`, via JNA in `core/TdlibEngine.java`) gestisce
autenticazione numero/codice/2FA, lista chat con foto, cronologia con media,
contatti, profilo, info, comandi/pulsanti bot e invio messaggi/allegati.
La sessione resta sul dispositivo (database TDLib locale).

Non è un'app ufficiale Telegram e non è affiliata a Telegram.
