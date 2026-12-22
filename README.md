# LinkLoopChat

Client Telegram **non ufficiale** Nexiquar per Android, Linux e Windows.

Versione provvisoria 0.3.0: interfaccia chat professionale e sobria in vero Liquid Glass, con allegati Nexiquar Drive/foto/video/documenti/audio, posizione, sondaggi, contatti, emoji/sticker/GIF, vocali, reazioni, rispondi/modifica/fissa, ricerca, profilo e impostazioni (stesso motore grafico del Nexiquar Store: aurora, backdrop campionato e sfocato, rifrazione, speculare, rim light) su Android, Linux e Windows; flusso di accesso predisposto secondo gli stati TDLib:

1. api_id e api_hash inseriti dall'utente e salvati solo sul dispositivo
2. numero di telefono
3. codice ricevuto via Telegram
4. password 2FA, se richiesta
5. lista chat, messaggi e invio

Nessuna credenziale Telegram è inclusa nel codice o nei pacchetti. Il motore nativo TDLib (`tdjson`) verrà collegato tramite `TelegramEngine` quando saranno disponibili api_id/api_hash propri di LinkLoopChat; fino ad allora la build mostra chiaramente lo stato provvisorio e non simula un accesso reale.

Non è un'app ufficiale Telegram e non è affiliata a Telegram.
