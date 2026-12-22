# LinkLoopChat

Client Telegram **non ufficiale** Nexiquar per Android, Linux e Windows.

Versione provvisoria 0.5.0: **layout del Telegram ufficiale** (titolo e menu,
ricerca "Cerca chat" a pillola, Chat archiviate, righe chat con avatar, ora e
badge, pulsante +, barra inferiore flottante Chat/Contatti/Impostazioni/
Profilo) con la **grafica Liquid Glass del Nexiquar Store**: aurora scura
dietro tutto, pannelli che campionano il backdrop, lo sfocano davvero
(bitmap ridotta + box blur), lo rifrangono con zoom verso il centro, tinta
vetro, riflesso speculare, rim light ciano/bianco/viola e ombre morbide
colorate. Rebrand LinkLoopChat, nessun marchio Telegram. Vedi NOTICE.md e
LICENSE (GPLv2).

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
