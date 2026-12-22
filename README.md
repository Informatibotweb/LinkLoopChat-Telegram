# LinkLoopChat

Client Telegram **non ufficiale** Nexiquar per Android, Linux e Windows.

Versione provvisoria 0.4.0: **grafica del Telegram ufficiale** — tema darkblue e
nuova interfaccia Liquid Glass (lista chat scura, ricerca a pillola, barra
inferiore in vetro flottante Chat/Contatti/Impostazioni/Profilo, composer in
vetro) — ripresa dal codice libero del client ufficiale Android (GPLv2,
https://github.com/DrKLO/Telegram) e desktop (GPLv3,
https://github.com/telegramdesktop/tdesktop), con rebrand LinkLoopChat.
Vedi NOTICE.md e LICENSE (GPLv2).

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
